package com.extracreditstudios.thelastsemester.shared.data;

import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.Character;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.ActiveEffect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectTiming;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;
import java.util.List;

/**
 * The hardcoded game content of the first version: characters, the basic attack, the perk pool
 * and the effects behind them. Client and server both read it from here.
 *
 * <p>The character ids follow the order of the character selection screen. Only The Hacker and
 * The Bitter One are implemented so far.
 */
public final class GameContent {

    public static final int HACKER = 0;
    public static final int ESOTERIC = 1;
    public static final int BITTER_ONE = 2;
    public static final int ALCOHOLIC = 3;

    // Every effect has its name and its description as a constant.
    static final String EFFECT_ENERGY_REGEN = "Energy Regeneration";
    private static final String EFFECT_ENERGY_REGEN_DESCRIPTION =
        "Regain energy at the end of every turn";
    static final String EFFECT_SHORTCUTS = "Shortcuts";
    private static final String EFFECT_SHORTCUTS_DESCRIPTION =
        "The Hacker finds shortcuts: extra energy at the end of every turn";
    static final String EFFECT_CYNICISM = "Cynicism";
    private static final String EFFECT_CYNICISM_DESCRIPTION =
        "The Bitter One lives on spite: regain HP at the end of every turn";
    static final String EFFECT_MENSA_HEAL = "Mensa Special Heal";
    private static final String EFFECT_MENSA_HEAL_DESCRIPTION =
        "Regain HP once after using the perk";

    /** Remaining turns of an effect that lasts the whole fight (see ActiveEffect). */
    private static final int WHOLE_FIGHT = -1;

    private static final Ability BASIC_ATTACK = new Ability(
        "Basic Attack", BalanceConfig.BASIC_ATTACK_DAMAGE, 0, BalanceConfig.BASIC_ATTACK_SPEED,
        List.of());

    // TODO: Ability gets "description" and "cpCost" later (see the TODO in Ability). Before
    // implementing, adapt all places that call new Ability(...). These are the values for it:
    //   Basic Attack    0 CP  "A simple hit. It costs no energy, so you can always use it."
    //   Copy & Paste   25 CP  "Copy a classmate's answers. Fast and cheap."
    //   Deadline Panic 50 CP  "Panic before the deadline unleashes a huge hit. Very fast, but
    //                          very expensive."
    //   Mensa Special  35 CP  "Hit slowly, then eat a hot meal to heal yourself."
    //   All-Nighter    40 CP  "Study through the night for a heavy hit. Strong, but slow."

    // Name, damage, energy cost, speed, effects.
    private static final List<Ability> PERKS = List.of(
        new Ability("Copy & Paste", 30, 4, 7, List.of()),
        new Ability("Deadline Panic", 50, 8, 8, List.of()),
        new Ability("Mensa Special", 15, 4, 3, List.of(EFFECT_MENSA_HEAL)),
        new Ability("All-Nighter", 45, 7, 4, List.of()));

    private GameContent() {
    }

    /** The basic attack of every character. It costs no energy, so it can always be chosen. */
    public static Ability basicAttack() {
        return BASIC_ATTACK;
    }

    /** All perks the shop can offer. */
    public static List<Ability> perkPool() {
        return PERKS;
    }

    /** An effect system that knows every effect used by the content below. */
    public static EffectSystem createEffectSystem() {
        EffectSystem effectSystem = new EffectSystem();
        effectSystem.getRegistry().register(new Effect(EFFECT_ENERGY_REGEN,
            EFFECT_ENERGY_REGEN_DESCRIPTION, EffectType.ENERGY_GAIN,
            EffectTiming.AFTER_TURN, WHOLE_FIGHT, BalanceConfig.ENERGY_REGEN_PER_TURN));
        effectSystem.getRegistry().register(new Effect(EFFECT_SHORTCUTS,
            EFFECT_SHORTCUTS_DESCRIPTION, EffectType.ENERGY_GAIN, EffectTiming.AFTER_TURN,
            WHOLE_FIGHT, BalanceConfig.HACKER_PASSIVE_ENERGY));
        effectSystem.getRegistry().register(new Effect(EFFECT_CYNICISM,
            EFFECT_CYNICISM_DESCRIPTION, EffectType.HEAL, EffectTiming.AFTER_TURN,
            WHOLE_FIGHT, BalanceConfig.BITTER_ONE_PASSIVE_HEAL));
        effectSystem.getRegistry().register(new Effect(EFFECT_MENSA_HEAL,
            EFFECT_MENSA_HEAL_DESCRIPTION, EffectType.HEAL, EffectTiming.AFTER_ATTACK, 1,
            BalanceConfig.MENSA_SPECIAL_HEAL));
        return effectSystem;
    }

    /** True if the character with this id exists in the game logic yet. */
    public static boolean isImplemented(int characterId) {
        return characterId == HACKER || characterId == BITTER_ONE;
    }

    /** The fixed template of a character. All characters share HP, energy and basic attack. */
    public static Character character(int characterId) {
        return switch (characterId) {
            case HACKER -> new Character("The Hacker", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case BITTER_ONE -> new Character("The Bitter One", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            default -> throw new IllegalArgumentException(
                "Character is not implemented yet: " + characterId);
        };
    }

    /**
     * A fresh CharacterInstance of this character, ready for a fight: full HP and energy, its
     * passive and the energy regeneration. The passive is not bought and not chosen, it is an
     * effect that lasts the whole fight. Use this instead of {@code new CharacterInstance(...)},
     * which would have neither the passive nor the regeneration.
     */
    public static CharacterInstance newCharacterInstance(int characterId) {
        CharacterInstance instance = new CharacterInstance(character(characterId));
        instance.putActiveEffect(new ActiveEffect(EFFECT_ENERGY_REGEN, WHOLE_FIGHT));
        instance.putActiveEffect(new ActiveEffect(passiveOf(characterId), WHOLE_FIGHT));
        return instance;
    }

    /** The name of the passive effect of a character. Every new character gets its own case. */
    private static String passiveOf(int characterId) {
        return switch (characterId) {
            case HACKER -> EFFECT_SHORTCUTS;
            case BITTER_ONE -> EFFECT_CYNICISM;
            default -> throw new IllegalArgumentException(
                "Character is not implemented yet: " + characterId);
        };
    }
}
