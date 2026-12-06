package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ShopOffersTest {
    private final Ability basic = ability("Basic");
    private final Ability first = ability("First");
    private final Ability second = ability("Second");
    private final Ability third = ability("Third");

    @Test
    void selectedAndRejectedOffersNeverReturnAndThePoolCanRunOut() {
        TournamentParticipation participant = participant("Alice");
        List<Ability> pool = List.of(first, second, third);

        participant.generateShopOffers(pool);
        List<Ability> initialOffers = participant.getShopOffers();
        assertEquals(2, initialOffers.size());
        assertTrue(participant.selectShopAbility(participant.getShopStateVersion(), 0));

        participant.generateShopOffers(pool);
        assertEquals(1, participant.getShopOffers().size());
        assertFalse(initialOffers.contains(participant.getShopOffers().get(0)));
        assertNull(participant.getSelectedOfferIndex());

        // Even an offer that was never selected is excluded next time.
        participant.generateShopOffers(pool);
        assertTrue(participant.getShopOffers().isEmpty());
        assertEquals(List.of(basic, initialOffers.get(0)), participant.getCharacter().getAbilities());
    }

    @Test
    void ownedAbilitiesAreExcludedButDifferentPlayersCanReceiveTheSameAbility() {
        TournamentParticipation alice = participant("Alice");
        TournamentParticipation bob = participant("Bob");
        alice.getCharacter().addPerk(first);

        alice.generateShopOffers(List.of(basic, first, second, second));
        bob.generateShopOffers(List.of(second));

        assertEquals(List.of(second), alice.getShopOffers());
        assertEquals(List.of(second), bob.getShopOffers());
        assertTrue(alice.selectShopAbility(alice.getShopStateVersion(), 0));
        assertTrue(bob.selectShopAbility(bob.getShopStateVersion(), 0));
        assertTrue(alice.getCharacter().getAbilities().contains(second));
        assertTrue(bob.getCharacter().getAbilities().contains(second));
    }

    @Test
    void staleInvalidAndRepeatedSelectionsDoNotChangeTheCharacterOrVersion() {
        TournamentParticipation participant = participant("Alice");
        participant.generateShopOffers(List.of(first));
        long oldVersion = participant.getShopStateVersion();
        participant.generateShopOffers(List.of(first, second, third));
        long version = participant.getShopStateVersion();
        Ability selected = participant.getShopOffers().get(0);

        assertFalse(participant.selectShopAbility(oldVersion, 0));
        assertFalse(participant.selectShopAbility(version, -1));
        assertFalse(participant.selectShopAbility(version, participant.getShopOffers().size()));
        assertEquals(version, participant.getShopStateVersion());
        assertEquals(List.of(basic), participant.getCharacter().getAbilities());

        assertTrue(participant.selectShopAbility(version, 0));
        long selectedVersion = participant.getShopStateVersion();
        assertTrue(selectedVersion > version);
        assertFalse(participant.selectShopAbility(selectedVersion, 1));
        assertEquals(selectedVersion, participant.getShopStateVersion());
        assertEquals(List.of(basic, selected), participant.getCharacter().getAbilities());
    }

    @Test
    void eliminatedParticipantsAndCharactersWithFullSlotsCannotGainAnotherPerk() {
        TournamentParticipation eliminated = participant("Eliminated");
        eliminated.generateShopOffers(List.of(first));
        eliminated.eliminate();
        assertFalse(eliminated.selectShopAbility(eliminated.getShopStateVersion(), 0));
        eliminated.generateShopOffers(List.of(second));
        assertTrue(eliminated.getShopOffers().isEmpty());
        assertEquals(List.of(basic), eliminated.getCharacter().getAbilities());

        TournamentParticipation full = participant("Full");
        full.generateShopOffers(List.of(ability("Extra")));
        full.getCharacter().addPerk(first);
        full.getCharacter().addPerk(second);
        full.getCharacter().addPerk(third);
        assertFalse(full.getCharacter().hasFreePerkSlot());
        assertFalse(full.selectShopAbility(full.getShopStateVersion(), 0));
        full.generateShopOffers(List.of(ability("Another")));
        assertTrue(full.getShopOffers().isEmpty());
        assertEquals(4, full.getCharacter().getAbilities().size());
    }

    private TournamentParticipation participant(String name) {
        return new TournamentParticipation(
            new CharacterInstance(new Character("Test", 100, 10, basic)), new Player(null, name));
    }

    private Ability ability(String name) {
        return new Ability(name, 10, 0, 5, List.of(), "Test ability", 0);
    }
}
