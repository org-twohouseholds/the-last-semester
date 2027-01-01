package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.Timer;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.tournament.FinalWinner;
import com.extracreditstudios.thelastsemester.screens.tournament.ResultScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.ResultUnavailableScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentScreen;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;

import java.util.ArrayList;
import java.util.List;

// The end of a battle: waits for the last attack, plays the K.O. and opens the next screen.
// It also remembers the life of every round for the result screen.
public class BattleEnding {

    // life (in percent) at the end of every round of this tournament, oldest first
    // (static, so it survives the new BattleScreen of the next round)
    private static final List<Integer> roundHps = new ArrayList<>();
    private static String lastRecordedMatchId = null;
    // the lobby of the rounds in the list above (a new lobby = a new tournament)
    private static String lastLobbyId = null;

    private final TheLastSemesterGame game;
    private final String[] players;
    private final GameCharacter playerCharacter;
    private final Stage stage;
    private final SceneView sceneView;
    private final KnockoutAnimation knockoutAnimation;
    private final AttackPhase attackPhase;

    // true as soon as the ending has begun (every ending starts only once)
    private boolean started = false;

    public BattleEnding(TheLastSemesterGame game, String[] players, GameCharacter playerCharacter,
                        Stage stage, SceneView sceneView, KnockoutAnimation knockoutAnimation,
                        AttackPhase attackPhase) {
        this.game = game;
        this.players = players;
        this.playerCharacter = playerCharacter;
        this.stage = stage;
        this.sceneView = sceneView;
        this.knockoutAnimation = knockoutAnimation;
        this.attackPhase = attackPhase;
    }

    // a new lobby = a new tournament: forget the rounds of the old one
    public static void setLobby(String lobbyId) {
        if (lobbyId == null || !lobbyId.equals(lastLobbyId)) {
            roundHps.clear();
            lastRecordedMatchId = null;
            lastLobbyId = lobbyId;
        }
    }

    public boolean isStarted() {
        return started;
    }

    // a new match appeared: we won this round
    public void roundWon(MatchDTO last) {
        if (started) {
            return;
        }
        started = true;
        knockoutThen(true, () -> openResult(ResultScreen.ResultType.ROUND_WON, last, -1));
    }

    // the server has no match for us anymore: we lost, or the tournament is over
    public void matchGone(MatchDTO last) {
        if (started) {
            return;
        }
        started = true;

        verifyResult(last, false);
    }

    // the finished match is on the screen: K.O., then the next screen
    public void matchFinished(MatchDTO last) {
        if (started) {
            return;
        }
        started = true;

        boolean won = isWinner(last);
        knockoutThen(won, () -> {
            if (won) {
                verifyResult(last, true);
            } else {
                openEliminated(last);
            }
        });
    }

    enum Destination { CHAMPION, ELIMINATED, NEXT_ROUND, RESUME_FIGHT, RETRY, EXPIRED }

    static Destination destination(LobbyApi.TournamentResult result, boolean wonRound) {
        return switch (result) {
            case WON -> Destination.CHAMPION;
            case LOST -> Destination.ELIMINATED;
            case RUNNING -> wonRound ? Destination.NEXT_ROUND : Destination.ELIMINATED;
            case ACTIVE_FIGHT -> Destination.RESUME_FIGHT;
            case UNREACHABLE, UNVERIFIED -> Destination.RETRY;
            case EXPIRED -> Destination.EXPIRED;
        };
    }

    private void verifyResult(MatchDTO last, boolean wonRound) {
        var battle = game.getScreen();
        LobbyApi.getTournamentResult(status -> {
            if (game.getScreen() != battle) return;
            Destination next = destination(status.result(), wonRound);
            // A missing match needs a verdict before we can play a knockout.
            if (!wonRound && (next == Destination.CHAMPION || next == Destination.ELIMINATED)) {
                knockoutThen(next == Destination.CHAMPION, () -> route(last, wonRound, status));
            } else {
                route(last, wonRound, status);
            }
        });
    }

    private void route(MatchDTO last, boolean wonRound, LobbyApi.TournamentStatus status) {
        switch (destination(status.result(), wonRound)) {
            case CHAMPION -> openFinalWinner(last);
            case ELIMINATED -> openEliminated(last);
            case NEXT_ROUND -> openResult(ResultScreen.ResultType.ROUND_WON, last, -1);
            case RESUME_FIGHT -> {
                if (wonRound) recordRound(last.matchId(), percent(last.self()));
                TournamentScreen.resumeFight(game, status.players());
            }
            case RETRY, EXPIRED -> game.goTo(new ResultUnavailableScreen(game, status.result(),
                result -> route(last, wonRound, result)));
        }
    }

    private void openFinalWinner(MatchDTO last) {
        game.goTo(new FinalWinner(game, ownCharacter(last)));
    }

    private void openEliminated(MatchDTO last) {
        openResult(ResultScreen.ResultType.ELIMINATED, last, percent(last.opponent()));
    }

    private void openResult(ResultScreen.ResultType type, MatchDTO last, int enemyHp) {
        int[] hps = recordRound(last.matchId(), percent(last.self()));
        game.goTo(new ResultScreen(game, type, ownCharacter(last), hps, enemyHp, players));
    }

    // plays the K.O. animation, then runs "then" (e.g. opens the next screen)
    // if attacks are still playing, the K.O. waits until they are over
    private void knockoutThen(boolean playerWon, Runnable then) {
        if (knockoutAnimation == null) {
            then.run();
            return;
        }
        float wait = attackPhase.secondsLeft();
        if (wait > 0f) {
            stage.addAction(Actions.sequence(
                Actions.delay(wait),
                Actions.run(() -> startKnockout(playerWon, then))
            ));
            return;
        }
        startKnockout(playerWon, then);
    }

    private void startKnockout(boolean playerWon, Runnable then) {
        Image loser = playerWon ? sceneView.getEnemy() : sceneView.getPlayer();
        Image winner = playerWon ? sceneView.getPlayer() : sceneView.getEnemy();
        knockoutAnimation.play(loser, winner, playerWon);
        Timer.schedule(new Timer.Task() {
            @Override
            public void run() {
                then.run();
            }
        }, KnockoutAnimation.TOTAL_DURATION);
    }

    // stores the life of the round that just ended (once per match) and returns all rounds so far
    static int[] recordRound(String matchId, int myHp) {
        if (!matchId.equals(lastRecordedMatchId)) {
            lastRecordedMatchId = matchId;
            // An eight-player bracket has at most three rounds. Never leak a
            // complete previous tournament into a new result, even offline.
            if (roundHps.size() >= 3) {
                roundHps.clear();
            }
            roundHps.add(myHp);
        }
        int[] all = new int[roundHps.size()];
        for (int i = 0; i < all.length; i++) {
            all[i] = roundHps.get(i);
        }
        return all;
    }

    private boolean isWinner(MatchDTO m) {
        return m.winnerId() != null && m.winnerId().equals(m.self().combatantId());
    }

    private GameCharacter ownCharacter(MatchDTO m) {
        String name = m.self().characterName();
        return name.isEmpty() ? playerCharacter : GameCharacter.byName(name);
    }

    private static int percent(CombatantDTO c) {
        return c.currentHP() * 100 / Math.max(1, c.maxHP());
    }
}
