package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyPlayerDTO;

import java.util.ArrayList;
import java.util.List;

import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;

public class Lobby {

    private String lobbyID;

    private int maxPlayers = 2;

    private final List<Player> playerList;

    private Tournament tournament;

    private volatile GamePhase phase;

    private long stateVersion = 0;

    private volatile Long deadlineMillis;

    private final EffectSystem effectSystem;

    private boolean finished = false;

    private boolean isPrivate;


    public Lobby(String lobbyID, long startAfterMilis, EffectSystem effectSystem) {
        this.lobbyID = lobbyID;
        playerList = new ArrayList<>();
        phase = GamePhase.LOBBY;
        deadlineMillis = System.currentTimeMillis() + startAfterMilis;
        this.effectSystem = effectSystem;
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

    public void setPhase(GamePhase phase) {
        this.phase = phase;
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

    public boolean isPrivate() {
        return isPrivate;
    }

    public void setPrivate(boolean isPrivate) {
        this.isPrivate = isPrivate;
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public synchronized void removePlayer(Player player) {
        playerList.remove(player);
    }

    public synchronized void addPlayer(Player player){
        if(maxPlayers > playerList.size()){
            playerList.add(player);
        }else{
            throw new IllegalArgumentException("The Lobby is already full.");
        }
    }

    public void startTournament(){
        int botNumber = 1;
        while (playerList.size() < maxPlayers) {
            Player bot = Player.bot(botNumber++, this);
            //TODO: how to set a real Character to bot. Random???
            bot.setCharacterInstance(GameContent.newCharacterInstance(0));
            playerList.add(bot);
        }
        List<TournamentParticipation> participants = this.playerList.stream()
            .map(player -> new TournamentParticipation(player.getCharacterInstance(), player)).toList();
        this.tournament = new Tournament(participants, effectSystem, this);
        this.tournament.start();
    }


    /*
    Server Team kann dann den Gameloop starten mit:

    scheduledExecutorService loop = Executors.newSingleThreadScheduledExecutor();
    loop.scheduleAtFixedRate(() -> {
       try {
          long now = System.currentTimeMillis();
            for (Lobby l : lobbies) l.tick(now);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }, 0, 100, TimeUnit.MILLISECONDS);
    */
    /** Only call while the lock on `Server.lobbies` is held. */
    public LobbyDTO toLobbyDto(){
        return new LobbyDTO(lobbyID, stateVersion, phase,
            deadlineMillis, maxPlayers, isPrivate, playerList
            .stream()
            .map(p -> new LobbyPlayerDTO(p.getUsername(), p.getCharacterInstance().getCharacter().name(), p.isBot()))
            .toList());
    }

    public synchronized void tick(long now) {
        switch (phase) {

            case LOBBY :
                boolean isFull = playerList.size() >= maxPlayers;
                if (isFull || now >= deadlineMillis) {
                    if(playerList.size() == 0){
                    finished = true;
                    break;
                }
                    startTournament();
                    enterPhase(GamePhase.FIGHT, now + 150000L); //TODO: Timer dauer aus config laden
                }//else wird vom Server Player hinzugefügt oder entfernt
                break;

            case FIGHT :
                boolean allDone = true;
                for (Match m : tournament.getBracket()) {
                    m.tick(now);
                    if (m.getStatus() != MatchStatus.FINISHED) {
                        allDone = false;
                    }
                }
                //TODO: Was passiert mit dem letzten Turn in dem der MatchTimer abläuft? Einfach Turn abbrechen/nicht ausführen?
                if (now >= deadlineMillis) {
                    tournament.getBracket().stream().filter((Match) ->
                        Match.getStatus() == MatchStatus.IN_PROGRESS)
                        .toList().forEach(Match::finishByTimeout);
                    allDone = true;
                }
                if (allDone && tournament.getBracket().size() == 1) {
                    tournament.finishTournament();
                    enterPhase(GamePhase.FINISHED, now + 60000L); //TODO: Timer dauer aus config laden
                }
                if (allDone && tournament.getBracket().size() > 1) {
                    tournament.advanceRound(now);
                    enterPhase(GamePhase.SHOP, now + 20000L); //TODO: Timer dauer aus config laden
                }
               break;

            case SHOP :
                if (now >= deadlineMillis) {
                    enterPhase(GamePhase.FIGHT, now + 150000L); //TODO: Timer dauer aus config laden
                }else{
                    //TODO: Shop implementieren
                }
                break;

            case FINISHED :
                //TODO: Hier kann noch was für den Gewinner des Tunieres passieren
                if(now >= deadlineMillis){
                   finished = true;
                }
        }
    }

    private void enterPhase(GamePhase next, long deadline) {
        phase = next;
        deadlineMillis = deadline;
        stateVersion++;
    }
}
