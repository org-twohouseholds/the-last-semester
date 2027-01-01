package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyPlayerDTO;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.data.BotNames;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;


public class Lobby {

    private final String lobbyID;

    // Size of a normal lobby. Must be a power of 2, because of the tournament bracket.
    public static final int DEFAULT_MAX_PLAYERS = 8;

    private final int maxPlayers;

    private final List<Player> playerList;

    private Tournament tournament;

    private volatile GamePhase phase;

    private volatile GamePhase nextPhase;

    private long stateVersion = 0;

    private volatile Long deadlineMillis;

    // end of the pause after the last fight of a round, null while fights are still running
    private Long roundEndMillis;

    public static final EffectSystem effectSystem = GameContent.createEffectSystem();

    private boolean finished = false;
    private boolean trophyAwardClaimed;

    private final boolean isPrivate;

    public Lobby(String lobbyID, long startAfterMilis,boolean isPrivate) {
        this(lobbyID, startAfterMilis, isPrivate, DEFAULT_MAX_PLAYERS);
    }

    // A smaller lobby (e.g. 2 players) is for tests that need one known 1v1 match.
    public Lobby(String lobbyID, long startAfterMilis, boolean isPrivate, int maxPlayers) {
        // same check as Kim's branch: only full knockout brackets
        if (maxPlayers != 2 && maxPlayers != 4 && maxPlayers != 8) {
            throw new IllegalArgumentException("Lobby size must be 2, 4 or 8");
        }
        this.lobbyID = lobbyID;
        this.maxPlayers = maxPlayers;
        playerList = new ArrayList<>();
        phase = GamePhase.LOBBY;
        deadlineMillis = System.currentTimeMillis() + startAfterMilis;
        this.isPrivate = isPrivate;
    }

    public boolean isPrivate(){
        return isPrivate;
    }

    public String getLobbyID() {
        return lobbyID;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public synchronized List<Player> getPlayerList() {
        return playerList;
    }

    /** For tests only: forces a phase without running the normal transitions. */
    public void setPhase(GamePhase phase) {
        this.phase = phase;
        if(phase == GamePhase.LOBBY || phase == GamePhase.FIGHT)
            nextPhase = GamePhase.SHOP;
        else if(phase == GamePhase.SHOP)
            nextPhase = GamePhase.FIGHT;
    }

    public GamePhase getPhase() {
        return phase;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public void incrementStateVersion() {
        stateVersion++;
    }

    public Long getDeadlineMillis() {
        return deadlineMillis;
    }

    public void setDeadlineMillis(Long deadlineMillis) {
        this.deadlineMillis = deadlineMillis;
    }

    public Tournament getTournament() {
        return tournament;
    }

    public synchronized Player getTournamentWinner() {
        if (tournament == null || tournament.getStatus() != TournamentStatus.FINISHED) {
            throw new IllegalStateException("The lobby has no finished tournament");
        }
        Player winner = tournament.getTournamentWinner();
        if (winner == null) {
            throw new IllegalStateException("The finished tournament has no winner");
        }
        return winner;
    }

    public synchronized Optional<Long> getTournamentWinnerAccountId() {
        if (tournament == null) {
            return Optional.empty();
        }
        Player winner = getTournamentWinner();
        if (winner.isBot()) {
            return Optional.empty();
        }

        Long accountId = winner.getAccountId();
        if (accountId == null) {
            throw new IllegalStateException("The tournament winner has no account ID");
        }

        return Optional.of(accountId);
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public synchronized Optional<Long> claimTrophyAward() {
        if (trophyAwardClaimed || tournament == null || tournament.getStatus() != TournamentStatus.FINISHED) {
            return Optional.empty();
        }
        Optional<Long> winner = getTournamentWinnerAccountId();
        trophyAwardClaimed = true;
        return winner;
    }

    public synchronized void finishTournamentIfFinalDecided(long now) {
        // A decided final belongs to its winner even during a phase transition.
        if (tournament == null
            || tournament.getStatus() != TournamentStatus.RUNNING
            || tournament.getCurrentBracket().size() != 1
            || tournament.getCurrentBracket().get(0).getStatus() != MatchStatus.FINISHED) {
            return;
        }
        tournament.finishTournament();
        enterPhase(GamePhase.FINISHED, now + BalanceConfig.TOURNAMENT_FINISHED_MILLIS);
    }

    public synchronized void removePlayer(Player player) {
        TournamentParticipation participant = stillPlayingParticipantOf(player);
        int index = playerList.indexOf(player);
        if (participant != null && index >= 0) {
            // Left during the tournament (e.g. after a win): a bot with the same name, character and perks
            // plays on, so the next opponent still gets a real fight. A new Player object, because the
            // server keeps using the old one for this account in other lobbies.
            Player bot = Player.bot(player.getUsername(), this);
            bot.setCharacterInstance(participant.getCharacterInstance());
            participant.replacePlayer(bot);
            playerList.set(index, bot);
            if (phase == GamePhase.SHOP) {
                selectRandomOffer(participant);
            }
            return;
        }
        playerList.remove(player);
        if (isShowingBotRoster()) {
            // Keep the lobby full without restarting the countdown when someone quits.
            fillWithBots();
        }
    }

    // the player's place in the running tournament, or null if there is none or they are already out
    private TournamentParticipation stillPlayingParticipantOf(Player player) {
        if (tournament == null || phase == GamePhase.FINISHED) {
            return null;
        }
        return tournament.getParticipants().stream()
            .filter(participant -> participant.getPlayer() == player && !participant.isEliminated())
            .findFirst()
            .orElse(null);
    }

    public synchronized void addPlayer(Player player) {
        if (maxPlayers > playerList.size()) {
            playerList.add(player);
        } else {
            throw new IllegalArgumentException("The Lobby is already full.");
        }
    }

    private boolean isShowingBotRoster() {
        return phase == GamePhase.LOBBY && playerList.stream().anyMatch(Player::isBot);
    }

    private void fillWithBots() {
        while (playerList.size() < maxPlayers) {
            // a random name nobody in the lobby has, so bots look like real players
            List<String> taken = playerList.stream().map(Player::getUsername).toList();
            Player bot = Player.bot(BotNames.pick(taken), this);
            // Bots get a random character.
            List<Integer> characters = GameContent.IMPLEMENTED_CHARACTERS;
            int characterId = characters.get((int) (Math.random() * characters.size()));
            bot.setCharacterInstance(GameContent.newCharacterInstance(characterId));
            playerList.add(bot);
        }
    }

    public void startTournament() {
        fillWithBots();
        List<TournamentParticipation> participants = this.playerList.stream()
            .map(player -> new TournamentParticipation(player.getCharacterInstance(), player)).toList();
        this.tournament = new Tournament(participants, this);
        this.tournament.start();
    }

    /** Only call while the lock on `Server.lobbies` is held. */
    public LobbyDTO toLobbyDto() {
        return new LobbyDTO(lobbyID, stateVersion, phase, System.currentTimeMillis(),
            deadlineMillis, maxPlayers, isPrivate, playerList
            .stream()
            .map(p -> new LobbyPlayerDTO(p.getUsername(), p.getCharacterInstance().getCharacter().name(),
                p.isBot()))
            .toList(),
            tournament == null ? null : tournament.getBracketDTO()
        );
    }

    public synchronized void tick(long now) {
        switch (phase) {

            case LOBBY:
                boolean isFull = playerList.size() >= maxPlayers;
                if (now < deadlineMillis && (!isFull || isShowingBotRoster())) {
                    break;
                }
                if (playerList.isEmpty()) {
                    finished = true;
                } else if (!isFull) {
                    fillWithBots();
                    enterPhase(GamePhase.LOBBY, now + BalanceConfig.LOBBY_BOT_PREVIEW_MILLIS);
                } else {
                    startTournament();
                    enterAnimation(GamePhase.SHOP, now, BalanceConfig.ANIMATION_TO_SHOP_MILLIS);
                }
                break;

            case FIGHT:
                boolean allDone = true;
                for (Match m : tournament.getCurrentBracket()) {
                    m.tick(now);
                    if (m.getStatus() != MatchStatus.FINISHED) {
                        allDone = false;
                    }
                }
                // TODO: Was passiert mit dem letzten Turn in dem der MatchTimer abläuft?
                // Einfach Turn abbrechen/nicht ausführen?
                if (now >= deadlineMillis) {
                    tournament.getCurrentBracket().stream().filter((Match) -> Match.getStatus() == MatchStatus.IN_PROGRESS)
                        .toList().forEach(Match::finishByTimeout);
                    allDone = true;
                }
                if (allDone && tournament.getCurrentBracket().size() == 1) {
                    finishTournamentIfFinalDecided(now);
                }
                if (allDone && tournament.getCurrentBracket().size() > 1) {
                    // Without the pause the next round would start in the same tick: the clients
                    // would never see their own fight as finished and stay in the battle screen.
                    if (roundEndMillis == null) {
                        roundEndMillis = now + BalanceConfig.ROUND_END_PAUSE_MILLIS;
                    } else if (now >= roundEndMillis) {
                        roundEndMillis = null;
                        tournament.advanceRound(now);
                        // prepare new offers for next shop phase
                        enterAnimation(GamePhase.SHOP, now, BalanceConfig.ANIMATION_TO_SHOP_MILLIS);
                    }
                }
                break;

            case SHOP:
                // Skip the remaining wait once every active participant is ready.
                boolean allSelected = tournament.getParticipants().stream()
                    .filter(participant -> !participant.isEliminated())
                    .allMatch(participant -> participant.getSelectedOfferIndex() != null
                        || participant.getShopOffers().isEmpty());
                if (allSelected || now >= deadlineMillis) {
                    // Randomly assign an offer if the player has not selected one.
                    tournament.getParticipants().forEach(this::selectRandomOffer);
                    enterAnimation(GamePhase.FIGHT, now, BalanceConfig.ANIMATION_TO_FIGHT_MILLIS);
                }
                break;
            case ANIMATION:
                if(now >= deadlineMillis) {
                    switch(nextPhase){
                        case SHOP -> enterShop(now);
                        case FIGHT -> enterFight(now);
                        default -> throw new IllegalStateException("Unexpected next game phase " + nextPhase);
                    }
                }
                break;
            case FINISHED:
                // TODO: Hier kann noch was für den Gewinner des Turniers passieren
                if (now >= deadlineMillis) {
                    finished = true;
                }
        }
    }

    private void enterAnimation(GamePhase targetPhase, long now, long animationDurationMillis) {
        this.nextPhase = targetPhase;
        enterPhase(GamePhase.ANIMATION, now + animationDurationMillis);
    }

    // creates each participant offers once when entering the shop
    private void enterShop(long now) {
        // Generate offers once for this shop phase.
        for (TournamentParticipation participant : tournament.getParticipants()) {
            participant.generateShopOffers(GameContent.perkPool());
            // A bot chooses right away, so the player does not have to wait for the shop timer.
            if (participant.getPlayer().isBot()) {
                selectRandomOffer(participant);
            }
        }

        enterPhase(GamePhase.SHOP, now + BalanceConfig.SHOP_MILLIS);
    }

    // Used for bots and for players who did not choose in time.
    // selectShopAbility() rejects participants who already chose.
    private void selectRandomOffer(TournamentParticipation participant) {
        List<Ability> offers = participant.getShopOffers();
        if (!offers.isEmpty()) {
            participant.selectShopAbility(participant.getShopStateVersion(),
                ThreadLocalRandom.current().nextInt(offers.size()));
        }
    }

    // start the fight with fresh timers, so shop time doesn't count
    private void enterFight(long now) {
        // Start the turn timers after the shop has ended.
        for (Match match : tournament.getCurrentBracket()) {
            if (match.getStatus() == MatchStatus.IN_PROGRESS) {
                match.setTurnDeadlineMillis(now + Match.TURN_DURATION_MILLIS);
            }
        }

        enterPhase(GamePhase.FIGHT, now + BalanceConfig.FIGHT_MILLIS);
    }

    private void enterPhase(GamePhase next, long deadline) {
        phase = next;
        deadlineMillis = deadline;
        stateVersion++;
    }

    // finds the tournament participant from a player in this lobby
    private TournamentParticipation findShopParticipant(Player player) {
        if (player == null || !playerList.contains(player)) {
            throw new IllegalArgumentException("Player is not in this lobby");
        }

        return tournament.getParticipants().stream()
            .filter(participant -> participant.getPlayer() == player)
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Player is not in this tournament"));
    }

    // Returns this player's stored shop offers.
    public synchronized ShopDTO getShopState(Player player) {
        if (phase != GamePhase.SHOP) {
            throw new IllegalStateException("Shop is not active");
        }

        return findShopParticipant(player)
            .getShopState(lobbyID, deadlineMillis);
    }

    // Accepts a selection only while the shop is open.
    public synchronized boolean selectShopAbility(
        Player player,
        long expectedVersion,
        int offerIndex,
        long now) {

        if (phase != GamePhase.SHOP
            || deadlineMillis == null
            || now >= deadlineMillis) {
            return false;
        }

        boolean accepted = findShopParticipant(player)
            .selectShopAbility(expectedVersion, offerIndex);

        if (accepted) {
            stateVersion++;
        }

        return accepted;
    }

}
