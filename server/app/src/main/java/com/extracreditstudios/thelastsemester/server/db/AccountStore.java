package com.extracreditstudios.thelastsemester.server.db;

// import com.extracreditstudios.thelastsemester.server.db.Account;
import com.extracreditstudios.thelastsemester.server.security.Passwords;

import io.javalin.http.ConflictResponse;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.UnauthorizedResponse;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

import javax.sql.DataSource;

public class AccountStore {

    public static void createAccount(DataSource ds, String username, String password_hash,
                                     String session_token_hash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "INSERT INTO account (username, password_hash, session_token_hash) VALUES " +
                     "(?, ?, ?)")) {
            ps.setString(1, username);
            ps.setString(2, password_hash);
            ps.setString(3, session_token_hash);
            ps.executeUpdate();
        } catch (SQLIntegrityConstraintViolationException e) {
            if (e.getErrorCode() == 1062) { // duplicate key
                if (e.getMessage().contains("uq_account_username")) {
                    throw new ConflictResponse("Username already taken");
                }
            }
            throw e; // session token collision (very unlikely) only fails one request
        }
    }

    public static void changePassword(DataSource ds, String sessionTokenHash, String oldPassword,
                                      String newPassword, String replacementTokenHash) throws SQLException {
        String oldHash;
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT password_hash FROM account WHERE session_token_hash = ?")) {
            ps.setString(1, sessionTokenHash);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new UnauthorizedResponse("Invalid session");
                }
                oldHash = rs.getString(1);
            }
        }

        if (!Passwords.verify(oldHash, oldPassword)) {
            throw new ForbiddenResponse("Invalid password");
        }
        String newHash = Passwords.hash(newPassword);

        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE account SET password_hash = ?, session_token_hash = ? " +
                 "WHERE session_token_hash = ? AND password_hash = ?")) {
            ps.setString(1, newHash);
            ps.setString(2, replacementTokenHash);
            ps.setString(3, sessionTokenHash);
            ps.setString(4, oldHash);
            if (ps.executeUpdate() == 0) {
                throw new ConflictResponse("Password was changed concurrently");
            }
        }
    }

    public static String findPasswordHash(DataSource ds, String session_token_hash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT password_hash FROM account WHERE session_token_hash = ?")) {
            ps.setString(1, session_token_hash);
            try (ResultSet result = ps.executeQuery()) {
                return result.next() ? result.getString("password_hash") : null;
            }
        }
    }

    public static void deleteAccount(DataSource ds, String session_token_hash,
                                     String password_hash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "DELETE FROM account WHERE session_token_hash = ? " +
                     "AND CAST(password_hash AS BINARY) = CAST(? AS BINARY)")) {
            ps.setString(1, session_token_hash);
            ps.setString(2, password_hash);
            if (ps.executeUpdate() == 0) {
                throw new ConflictResponse("Account changed before deletion");
            }
        }
    }

    public static void deleteAccountByUsername(DataSource ds, String username, String passwordHash)
        throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "DELETE FROM account WHERE username = ? " +
                     "AND CAST(password_hash AS BINARY) = CAST(? AS BINARY)")) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            if (ps.executeUpdate() == 0) {
                throw new ConflictResponse("Account changed before deletion");
            }
        }
    }

    /**
     * Returns false if no account has this session token.
     */
    public static boolean selectCharacter(DataSource ds, String session_token_hash,
                                          int character_id) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE account SET selected_character_id = ? WHERE session_token_hash = ?")) {
            ps.setInt(1, character_id);
            ps.setString(2, session_token_hash);
            return ps.executeUpdate() > 0;
        }
    }

    public static Account getAccount(DataSource ds, String username) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT * FROM account WHERE username = ?")) {
            ps.setString(1, username);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Account(rs.getLong("id"), rs.getString("username"), rs.getString("password_hash"),
                    rs.getString("session_token_hash"), rs.getInt("selected_character_id"), rs.getInt("trophy_count"));
            }
        }
        // Both login and credential-based deletion perform a verification on a hit.
        // On a miss, match that work after returning the connection to the pool.
        Passwords.verifyMissingAccount();
        throw new NotFoundResponse("Account with username: " + username + " not found");
    }

    public static Account getAccountBySessionTokenHash(DataSource ds, String sessionTokenHash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT * FROM account WHERE session_token_hash = ?")) {
            ps.setString(1, sessionTokenHash);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Account(rs.getLong("id"), rs.getString("username"), rs.getString("password_hash"),
                        rs.getString("session_token_hash"), rs.getInt("selected_character_id"), rs.getInt("trophy_count"));
                }
            }
        }
        throw new UnauthorizedResponse("Invalid session");
    }

    public static int getTrophyCount(DataSource ds, long accountId) throws SQLException {
        try (Connection c = ds.getConnection()) {
            return getTrophyCount(c, accountId);
        }
    }

    public static int getTrophyCount(Connection c, long accountId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                 "SELECT trophy_count FROM account WHERE id = ?")) {
            ps.setLong(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("trophy_count");
                }
            }
        }
        throw new NotFoundResponse("Account not found");
    }

    public static boolean setTrophyCount(DataSource ds, long accountId, int trophyCount) throws SQLException {
        try (Connection c = ds.getConnection()) {
            return setTrophyCount(c, accountId, trophyCount);
        }
    }

    public static boolean setTrophyCount(Connection c, long accountId, int trophyCount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                 "UPDATE account SET trophy_count = ? WHERE id = ?")) {
            ps.setInt(1, trophyCount);
            ps.setLong(2, accountId);
            return ps.executeUpdate() == 1;
        }
    }

    // A login that verified the previous password must not overwrite a rotated session.
    public static void updateSessionToken(DataSource ds, Account verifiedAccount,
                                          String sessionTokenHash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE account SET session_token_hash = ? WHERE id = ? AND password_hash = ?")) {
            ps.setString(1, sessionTokenHash);
            ps.setLong(2, verifiedAccount.id());
            ps.setString(3, verifiedAccount.password_hash());
            if (ps.executeUpdate() == 0) {
                throw new UnauthorizedResponse("Invalid credentials");
            }
        }
    }

    public static void setSessionTokenNull(DataSource ds, String session_token_hash) throws SQLException {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE account SET session_token_hash = NULL WHERE session_token_hash = ?")) {
            ps.setString(1, session_token_hash);
            ps.executeUpdate();
        }
    }
}
