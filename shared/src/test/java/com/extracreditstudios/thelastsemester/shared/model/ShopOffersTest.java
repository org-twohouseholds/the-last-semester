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
        assertEquals(List.of(basic, initialOffers.get(0)), participant.getCharacterInstance().getAbilities());
    }

    @Test
    void ownedAbilitiesAreExcludedButDifferentPlayersCanReceiveTheSameAbility() {
        TournamentParticipation alice = participant("Alice");
        TournamentParticipation bob = participant("Bob");
        alice.getCharacterInstance().addPerk(first);

        alice.generateShopOffers(List.of(basic, first, second, second));
        bob.generateShopOffers(List.of(second));

        assertEquals(List.of(second), alice.getShopOffers());
        assertEquals(List.of(second), bob.getShopOffers());
        assertTrue(alice.selectShopAbility(alice.getShopStateVersion(), 0));
        assertTrue(bob.selectShopAbility(bob.getShopStateVersion(), 0));
        assertTrue(alice.getCharacterInstance().getAbilities().contains(second));
        assertTrue(bob.getCharacterInstance().getAbilities().contains(second));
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
        assertEquals(List.of(basic), participant.getCharacterInstance().getAbilities());

        assertTrue(participant.selectShopAbility(version, 0));
        long selectedVersion = participant.getShopStateVersion();
        assertTrue(selectedVersion > version);
        assertFalse(participant.selectShopAbility(selectedVersion, 1));
        assertEquals(selectedVersion, participant.getShopStateVersion());
        assertEquals(List.of(basic, selected), participant.getCharacterInstance().getAbilities());
    }

    @Test
    void eliminatedParticipantsAndCharactersWithFullSlotsCannotGainAnotherPerk() {
        TournamentParticipation eliminated = participant("Eliminated");
        eliminated.generateShopOffers(List.of(first));
        eliminated.eliminate();
        assertFalse(eliminated.selectShopAbility(eliminated.getShopStateVersion(), 0));
        eliminated.generateShopOffers(List.of(second));
        assertTrue(eliminated.getShopOffers().isEmpty());
        assertEquals(List.of(basic), eliminated.getCharacterInstance().getAbilities());

        TournamentParticipation full = participant("Full");
        full.generateShopOffers(List.of(ability("Extra")));
        full.getCharacterInstance().addPerk(first);
        full.getCharacterInstance().addPerk(second);
        full.getCharacterInstance().addPerk(third);
        assertFalse(full.getCharacterInstance().hasFreePerkSlot());
        assertFalse(full.selectShopAbility(full.getShopStateVersion(), 0));
        full.generateShopOffers(List.of(ability("Another")));
        assertTrue(full.getShopOffers().isEmpty());
        assertEquals(4, full.getCharacterInstance().getAbilities().size());
    }

    private TournamentParticipation participant(String name) {
        return new TournamentParticipation(
            new CharacterInstance(new Character("Test", 100, 10, basic)), new Player(null, name));
    }

    private Ability ability(String name) {
        return new Ability(name, 10, 0, 5, List.of(), "Test ability", 0);
    }
}
