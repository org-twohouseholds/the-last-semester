package com.extracreditstudios.thelastsemester.battleScreen;

import static org.junit.jupiter.api.Assertions.*;

import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.BracketInfo;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.BracketMatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BattleMembershipTest {
    private static final long SECOND = 1_000_000_000L;
    private static final BracketMatch FINISHED = new BracketMatch("Sam", "Pat", "FINISHED", "Sam");
    private static final BracketInfo FIRST = new BracketInfo(1, List.of(List.of(FINISHED)), Map.of());
    private static final BracketInfo NEXT = new BracketInfo(2, List.of(List.of(FINISHED),
        List.of(new BracketMatch("Sam", "Kim", "IN_PROGRESS", null))), Map.of());

    private final List<Runnable> quits = new ArrayList<>();
    private final List<String> navigation = new ArrayList<>();
    private final BattleRecovery recovery = new BattleRecovery(0, quits::add, () -> navigation.add("home"));

    private void receive(BracketInfo bracket, String player) {
        recovery.checkBracket();
        recovery.bracketReceived(bracket, player);
    }

    @Test
    void missingLobbyReturnsHomeOnceWithoutQuittingOrOfferingRetry() {
        recovery.checkBracket();
        recovery.lobbyGone();
        recovery.lobbyGone();
        recovery.bracketReceived(FIRST, "Pat");
        assertFalse(recovery.canPoll());
        assertFalse(recovery.timeout(200 * SECOND));
        recovery.retry(() -> fail("no lobby to retry"));
        recovery.leave();
        assertTrue(quits.isEmpty());
        assertEquals(List.of("home"), navigation);
    }

    @Test
    void lateMissingLobbyCannotInterruptRetry() {
        assertTrue(recovery.timeout(15 * SECOND));
        recovery.retry(() -> navigation.add("retry"));
        recovery.lobbyGone();
        assertEquals(List.of("retry"), navigation);
        assertTrue(quits.isEmpty());
    }

    @Test
    void confirmedLossQuitsOnceBeforeNavigatingHome() {
        receive(FIRST, "pat");
        assertFalse(recovery.active());
        recovery.leave();
        assertEquals(1, quits.size());
        assertTrue(navigation.isEmpty());
        quits.get(0).run();
        assertEquals(List.of("home"), navigation);
    }

    @Test
    void onlyPlayersStillInTheCurrentRoundCanRetry() {
        receive(NEXT, "Sam");
        assertTrue(recovery.canPoll());
        receive(NEXT, "Pat");
        assertEquals(1, quits.size());
    }

    @Test
    void incompleteEvidenceDoesNotForfeitTheTournament() {
        receive(new BracketInfo(0, List.of(), Map.of()), "Sam");
        receive(NEXT, null);
        receive(new BracketInfo(1, List.of(List.of(
            new BracketMatch("Sam", "Pat", "FINISHED", null))), Map.of()), "Pat");
        assertTrue(recovery.canPoll());
        assertTrue(quits.isEmpty());
    }

    @Test
    void transientBracketFailureResumesPollingWithoutResettingDeadline() {
        recovery.checkBracket();
        assertFalse(recovery.canPoll());
        assertFalse(recovery.timeout(14 * SECOND));
        recovery.finishBracketCheck();
        assertTrue(recovery.canPoll());
        assertTrue(recovery.timeout(15 * SECOND));
        assertTrue(quits.isEmpty());
    }

    @Test
    void currentRoundWinnerGetsALongerButBoundedWait() {
        receive(FIRST, "SAM");
        assertTrue(recovery.betweenRounds());
        assertFalse(recovery.timeout(15 * SECOND));
        receive(FIRST, "Sam");
        assertTrue(recovery.timeout(200 * SECOND));
        assertTrue(quits.isEmpty());
    }

    @Test
    void retryIgnoresLateEliminationAndDuplicateClicks() {
        recovery.checkBracket();
        assertTrue(recovery.timeout(15 * SECOND));
        recovery.bracketReceived(FIRST, "Pat");
        recovery.retry(() -> navigation.add("retry"));
        recovery.retry(() -> fail("duplicate retry"));
        recovery.leave();
        recovery.bracketReceived(FIRST, "Pat");
        assertFalse(recovery.active());
        assertTrue(quits.isEmpty());
        assertEquals(List.of("retry"), navigation);
    }

    @Test
    void snapshotSupersedesOutstandingBracketCheck() {
        recovery.checkBracket();
        recovery.finishBracketCheck();
        recovery.bracketReceived(FIRST, "Pat");
        assertTrue(recovery.canPoll());
        assertTrue(quits.isEmpty());
    }

    @Test
    void explicitExitAfterTimeoutQuitsBeforeReturning() {
        assertTrue(recovery.timeout(15 * SECOND));
        recovery.leave();
        recovery.retry(() -> fail("already leaving"));
        assertTrue(navigation.isEmpty());
        quits.get(0).run();
        assertEquals(List.of("home"), navigation);
    }
}
