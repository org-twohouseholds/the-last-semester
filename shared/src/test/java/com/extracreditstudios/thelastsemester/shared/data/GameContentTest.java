package com.extracreditstudios.thelastsemester.shared.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.Player;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.ActiveEffect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Character passives, perk effects and basic attack. */
class GameContentTest {

    private EffectSystem effectSystem;

    @BeforeEach
    void setUp() {
        effectSystem = GameContent.createEffectSystem();
    }

    private static Ability perk(String name) {
        return GameContent.perkPool().stream()
            .filter(ability -> ability.name().equals(name))
            .findFirst()
            .orElseThrow();
    }

    @Test
    void everyImplementedCharacterHasADescribedPassive() {
        for (int id : GameContent.IMPLEMENTED_CHARACTERS) {
            List<Effect> passive = GameContent.passiveEffects(id);
            assertFalse(passive.isEmpty(), "no passive for character " + id);
            for (Effect effect : passive) {
                assertFalse(effect.description().isBlank(), "no description for " + effect.name());
            }
        }
        assertEquals("Shortcuts", GameContent.passiveEffects(GameContent.HACKER).get(0).name());
        assertEquals("Cynicism", GameContent.passiveEffects(GameContent.BITTER_ONE).get(0).name());
    }

    @Test
    void everyEffectOfTheBasicAttackAndThePerksIsRegistered() {
        assertTrue(GameContent.effectsOf(GameContent.basicAttack()).isEmpty());
        for (Ability perk : GameContent.perkPool()) {
            List<Effect> effects = GameContent.effectsOf(perk);
            assertEquals(perk.effects().size(), effects.size(), perk.name());
            for (Effect effect : effects) {
                assertFalse(effect.description().isBlank(), "no description for " + effect.name());
            }
        }
        assertEquals(List.of("Light-Damage Amplifier", "Light Heal"),
            GameContent.effectsOf(perk("Power Nap")).stream().map(Effect::name).toList());
    }

    private static void playTurn(Match match, TournamentParticipation a, Ability choiceA,
                                 TournamentParticipation b, Ability choiceB) {
        assertTrue(match.submitAbility(a, choiceA));
        assertTrue(match.submitAbility(b, choiceB));
        match.resolveTurn(System.currentTimeMillis());
    }

    // --- Content ---

    // The pool has eight perks, each with its own name.
    @Test
    void thePoolHasEightDifferentPerks() {
        List<Ability> pool = GameContent.perkPool();
        Set<String> names = new HashSet<>();
        for (Ability perk : pool) {
            names.add(perk.name());
        }
        assertEquals(8, pool.size());
        assertEquals(8, names.size());
    }

    // Everybody can always act: the basic attack is free. Every perk fits into a full energy bar.
    @Test
    void theBasicAttackIsFreeAndEveryPerkFitsIntoTheEnergyBar() {
        assertEquals(0, GameContent.basicAttack().energyCost());
        for (Ability perk : GameContent.perkPool()) {
            assertTrue(perk.energyCost() <= BalanceConfig.MAX_ENERGY);
        }
    }

    // A missing effect would crash the fight (the registry returns null), so every effect that
    // a character instance or a perk uses must be registered.
    @Test
    void everyUsedEffectIsRegistered() {
        for (Ability perk : GameContent.perkPool()) {
            for (String effectName : perk.effects()) {
                assertNotNull(effectSystem.getRegistry().getEffect(effectName), effectName);
            }
        }
        for (int id : new int[] {GameContent.HACKER, GameContent.BITTER_ONE}) {
            for (ActiveEffect effect : GameContent.newCharacterInstance(id).getActiveEffects()) {
                assertNotNull(effectSystem.getRegistry().getEffect(effect.getEffectName()));
            }
        }
    }

    // --- Characters ---

    // All 8 characters (0 to 7) exist. Other IDs are rejected.
    @Test
    void allEightCharactersAreImplemented() {
        for (int id = 0; id <= 7; id++) {
            assertTrue(GameContent.isImplemented(id));
        }
        assertFalse(GameContent.isImplemented(-1));
        assertFalse(GameContent.isImplemented(8));
        assertThrows(IllegalArgumentException.class, () -> GameContent.character(8));
    }

    // A new instance has full HP and energy, the shared basic attack and its passive for the
    // whole fight (-1).
    @Test
    void aNewCharacterInstanceHasFullValuesAndItsPassive() {
        CharacterInstance instance = GameContent.newCharacterInstance(GameContent.HACKER);

        assertEquals(BalanceConfig.MAX_HP, instance.getCurrentHP());
        assertEquals(BalanceConfig.MAX_ENERGY, instance.getCurrentEnergy());
        assertTrue(instance.canUse(GameContent.basicAttack()));
        assertEquals(2, instance.getActiveEffects().size());
        for (ActiveEffect effect : instance.getActiveEffects()) {
            assertEquals(-1, effect.getRemainingTurns());
        }
        assertEquals(GameContent.EFFECT_SHORTCUTS,
            instance.getActiveEffects().get(1).getEffectName());
    }

    // --- Passives and perks in a real fight ---

    // The Bitter One heals a little at the end of every turn, The Hacker does not.
    // Both use the basic attack. The order does not matter for the result.
    @Test
    void theBitterOneHealsAtTheEndOfEveryTurn() {
        TournamentParticipation hacker = new TournamentParticipation(
            GameContent.newCharacterInstance(GameContent.HACKER), new Player(null, "Hacker"));
        TournamentParticipation bitter = new TournamentParticipation(
            GameContent.newCharacterInstance(GameContent.BITTER_ONE), new Player(null, "Bitter"));
        Match match = new Match(hacker, bitter, null);

        playTurn(match, hacker, GameContent.basicAttack(), bitter, GameContent.basicAttack());

        int afterHit = BalanceConfig.MAX_HP - BalanceConfig.BASIC_ATTACK_DAMAGE;
        assertEquals(afterHit, hacker.getCharacterInstance().getCurrentHP());
        assertEquals(afterHit + BalanceConfig.BITTER_ONE_PASSIVE_HEAL,
            bitter.getCharacterInstance().getCurrentHP());
    }

    // Both pay the energy of Deadline Panic. At the end of the turn both regain the regeneration,
    // The Hacker additionally gets the energy of his passive.
    @Test
    void onlyTheHackerRegainsExtraEnergy() {
        Ability deadlinePanic = perk("Deadline Panic");
        CharacterInstance hackerInstance = GameContent.newCharacterInstance(GameContent.HACKER);
        hackerInstance.addPerk(deadlinePanic);
        CharacterInstance bitterInstance = GameContent.newCharacterInstance(GameContent.BITTER_ONE);
        bitterInstance.addPerk(deadlinePanic);
        TournamentParticipation hacker =
            new TournamentParticipation(hackerInstance, new Player(null, "Hacker"));
        TournamentParticipation bitter =
            new TournamentParticipation(bitterInstance, new Player(null, "Bitter"));
        Match match = new Match(hacker, bitter, null);

        playTurn(match, hacker, deadlinePanic, bitter, deadlinePanic);

        int afterPaying = BalanceConfig.MAX_ENERGY - deadlinePanic.energyCost();
        assertEquals(afterPaying + BalanceConfig.ENERGY_REGEN_PER_TURN
            + BalanceConfig.HACKER_PASSIVE_ENERGY, hackerInstance.getCurrentEnergy());
        assertEquals(afterPaying + BalanceConfig.ENERGY_REGEN_PER_TURN,
            bitterInstance.getCurrentEnergy());
    }

    // Mensa Special heals once when it is used. In the next turn the heal is gone and only the
    // passive of The Bitter One stays.
    @Test
    void mensaSpecialHealsOnlyOnce() {
        Ability deadlinePanic = perk("Deadline Panic");
        Ability mensaSpecial = perk("Mensa Special");
        Ability basic = GameContent.basicAttack();
        CharacterInstance hackerInstance = GameContent.newCharacterInstance(GameContent.HACKER);
        hackerInstance.addPerk(deadlinePanic);
        CharacterInstance bitterInstance = GameContent.newCharacterInstance(GameContent.BITTER_ONE);
        bitterInstance.addPerk(mensaSpecial);
        TournamentParticipation hacker =
            new TournamentParticipation(hackerInstance, new Player(null, "Hacker"));
        TournamentParticipation bitter =
            new TournamentParticipation(bitterInstance, new Player(null, "Bitter"));
        Match match = new Match(hacker, bitter, null);
        int passiveHeal = BalanceConfig.BITTER_ONE_PASSIVE_HEAL;

        // Turn 1: Deadline Panic is faster than the basic attack and hits first.
        playTurn(match, hacker, deadlinePanic, bitter, basic);
        int bitterHp = BalanceConfig.MAX_HP - deadlinePanic.baseDamage() + passiveHeal;
        assertEquals(bitterHp, bitterInstance.getCurrentHP());

        // Turn 2: the basic attack is faster than Mensa Special, so it hits first. Mensa Special
        // then heals once, and the passive adds its part.
        playTurn(match, hacker, basic, bitter, mensaSpecial);
        bitterHp = bitterHp - basic.baseDamage() + BalanceConfig.MENSA_SPECIAL_HEAL + passiveHeal;
        assertEquals(bitterHp, bitterInstance.getCurrentHP());

        // Turn 3: no Mensa heal any more, only the passive.
        playTurn(match, hacker, basic, bitter, basic);
        bitterHp = bitterHp - basic.baseDamage() + passiveHeal;
        assertEquals(bitterHp, bitterInstance.getCurrentHP());
    }

    @Test
    void lockingInDoesNotStackOrCarryOver() {
        CharacterInstance fighter = GameContent.newCharacterInstance(GameContent.HACKER);
        CharacterInstance attacker = GameContent.newCharacterInstance(GameContent.GHOST);
        Ability locking = perk("Locking in");
        fighter.addPerk(locking);
        fighter.useAbility(locking, effectSystem.getRegistry());
        fighter.useAbility(locking, effectSystem.getRegistry());
        fighter.takeDamage(15, attacker);
        assertEquals(fighter.getMaxHP() - 15 + (int) BalanceConfig.HEAL_ON_DMG_HEAL, fighter.getCurrentHP());
        fighter.resetStats();
        fighter.takeDamage(15, attacker);
        assertEquals(fighter.getMaxHP() - 15, fighter.getCurrentHP());
    }
}
