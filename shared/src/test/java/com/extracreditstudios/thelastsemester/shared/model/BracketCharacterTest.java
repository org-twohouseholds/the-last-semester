package com.extracreditstudios.thelastsemester.shared.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;

class BracketCharacterTest {
    @Test
    void eliminatedGhostKeepsItsCharacterAfterLeaving() {
        Lobby lobby = new Lobby("bracket", 1, false, 4);
        for (long i = 1; i <= 4; i++) {
            Player player = new Player(i, "player" + i);
            player.setLobby(lobby);
            player.setCharacterInstance(GameContent.newCharacterInstance(
                i == 1 ? GameContent.GHOST : GameContent.HACKER));
            lobby.addPlayer(player);
        }
        lobby.startTournament();
        var tournament = lobby.getTournament();
        var ghost = tournament.getParticipants().get(0);
        for (Match match : tournament.getCurrentBracket()) {
            match.determineAutoWinner(match.getParticipantA() == ghost
                ? match.getParticipantB() : match.getParticipantA());
        }
        lobby.removePlayer(ghost.getPlayer());
        tournament.advanceRound(0);
        var snapshot = lobby.toLobbyDto();
        assertTrue(snapshot.players().stream().noneMatch(p -> "player1".equals(p.username())));
        var match = snapshot.bracket().rounds().get(0).stream()
            .filter(m -> "player1".equals(m.playerAName()) || "player1".equals(m.playerBName()))
            .findFirst().orElseThrow();
        assertEquals("The Ghost", "player1".equals(match.playerAName())
            ? match.playerACharacter() : match.playerBCharacter());
    }
}
