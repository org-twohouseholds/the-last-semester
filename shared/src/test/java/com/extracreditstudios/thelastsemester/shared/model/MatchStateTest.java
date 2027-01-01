package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchStateTest {
    private final Ability basic = new Ability("Basic", 10, 0, 5, List.of(), "description", 2 );
    private final Ability perk = new Ability("Own Perk", 20, 5, 9, List.of(), "description", 2 );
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
            new CharacterInstance(new Character("Test", 100, 50, basic)), new Player(null, name));
    }

    @Test
    void eachParticipantSeesOnlyTheirOwnAbilitiesAndSelection() {
        alice.getCharacterInstance().addPerk(perk);
        List<Ability> abilitiesBefore = alice.getCharacterInstance().getAbilities();
        assertEquals(List.of(basic, perk), abilitiesBefore);
        assertThrows(UnsupportedOperationException.class, () -> abilitiesBefore.clear());
        assertTrue(match.submitAbility(alice, perk));

        MatchDTO forAlice = match.getState(alice);
        MatchDTO forBob = match.getState(bob);
        assertEquals("Alice", forAlice.self().name());
        assertEquals("Bob", forAlice.opponent().name());
        assertEquals("Bob", forBob.self().name());
        assertEquals("Alice", forBob.opponent().name());
        assertEquals(alice.getPlayer().getPlayerId().toString(), forAlice.self().combatantId());
        assertEquals(bob.getPlayer().getPlayerId().toString(), forAlice.opponent().combatantId());
        assertEquals(100, forAlice.self().maxHP());
        assertEquals(100, forAlice.self().currentHP());
        assertEquals(50, forAlice.self().maxEnergy());
        assertEquals(50, forAlice.self().currentEnergy());
        assertEquals(List.of(basic.toDTO(), perk.toDTO()), forAlice.myAbilities());
        assertEquals(perk.description(), forAlice.myAbilities().get(1).description());
        assertEquals(perk.description(), forAlice.mySubmittedAbility().description());
        assertEquals(List.of(basic.toDTO()), forBob.myAbilities());
        assertEquals(perk.toDTO(), forAlice.mySubmittedAbility());
        assertNull(forBob.mySubmittedAbility());
        assertFalse(forAlice.opponentHasSubmitted());
        assertTrue(forBob.opponentHasSubmitted());
        assertNull(forAlice.winnerId());
        //TODO Timer ist jetzt implementiert und muss daher anderst getestet werden
        //assertNull(forAlice.turnDeadlineMillis());
        //assertNull(forAlice.matchDeadlineMillis());
        assertTrue(forAlice.lastTurnEvents().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> forAlice.myAbilities().clear());

        alice.getCharacterInstance().addPerk(new Ability("Later", 1, 0, 1, List.of(), "description", 2 ));
        assertEquals(2, abilitiesBefore.size());
        assertEquals(2, forAlice.myAbilities().size());
        assertTrue(match.submitAbility(bob, basic));
        match.resolveTurn(currentTime);
        assertEquals(100, forAlice.self().currentHP());
        assertEquals(50, forAlice.self().currentEnergy());
        assertEquals(90, match.getState(alice).self().currentHP());
        assertEquals(45, match.getState(alice).self().currentEnergy());
        assertEquals(80, match.getState(alice).opponent().currentHP());
    }

    @Test
    void bothPlayersSeeResolvedAttacksInOrder() {
        alice.getCharacterInstance().addPerk(perk);
        assertTrue(match.submitAbility(alice, perk));
        assertTrue(match.getState(bob).lastTurnEvents().isEmpty());
        assertTrue(match.submitAbility(bob, basic));
        match.resolveTurn(currentTime);

        List<TurnEventDTO> events = match.getState(bob).lastTurnEvents();
        assertEquals(List.of("Own Perk", "Basic"),
            events.stream().map(TurnEventDTO::abilityName).toList());
        assertEquals(alice.getPlayer().getPlayerId().toString(), events.get(0).actorId());
        assertEquals(bob.getPlayer().getPlayerId().toString(), events.get(1).actorId());
        assertEquals(events, match.getState(alice).lastTurnEvents());
        assertEquals(events, match.getState(bob).lastTurnEvents());
    }

    @Test
    void defeatedPlayerHasNoAttackEvent() {
        Ability finisher = new Ability("Finisher", 100, 5, 9, List.of(), "description", 2);
        bob.getCharacterInstance().addPerk(finisher);
        assertTrue(match.submitAbility(alice, basic));
        assertTrue(match.submitAbility(bob, finisher));
        match.resolveTurn(currentTime);

        List<TurnEventDTO> events = match.getState(alice).lastTurnEvents();
        assertEquals(List.of("Finisher"), events.stream().map(TurnEventDTO::abilityName).toList());
    }

    @Test
    void deadlineIsExclusiveEvenBeforeTheNextTick() {
        match.setTurnDeadlineMillis(1000L);
        long version = match.getStateVersion();
        assertFalse(match.submitAbilityAt(bob, basic, 1000L));
        assertFalse(match.submitAbilityAt(bob, basic, 1001L));
        assertFalse(match.submitAbility(bob, basic));
        assertEquals(version, match.getStateVersion());
        assertTrue(match.getPendingActions().isEmpty());
        assertTrue(match.submitAbilityAt(alice, basic, 999L));
        match.tick(1000L);
        assertEquals(2, match.getTurnNumber());
    }

    private Ability equipShopAbility(String name) {
        Ability ability = GameContent.perkPool().stream()
            .filter(candidate -> candidate.name().equals(name)).findFirst().orElseThrow();
        alice.getCharacterInstance().addPerk(ability);
        return ability;
    }

    private List<TurnEventDTO> playAgainstBasic(Ability ability) {
        assertTrue(match.submitAbility(alice, ability));
        assertTrue(match.submitAbility(bob, basic));
        match.resolveTurn(currentTime);
        return match.getState(bob).lastTurnEvents();
    }

    @Test
    void mensaSpecialReportsDamageThenActualSelfHealing() {
        List<TurnEventDTO> events = playAgainstBasic(equipShopAbility("Mensa Special"));
        assertEquals(List.of(EventType.DAMAGE, EventType.DAMAGE, EventType.HEAL),
            events.stream().map(TurnEventDTO::type).toList());
        String aliceId = alice.getPlayer().getPlayerId().toString();
        assertEquals(new TurnEventDTO(2, EventType.HEAL, aliceId, aliceId,
            "Mensa Special", 10, 100, 46), events.get(2));
    }

    @Test
    void energyDrinkReportsActualGainEvenAtFullEnergy() {
        Ability drink = equipShopAbility("Devour Energy Drinks");
        playAgainstBasic(equipShopAbility("Power Nap")); // Spend four energy.
        for (int expectedGain : List.of(4, 0)) {
            List<TurnEventDTO> events = playAgainstBasic(drink);
            TurnEventDTO gain = events.stream().filter(e -> e.type() == EventType.ENERGY_GAIN)
                .findFirst().orElseThrow();
            String aliceId = alice.getPlayer().getPlayerId().toString();
            assertEquals(aliceId, gain.actorId());
            assertEquals(aliceId, gain.targetId());
            assertEquals(drink.name(), gain.abilityName());
            assertEquals(expectedGain, gain.amount());
            assertEquals(50, gain.targetEnergyAfter());
        }
    }

    @Test
    void outsidersCannotReadTheMatchState() {
        assertThrows(IllegalArgumentException.class, () -> match.getState(fighter("Outsider")));
        assertThrows(IllegalArgumentException.class, () -> match.getState(null));
        assertEquals(0, match.getStateVersion());
    }

    @Test
    void matchIdStaysStableAndOnlySuccessfulChangesIncreaseTheVersion() {
        String matchId = match.getMatchId();
        UUID.fromString(matchId);
        UUID playerId = alice.getPlayer().getPlayerId();
        assertEquals(playerId, alice.getPlayer().getPlayerId());
        Player botA = Player.bot(1, lobby);
        Player botB = Player.bot(1, lobby);
        assertTrue(botA.isBot());
        assertFalse(botA.getPlayerId().equals(botB.getPlayerId()));
        assertFalse(playerId.equals(bob.getPlayer().getPlayerId()));
        long beforeRead = System.currentTimeMillis();
        MatchDTO initial = match.getState(alice);
        assertTrue(initial.serverTimeMillis() >= beforeRead);
        assertTrue(initial.serverTimeMillis() <= System.currentTimeMillis());
        assertEquals(playerId.toString(), initial.self().combatantId());
        assertEquals(0, initial.stateVersion());
        assertEquals(0, match.getState(alice).stateVersion());
        assertFalse(match.submitAbility(fighter("Outsider"), basic));
        assertFalse(match.submitAbility(alice, perk));
        assertEquals(0, match.getStateVersion());

        Ability finisher = new Ability("Finisher", 100, 5, 9, List.of(), "description", 2 );
        bob.getCharacterInstance().addPerk(finisher);
        assertTrue(match.submitAbility(alice, basic));
        assertFalse(match.submitAbility(alice, basic));
        assertEquals(1, match.getStateVersion());
        assertThrows(UnsupportedOperationException.class, () -> match.getPendingActions().clear());
        assertTrue(match.submitAbility(bob, finisher));
        assertEquals(2, match.getStateVersion());
        match.resolveTurn(currentTime);
        MatchDTO finished = match.getState(alice);
        assertEquals(3, finished.stateVersion());
        assertEquals(matchId, finished.matchId());
        assertEquals(playerId.toString(), finished.self().combatantId());
        assertEquals(MatchStatus.FINISHED, finished.status());
        assertEquals(bob.getPlayer().getPlayerId().toString(), finished.winnerId());
        assertEquals(bob, match.determineWinner());
        assertNull(finished.mySubmittedAbility());
        assertFalse(finished.opponentHasSubmitted());
        assertFalse(match.submitAbility(alice, basic));
        match.setStatus(MatchStatus.FINISHED);
        assertEquals(3, match.getStateVersion());

        Match other = new Match(alice, bob, tournament);
        other.setStatus(MatchStatus.FINISHED);
        assertEquals(1, other.getStateVersion());
        other.setStatus(MatchStatus.FINISHED);
        assertEquals(1, other.getStateVersion());
    }
}
