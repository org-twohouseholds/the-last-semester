package com.extracreditstudios.thelastsemester.server;

import com.extracreditstudios.thelastsemester.server.db.*;
import com.extracreditstudios.thelastsemester.server.security.*;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.ChangePassword;
import com.extracreditstudios.thelastsemester.shared.messages.Delete;
import com.extracreditstudios.thelastsemester.shared.messages.Login;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.Register;
import com.extracreditstudios.thelastsemester.shared.messages.SelectAction;
import com.extracreditstudios.thelastsemester.shared.messages.SelectCharacter;
import com.extracreditstudios.thelastsemester.shared.messages.SelectShopAbility;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;
import com.extracreditstudios.thelastsemester.shared.model.*;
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
import java.util.*;
import java.util.concurrent.*;
import java.sql.SQLException;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;

import javax.sql.DataSource;

public class Server {

    private static final String DELETE_WITH_CREDENTIALS_PATH = "/api/account/delete-with-credentials";
    private static final ScheduledExecutorService scheduler =
        Executors.newSingleThreadScheduledExecutor();
    private static final ScheduledExecutorService trophyAwardExecutor =
        Executors.newSingleThreadScheduledExecutor();
    private static final long TICK_MILLIS = 100;
    private static final long START_LOBBY_AFTER_MILLIS = 60_000;
    private static final Set<Lobby> lobbies = ConcurrentHashMap.newKeySet();
    private static final Map<Long, Player> account2Player = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        HikariDataSource ds = setupDB();
        Javalin server = createServer(ds);
        startGameLoop(ds);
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
        setupTrophyCount(server, ds);
        setupJoinLobby(server, ds);
        setupJoinLobbyViaId(server, ds);
        setupCreatePrivateLobby(server, ds);
        setupQuitLobby(server, ds);
        setupLobbyPolling(server, ds);
        setupMatchPolling(server, ds);
        setupShopPolling(server, ds);
        setupSelectCharacter(server, ds);
        selectAction(server, ds);
        setupShopBuy(server, ds);

        server.get("/protocol-version", ctx -> {
            ctx.header("Cache-Control", "no-store");
            ctx.json(java.util.Map.of("protocolVersion", Protocol.VERSION));
        });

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
        if(ctx.path().equals(DELETE_WITH_CREDENTIALS_PATH)) {
            return;
        }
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

    // A join must either finish before deletion or validate its token after the row is gone.
    // Keep database calls outside the lobby monitor so ticks and fights can keep running.
    private static final ReentrantReadWriteLock membership = new ReentrantReadWriteLock(true);

    private static void registerJoin(Javalin server, String path, io.javalin.http.Handler handler) {
        server.post(path, ctx -> {
            membership.readLock().lock();
            try {
                handler.handle(ctx);
            } finally {
                membership.readLock().unlock();
            }
        });
    }

    private static void deleteAccount(DataSource ds, Account account, String tokenHash) throws SQLException {
        membership.writeLock().lock();
        try {
            if (tokenHash == null) {
                AccountStore.deleteAccountByUsername(ds, account.username(), account.password_hash());
            } else {
                AccountStore.deleteAccount(ds, tokenHash, account.password_hash());
            }
            synchronized (lobbies) {
                Player player = account2Player.remove(account.id());
                if (player != null && player.getLobby() != null) {
                    leaveLobby(player.getLobby(), player, ds);
                }
            }
        } finally {
            membership.writeLock().unlock();
        }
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
            Account account;
            try {
                account = AccountStore.getAccountBySessionTokenHash(ds, session_token_hash);
            } catch (UnauthorizedResponse e) {
                ctx.header("WWW-Authenticate", "Bearer");
                throw new UnauthorizedResponse("A valid session token is required");
            }

            if (!Passwords.verify(account.password_hash(), request.password())) {
                throw new ForbiddenResponse("Incorrect password");
            }

            deleteAccount(ds, account, session_token_hash);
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

            deleteAccount(ds, account, null);
            ctx.status(204);
        });
    }

    private static void setupLogin(Javalin server, DataSource ds) {
        server.post("/api/auth/login", ctx -> {
            Login.Request request = MessageValidator.validateLoginRequest(ctx);
            Account account;
            try {
                account = AccountStore.getAccount(ds, request.username());
            } catch (NotFoundResponse missing) {
                throw new UnauthorizedResponse("Invalid credentials");
            }
            String password = request.password();
            boolean isVerified = Passwords.verify(account.password_hash(), password);
            if (isVerified) {
                String session_token = SessionTokens.newToken();
                String session_token_hash = SessionTokens.hash(session_token);
                AccountStore.updateSessionToken(ds, account, session_token_hash);
                ctx.json(new Login.Response(session_token));
                ctx.status(200);
            } else {
                throw new UnauthorizedResponse("Invalid credentials");
            }
        });
    }

    private static void setupLogout(Javalin server, DataSource ds) {
        server.post("/api/auth/logout", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            AccountStore.setSessionTokenNull(ds, sessionTokenHash);
            ctx.status(204);
        });
    }


    private static void setupChangePassword(Javalin server, DataSource ds) {
        server.after("/api/account/password", ctx -> {
            // Include the challenge for well-formed tokens that have expired, too.
            if (ctx.statusCode() == 401) {
                ctx.header("WWW-Authenticate", "Bearer");
            }
        });
        server.put("/api/account/password", ctx -> {
            String sessionTokenHash = SessionTokens.hash(checkAndGetSessionToken(ctx));
            ChangePassword.Request request = MessageValidator.validateChangePasswordRequest(ctx);

            String replacement = SessionTokens.newToken();
            AccountStore.changePassword(ds, sessionTokenHash, request.old_password(),
                request.new_password(), SessionTokens.hash(replacement));

            ctx.header("Cache-Control", "no-store");
            ctx.json(new ChangePassword.Response(replacement));
            ctx.status(200);
        });
    }

    private static void setupSelectCharacter(Javalin server, DataSource ds) {
        server.post("/api/character/select", ctx -> {
            String session_token = checkAndGetSessionToken(ctx);
            SelectCharacter.Request request = MessageValidator.validateSelectCharacterRequest(ctx);
            String session_token_hash = SessionTokens.hash(session_token);
            if(!GameContent.isImplemented(request.character_id())) {
                throw new BadRequestResponse("Selected character is not implemented yet");
            }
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
            Match match;
            TournamentParticipation participant;
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                if (!Objects.equals(lobby.getLobbyID(), request.lobbyId())) {
                    throw new NotFoundResponse("Lobby not found");
                }
                if(lobby.getPhase() != GamePhase.FIGHT){
                    throw new ConflictResponse("You can only select ability in a fight");
                }
                match = findMatch(lobby, account.id())
                    .filter(candidate -> Objects.equals(candidate.getMatchId(), request.matchId()))
                    .orElseThrow(() -> new NotFoundResponse("Match not found"));
                participant = participantOf(match, account.id());
            }
            synchronized (match) {
                if (request.turn() != match.getTurnNumber()) {
                    throw new ConflictResponse("The requested turn is no longer current");
                }

                Ability ability = participant.getCharacterInstance().getAbilities().stream()
                    .filter(candidate -> candidate.toDTO().equals(request.ability()))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestResponse("Ability is not available to this player"));

                if (!match.submitAbility(participant, ability)) {
                    throw new ConflictResponse("The action cannot be submitted at this time");
                }
            }
            ctx.status(204);
        });
    }

    private static Account joiningAccount(Context ctx, DataSource ds) throws SQLException {
        return AccountStore.getAccountBySessionTokenHash(ds, SessionTokens.hash(checkAndGetSessionToken(ctx)));
    }

    private static void setupCreatePrivateLobby(Javalin server, DataSource ds) {
        registerJoin(server, "/api/lobby/create", ctx -> {
            Account account = joiningAccount(ctx, ds);
            LobbyDTO snapshot;
            synchronized (lobbies) {
                if (account2Player.containsKey(account.id())) {
                    throw new ConflictResponse("Already in a lobby");
                }
                CharacterInstance characterInstance = GameContent.newCharacterInstance(account.selected_character_id());
                Lobby lobby = createLobby(true);
                joinLobby(account, lobby, characterInstance);
                snapshot = lobby.toLobbyDto();
            }
            ctx.json(snapshot);
            ctx.status(201);
        });
    }

    private static void setupShopBuy(Javalin server, DataSource ds) {
        server.post("/api/shop/buy", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);

            SelectShopAbility.Request request = MessageValidator.validateSelectShopAbility(ctx);
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                if (!Objects.equals(lobby.getLobbyID(), request.lobbyId())) {
                    throw new ConflictResponse(
                        "The lobby ID in the request does not match the player's current lobby");
                }
                long now = System.currentTimeMillis();
                if (!lobby.selectShopAbility(player, request.stateVersion(), request.offerIndex(), now)) {
                    if (lobby.getPhase() == GamePhase.SHOP && lobby.getDeadlineMillis() != null
                            && now < lobby.getDeadlineMillis()) {
                        ShopDTO shop = lobby.getShopState(player);
                        if (request.stateVersion() == shop.stateVersion() && shop.selectedOfferIndex() == null
                                && request.offerIndex() >= shop.offers().size()) {
                            throw new BadRequestResponse("Invalid offer index");
                        }
                    }
                    throw new ConflictResponse("The shop selection can no longer be applied");
                }
            }
            ctx.status(204);
        });
    }

    private static void setupShopPolling(Javalin server, DataSource ds) {
        server.get("/api/shop", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);
            ShopDTO snapshot;
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                if (lobby.getPhase() != GamePhase.SHOP) {
                    throw new ConflictResponse("Shop is not active");
                }
                ShopDTO shop = lobby.getShopState(player);
                snapshot = new ShopDTO(shop.lobbyId(), shop.stateVersion(), shop.deadlineMillis(),
                    shop.offers(), shop.selectedOfferIndex(), System.currentTimeMillis());
            }
            ctx.json(snapshot);
            ctx.status(200);
        });
    }

    private static void setupTrophyCount(Javalin server, DataSource ds) {
        server.get("/api/account/trophies", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);

            int trophyCount = AccountStore.getTrophyCount(ds, account.id());
            ctx.json(Map.of("trophyCount", trophyCount));
            ctx.status(200);
        });
    }

    private static void setupJoinLobby(Javalin server, DataSource ds) {
        registerJoin(server, "/api/lobby/join", ctx -> {
            Account account = joiningAccount(ctx, ds);
            synchronized (lobbies) {
                if (account2Player.containsKey(account.id())) {
                    throw new ConflictResponse("Already in a lobby");
                }
                Lobby lobby = lobbies.stream()
                    .filter(l -> l.getPhase() == GamePhase.LOBBY)
                    .filter(l -> l.getPlayerList().size() < l.getMaxPlayers())
                    .filter(l -> !l.isPrivate())
                    .findFirst()
                    .orElseGet(() -> createLobby(false));
                CharacterInstance characterInstance = GameContent.newCharacterInstance(account.selected_character_id());
                joinLobby(account, lobby, characterInstance);
            }
            ctx.status(204);
        });
    }

    private static void setupJoinLobbyViaId(Javalin server, DataSource ds) {
        registerJoin(server, "/api/lobby/{lobbyId}/join", ctx -> {
            Account account = joiningAccount(ctx, ds);
            String lobbyId = ctx.pathParam("lobbyId");
            synchronized (lobbies) {
                if (account2Player.containsKey(account.id())) {
                    throw new ConflictResponse("Already in a lobby");
                }
                Lobby lobby = lobbies.stream().filter(l -> l.getLobbyID().equals(lobbyId))
                    .findFirst().orElseThrow(() -> new NotFoundResponse("Lobby not found"));
                if(lobby.getPhase() != GamePhase.LOBBY) {
                    throw new ConflictResponse("Game already started");
                }
                if(lobby.getPlayerList().size() >= lobby.getMaxPlayers()) {
                    throw new ConflictResponse("Lobby is already full");
                }
                CharacterInstance characterInstance = GameContent.newCharacterInstance(account.selected_character_id());
                joinLobby(account, lobby, characterInstance);
            }
            ctx.status(204);
        });
    }


    private static Lobby createLobby(boolean isPrivate) {
        Lobby lobby = new Lobby(String.valueOf(UUID.randomUUID()), START_LOBBY_AFTER_MILLIS, isPrivate);
        lobbies.add(lobby);
        return lobby;
    }

    private static void joinLobby(Account account, Lobby lobby, CharacterInstance characterInstance) {
        Player player = new Player(account.id(), account.username());
        player.setTrophyCount(account.trophyCount());
        player.setCharacterInstance(characterInstance);
        lobby.addPlayer(player);
        player.setLobby(lobby);
        account2Player.put(account.id(), player);
        lobby.incrementStateVersion();
    }

    private static void startGameLoop(DataSource ds){
        scheduler.scheduleAtFixedRate(() -> {
            try {
                tickLobbies(System.currentTimeMillis(), ds);
            } catch (Exception e) {
                System.getLogger(Server.class.getName()).log(System.Logger.Level.ERROR,
                    "Failed to tick lobbies", e);
            }
        }, 0, TICK_MILLIS, TimeUnit.MILLISECONDS);
    }

    private static void tickLobbies(long now, DataSource ds){
        List<Long> trophyWinnerAccountIds = new ArrayList<>();
        synchronized (lobbies) {
            for(Lobby lobby : lobbies){
                try {
                    lobby.tick(now);
                    lobby.claimTrophyAward().ifPresent(trophyWinnerAccountIds::add);
                    if (lobby.isFinished()) {
                        removeLobby(lobby);
                    }
                }
                catch (Exception e){
                    System.getLogger(Server.class.getName()).log(System.Logger.Level.ERROR, "Failed to process lobby " + lobby.getLobbyID(), e);
                    removeLobby(lobby);
                }
            }
        }
        for (Long accountId : trophyWinnerAccountIds) {
            awardTrophy(ds, accountId);
        }
    }

    // Only the single trophy executor accesses this state. Keep the same absolute target
    // on retries, even if the previous write succeeded but its acknowledgement was lost.
    private static final Map<Long, PendingTrophies> pendingTrophies = new HashMap<>();

    private static final class PendingTrophies {
        private Integer baseline;
        private int wins;

        boolean persist(DataSource ds, long accountId) throws SQLException {
            try (var connection = ds.getConnection()) {
                if (baseline == null) {
                    baseline = AccountStore.getTrophyCount(connection, accountId);
                }
                return AccountStore.setTrophyCount(connection, accountId, baseline + wins);
            }
        }
    }

    private static void awardTrophy(DataSource ds, long accountId) {
        trophyAwardExecutor.execute(() -> {
            PendingTrophies pending = pendingTrophies.computeIfAbsent(accountId, id -> new PendingTrophies());
            pending.wins++;
            try {
                boolean updated = DBHelper.runWithRetry(() -> pending.persist(ds, accountId));
                pendingTrophies.remove(accountId);
                if (!updated) {
                    System.getLogger(Server.class.getName()).log(System.Logger.Level.WARNING,
                        "Could not award tournament trophy: account " + accountId + " not found");
                }
            } catch (NotFoundResponse deleted) {
                pendingTrophies.remove(accountId);
            } catch (SQLException | RuntimeException e) {
                System.getLogger(Server.class.getName()).log(System.Logger.Level.ERROR,
                    "Could not persist tournament trophy for account " + accountId, e);
            }
        });
    }

    /** Only call while holding the lobby lock. Bots have no account ID. */
    private static void detachPlayer(Player player) {
        player.setLobby(null);
        if (player.getAccountId() != null) {
            account2Player.remove(player.getAccountId(), player);
        }
    }

    private static void removeLobby(Lobby lobby){
        lobbies.remove(lobby);

        try {
            lobby.getPlayerList().forEach(Server::detachPlayer);
        } catch (RuntimeException e) {
            System.getLogger(Server.class.getName()).log(
                System.Logger.Level.ERROR,
                "Failed to detach players from lobby " + lobby.getLobbyID(), e);
        }
    }

    /** Only call while the lock on `Server.lobbies` is held. */
    private static void leaveLobby(Lobby lobby, Player player, DataSource ds){
        Long accountId = player.getAccountId();
        // Before combat the seat stays in the bracket. removePlayer supplies a bot.
        if (lobby.getPhase() == GamePhase.FIGHT) {
            findMatch(lobby, accountId).filter(m -> m.getStatus() != MatchStatus.FINISHED)
                .ifPresent(m -> m.determineAutoWinner(
                    participantOf(m, accountId) == m.getParticipantA()
                        ? m.getParticipantB() : m.getParticipantA()));
        }
        lobby.finishTournamentIfFinalDecided(System.currentTimeMillis());
        lobby.removePlayer(player);
        detachPlayer(player);
        lobby.incrementStateVersion();
        if (lobby.getPlayerList().stream().allMatch(Player::isBot)) {
            removeLobby(lobby);
            lobby.claimTrophyAward().ifPresent(winnerId -> awardTrophy(ds, winnerId));
        }
    }


    private static void setupQuitLobby(Javalin server, DataSource ds) {
        server.post("/api/lobby/quit", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                leaveLobby(lobby, player, ds);
            }
            ctx.status(204);
        });
    }

    private static Lobby checkAndGetLobby(Player player) {
        if (player == null || player.getLobby() == null) {
            throw new ConflictResponse("Not in a lobby");
        }
        return lobbies.stream()
            .filter(l -> l.getPlayerList().contains(player))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException(
                "A player is marked inLobby but is in no lobby"));
    }

    private static void setupLobbyPolling(Javalin server, DataSource ds) {
        server.get("/api/lobby", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);
            LobbyDTO snapshot;
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                snapshot = lobby.toLobbyDto();
            }
            ctx.json(snapshot);
            ctx.status(200);
        });
    }

    /** Only call while the lock on `Server.lobbies` is held. */
    private static Optional<Match> findMatch(Lobby lobby, Long accountId) {
        if(lobby.getTournament() == null){
            return Optional.empty();
        }
        return lobby.getTournament().getCurrentBracket().stream()
            .filter(m -> Objects.equals(m.getParticipantA().getPlayer().getAccountId(), accountId)
                || Objects.equals(m.getParticipantB().getPlayer().getAccountId(), accountId))
            .findFirst();
    }

    /** Only call while the lock on `Server.lobbies` is held. */
    private static TournamentParticipation participantOf(Match match, Long accountId) {
        return Objects.equals(match.getParticipantA().getPlayer().getAccountId(), accountId)
            ? match.getParticipantA() : match.getParticipantB();
    }

    private static void setupMatchPolling(Javalin server, DataSource ds) {
        server.get("/api/fight", ctx -> {
            String sessionToken = checkAndGetSessionToken(ctx);
            String sessionTokenHash = SessionTokens.hash(sessionToken);
            Account account = AccountStore.getAccountBySessionTokenHash(ds, sessionTokenHash);
            MatchDTO snapshot;
            synchronized (lobbies) {
                Player player = account2Player.get(account.id());
                Lobby lobby = checkAndGetLobby(player);
                Match match = findMatch(lobby, player.getAccountId()).orElseThrow(() -> new ConflictResponse("Not in a match"));
                snapshot = match.getState(participantOf(match, player.getAccountId()));
            }
            ctx.json(snapshot);
            ctx.status(200);
        });
    }

}
