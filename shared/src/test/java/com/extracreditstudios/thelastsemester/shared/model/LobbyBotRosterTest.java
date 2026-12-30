package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.LobbyPlayerDTO;
import org.junit.jupiter.api.Test;

class LobbyBotRosterTest {
    private final Lobby lobby = new Lobby("BOT_TEST", 60000L, false);
    private final long deadline = lobby.getDeadlineMillis();

    @Test
    void showsTheFullRosterBeforeStartingTheTournament() {
        addPlayer("Alice");
        lobby.tick(deadline - 1);
        LobbyDTO waiting = lobby.toLobbyDto();
        assertEquals(1, waiting.players().size());

        lobby.tick(deadline);
        LobbyDTO preview = lobby.toLobbyDto();
        assertEquals(GamePhase.LOBBY, preview.phase());
        assertTrue(preview.stateVersion() > waiting.stateVersion());
        assertEquals(deadline + BalanceConfig.LOBBY_BOT_PREVIEW_MILLIS, preview.deadlineMillis());
        assertEquals(preview.maxPlayers() - 1,
            preview.players().stream().filter(LobbyPlayerDTO::bot).count());
        assertNull(preview.bracket());

        lobby.tick(preview.deadlineMillis() - 1);
        assertEquals(GamePhase.LOBBY, lobby.getPhase());
        assertEquals(preview.stateVersion(), lobby.getStateVersion());

        lobby.tick(preview.deadlineMillis());
        LobbyDTO intro = lobby.toLobbyDto();
        assertEquals(GamePhase.ANIMATION, intro.phase());
        assertEquals(preview.players(), intro.players());
        assertNotNull(intro.bracket());
        assertEquals(preview.deadlineMillis() + BalanceConfig.ANIMATION_TO_SHOP_MILLIS,
            intro.deadlineMillis());
    }

    @Test
    void leavingDuringThePreviewDoesNotRestartTheCountdown() {
        addPlayer("Alice");
        Player bob = addPlayer("Bob");
        lobby.tick(deadline);
        long start = lobby.getDeadlineMillis();

        lobby.removePlayer(bob);
        lobby.tick(start - 1);
        assertEquals(GamePhase.LOBBY, lobby.getPhase());
        assertEquals(lobby.getMaxPlayers(), lobby.getPlayerList().size());
        lobby.tick(start);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());
    }

    private Player addPlayer(String name) {
        Player player = new Player(null, name);
        player.setLobby(lobby);
        player.setCharacterInstance(GameContent.newCharacterInstance(GameContent.HACKER));
        lobby.addPlayer(player);
        return player;
    }
}
