package com.extracreditstudios.thelastsemester.battleScreen;

import org.junit.jupiter.api.Test;

import static com.extracreditstudios.thelastsemester.battleScreen.BattleEnding.Destination;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BattleEndingTest {
    @Test
    void reconnectResumesActiveCombatWithoutSendingWinnersThroughTheShopAgain() {
        assertEquals(Destination.RESUME_FIGHT, BattleEnding.destination(ACTIVE_FIGHT, true));
        assertEquals(Destination.RESUME_FIGHT, BattleEnding.destination(ACTIVE_FIGHT, false));
        assertEquals(Destination.RETRY, BattleEnding.destination(UNREACHABLE, true));
    }

    @Test
    void onlyAnActiveTournamentAdvancesARoundWinnerToTheShop() {
        assertEquals(Destination.NEXT_ROUND, BattleEnding.destination(RUNNING, true));
        assertEquals(Destination.CHAMPION, BattleEnding.destination(WON, true));
        assertEquals(Destination.ELIMINATED, BattleEnding.destination(LOST, true));
        assertEquals(Destination.RETRY, BattleEnding.destination(UNVERIFIED, true));
        assertEquals(Destination.EXPIRED, BattleEnding.destination(EXPIRED, true));
    }

    @Test
    void missingMatchDoesNotTurnLookupFailureIntoElimination() {
        assertEquals(Destination.RETRY, BattleEnding.destination(UNVERIFIED, false));
        assertEquals(Destination.EXPIRED, BattleEnding.destination(EXPIRED, false));
        assertEquals(Destination.CHAMPION, BattleEnding.destination(WON, false));
        assertEquals(Destination.ELIMINATED, BattleEnding.destination(RUNNING, false));
    }
}
