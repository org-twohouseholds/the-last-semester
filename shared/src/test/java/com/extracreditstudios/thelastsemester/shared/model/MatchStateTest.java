package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.ActiveEffect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;

import org.junit.jupiter.api.BeforeEach;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchStateTest {
    private final Ability basic = new Ability("Basic", 10, 0, 5, List.of(), "description", 2 );
    private final Ability perk = new Ability("Own Perk", 20, 5, 9, List.of(), "description", 2 );
    private TournamentParticipation alice;
    private TournamentParticipation bob;
    private Lobby lobby;
    private Tournament tournament;
    private Match match;
    private final long currentTime = System.currentTimeMillis();

    @BeforeEach
    void setUpLobby() {
        lobby = new Lobby("LOBBY_ID", 20000L, false, 2);
        for (String name : List.of("Alice", "Bob")) {
            Player player = new Player(null, name);
            player.setLobby(lobby);
            player.setCharacterInstance(new CharacterInstance(new Character("Test", 100, 50, basic)));
            lobby.addPlayer(player);
        }
        lobby.startTournament();
        lobby.setPhase(GamePhase.FIGHT);
        tournament = lobby.getTournament();
        alice = tournament.getParticipants().get(0);
        bob = tournament.getParticipants().get(1);
        match = tournament.getCurrentBracket().get(0);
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
        assertEquals(3, events.size());
        assertEquals("Basic", events.get(0).abilityName());
        assertEquals("Mensa Special", events.get(1).abilityName());
        String aliceId = alice.getPlayer().getPlayerId().toString();
        assertEquals(new TurnEventDTO(2, EffectType.HEAL, aliceId, aliceId,
            null, 10, 100, 46), events.get(2));
    }

    @Test
    void energyDrinkReportsActualGainEvenAtFullEnergy() {
        Ability drink = equipShopAbility("Devour Energy Drinks");
        playAgainstBasic(equipShopAbility("Power Nap")); // Spend four energy.
        for (int expectedGain : List.of(4, 0)) {
            List<TurnEventDTO> events = playAgainstBasic(drink);
            TurnEventDTO gain = events.stream().filter(e -> e.type() == EffectType.ENERGY_GAIN)
                .findFirst().orElseThrow();
            String aliceId = alice.getPlayer().getPlayerId().toString();
            assertEquals(aliceId, gain.actorId());
            assertEquals(aliceId, gain.targetId());
            assertNull(gain.abilityName());
            assertTrue(events.stream().anyMatch(e -> drink.name().equals(e.abilityName())));
            assertEquals(expectedGain, gain.amount());
            assertEquals(50, gain.targetEnergyAfter());
        }
    }

    @Test
    void powerNapRecordsEachEffectOnce() {
        List<TurnEventDTO> events = playAgainstBasic(equipShopAbility("Power Nap"));
        assertEquals("Power Nap", events.get(1).abilityName());
        assertEquals(List.of(EffectType.DMG_AMPLIFICATION, EffectType.HEAL),
            events.stream().skip(2).map(TurnEventDTO::type).toList());
    }

    @Test
    void turnEndRegenerationWorksAfterChoicesAreCleared() {
        alice.getCharacterInstance().putActiveEffect(new ActiveEffect("Energy Regeneration", -1));
        alice.getCharacterInstance().addPerk(perk);
        List<TurnEventDTO> events = playAgainstBasic(perk);
        assertEquals(EffectType.ENERGY_GAIN, events.get(2).type());
        assertTrue(events.get(2).amount() > 0);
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
