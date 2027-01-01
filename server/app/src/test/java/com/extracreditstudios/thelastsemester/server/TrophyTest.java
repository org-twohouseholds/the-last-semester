package com.extracreditstudios.thelastsemester.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.server.db.Account;
import com.extracreditstudios.thelastsemester.server.db.AccountStore;
import com.extracreditstudios.thelastsemester.server.security.Passwords;
import com.extracreditstudios.thelastsemester.server.security.SessionTokens;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.model.GamePhase;
import com.extracreditstudios.thelastsemester.shared.model.Lobby;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.Player;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.NotFoundResponse;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLTransientException;
import java.sql.Statement;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrophyTest {

    private static final String LOOPBACK = "127.0.0.1";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private static JdbcDataSource dataSource;
    private static Javalin server;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws SQLException {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:trophy_test;MODE=MySQL;DB_CLOSE_DELAY=-1");

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE account (
                    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                    username VARCHAR(20) NOT NULL,
                    password_hash VARCHAR(255) NOT NULL,
                    session_token_hash CHAR(64),
                    selected_character_id INT NOT NULL DEFAULT 0,
                    trophy_count INT UNSIGNED NOT NULL DEFAULT 0,
                    CONSTRAINT uq_account_username UNIQUE (username),
                    CONSTRAINT uq_account_session_token_hash UNIQUE (session_token_hash)
                )
                """);
        }

        server = Server.createServer(dataSource).start(LOOPBACK, 0);
        baseUrl = "http://" + LOOPBACK + ":" + server.port();
    }

    @AfterAll
    static void stopServer() throws ReflectiveOperationException {
        if (server != null) {
            server.stop();
        }
        serverLobbies().clear();
        serverPlayers().clear();
    }

    @BeforeEach
    void clearState() throws SQLException, ReflectiveOperationException {
        serverLobbies().clear();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("TRUNCATE TABLE account");
        }
        serverPlayers().clear();
    }

    @Test
    void trophyAwardIsRetriedAfterTransientDatabaseFailures() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        serverLobbies().add(finishedLobby(account.id()));

        AtomicInteger connectionAttempts = new AtomicInteger();
        DataSource flakyDataSource = (DataSource) Proxy.newProxyInstance(
            DataSource.class.getClassLoader(), new Class<?>[] {DataSource.class},
            (proxy, method, args) -> {
                if (method.getName().equals("getConnection")
                    && connectionAttempts.incrementAndGet() < 3) {
                    throw new SQLTransientException("temporary");
                }
                try {
                    return method.invoke(dataSource, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            });

        tickLobbies(System.currentTimeMillis(), flakyDataSource);
        awaitTrophyAwards();

        assertEquals(3, connectionAttempts.get());
        assertEquals(1, trophyCount(sessionToken));
    }

    @Test
    void failedTrophyIsRecoveredByNextWinAfterQuitAndRejoin() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");

        AtomicInteger connectionAttempts = new AtomicInteger();
        DataSource brokenDataSource = (DataSource) Proxy.newProxyInstance(
            DataSource.class.getClassLoader(), new Class<?>[] {DataSource.class},
            (proxy, method, args) -> {
                connectionAttempts.incrementAndGet();
                throw new SQLTransientException("database down");
            });

        Lobby first = joinAndWin(sessionToken, account.id());
        first.setDeadlineMillis(System.currentTimeMillis() + 60_000L);
        tickLobbies(System.currentTimeMillis(), brokenDataSource);
        awaitTrophyAwards();

        assertEquals(3, connectionAttempts.get());
        assertEquals(0, trophyCount(sessionToken));
        postLobbyAction(sessionToken, "quit");
        assertFalse(serverPlayers().containsKey(account.id()));

        joinAndWin(sessionToken, account.id());
        tickLobbies(System.currentTimeMillis(), dataSource);
        awaitTrophyAwards();
        assertEquals(2, trophyCount(sessionToken));
    }

    @Test
    void rejoiningWinnerKeepsExistingTrophies() throws Exception {
        String token = createAccount("tournament_winner");
        long id = AccountStore.getAccount(dataSource, "tournament_winner").id();
        assertTrue(AccountStore.setTrophyCount(dataSource, id, 5));
        postLobbyAction(token, "join");
        postLobbyAction(token, "quit");
        joinAndWin(token, id);
        assertEquals(5, serverPlayers().get(id).getTrophyCount());
        tickLobbies(System.currentTimeMillis(), dataSource);
        awaitTrophyAwards();
        assertEquals(6, trophyCount(token));
    }

    private static Lobby joinAndWin(String token, long id) throws Exception {
        Lobby lobby = new Lobby(UUID.randomUUID().toString(), 60_000L, false, 2);
        serverLobbies().add(lobby);
        postLobbyAction(token, "join");
        assertEquals(lobby, serverPlayers().get(id).getLobby());
        lobby.startTournament();
        finishWithWinner(lobby, id);
        return lobby;
    }

    private static void postLobbyAction(String token, String action) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/lobby/" + action))
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .POST(HttpRequest.BodyPublishers.noBody()).build();
        assertEquals(204, CLIENT.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    void trophyCountEndpointReturnsOnlyTheAuthenticatedAccountsCount() throws Exception {
        String firstToken = createAccount("first_trophy_user");
        String secondToken = createAccount("second_trophy_user");
        Account firstAccount = AccountStore.getAccount(dataSource, "first_trophy_user");
        Account secondAccount = AccountStore.getAccount(dataSource, "second_trophy_user");

        assertTrue(AccountStore.setTrophyCount(dataSource, secondAccount.id(), secondAccount.trophyCount()+1));
        assertTrue(AccountStore.setTrophyCount(dataSource, secondAccount.id(), 2));
        HttpResponse<String> firstResponse = getTrophyCount(firstToken);
        JsonNode firstBody = JSON.readTree(firstResponse.body());
        assertEquals(200, firstResponse.statusCode());
        assertEquals(1, firstBody.size());
        assertTrue(firstBody.has("trophyCount"));
        assertEquals(0, firstBody.get("trophyCount").asInt());
        assertEquals(2, trophyCount(secondToken));
        assertEquals(0, AccountStore.getTrophyCount(dataSource, firstAccount.id()));
    }

    @Test
    void trophyCountEndpointRejectsMissingMalformedAndUnknownSessions() throws Exception {
        createAccount("trophy_user");

        assertEquals(401, getTrophyCountWithAuthorization(null).statusCode());
        assertEquals(401, getTrophyCountWithAuthorization("Basic not-a-bearer-token").statusCode());
        assertEquals(401, getTrophyCount(SessionTokens.newToken()).statusCode());
    }

    @Test
    void trophyCountEndpointRejectsMissingOrOutdatedProtocolVersion() throws Exception {
        String sessionToken = createAccount("trophy_user");

        assertEquals(426, getTrophyCount(sessionToken, null).statusCode());
        assertEquals(426, getTrophyCount(sessionToken, "outdated-version").statusCode());
        assertEquals(200, getTrophyCount(sessionToken, Protocol.VERSION).statusCode());
    }

    @Test
    void incrementingMissingAccountReturnsFalseAndReadingItReturnsNotFound() throws Exception {
        assertFalse(AccountStore.setTrophyCount(dataSource, Long.MAX_VALUE, 2));
        assertThrows(NotFoundResponse.class,
                () -> AccountStore.getTrophyCount(dataSource, Long.MAX_VALUE));
    }

    @Test
    void unfinishedTournamentDoesNotAwardTrophyOrRemoveLobby() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = lobbyWithPlayers(account.id());
        serverLobbies().add(lobby);

        tickLobbies(System.currentTimeMillis(), dataSource);

        assertEquals(0, trophyCount(sessionToken));
        assertTrue(serverLobbies().contains(lobby));
    }

    @Test
    void finishedLobbyWithoutTournamentDoesNotAwardTrophy() throws Exception {
        String sessionToken = createAccount("trophy_user");
        Lobby lobby = new Lobby(UUID.randomUUID().toString(), 60_000L, false);
        lobby.setPhase(com.extracreditstudios.thelastsemester.shared.model.GamePhase.FINISHED);
        lobby.setDeadlineMillis(0L);
        serverLobbies().add(lobby);

        tickLobbies(System.currentTimeMillis(), dataSource);

        assertEquals(0, trophyCount(sessionToken));
        assertFalse(serverLobbies().contains(lobby));
    }

    @Test
    void botTournamentWinnerDoesNotReceiveTrophy() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = finishedLobbyWithBotWinner(account.id());
        serverLobbies().add(lobby);

        tickLobbies(System.currentTimeMillis(), dataSource);
        awaitTrophyAwards();

        assertEquals(0, trophyCount(sessionToken));
        assertFalse(serverLobbies().contains(lobby));
    }

    @Test
    void lobbyRejectsTournamentWinnerLookupBeforeTournamentFinishes() throws Exception {
        createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = lobbyWithPlayers(account.id());

        assertThrows(IllegalStateException.class, lobby::getTournamentWinner);
    }

    @Test
    void finishedTournamentAwardsItsHumanWinnerOnce() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = finishedLobby(account.id());
        serverLobbies().add(lobby);

        // Expiry detaches the winner before the award is submitted to the executor.
        tickLobbies(System.currentTimeMillis(), dataSource);
        assertFalse(serverPlayers().containsKey(account.id()));
        awaitTrophyAwards();
        assertEquals(1, trophyCount(sessionToken));
        assertFalse(serverLobbies().contains(lobby));

        tickLobbies(System.currentTimeMillis(), dataSource);
        awaitTrophyAwards();

        assertEquals(1, trophyCount(sessionToken));
    }

    @Test
    void trophyIsAwardedBeforeLobbyExpiresAndOnlyOnce() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = finishedLobby(account.id());
        long now = System.currentTimeMillis();
        lobby.setDeadlineMillis(now + 60_000L);
        serverLobbies().add(lobby);

        tickLobbies(now, dataSource);
        awaitTrophyAwards();
        assertEquals(1, trophyCount(sessionToken));
        assertTrue(serverLobbies().contains(lobby));

        tickLobbies(now + 100, dataSource);
        awaitTrophyAwards();
        assertEquals(1, trophyCount(sessionToken));

        tickLobbies(now + 60_000L, dataSource);
        assertFalse(serverLobbies().contains(lobby));
    }

    @Test
    void leavingFinishedLobbyAwardsWinnerBeforeRemoval() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = finishedLobby(account.id());
        serverLobbies().add(lobby);
        Method leave = Server.class.getDeclaredMethod("leaveLobby", Lobby.class, Player.class, DataSource.class);
        leave.setAccessible(true);
        for (Player player : java.util.List.copyOf(lobby.getPlayerList())) {
            leave.invoke(null, lobby, player, dataSource);
        }
        awaitTrophyAwards();
        assertEquals(1, trophyCount(sessionToken));
        assertFalse(serverLobbies().contains(lobby));
    }

    @Test
    void leavingFinalDuringFightFinishesTournament() throws Exception {
        verifyFinalForfeit(GamePhase.FIGHT, false);
    }

    @Test
    void leavingBeforeFightKeepsFinalOpenWithABot() throws Exception {
        String token = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        for (GamePhase phase : java.util.List.of(GamePhase.SHOP, GamePhase.ANIMATION)) {
            Lobby lobby = lobbyWithPlayers(account.id());
            lobby.setPhase(phase);
            serverLobbies().add(lobby);
            Player opponent = lobby.getPlayerList().get(1);
            Match match = lobby.getTournament().getCurrentBracket().get(0);
            TournamentParticipation seat = match.getParticipantA().getPlayer() == opponent
                ? match.getParticipantA() : match.getParticipantB();
            Method leave = Server.class.getDeclaredMethod("leaveLobby", Lobby.class, Player.class, DataSource.class);
            leave.setAccessible(true);
            leave.invoke(null, lobby, opponent, dataSource);

            assertEquals(phase, lobby.getPhase());
            assertTrue(seat.getPlayer().isBot());
            assertFalse(seat.isEliminated());
            assertEquals(com.extracreditstudios.thelastsemester.shared.model.MatchStatus.IN_PROGRESS,
                match.getStatus());
            assertTrue(lobby.claimTrophyAward().isEmpty());
        }
        awaitTrophyAwards();
        assertEquals(0, trophyCount(token));
    }

    @Test
    void winnerCanLeaveBeforeNextTick() throws Exception {
        verifyFinalForfeit(GamePhase.FIGHT, true);
    }

    private static void verifyFinalForfeit(GamePhase phase, boolean leaveWinnerImmediately) throws Exception {
        String token = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        Lobby lobby = lobbyWithPlayers(account.id());
        lobby.setPhase(phase);
        serverLobbies().add(lobby);
        Player winner = lobby.getPlayerList().get(0);
        Player opponent = lobby.getPlayerList().get(1);
        Method leave = Server.class.getDeclaredMethod("leaveLobby", Lobby.class, Player.class, DataSource.class);
        leave.setAccessible(true);

        leave.invoke(null, lobby, opponent, dataSource);
        assertEquals(GamePhase.FINISHED, lobby.getPhase());
        assertEquals(winner, lobby.getTournamentWinner());
        assertTrue(serverLobbies().contains(lobby));
        if (leaveWinnerImmediately) {
            leave.invoke(null, lobby, winner, dataSource);
            assertFalse(serverLobbies().contains(lobby));
        } else {
            Method tick = Server.class.getDeclaredMethod("tickLobbies", long.class, DataSource.class);
            tick.setAccessible(true);
            tick.invoke(null, System.currentTimeMillis(), dataSource);
            assertTrue(serverLobbies().contains(lobby));
        }
        awaitTrophyAwards();
        assertEquals(1, trophyCount(token));
    }

    @Test
    void gameLoopDoesNotWaitForTrophyDatabaseWrite() throws Exception {
        String sessionToken = createAccount("tournament_winner");
        Account account = AccountStore.getAccount(dataSource, "tournament_winner");
        serverLobbies().add(finishedLobby(account.id()));
        CountDownLatch databaseAccessStarted = new CountDownLatch(1);
        CountDownLatch allowDatabaseAccess = new CountDownLatch(1);
        CountDownLatch gameLoopReturned = new CountDownLatch(1);
        DataSource blockedDataSource = blockConnectionsUntilReleased(
                dataSource, databaseAccessStarted, allowDatabaseAccess);

        Thread gameLoopThread = new Thread(() -> {
            try {
                tickLobbies(System.currentTimeMillis(), blockedDataSource);
            } catch (Exception e) {
                throw new AssertionError(e);
            } finally {
                gameLoopReturned.countDown();
            }
        });
        gameLoopThread.start();

        boolean returnedWhileDatabaseWasBlocked;
        try {
            assertTrue(databaseAccessStarted.await(2, TimeUnit.SECONDS),
                    "Trophy processing should attempt a database connection");
            returnedWhileDatabaseWasBlocked = gameLoopReturned.await(1, TimeUnit.SECONDS);
        } finally {
            allowDatabaseAccess.countDown();
            gameLoopThread.join(2_000);
        }

        assertTrue(returnedWhileDatabaseWasBlocked,
                "The game loop should schedule trophy persistence instead of waiting for the database");
        awaitTrophyAwards();
        assertEquals(1, trophyCount(sessionToken));
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, Player> serverPlayers() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("account2Player");
        field.setAccessible(true);
        return (Map<Long, Player>) field.get(null);
    }

    private static Lobby finishedLobby(long accountId) throws ReflectiveOperationException {
        Lobby lobby = lobbyWithPlayers(accountId);
        finishWithWinner(lobby, accountId);
        return lobby;
    }

    private static void finishWithWinner(Lobby lobby, long accountId) {
        Match finalMatch = lobby.getTournament().getCurrentBracket().get(0);
        TournamentParticipation winnerParticipation = Long.valueOf(accountId).equals(
            finalMatch.getParticipantA().getPlayer().getAccountId())
            ? finalMatch.getParticipantA() : finalMatch.getParticipantB();
        finalMatch.determineAutoWinner(winnerParticipation);
        lobby.getTournament().finishTournament();
        lobby.setPhase(com.extracreditstudios.thelastsemester.shared.model.GamePhase.FINISHED);
        lobby.setDeadlineMillis(0L);
    }

    private static Lobby finishedLobbyWithBotWinner(long accountId) {
        // 2 places, so the only match in the first round is the final
        Lobby lobby = new Lobby(UUID.randomUUID().toString(), 60_000L, false, 2);
        Player human = new Player(accountId, "tournament_winner");
        human.setCharacterInstance(GameContent.newCharacterInstance(0));
        lobby.addPlayer(human);
        lobby.startTournament();

        Match finalMatch = lobby.getTournament().getCurrentBracket().get(0);
        TournamentParticipation botParticipation = finalMatch.getParticipantA().getPlayer().isBot()
            ? finalMatch.getParticipantA() : finalMatch.getParticipantB();
        finalMatch.determineAutoWinner(botParticipation);
        lobby.getTournament().finishTournament();
        lobby.setPhase(com.extracreditstudios.thelastsemester.shared.model.GamePhase.FINISHED);
        lobby.setDeadlineMillis(0L);
        assertTrue(lobby.getTournamentWinner().isBot());
        return lobby;
    }

    private static Lobby lobbyWithPlayers(long accountId) throws ReflectiveOperationException {
        // 2 places, so the only match in the first round is the final
        Lobby lobby = new Lobby(UUID.randomUUID().toString(), 60_000L, false, 2);
        Player winner = new Player(accountId, "tournament_winner");
        Player opponent = new Player(accountId + 1, "opponent");
        winner.setCharacterInstance(GameContent.newCharacterInstance(0));
        opponent.setCharacterInstance(GameContent.newCharacterInstance(2));
        lobby.addPlayer(winner);
        lobby.addPlayer(opponent);
        lobby.startTournament();
        serverPlayers().put(accountId, winner);
        return lobby;
    }

    private static String createAccount(String username) throws SQLException {
        String sessionToken = SessionTokens.newToken();
        AccountStore.createAccount(dataSource, username, Passwords.hash("TestPassword123"),
                SessionTokens.hash(sessionToken));
        return sessionToken;
    }

    private static int trophyCount(String sessionToken) throws Exception {
        HttpResponse<String> response = getTrophyCount(sessionToken);
        assertEquals(200, response.statusCode());
        JsonNode body = JSON.readTree(response.body());
        return body.path("trophyCount").asInt(-1);
    }

    private static void awaitTrophyAwards() throws Exception {
        Field field = Server.class.getDeclaredField("trophyAwardExecutor");
        field.setAccessible(true);
        ScheduledExecutorService executor = (ScheduledExecutorService) field.get(null);
        executor.submit(() -> { }).get(5, TimeUnit.SECONDS);
    }

    private static HttpResponse<String> getTrophyCount(String sessionToken) throws Exception {
        return getTrophyCount(sessionToken, Protocol.VERSION);
    }

    private static HttpResponse<String> getTrophyCount(String sessionToken, String protocolVersion)
            throws Exception {
        String authorization = sessionToken == null ? null : "Bearer " + sessionToken;
        return getTrophyCountWithHeaders(authorization, protocolVersion);
    }

    private static HttpResponse<String> getTrophyCountWithAuthorization(String authorization)
            throws Exception {
        return getTrophyCountWithHeaders(authorization, Protocol.VERSION);
    }

    private static HttpResponse<String> getTrophyCountWithHeaders(String authorization,
            String protocolVersion) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/account/trophies"))
                .GET();
        if (protocolVersion != null) {
            request.header("protocol-version", protocolVersion);
        }
        if (authorization != null) {
            request.header("Authorization", authorization);
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @SuppressWarnings("unchecked")
    private static Set<Lobby> serverLobbies() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("lobbies");
        field.setAccessible(true);
        return (Set<Lobby>) field.get(null);
    }

    private void tickLobbies(long now, DataSource ds) throws Exception {
        Method method = Server.class.getDeclaredMethod("tickLobbies", long.class, DataSource.class);
        method.setAccessible(true);
        method.invoke(null, now, ds);
    }

    private static DataSource blockConnectionsUntilReleased(DataSource delegate,
            CountDownLatch databaseAccessStarted, CountDownLatch allowDatabaseAccess) {
        return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(),
                new Class<?>[] {DataSource.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getConnection")) {
                        databaseAccessStarted.countDown();
                        if (!allowDatabaseAccess.await(5, TimeUnit.SECONDS)) {
                            throw new SQLException("Timed out waiting to release test database");
                        }
                    }
                    try {
                        return method.invoke(delegate, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
