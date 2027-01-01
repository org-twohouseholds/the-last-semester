package com.extracreditstudios.thelastsemester.screens;

import org.junit.jupiter.api.Test;

import static com.extracreditstudios.thelastsemester.screens.ShopScreen.LoadAction.*;
import static com.extracreditstudios.thelastsemester.screens.ShopScreen.conflictAction;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;
import static com.extracreditstudios.thelastsemester.screens.ShopScreen.loadFailureAction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopScreenTest {
    @Test
    void retryOnlyTransientOfferFailures() {
        for (int code : new int[]{0, 408, 500, 502, 503, 504, 599}) {
            assertEquals(RETRY_OFFERS, loadFailureAction(code, true, 1, 120), "code " + code);
        }
        // Cancellation, malformed data, authentication, lobby conflicts and protocol mismatches.
        for (int code : new int[]{ShopApi.LOAD_CANCELLED, 200, 400, 401, 403, 409, 426, 600}) {
            assertEquals(SHOW_ERROR, loadFailureAction(code, true, 1, 120), "code " + code);
        }
    }

    @Test
    void offerRetriesRespectBothBudgetsAndLeaveTheOpeningShopAlone() {
        assertEquals(SHOW_ERROR, loadFailureAction(503, false, 1, 1));
        assertEquals(RETRY_OFFERS, loadFailureAction(503, true, 2, 179));
        assertEquals(ROUTE_RESULT, loadFailureAction(503, true, 3, 10));
        assertEquals(ROUTE_RESULT, loadFailureAction(0, true, 1, 180));
    }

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
