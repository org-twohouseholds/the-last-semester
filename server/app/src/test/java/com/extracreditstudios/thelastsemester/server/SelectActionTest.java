package com.extracreditstudios.thelastsemester.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.server.db.AccountStore;
import com.extracreditstudios.thelastsemester.server.db.Account;
import com.extracreditstudios.thelastsemester.server.security.SessionTokens;
import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.SelectAction;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SelectActionTest {

    private static final String LOOPBACK = "127.0.0.1";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private static JdbcDataSource dataSource;
    private static Javalin server;
    private static String baseUrl;

    private Lobby lobby;
    private Match match;
    private Player alice;
    private Player bob;
    private Long aliceId;
    private Long bobId;
    private String lobbyId;
    private String matchId;
    private String aliceToken;
    private String bobToken;
    private String outsiderToken;
    private Ability aliceAbility;
    private Ability bobAbility;
    private TournamentParticipation aliceParticipation;

    @BeforeAll
    static void startServer() throws SQLException {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:select_action_test;MODE=MySQL;DB_CLOSE_DELAY=-1");

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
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

        server = Server.createServer(dataSource).start(LOOPBACK, 0);
        baseUrl = "http://" + LOOPBACK + ":" + server.port();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    @BeforeEach
    void createMatchAndSessions() throws SQLException, ReflectiveOperationException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM account");
        }

        aliceToken = createSession("select_action_alice");
        bobToken = createSession("select_action_bob");
        outsiderToken = createSession("select_action_guest");

        Account aliceAccount = AccountStore.getAccount(dataSource, "select_action_alice");
        Account bobAccount = AccountStore.getAccount(dataSource, "select_action_bob");
        aliceId = aliceAccount.id();
        bobId = bobAccount.id();

        lobbyId = UUID.randomUUID().toString();
        // 2 places, so alice and bob fight each other and no bots join
        lobby = new Lobby(lobbyId, 60_000L, false, 2);

        aliceAbility = GameContent.basicAttack();
        bobAbility = GameContent.basicAttack();

        alice = new Player(aliceId, "select_action_alice");
        bob = new Player(bobId, "select_action_bob");
        alice.setLobby(lobby);
        bob.setLobby(lobby);
        alice.setCharacterInstance(GameContent.newCharacterInstance(0));
        bob.setCharacterInstance(GameContent.newCharacterInstance(2));
        lobby.addPlayer(alice);
        lobby.addPlayer(bob);

        lobby.startTournament();
        lobby.setPhase(GamePhase.FIGHT);
        match = lobby.getTournament().getCurrentBracket().get(0);
        aliceParticipation = match.getParticipantA().getPlayer().getAccountId().equals(aliceId)
            ? match.getParticipantA() : match.getParticipantB();
        matchId = match.getMatchId();
        serverLobbies().add(lobby);
        serverPlayers().put(aliceId, alice);
        serverPlayers().put(bobId, bob);
    }

    @AfterEach
    void removeMatch() throws ReflectiveOperationException {
        if (lobby != null) {
            serverLobbies().remove(lobby);
        }
        if (aliceId != null) {
            serverPlayers().remove(aliceId);
        }
        if (bobId != null) {
            serverPlayers().remove(bobId);
        }
    }

    @Test
    void phasesRunThroughAnimationBetweenLobbyShopAndFight() {
        Lobby lobby = new Lobby("id", 0, false, 2);
        lobby.addPlayer(alice);
        lobby.addPlayer(bob);
        long now = System.currentTimeMillis();

        lobby.tick(now);                                   // full lobby starts
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());

        now += BalanceConfig.ANIMATION_TO_SHOP_MILLIS;
        lobby.tick(now);
        assertEquals(GamePhase.SHOP, lobby.getPhase());

        now += BalanceConfig.SHOP_MILLIS;                  // shop times out
        lobby.tick(now);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());

        now += BalanceConfig.ANIMATION_TO_FIGHT_MILLIS;
        lobby.tick(now);
        assertEquals(GamePhase.FIGHT, lobby.getPhase());
    }

    @Test
    void missingSessionTokenIsUnauthorized() throws Exception {
        HttpResponse<String> response = select(null, request(aliceAbility.toDTO()));

        assertEquals(401, response.statusCode());
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @Test
    void unknownSessionTokenIsUnauthorized() throws Exception {
        HttpResponse<String> response = select(SessionTokens.newToken(), request(aliceAbility.toDTO()));

        assertEquals(401, response.statusCode());
    }

    @Test
    void wrongProtocolVersionRequiresUpgrade() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/fight/select"))
            .header("protocol-version", "0.0.0")
            .POST(HttpRequest.BodyPublishers.noBody())
            .build();

        HttpResponse<String> response = CLIENT.send(request,
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(426, response.statusCode());
    }

    @Test
    void invalidRequestBodyIsBadRequest() throws Exception {
        HttpResponse<String> response = selectRaw(aliceToken, "{}");

        assertEquals(400, response.statusCode());
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void submittingOutsideFightPhaseIsConflict() throws Exception {
        lobby.setPhase(GamePhase.ANIMATION);

        HttpResponse<String> response = select(aliceToken, request(aliceAbility.toDTO()));

        assertEquals(409, response.statusCode());
        assertEquals(1, match.getTurnNumber());
    }

    @Test
    void unknownLobbyIsNotFound() throws Exception {
        SelectAction.Request request = new SelectAction.Request(
            UUID.randomUUID().toString(), matchId, 1, aliceAbility.toDTO());

        HttpResponse<String> response = select(aliceToken, request);

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("Lobby not found"));
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void unknownMatchIsNotFound() throws Exception {
        SelectAction.Request request = new SelectAction.Request(
            lobbyId, UUID.randomUUID().toString(), 1, aliceAbility.toDTO());

        HttpResponse<String> response = select(aliceToken, request);

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("Match not found"));
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void accountWithoutLobbyCannotSubmit() throws Exception {
        HttpResponse<String> response = select(outsiderToken, request(aliceAbility.toDTO()));

        assertEquals(409, response.statusCode());
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void staleTurnIsConflict() throws Exception {
        SelectAction.Request request = new SelectAction.Request(
            lobbyId, matchId, 2, aliceAbility.toDTO());

        HttpResponse<String> response = select(aliceToken, request);

        assertEquals(409, response.statusCode());
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void unavailableAbilityIsBadRequest() throws Exception {
        AbilityDTO unavailableAbility = new AbilityDTO(
            "Unavailable", 10, 0, 4, "Not available to this player");

        HttpResponse<String> response = select(aliceToken, request(unavailableAbility));

        assertEquals(400, response.statusCode());
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void negativeSpeedIsBadRequest() throws Exception {
        AbilityDTO invalidAbility = new AbilityDTO("Invalid", 0, 0, -1, "Description");

        HttpResponse<String> response = select(aliceToken, request(invalidAbility));

        assertEquals(400, response.statusCode());
        // Ensure validation rejects the speed, rather than the ability lookup.
        assertTrue(response.body().contains("non-negative damage, energy cost and speed"));
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void abilityThatExceedsCurrentEnergyIsConflict() throws Exception {
        Ability expensiveAbility = new Ability(
            "Too expensive", 10, 51, 4, List.of(), "Costs more energy than available", 0);
        aliceParticipation.getCharacterInstance().addPerk(expensiveAbility);

        HttpResponse<String> response = select(aliceToken, request(expensiveAbility.toDTO()));

        assertEquals(409, response.statusCode());
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void eachParticipantCanSubmitAndSecondSubmissionResolvesTurn() throws Exception {
        HttpResponse<String> aliceResponse = select(aliceToken, request(aliceAbility.toDTO()));
        HttpResponse<String> bobResponse = select(bobToken,
            new SelectAction.Request(lobbyId, matchId, 1, bobAbility.toDTO()));

        assertEquals(204, aliceResponse.statusCode());
        assertEquals(204, bobResponse.statusCode());
        assertEquals(1, match.getTurnNumber());

        match.tick(System.currentTimeMillis());

        assertEquals(2, match.getTurnNumber());
        assertTrue(match.getStateVersion() > 0);
    }

    @Test
    void participantCannotSubmitTwiceInSameTurn() throws Exception {
        assertEquals(204, select(aliceToken, request(aliceAbility.toDTO())).statusCode());

        HttpResponse<String> secondResponse = select(aliceToken, request(aliceAbility.toDTO()));

        assertEquals(409, secondResponse.statusCode());
        assertEquals(1, match.getTurnNumber());
    }

    private String createSession(String username) throws SQLException {
        String token = SessionTokens.newToken();
        AccountStore.createAccount(dataSource, username, "unused", SessionTokens.hash(token));
        return token;
    }

    private SelectAction.Request request(AbilityDTO ability) {
        return new SelectAction.Request(lobbyId, matchId, match.getTurnNumber(), ability);
    }

    private HttpResponse<String> select(String token, SelectAction.Request request)
        throws Exception {
        return selectRaw(token, JSON.writeValueAsString(request));
    }

    private HttpResponse<String> selectRaw(String token, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/fight/select"))
            .header("protocol-version", Protocol.VERSION)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }

        return CLIENT.send(request.build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static Set<Lobby> serverLobbies() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("lobbies");
        field.setAccessible(true);
        return (Set<Lobby>) field.get(null);
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, Player> serverPlayers() throws ReflectiveOperationException {
        Field field = Server.class.getDeclaredField("account2Player");
        field.setAccessible(true);
        return (Map<Long, Player>) field.get(null);
    }
}
