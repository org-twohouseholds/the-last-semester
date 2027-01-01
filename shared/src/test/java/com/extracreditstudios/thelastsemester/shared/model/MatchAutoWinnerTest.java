package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchAutoWinnerTest {
    private final Ability attack = new Ability("Attack", 10, 0, 5, List.of(), "Basic attack", 0);
    private final TournamentParticipation alice = fighter("Alice");
    private final TournamentParticipation bob = fighter("Bob");
    private final List<TournamentParticipation> participations = setUpLobby();
    private final EffectSystem effectSystem = new EffectSystem();
    private final Lobby lobby = new Lobby("LOBBY_ID", 20000L, false);
    private final Tournament tournament = new Tournament(participations, lobby);
    private final Match match = new Match(alice, bob, tournament);
    private long currentTime = System.currentTimeMillis();

    private List<TournamentParticipation> setUpLobby(){
        List<TournamentParticipation>  participations = new ArrayList<>();
        participations.add(alice);
        participations.add(bob);
        return participations;
    }

    private TournamentParticipation fighter(String name) {
        return new TournamentParticipation(
            new CharacterInstance(new Character("Test", 100, 50, attack)), new Player(null, name));
    }

    @Test
    void eitherRemainingParticipantCanWinWithoutChangingHpOrEnergy() {
        for (TournamentParticipation remaining : List.of(alice, bob)) {
            Match game = new Match(alice, bob, tournament);
            assertTrue(game.submitAbility(alice, attack));
            assertTrue(game.submitAbility(bob, attack));
            MatchDTO before = game.getState(remaining);
            assertSame(remaining, game.determineAutoWinner(remaining));
            assertSame(remaining, game.determineWinner());
            MatchDTO after = game.getState(remaining);
            assertEquals(MatchStatus.FINISHED, after.status());
            assertEquals(remaining.getPlayer().getPlayerId().toString(), after.winnerId());
            assertEquals(after.winnerId(), after.self().combatantId());
            assertEquals(after.winnerId(), game.getState(remaining == alice ? bob : alice).winnerId());
            assertEquals(before.self(), after.self());
            assertEquals(before.opponent(), after.opponent());
            assertEquals(before.turnNumber(), after.turnNumber());
            assertEquals(before.stateVersion() + 1, after.stateVersion());
            assertTrue(game.getPendingActions().isEmpty());
            assertNull(after.mySubmittedAbility());
            assertFalse(after.opponentHasSubmitted());
            assertFalse(game.submitAbility(alice, attack));
            assertThrows(IllegalStateException.class, () -> game.resolveTurn(currentTime));
        }
    }

    @Test
    void forfeitDoesNotRepeatLastTurn() {
        resolveAndFinish(false);
    }

    @Test
    void timeoutDoesNotRepeatLastTurn() {
        resolveAndFinish(true);
    }

    private void resolveAndFinish(boolean timeout) {
        assertTrue(match.submitAbility(alice, attack));
        assertTrue(match.submitAbility(bob, attack));
        match.resolveTurn(currentTime);
        MatchDTO before = match.getState(alice);
        if (timeout) {
            match.finishByTimeout();
        } else {
            match.determineAutoWinner(alice);
        }
        MatchDTO after = match.getState(alice);
        assertFalse(before.lastTurnEvents().isEmpty());
        assertTrue(after.lastTurnEvents().isEmpty());
        assertEquals(before.self(), after.self());
        assertEquals(before.opponent(), after.opponent());
    }

    @Test
    void invalidParticipantsCannotEndTheMatch() {
        assertTrue(match.submitAbility(alice, attack));
        MatchDTO before = match.getState(alice);
        assertThrows(IllegalArgumentException.class, () -> match.determineAutoWinner(fighter("Outsider")));
        assertThrows(IllegalArgumentException.class, () -> match.determineAutoWinner(null));
        MatchDTO after = match.getState(alice);
        assertEquals(before.stateVersion(), after.stateVersion());
        assertEquals(MatchStatus.IN_PROGRESS, after.status());
        assertEquals(before.mySubmittedAbility(), after.mySubmittedAbility());
        assertNull(after.winnerId());
    }

    @Test
    void finishedResultsCannotBeOverwrittenByRepeatedOrLateForfeits() {
        assertSame(bob, match.determineAutoWinner(bob));
        long version = match.getStateVersion();
        assertSame(bob, match.determineAutoWinner(bob));
        assertSame(bob, match.determineAutoWinner(alice));
        assertEquals(version, match.getStateVersion());
        assertThrows(IllegalStateException.class, () -> match.setStatus(MatchStatus.IN_PROGRESS));
        assertThrows(IllegalArgumentException.class, () -> match.setStatus(null));
        assertSame(bob, match.determineWinner());

        Match knockout = new Match(alice, bob, tournament);
        Ability finisher = new Ability("Finisher", 100, 5, 9, List.of(), "Wins by knockout", 0);
        alice.getCharacterInstance().addPerk(finisher);
        knockout.submitAbility(alice, finisher);
        knockout.submitAbility(bob, attack);
        knockout.resolveTurn(currentTime);
        long knockoutVersion = knockout.getStateVersion();
        assertSame(alice, knockout.determineAutoWinner(bob));
        assertEquals(knockoutVersion, knockout.getStateVersion());
        assertEquals(alice.getPlayer().getPlayerId().toString(), knockout.getState(bob).winnerId());
    }
}
