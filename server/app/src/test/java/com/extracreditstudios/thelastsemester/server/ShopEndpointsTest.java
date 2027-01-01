package com.extracreditstudios.thelastsemester.server;

import com.extracreditstudios.thelastsemester.server.db.Account;
import com.extracreditstudios.thelastsemester.server.db.AccountStore;
import com.extracreditstudios.thelastsemester.server.security.SessionTokens;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.SelectShopAbility;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;
import com.extracreditstudios.thelastsemester.shared.model.GamePhase;
import com.extracreditstudios.thelastsemester.shared.model.Lobby;
import com.extracreditstudios.thelastsemester.shared.model.Player;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Set;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopEndpointsTest {

    private static final String LOOPBACK = "127.0.0.1";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newHttpClient();

    private static JdbcDataSource dataSource;
    private static Javalin server;
    private static String baseUrl;

    private Lobby lobby;
    private Player player;
    private Long accountId;
    private String lobbyId;
    private String token;

    @BeforeAll
    static void startServer() throws SQLException {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:shop_endpoints_test;MODE=MySQL;DB_CLOSE_DELAY=-1");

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
    void setUpShop() throws SQLException, ReflectiveOperationException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM account");
        }
        serverLobbies().clear();
        serverPlayers().clear();

        token = SessionTokens.newToken();
        String username = "shop_player";
        AccountStore.createAccount(dataSource, username, "unused", SessionTokens.hash(token));
        Account account = AccountStore.getAccount(dataSource, username);
        accountId = account.id();

        lobbyId = "shop-test-lobby";
        lobby = new Lobby(lobbyId, 60_000L, false);
        player = new Player(accountId, username);
        player.setLobby(lobby);
        player.setCharacterInstance(GameContent.newCharacterInstance(GameContent.HACKER));
        lobby.addPlayer(player);
        lobby.startTournament();
        lobby.setPhase(GamePhase.SHOP);
        lobby.setDeadlineMillis(System.currentTimeMillis() + 60_000L);

        TournamentParticipation participation = lobby.getTournament().getParticipants().stream()
            .filter(candidate -> candidate.getPlayer() == player)
            .findFirst()
            .orElseThrow();
        participation.generateShopOffers(GameContent.perkPool());

        serverLobbies().add(lobby);
        serverPlayers().put(accountId, player);
    }

    @AfterEach
    void clearServerState() throws ReflectiveOperationException {
        if (lobby != null) {
            serverLobbies().remove(lobby);
        }
        if (accountId != null) {
            serverPlayers().remove(accountId);
        }
    }

    @Test
    void getShopReturnsTheAuthenticatedPlayersOffers() throws Exception {
        long before = System.currentTimeMillis();
        HttpResponse<String> response = getShop(token);

        assertEquals(200, response.statusCode());
        ShopDTO shop = JSON.readValue(response.body(), ShopDTO.class);
        assertEquals(lobbyId, shop.lobbyId());
        assertTrue(shop.serverTimeMillis() >= before && shop.serverTimeMillis() <= System.currentTimeMillis());
        assertEquals(2, shop.offers().size());
        assertNull(shop.selectedOfferIndex());
        assertTrue(shop.stateVersion() > 0);
    }

    @Test
    void getShopRequiresAValidSession() throws Exception {
        HttpResponse<String> response = getShop(null);

        assertEquals(401, response.statusCode());
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @Test
    void getShopOutsideShopPhaseReturnsConflict() throws Exception {
        lobby.setPhase(GamePhase.FIGHT);

        assertEquals(409, getShop(token).statusCode());
    }

    @Test
    void buyShopOfferAddsItToThePlayerAndMarksItSelected() throws Exception {
        ShopDTO before = JSON.readValue(getShop(token).body(), ShopDTO.class);
        SelectShopAbility.Request request = new SelectShopAbility.Request(
            lobbyId, before.stateVersion(), 0);

        HttpResponse<String> response = buyShopOffer(token, request);

        assertEquals(204, response.statusCode());
        ShopDTO after = JSON.readValue(getShop(token).body(), ShopDTO.class);
        assertEquals(0, after.selectedOfferIndex());
        assertTrue(after.stateVersion() > before.stateVersion());
        assertTrue(player.getCharacterInstance().getAbilities().stream()
            .anyMatch(ability -> ability.toDTO().equals(before.offers().get(0))));
    }

    @Test
    void staleShopVersionIsRejected() throws Exception {
        ShopDTO shop = JSON.readValue(getShop(token).body(), ShopDTO.class);
        SelectShopAbility.Request staleRequest = new SelectShopAbility.Request(
            lobbyId, shop.stateVersion() - 1, 0);

        HttpResponse<String> response = buyShopOffer(token, staleRequest);
        assertEquals(409, response.statusCode());
        assertTrue(response.body().contains("The shop selection can no longer be applied"));
        assertNull(JSON.readValue(getShop(token).body(), ShopDTO.class).selectedOfferIndex());
    }

    @Test
    void negativeOfferIndexIsRejected() throws Exception {
        ShopDTO shop = JSON.readValue(getShop(token).body(), ShopDTO.class);
        HttpResponse<String> response = buyShopOffer(token,
            new SelectShopAbility.Request(lobbyId, shop.stateVersion(), -1));

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("Invalid offer index"));
        assertNull(JSON.readValue(getShop(token).body(), ShopDTO.class).selectedOfferIndex());
    }

    @Test
    void lastAvailableOfferCanBeSelected() throws Exception {
        ShopDTO shop = JSON.readValue(getShop(token).body(), ShopDTO.class);
        int lastIndex = shop.offers().size() - 1;
        HttpResponse<String> response = buyShopOffer(token,
            new SelectShopAbility.Request(lobbyId, shop.stateVersion(), lastIndex));

        assertEquals(204, response.statusCode());
        assertEquals(lastIndex, JSON.readValue(getShop(token).body(), ShopDTO.class).selectedOfferIndex());
    }

    @Test
    void offerOutsideTheShopListIsRejected() throws Exception {
        ShopDTO shop = JSON.readValue(getShop(token).body(), ShopDTO.class);
        SelectShopAbility.Request invalidRequest = new SelectShopAbility.Request(
            lobbyId, shop.stateVersion(), shop.offers().size());

        HttpResponse<String> response = buyShopOffer(token, invalidRequest);
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("Invalid offer index"));
        assertNull(JSON.readValue(getShop(token).body(), ShopDTO.class).selectedOfferIndex());
    }

    private HttpResponse<String> getShop(String sessionToken) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/shop"))
            .header("protocol-version", Protocol.VERSION)
            .GET();
        if (sessionToken != null) {
            request.header("Authorization", "Bearer " + sessionToken);
        }
        return CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> buyShopOffer(
            String sessionToken,
            SelectShopAbility.Request shopRequest) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/shop/buy"))
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + sessionToken)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(
                JSON.writeValueAsString(shopRequest), StandardCharsets.UTF_8))
            .build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
