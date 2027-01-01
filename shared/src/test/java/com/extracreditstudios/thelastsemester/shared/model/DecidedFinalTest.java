package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.*;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import java.util.List;
import org.junit.jupiter.api.Test;

class DecidedFinalTest {
    @Test
    void leavingAfterADecidedFinalKeepsTheHumanAwardExactlyOnce() {
        for (int steps = 0; steps < 4; steps++) {
            Lobby lobby = new Lobby("final", 1000L, false, 2);
            for (long id : List.of(1L, 2L)) {
                Player player = new Player(id, "Player " + id);
                player.setCharacterInstance(GameContent.newCharacterInstance(GameContent.HACKER));
                lobby.addPlayer(player);
            }
            lobby.tick(System.currentTimeMillis());
            for (int i = 0; i < steps; i++) {
                lobby.tick(lobby.getDeadlineMillis());
            }
            GamePhase phase = lobby.getPhase();
            lobby.finishTournamentIfFinalDecided(0L);
            assertEquals(phase, lobby.getPhase());

            Match match = lobby.getTournament().getCurrentBracket().get(0);
            Player winner = match.getParticipantA().getPlayer();
            match.determineAutoWinner(match.getParticipantA());
            lobby.finishTournamentIfFinalDecided(System.currentTimeMillis());
            lobby.removePlayer(match.getParticipantB().getPlayer());
            lobby.removePlayer(winner);
            assertEquals(GamePhase.FINISHED, lobby.getPhase());
            assertEquals(winner.getAccountId(), lobby.claimTrophyAward().orElseThrow());
            assertTrue(lobby.claimTrophyAward().isEmpty());
        }
    }
}
