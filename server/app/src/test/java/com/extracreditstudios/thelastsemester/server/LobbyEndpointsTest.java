package com.extracreditstudios.thelastsemester.server;

import com.extracreditstudios.thelastsemester.server.security.Passwords;
import com.extracreditstudios.thelastsemester.server.security.SessionTokens;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyPlayerDTO;
import com.extracreditstudios.thelastsemester.shared.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.javalin.Javalin;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.*;

class LobbyEndpointsTest {

    private static Javalin server;
    private static JdbcDataSource ds;

    private static final HttpClient client = HttpClient.newHttpClient();
    private static final ObjectMapper mapper = new ObjectMapper();

    private static final String FIRST_USERNAME = "TestPlayer";
    private static final String PASSWORD = "CorrectPassword123!";
    private static final String SECOND_USERNAME = "SecondPlayer";

    private String token;

    private static final String JOIN = "/api/lobby/join";
    private static final String QUIT = "/api/lobby/quit";
    private static final String LOBBY = "/api/lobby";
    private static final String FIGHT = "/api/fight";
    private static final String CREATE = "/api/lobby/create";

    private static String joinByIdPath(String lobbyId) {
        return "/api/lobby/" + lobbyId + "/join";
    }

    private record Endpoint(String method, String path) {
    }

    private static final List<Endpoint> ENDPOINTS = List.of(
        new Endpoint("POST", JOIN),
        new Endpoint("POST", CREATE),
        new Endpoint("POST", joinByIdPath("be740a3a-fc87-478e-8f31-67dc430dcacb")),
        new Endpoint("POST", QUIT),
        new Endpoint("GET", LOBBY),
        new Endpoint("GET", FIGHT));

    @BeforeAll
    static void startServer() throws SQLException {
        ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:lobby_test;MODE=MySQL;DB_CLOSE_DELAY=-1");
        createSchema();
        server = Server.createServer(ds).start("127.0.0.1", 0);
    }

    private static void createSchema() throws SQLException {
        try (Connection connection = ds.getConnection();
             Statement stmt = connection.createStatement()) {

            stmt.execute("""
                CREATE TABLE account (
                   id                    BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
                   username              VARCHAR(20)  NOT NULL,
                   password_hash         VARCHAR(255) NOT NULL,
                   session_token_hash    CHAR(64)     NULL,
                   selected_character_id INT          NOT NULL DEFAULT 0,
                   trophy_count          INT UNSIGNED NOT NULL DEFAULT 0,
                   CONSTRAINT uq_account_username UNIQUE(username),
                   CONSTRAINT uq_account_session_token_hash UNIQUE(session_token_hash)
                 )
                """);
        }

        insertAccount(FIRST_USERNAME);
    }

    private static void insertAccount(String username) throws SQLException {
        try (Connection connection = ds.getConnection();
             PreparedStatement ps = connection.prepareStatement("""
                 INSERT INTO account (username, password_hash)
                 SELECT ?, ?
                 WHERE NOT EXISTS (SELECT 1 FROM account WHERE username = ?)
                 """)) {

            ps.setString(1, username);
            ps.setString(2, Passwords.hash(PASSWORD));
            ps.setString(3, username);
            ps.executeUpdate();
        }
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    @BeforeEach
    void resetServerState() throws Exception {
        lobbies().clear();
        ((Map<?, ?>) staticField("account2Player")).clear();
        token = login(FIRST_USERNAME);
    }

    @Test
    void deletionRemovesTheSeatAndPlayerForBothAuthenticationMethods() throws Exception {
        for (boolean byName : new boolean[]{true, false}) {
            String name = byName ? "DeleteByName" : "DeleteByToken";
            String session = createAndLogin(name);
            assertEquals(204, post(JOIN, session).statusCode());
            Player player = onlyLobby().getPlayerList().get(0);
            String path = byName ? "/api/account/delete-with-credentials" : "/api/account/delete";
            String body = mapper.writeValueAsString(byName
                ? Map.of("username", name, "password", PASSWORD) : Map.of("password", PASSWORD));
            HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
            if (!byName) {
                request.header("Authorization", "Bearer " + session);
            }
            assertEquals(204, client.send(request.build(), HttpResponse.BodyHandlers.ofString()).statusCode());
            assertNull(player.getLobby());
            assertTrue(lobbies().isEmpty());
            assertTrue(((Map<?, ?>) staticField("account2Player")).isEmpty());
            assertEquals(401, post(JOIN, session).statusCode());
        }
    }

    // region Common

    @Test
    void missingProtocolVersionReturns426() throws Exception {
        for (Endpoint e : ENDPOINTS) {
            HttpResponse<String> response = send(e, null, null);
            assertEquals(426, response.statusCode(), e.toString());
        }
    }

    @Test
    void wrongProtocolVersionReturns426() throws Exception {
        for (Endpoint e : ENDPOINTS) {
            HttpResponse<String> response = send(e, Protocol.VERSION + "-alt", null);
            assertEquals(426, response.statusCode(), e.toString());
        }
    }

    @Test
    void missingAuthorizationReturns401() throws Exception {
        for (Endpoint e : ENDPOINTS) {
            assertUnauthorizedWithHeader(e, null);
        }
    }

    @Test
    void wrongAuthorizationSchemeReturns401() throws Exception {
        for (Endpoint e : ENDPOINTS) {
            assertUnauthorizedWithHeader(e, "Basic abc123");
        }
    }

    @Test
    void malformedTokenReturns401() throws Exception {
        for (Endpoint e : ENDPOINTS) {
            assertUnauthorizedWithHeader(e, "Bearer !");
        }
    }

    @Test
    void unknownTokenReturns401() throws Exception {
        String unknownToken = SessionTokens.newToken();
        for (Endpoint e : ENDPOINTS) {
            HttpResponse<String> response =
                send(e, Protocol.VERSION, "Bearer " + unknownToken);
            assertEquals(401, response.statusCode(), e.toString());
        }
    }

    // endregion

    // region JoinLobby

    @Test
    void firstJoinCreatesLobby() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        assertEquals(1, lobbies().size());
        Lobby lobby = onlyLobby();
        assertEquals(1, lobby.getPlayerList().size());
        assertTrue(containsPlayer(lobby, FIRST_USERNAME));
    }

    @Test
    void secondPlayerJoinsExistingLobby() throws Exception {
        String firstToken = token;
        String secondToken = createAndLogin(SECOND_USERNAME);

        assertEquals(204, post(JOIN, firstToken).statusCode());
        assertEquals(204, post(JOIN, secondToken).statusCode());

        assertEquals(1, lobbies().size());
        Lobby lobby = onlyLobby();
        assertEquals(2, lobby.getPlayerList().size());
        assertTrue(containsPlayer(lobby, FIRST_USERNAME));
        assertTrue(containsPlayer(lobby, SECOND_USERNAME));
    }

    @Test
    void joiningTwiceReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        assertConflict(post(JOIN, token), "Already in a lobby");

        assertEquals(1, onlyLobby().getPlayerList().size());
    }

    @Test
    void fullLobbyLeadsToNewLobby() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        int maxPlayers = onlyLobby().getMaxPlayers();

        for (int i = 0; i < maxPlayers; i++) {
            assertEquals(204, post(JOIN, createAndLogin("Player" + i)).statusCode());
        }

        assertEquals(2, lobbies().size());
        List<Integer> sizes = lobbies().stream()
            .map(l -> l.getPlayerList().size())
            .sorted()
            .toList();
        assertEquals(List.of(1, maxPlayers), sizes);
    }

    // endregion

    // region CreatePrivateLobby

    @Test
    void createReturnsPrivateLobbySnapshot() throws Exception {
        LobbyDTO dto = createPrivateAndParse(token);

        assertNotNull(dto.lobbyId());
        assertFalse(dto.lobbyId().isBlank());
        assertTrue(dto.isPrivate());
        assertEquals(GamePhase.LOBBY, dto.phase());
        assertEquals(Set.of(FIRST_USERNAME), usernames(dto));
    }

    @Test
    void createAddsPrivateLobbyWithCreator() throws Exception {
        LobbyDTO dto = createPrivateAndParse(token);

        assertEquals(1, lobbies().size());
        Lobby lobby = onlyLobby();
        assertTrue(lobby.isPrivate());
        assertEquals(dto.lobbyId(), lobby.getLobbyID());
        assertEquals(1, lobby.getPlayerList().size());
        assertTrue(containsPlayer(lobby, FIRST_USERNAME));
    }

    @Test
    void createdLobbyIsVisibleViaPolling() throws Exception {
        LobbyDTO created = createPrivateAndParse(token);

        LobbyDTO polled = pollLobby(token);

        assertEquals(created.lobbyId(), polled.lobbyId());
        assertTrue(polled.isPrivate());
    }

    @Test
    void createTwiceReturns409() throws Exception {
        createPrivateAndParse(token);

        assertConflict(createPrivate(token), "Already in a lobby");

        assertEquals(1, lobbies().size());
    }

    @Test
    void createWhileInPublicLobbyReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        assertConflict(createPrivate(token), "Already in a lobby");

        assertEquals(1, lobbies().size());
        assertFalse(onlyLobby().isPrivate());
    }

    @Test
    void eachCreateProducesDifferentLobbyId() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);

        LobbyDTO first = createPrivateAndParse(token);
        LobbyDTO second = createPrivateAndParse(secondToken);

        assertNotEquals(first.lobbyId(), second.lobbyId());
        assertEquals(2, lobbies().size());
    }

    @Test
    void quittingCreatedLobbyRemovesIt() throws Exception {
        createPrivateAndParse(token);

        assertEquals(204, post(QUIT, token).statusCode());

        assertTrue(lobbies().isEmpty());
    }

    @Test
    void canCreateAgainAfterQuit() throws Exception {
        LobbyDTO first = createPrivateAndParse(token);
        assertEquals(204, post(QUIT, token).statusCode());

        LobbyDTO second = createPrivateAndParse(token);

        assertNotEquals(first.lobbyId(), second.lobbyId());
        assertEquals(1, lobbies().size());
    }

    // endregion

    // region JoinLobbyViaId

    @Test
    void joinPrivateLobbyViaId() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO created = createPrivateAndParse(token);

        assertEquals(204, joinById(created.lobbyId(), secondToken).statusCode());

        assertEquals(1, lobbies().size());
        Lobby lobby = onlyLobby();
        assertEquals(2, lobby.getPlayerList().size());
        assertTrue(containsPlayer(lobby, FIRST_USERNAME));
        assertTrue(containsPlayer(lobby, SECOND_USERNAME));
    }

    @Test
    void joinPublicLobbyViaId() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        assertEquals(204, post(JOIN, token).statusCode());
        String lobbyId = onlyLobby().getLobbyID();

        assertEquals(204, joinById(lobbyId, secondToken).statusCode());

        assertEquals(1, lobbies().size());
        Lobby lobby = onlyLobby();
        assertFalse(lobby.isPrivate());
        assertEquals(2, lobby.getPlayerList().size());
        assertTrue(containsPlayer(lobby, SECOND_USERNAME));
    }

    @Test
    void bothPlayersSeeSamePrivateLobbyAfterJoinViaId() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO created = createPrivateAndParse(token);
        assertEquals(204, joinById(created.lobbyId(), secondToken).statusCode());

        LobbyDTO seenByFirst = pollLobby(token);
        LobbyDTO seenBySecond = pollLobby(secondToken);

        assertEquals(created.lobbyId(), seenByFirst.lobbyId());
        assertEquals(created.lobbyId(), seenBySecond.lobbyId());
        assertTrue(seenBySecond.isPrivate());
        assertEquals(Set.of(FIRST_USERNAME, SECOND_USERNAME), usernames(seenBySecond));
        assertTrue(seenByFirst.stateVersion() > created.stateVersion());
    }

    @Test
    void joinViaIdWithUnknownIdReturns404() throws Exception {
        HttpResponse<String> response =
            joinById("00000000-0000-0000-0000-000000000000", token);

        assertEquals(404, response.statusCode(), response.body());
        assertTrue(lobbies().isEmpty());
    }

    @Test
    void joinViaIdWithMalformedIdReturns404() throws Exception {
        HttpResponse<String> response = joinById("not-a-lobby-id", token);

        assertEquals(404, response.statusCode(), response.body());
    }

    @Test
    void failedJoinViaIdDoesNotPutPlayerInLobby() throws Exception {
        assertEquals(404,
            joinById("00000000-0000-0000-0000-000000000000", token).statusCode());

        assertConflict(get(LOBBY, token), "Not in a lobby");
        assertEquals(204, post(JOIN, token).statusCode());
    }

    @Test
    void joinViaIdWhileAlreadyInSameLobbyReturns409() throws Exception {
        LobbyDTO created = createPrivateAndParse(token);

        assertConflict(joinById(created.lobbyId(), token), "Already in a lobby");

        assertEquals(1, onlyLobby().getPlayerList().size());
    }

    @Test
    void joinViaIdWhileInOtherLobbyReturns409() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO other = createPrivateAndParse(secondToken);
        assertEquals(204, post(JOIN, token).statusCode());

        assertConflict(joinById(other.lobbyId(), token), "Already in a lobby");

        Lobby otherLobby = lobbies().stream()
            .filter(l -> l.getLobbyID().equals(other.lobbyId()))
            .findFirst().orElseThrow();
        assertEquals(1, otherLobby.getPlayerList().size());
        assertFalse(containsPlayer(otherLobby, FIRST_USERNAME));
    }

    @Test
    void joinViaIdFullLobbyReturns409() throws Exception {
        LobbyDTO created = createPrivateAndParse(token);
        int maxPlayers = onlyLobby().getMaxPlayers();

        for (int i = 0; i < maxPlayers - 1; i++) {
            assertEquals(204,
                joinById(created.lobbyId(), createAndLogin("Player" + i)).statusCode());
        }
        assertEquals(maxPlayers, onlyLobby().getPlayerList().size());

        String extraToken = createAndLogin("ExtraPlayer");
        assertConflict(joinById(created.lobbyId(), extraToken), "Lobby is already full");

        assertEquals(maxPlayers, onlyLobby().getPlayerList().size());
        assertConflict(get(LOBBY, extraToken), "Not in a lobby");
    }

    @Test
    void joinViaIdAfterGameStartedReturns409() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO created = createPrivateAndParse(token);
        tickUntilMatch(token);

        assertConflict(joinById(created.lobbyId(), secondToken), "Game already started");

        assertFalse(containsPlayer(onlyLobby(), SECOND_USERNAME));
    }

    @Test
    void canJoinViaIdAfterQuittingOtherLobby() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO created = createPrivateAndParse(token);
        assertEquals(204, post(JOIN, secondToken).statusCode());
        assertEquals(204, post(QUIT, secondToken).statusCode());

        assertEquals(204, joinById(created.lobbyId(), secondToken).statusCode());

        assertEquals(2, onlyLobby().getPlayerList().size());
    }

    @Test
    void quickMatchNeverJoinsPrivateLobby() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        LobbyDTO created = createPrivateAndParse(token);

        assertEquals(204, post(JOIN, secondToken).statusCode());

        assertEquals(2, lobbies().size());
        LobbyDTO secondsLobby = pollLobby(secondToken);
        assertNotEquals(created.lobbyId(), secondsLobby.lobbyId());
        assertFalse(secondsLobby.isPrivate());

        Lobby privateLobby = lobbies().stream()
            .filter(Lobby::isPrivate)
            .findFirst().orElseThrow();
        assertEquals(1, privateLobby.getPlayerList().size());
        assertFalse(containsPlayer(privateLobby, SECOND_USERNAME));
    }

    @Test
    void quickMatchStillJoinsPublicLobbyWhenPrivateLobbyExists() throws Exception {
        String secondToken = createAndLogin(SECOND_USERNAME);
        String thirdToken = createAndLogin("ThirdPlayer");
        createPrivateAndParse(token);
        assertEquals(204, post(JOIN, secondToken).statusCode());

        assertEquals(204, post(JOIN, thirdToken).statusCode());

        assertEquals(2, lobbies().size());
        Lobby publicLobby = lobbies().stream()
            .filter(l -> !l.isPrivate())
            .findFirst().orElseThrow();
        assertEquals(2, publicLobby.getPlayerList().size());
    }

    // endregion

    // region QuitLobby

    @Test
    void quitWithoutEverJoiningReturns409() throws Exception {
        assertConflict(post(QUIT, token), "Not in a lobby");
    }

    @Test
    void lastPlayerQuittingRemovesLobby() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        assertEquals(204, post(QUIT, token).statusCode());

        assertTrue(lobbies().isEmpty());
    }

    @Test
    void otherPlayerStaysInLobby() throws Exception {
        String leavingToken = token;
        String stayingToken = createAndLogin(SECOND_USERNAME);
        assertEquals(204, post(JOIN, leavingToken).statusCode());
        assertEquals(204, post(JOIN, stayingToken).statusCode());

        assertEquals(204, post(QUIT, leavingToken).statusCode());

        Lobby lobby = onlyLobby();
        assertEquals(1, lobby.getPlayerList().size());
        assertFalse(containsPlayer(lobby, FIRST_USERNAME));
        assertTrue(containsPlayer(lobby, SECOND_USERNAME));
        assertEquals(200, get(LOBBY, stayingToken).statusCode());
    }

    @Test
    void quittingTwiceReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        assertEquals(204, post(QUIT, token).statusCode());

        assertConflict(post(QUIT, token), "Not in a lobby");
    }

    @Test
    void canJoinAgainAfterQuit() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        assertEquals(204, post(QUIT, token).statusCode());

        assertEquals(204, post(JOIN, token).statusCode());

        assertTrue(containsPlayer(onlyLobby(), FIRST_USERNAME));
    }

    // endregion

    // region LobbyPolling

    @Test
    void lobbyPollWithoutLobbyReturns409() throws Exception {
        assertConflict(get(LOBBY, token), "Not in a lobby");
    }

    @Test
    void pollingIncludesServerTimeEvenWhenTheLobbyHasNotChanged() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        LobbyDTO first = pollLobby(token);

        long before = System.currentTimeMillis();
        LobbyDTO second = pollLobby(token);

        assertEquals(first.stateVersion(), second.stateVersion());
        assertEquals(onlyLobby().getDeadlineMillis(), second.deadlineMillis());
        assertTrue(second.serverTimeMillis() >= before);
        assertTrue(second.serverTimeMillis() <= System.currentTimeMillis());
    }

    @Test
    void pollReturnsSnapshotWithAllPlayers() throws Exception {
        String firstToken = token;
        String secondToken = createAndLogin(SECOND_USERNAME);
        assertEquals(204, post(JOIN, firstToken).statusCode());
        assertEquals(204, post(JOIN, secondToken).statusCode());

        LobbyDTO dto = pollLobby(firstToken);

        assertNotNull(dto.lobbyId());
        assertEquals(GamePhase.LOBBY, dto.phase());
        assertEquals(onlyLobby().getMaxPlayers(), dto.maxPlayers());
        assertEquals(2, dto.players().size());
        assertEquals(Set.of(FIRST_USERNAME, SECOND_USERNAME), usernames(dto));
        for (LobbyPlayerDTO player : dto.players()) {
            assertFalse(player.bot(), player.toString());
            assertNotNull(player.characterName(), player.toString());
            assertFalse(player.characterName().isBlank(), player.toString());
        }
    }

    @Test
    void playersInSameLobbySeeSameLobby() throws Exception {
        String firstToken = token;
        String secondToken = createAndLogin(SECOND_USERNAME);
        assertEquals(204, post(JOIN, firstToken).statusCode());
        assertEquals(204, post(JOIN, secondToken).statusCode());

        LobbyDTO seenByFirst = pollLobby(firstToken);
        LobbyDTO seenBySecond = pollLobby(secondToken);

        assertEquals(seenByFirst.lobbyId(), seenBySecond.lobbyId());
        assertEquals(usernames(seenByFirst), usernames(seenBySecond));
    }

    @Test
    void pollReflectsPlayerLeaving() throws Exception {
        String stayingToken = token;
        String leavingToken = createAndLogin(SECOND_USERNAME);
        assertEquals(204, post(JOIN, stayingToken).statusCode());
        assertEquals(204, post(JOIN, leavingToken).statusCode());
        LobbyDTO before = pollLobby(stayingToken);

        assertEquals(204, post(QUIT, leavingToken).statusCode());
        LobbyDTO after = pollLobby(stayingToken);

        assertEquals(before.lobbyId(), after.lobbyId());
        assertEquals(Set.of(FIRST_USERNAME), usernames(after));
        assertTrue(after.stateVersion() > before.stateVersion());
    }

    @Test
    void pollAfterQuitReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        assertEquals(204, post(QUIT, token).statusCode());

        assertConflict(get(LOBBY, token), "Not in a lobby");
    }

    // endregion

    // region MatchPolling

    @Test
    void matchPollWithoutLobbyReturns409() throws Exception {
        assertConflict(get(FIGHT, token), "Not in a lobby");
    }

    @Test
    void pollBeforeTournamentReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        assertConflict(get(FIGHT, token), "Not in a match");
    }

    @Test
    void pollDuringMatchReturnsSnapshot() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());

        HttpResponse<String> response = tickUntilMatch(token);

        assertJson(response);
    }

    @Test
    void pollAfterQuittingMatchReturns409() throws Exception {
        assertEquals(204, post(JOIN, token).statusCode());
        tickUntilMatch(token);

        assertEquals(204, post(QUIT, token).statusCode());

        assertConflict(get(FIGHT, token), "Not in a lobby");
    }

    // endregion

    @Test
    void onlySeatedPlayersAreIndexed() throws Exception {
        Map<?, ?> players = (Map<?, ?>) staticField("account2Player");
        assertEquals(404, joinById("missing", token).statusCode());
        assertTrue(players.isEmpty());
        for (int i = 0; i < 3; i++) {
            assertEquals(204, post(JOIN, token).statusCode());
            assertEquals(1, players.size());
            assertEquals(204, post(QUIT, token).statusCode());
            assertTrue(players.isEmpty());
        }
        assertEquals(201, createPrivate(token).statusCode());
        Method remove = Server.class.getDeclaredMethod("removeLobby", Lobby.class);
        remove.setAccessible(true);
        synchronized (lobbies()) {
            remove.invoke(null, onlyLobby());
        }
        assertTrue(players.isEmpty());
    }

    // region Helper

    private static HttpResponse<String> createPrivate(String sessionToken) throws Exception {
        return post(CREATE, sessionToken);
    }

    private static LobbyDTO createPrivateAndParse(String sessionToken) throws Exception {
        HttpResponse<String> response = createPrivate(sessionToken);
        assertEquals(201, response.statusCode(), response.body());
        assertJson(response);
        return mapper.readValue(response.body(), LobbyDTO.class);
    }

    private static HttpResponse<String> joinById(String lobbyId, String sessionToken)
        throws Exception {
        return post(joinByIdPath(lobbyId), sessionToken);
    }

    private static String login(String username) throws Exception {
        String json = mapper.writeValueAsString(
            Map.of("username", username, "password", PASSWORD));
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/login"))
            .header("protocol-version", Protocol.VERSION)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
        HttpResponse<String> response =
            client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body()).required("session_token").asText();
    }

    private static String createAndLogin(String username) throws Exception {
        insertAccount(username);
        return login(username);
    }

    private static URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.port() + path);
    }

    private static HttpResponse<String> send(Endpoint endpoint, String version,
                                             String authorization)
        throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(endpoint.path()))
            .method(endpoint.method(), HttpRequest.BodyPublishers.noBody());
        if (version != null) {
            builder.header("protocol-version", version);
        }
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String path, String sessionToken) throws Exception {
        return send(new Endpoint("POST", path), Protocol.VERSION, "Bearer " + sessionToken);
    }

    private static HttpResponse<String> get(String path, String sessionToken) throws Exception {
        return send(new Endpoint("GET", path), Protocol.VERSION, "Bearer " + sessionToken);
    }

    private static void assertUnauthorizedWithHeader(Endpoint e, String authorization)
        throws Exception {
        HttpResponse<String> response = send(e, Protocol.VERSION, authorization);
        assertEquals(401, response.statusCode(), e.toString());
        assertEquals("Bearer",
            response.headers().firstValue("WWW-Authenticate").orElse(null), e.toString());
    }

    private static void assertConflict(HttpResponse<String> response, String message) {
        assertEquals(409, response.statusCode(), response.body());
        assertTrue(response.body().contains(message), response.body());
    }

    private static void assertJson(HttpResponse<String> response) throws IOException {
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
            .startsWith("application/json"));
        assertTrue(mapper.readTree(response.body()).isObject(), response.body());
    }

    private static HttpResponse<String> tickUntilMatch(String sessionToken) throws Exception {
        Method tick = Server.class.getDeclaredMethod("tickLobbies", long.class, DataSource.class);
        tick.setAccessible(true);
        long now = System.currentTimeMillis() + 61_000;

        HttpResponse<String> response = null;
        for (int i = 0; i < 600; i++) {
            tick.invoke(null, now + i * 1_000L, ds);
            response = get(FIGHT, sessionToken);
            if (response.statusCode() == 200) {
                return response;
            }
            if (lobbies().isEmpty()) {
                break;
            }
        }
        return fail("No Match. Last answer: "
            + response.statusCode() + " " + response.body());
    }

    private static LobbyDTO pollLobby(String sessionToken) throws Exception {
        HttpResponse<String> response = get(LOBBY, sessionToken);
        assertEquals(200, response.statusCode(), response.body());
        assertJson(response);
        return mapper.readValue(response.body(), LobbyDTO.class);
    }

    private static Set<String> usernames(LobbyDTO dto) {
        return dto.players().stream()
            .map(LobbyPlayerDTO::username)
            .collect(Collectors.toSet());
    }

    private static Object staticField(String name) throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    @SuppressWarnings("unchecked")
    private static Set<Lobby> lobbies() throws ReflectiveOperationException {
        return (Set<Lobby>) staticField("lobbies");
    }

    private static Lobby onlyLobby() throws ReflectiveOperationException {
        List<Lobby> all = new ArrayList<>(lobbies());
        assertEquals(1, all.size());
        return all.get(0);
    }

    private static boolean containsPlayer(Lobby lobby, String username) {
        return lobby.getPlayerList().stream()
            .anyMatch(p -> p.getUsername().equals(username));
    }

    // endregion
}
