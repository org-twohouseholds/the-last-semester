package com.extracreditstudios.thelastsemester.screens;

import com.extracreditstudios.thelastsemester.screens.tournament.TournamentRetry;
import org.junit.jupiter.api.Test;

import static com.extracreditstudios.thelastsemester.screens.ShopScreen.LoadAction.*;
import static com.extracreditstudios.thelastsemester.screens.ShopScreen.conflictAction;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;
import static com.extracreditstudios.thelastsemester.screens.ShopScreen.loadFailureAction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShopScreenTest {
    @Test
    void aShortOutageRecoversAndEachNewOutageGetsItsOwnWindow() {
        var retry = new TournamentRetry();
        long start = 123_000_000_000L;
        for (int i = 0; i < 30; i++) {
            boolean withinWindow = retry.canRetry(start + i * 1_000_000_000L);
            assertEquals(RETRY_OFFERS, loadFailureAction(0, true, withinWindow, i + 1));
        }
        assertEquals(ROUTE_RESULT, loadFailureAction(503, true, retry.canRetry(start + 30_000_000_000L), 31));
        retry.reset();
        assertEquals(RETRY_OFFERS, loadFailureAction(503, true, retry.canRetry(start + 45_000_000_000L), 32));
    }

    @Test
    void liveMatchTakesPriorityEvenOnTheLastShopAttempt() {
        assertEquals(ROUTE_RESULT, conflictAction(ACTIVE_FIGHT, 180, true));
        assertEquals(ROUTE_RESULT, conflictAction(ACTIVE_FIGHT, 1, false));
        assertEquals(RETRY_OFFERS, conflictAction(RUNNING, 17, true));
        assertEquals(RETRY_OFFERS, conflictAction(UNREACHABLE, 17, true));
        assertEquals(ROUTE_RESULT, conflictAction(UNREACHABLE, 180, true));
    }

    @Test
    void retryOnlyTransientOfferFailures() {
        for (int code : new int[]{0, 408, 500, 502, 503, 504, 599}) {
            assertEquals(RETRY_OFFERS, loadFailureAction(code, true, true, 120), "code " + code);
        }
        // Cancellation, malformed data, authentication, lobby conflicts and protocol mismatches.
        for (int code : new int[]{ShopApi.LOAD_CANCELLED, 200, 400, 401, 403, 409, 426, 600}) {
            assertEquals(SHOW_ERROR, loadFailureAction(code, true, true, 120), "code " + code);
        }
    }

    @Test
    void offerRetriesRespectBothBudgetsAndLeaveTheOpeningShopAlone() {
        assertEquals(SHOW_ERROR, loadFailureAction(503, false, true, 1));
        assertEquals(RETRY_OFFERS, loadFailureAction(503, true, true, 179));
        assertEquals(ROUTE_RESULT, loadFailureAction(503, true, false, 10));
        assertEquals(ROUTE_RESULT, loadFailureAction(0, true, true, 180));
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
