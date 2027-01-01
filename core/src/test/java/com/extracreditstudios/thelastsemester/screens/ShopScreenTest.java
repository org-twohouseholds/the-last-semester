package com.extracreditstudios.thelastsemester.screens;

import org.junit.jupiter.api.Test;

import static com.extracreditstudios.thelastsemester.screens.ShopScreen.ConflictAction.*;
import static com.extracreditstudios.thelastsemester.screens.ShopScreen.conflictAction;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopScreenTest {
    @Test
    void transientLookupFailuresShareTheOpeningShopBudget() {
        assertEquals(RETRY_OFFERS, conflictAction(UNVERIFIED, 1, false));
        assertEquals(RETRY_OFFERS, conflictAction(RUNNING, 2, false));
        assertEquals(ROUTE_RESULT, conflictAction(UNVERIFIED, 3, false));
        assertEquals(SHOW_ERROR, conflictAction(RUNNING, 3, false));
    }

    @Test
    void unverifiedBetweenRoundsRetriesUntilManualRecovery() {
        assertEquals(RETRY_OFFERS, conflictAction(UNVERIFIED, 179, true));
        assertEquals(ROUTE_RESULT, conflictAction(UNVERIFIED, 180, true));
    }

    @Test
    void confirmedResultsAndExpiredLobbiesRouteImmediately() {
        assertEquals(ROUTE_RESULT, conflictAction(EXPIRED, 1, true));
        assertEquals(ROUTE_RESULT, conflictAction(WON, 1, true));
        assertEquals(ROUTE_RESULT, conflictAction(LOST, 1, true));
    }
}
