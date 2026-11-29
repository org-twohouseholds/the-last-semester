package com.extracreditstudios.thelastsemester.server;

import com.extracreditstudios.thelastsemester.server.db.*;
import com.extracreditstudios.thelastsemester.server.security.*;
import com.extracreditstudios.thelastsemester.shared.messages.ChangePassword;
import com.extracreditstudios.thelastsemester.shared.messages.Delete;
import com.extracreditstudios.thelastsemester.shared.messages.Login;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.Register;
import com.extracreditstudios.thelastsemester.shared.messages.SelectAction;
import com.extracreditstudios.thelastsemester.shared.messages.SelectCharacter;
import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.Tournament;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.ConflictResponse;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.HttpResponseException;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.http.staticfiles.Location;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import javax.sql.DataSource;

public class Server {

    private static final Map<MatchKey, Match> activeMatches = new ConcurrentHashMap<>();

    public static void registerTournament(Tournament tournament) {
        String lobbyId = tournament.getLobby().getLobbyID();
        for (Match match : tournament.getBracket()) {
            MatchKey key = new MatchKey(lobbyId, match.getMatchId());
            Match existingMatch = activeMatches.putIfAbsent(key, match);
            if (existingMatch != null && existingMatch != match) {
                throw new IllegalStateException("A different match already uses this lobby and match ID");
            }
        }
    }

    public static void removeTournament(Tournament tournament) {
        String lobbyId = tournament.getLobby().getLobbyID();
        for (Match match : tournament.getBracket()) {
            activeMatches.remove(new MatchKey(lobbyId, match.getMatchId()), match);
        }
    }

    private static Match findMatch(String lobbyId, String matchId) {
        return activeMatches.get(new MatchKey(lobbyId, matchId));
    }

    private record MatchKey(String lobbyId, String matchId) { }

    public static void main(String[] args) throws IOException {
        HikariDataSource ds = setupDB();
        Javalin server = createServer(ds);
        server.start(7070);
    }

    static Javalin createServer(DataSource ds) {
        return createServer(ds, cfg -> {
        });
    }

    // extraConfig lets tests change the setup
    static Javalin createServer(DataSource ds, Consumer<JavalinConfig> extraConfig) {
        Javalin server = Javalin.create(cfg -> {
            cfg.staticFiles.add(sfConfig -> {
                sfConfig.directory = "/static"; // serve src/main/resources/static (index.html)
                sfConfig.location = Location.CLASSPATH;
                sfConfig.hostedPath = "/";
            });
            extraConfig.accept(cfg);
        });
        server.before("/api/*", Server::checkProtocolVersion);
        setupRegister(server, ds);
        setupDelete(server, ds);
        setupDeleteWithCredentials(server, ds);
        setupLogin(server, ds);
        setupLogout(server, ds);
        setupChangePassword(server, ds);
        setupSelectCharacter(server, ds);
        selectAction(server, ds);
        return server;
    }

    private static HikariDataSource setupDB() throws IOException {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:mysql://db:3306/the_last_semester");
        cfg.setUsername("user");
        cfg.setPassword(Files.readString(Path.of("/run/secrets/db_pw")).strip());
        return new HikariDataSource(cfg);
    }

    private static void checkProtocolVersion(Context ctx) {
        String protocolVersion = ctx.header("protocol-version");
        if (protocolVersion == null || !protocolVersion.equals(Protocol.VERSION)) {
            throw new HttpResponseException(426, "Please update your game");
        }
    }

    private static String checkAndGetSessionToken(Context ctx) {
        // Require the Bearer prefix before extracting the token.
        String authorization = ctx.header("Authorization");
        String bearerPrefix = "Bearer ";
        if (authorization == null ||
            !authorization.regionMatches(true, 0, bearerPrefix, 0, bearerPrefix.length())) {
            ctx.header("WWW-Authenticate", "Bearer");
            throw new UnauthorizedResponse("A valid session token is required");
        }

        String session_token = authorization.substring(bearerPrefix.length()).strip();
        if (!MessageValidator.validateSessionToken(session_token)) {
            ctx.header("WWW-Authenticate", "Bearer");
            throw new UnauthorizedResponse("Invalid session token");
        }
        return session_token;
    }

    private static String getPasswordHashBySessionTokenHash(Context ctx, DataSource ds, String sessionTokenHash)
        throws SQLException {
        String passwordHash = AccountStore.findPasswordHash(ds, sessionTokenHash);
        if (passwordHash == null) {
            ctx.header("WWW-Authenticate", "Bearer");
            throw new UnauthorizedResponse("A valid session token is required");
        }
        return passwordHash;
    }

    private static void setupRegister(Javalin server, DataSource ds) {
        server.post("/api/auth/register", ctx -> {
            Register.Request request = MessageValidator.validateRegisterRequest(ctx);
            String password_hash = Passwords.hash(request.password());
            String session_token = SessionTokens.newToken();
            String session_token_hash = SessionTokens.hash(session_token);
            AccountStore.createAccount(ds, request.username(), password_hash, session_token_hash);
            ctx.json(new Register.Response(session_token));
            ctx.status(201);
        });
    }

    private static void setupDelete(Javalin server, DataSource ds) {
        server.post("/api/account/delete", ctx -> {
            Delete.Request request = MessageValidator.validateDeleteRequest(ctx);

            String session_token = checkAndGetSessionToken(ctx);
            String session_token_hash = SessionTokens.hash(session_token);
            String password_hash = getPasswordHashBySessionTokenHash(ctx, ds, session_token_hash);

            if (!Passwords.verify(password_hash, request.password())) {
                throw new ForbiddenResponse("Incorrect password");
            }

            AccountStore.deleteAccount(ds, session_token_hash, password_hash);
            ctx.status(204);
        });
    }

    private static void setupDeleteWithCredentials(Javalin server, DataSource ds) {
        server.post("/api/account/delete-with-credentials", ctx -> {
            Delete.WithCredentialsRequest request = MessageValidator.validateDeleteWithCredentialsRequest(ctx);
            Account account;
            try {
                account = AccountStore.getAccount(ds, request.username());
            } catch (NotFoundResponse e) {
                throw new ForbiddenResponse("Invalid credentials");
            }

            if (!Passwords.verify(account.password_hash(), request.password())) {
                throw new ForbiddenResponse("Invalid credentials");
            }

            AccountStore.deleteAccountByUsername(ds, account.username(), account.password_hash());
            ctx.status(204);
        });
    }

    private static void setupLogin(Javalin server, DataSource ds) {
        server.post("/api/auth/login", ctx -> {
            Login.Request request = MessageValidator.validateLoginRequest(ctx);
            Account account = AccountStore.getAccount(ds, request.username());
            String password = request.password();
            boolean isVerified = Passwords.verify(account.password_hash(), password);
            if (isVerified) {
                String session_token = SessionTokens.newToken();
                String session_token_hash = SessionTokens.hash(session_token);
                AccountStore.updateSessionToken(ds, account.username(), session_token_hash);
                ctx.json(new Login.Response(session_token));
                ctx.status(200);
            } else {
                throw new HttpResponseException(401, "Invalid password");
            }
        });
    }

    private static void setupLogout(Javalin server, DataSource ds) {
        server.post("/api/auth/logout", ctx -> {
            String session_token = checkAndGetSessionToken(ctx);
            String session_token_hash = SessionTokens.hash(session_token);
            AccountStore.setSessionTokenNull(ds, session_token_hash);
            ctx.status(204);
        });
    }


    private static void setupChangePassword(Javalin server, DataSource ds) {
        server.put("/api/account/password", ctx -> {
            String authorization = ctx.header("Authorization");

            if (authorization == null || !authorization.startsWith("Bearer ") ||
                authorization.substring(7).isBlank()) {
                throw new UnauthorizedResponse("Missing or invalid session token");
            }

            String sessionTokenHash = SessionTokens.hash(authorization.substring(7));
            ChangePassword.Request request = MessageValidator.validateChangePasswordRequest(ctx);

            AccountStore.changePassword(ds, sessionTokenHash, request.old_password(),
                request.new_password());

            ctx.status(204);
        });
    }

    private static void setupSelectCharacter(Javalin server, DataSource ds) {
        server.post("/api/character/select", ctx -> {
            String session_token = checkAndGetSessionToken(ctx);
            SelectCharacter.Request request = MessageValidator.validateSelectCharacterRequest(ctx);
            String session_token_hash = SessionTokens.hash(session_token);
            if (!AccountStore.selectCharacter(ds, session_token_hash, request.character_id())) {
                ctx.header("WWW-Authenticate", "Bearer");
                throw new UnauthorizedResponse("A valid session token is required");
            }
            ctx.status(204);
        });
    }

    private static void selectAction(Javalin server, DataSource ds) {
        server.post("/api/fight/select", ctx -> {
            String session_token = checkAndGetSessionToken(ctx);
            String session_token_hash = SessionTokens.hash(session_token);
            Account account;
            try {
                account = AccountStore.getAccountBySessionTokenHash(ds, session_token_hash);
            } catch (UnauthorizedResponse e) {
                ctx.header("WWW-Authenticate", "Bearer");
                throw new UnauthorizedResponse("A valid session token is required");
            }

            SelectAction.Request request = MessageValidator.validateSelectAction(ctx);
            Match match = findMatch(request.lobbyId(), request.matchId());
            if (match == null) {
                throw new NotFoundResponse("Match not found");
            }

            TournamentParticipation participant;
            if (match.getParticipantA().getPlayer().getUsername().equals(account.username())) {
                participant = match.getParticipantA();
            } else if (match.getParticipantB().getPlayer().getUsername().equals(account.username())) {
                participant = match.getParticipantB();
            } else {
                throw new ForbiddenResponse("You are not a participant in this match");
            }

            // Muss, weil Thread wie mehrere HTTP Anfragen funktionieren
            synchronized (match) {
                if (request.turn() != match.getTurnNumber()) {
                    throw new ConflictResponse("The requested turn is no longer current");
                }

                Ability ability = participant.getCharacter().getAbilities().stream()
                    .filter(candidate -> candidate.toDTO().equals(request.ability()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestResponse("Ability is not available to this player"));

                if (!match.submitAbility(participant, ability)) {
                    throw new ConflictResponse("The action cannot be submitted at this time");
                }
                if (match.bothSubmitted()) {
                    match.resolveTurn(System.currentTimeMillis());
                }
            }
            ctx.status(204);
        });
    }

}
