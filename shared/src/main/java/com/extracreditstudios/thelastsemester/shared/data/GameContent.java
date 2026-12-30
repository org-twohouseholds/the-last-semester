package com.extracreditstudios.thelastsemester.shared.data;

import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.Character;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.ActiveEffect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectRegistry;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectTiming;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;
import java.util.ArrayList;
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
    public static final int GHOST = 4;
    public static final int SLEEPING_PILL = 5;
    public static final int SWEET_GRANDMA = 6;
    public static final int FOREVER_STUDENT = 7;

    /** The characters that are implemented so far. Add new ones here. */
    public static final List<Integer> IMPLEMENTED_CHARACTERS = List.of(HACKER, ESOTERIC, BITTER_ONE, ALCOHOLIC, GHOST, SLEEPING_PILL, SWEET_GRANDMA, FOREVER_STUDENT);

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

    static final String EFFECT_LIGHT_DMG_AMP = "Light-Damage Amplifier";
    private static final String EFFECT_LIGHT_DMG_AMP_DESCRIPTION =
        "Gain a slight damage boost for the remainder of the Match";

    static final String EFFECT_LIGHT_HEAL = "Light Heal";
    private static final String EFFECT_LIGHT_HEAL_DESCRIPTION =
        "Regain a small amount of HP once after using the perk";

    static final String EFFECT_LIGHT_DMG_REDUCTION = "Light-Damage Reduction";
    private static final String EFFECT_LIGHT_DMG_REDUCTION_DESCRIPTION = "Gain a slight damage reduction for the remainder of the Match";

    static final String EFFECT_SINGULAR_ENERGY_GAIN = "Gain Energy";
    private static final String EFFECT_SINGULAR_ENERGY_GAIN_DESCRIPTION = "Gain a good amount of Energy once";

    static final String EFFECT_HEAL_ON_DMG = "Heal on Damage";
    private static final String EFFECT_HEAL_ON_DMG_DESCRIPTION = "Gain a little health every time you take damage";

    static final String EFFECT_BURN_ON_DMG = "Burn On Damage";
    private static final String EFFECT_BURN_ON_DMG_DESCRIPTION = "Burn the enemy each time you receive damage";

    static final String EFFECT_INCREASE_MAX_HEALTH = "Increase Max Health";
    private static final String EFFECT_INCREASE_MAX_HEALTH_DESCRIPTION = "Increases the maximum amount of Health a player has";

    static final String EFFECT_INCREASE_MAX_ENERGY = "Increase Max Energy";
    private static final String EFFECT_INCREASE_MAX_ENERGY_DESCRIPTION = "Increases the maximum amount of Energy a player has";

    static final String EFFECT_INCREASE_MAX_HP_ON_HIT = "Increase Max HP";
    private static final String EFFECT_INCREASE_MAX_HP_ON_HIT_DESCRIPTION = "Gain max HP when hit.";

    static final String EFFECT_HEAL_ON_ATTACK = "Increase HP when Attacking";
    private static final String EFFECT_HEAL_ON_ATTACK_DESCRIPTION = "You heal every time you attack your opponent";

    static final String EFFECT_DMG_ON_ROUND = "Damage every Round";
    private static final String EFFECT_DMG_ON_ROUND_DESCRIPTION = "Damage your opponent at the end of every Turn";


    /** Remaining turns of an effect that lasts the whole fight (see ActiveEffect). */
    private static final int WHOLE_FIGHT = -1;

    // Name, damage, energy cost, speed, effects, description, CP price (0 = not for sale).
    private static final Ability BASIC_ATTACK = new Ability(
        "Basic Attack", BalanceConfig.BASIC_ATTACK_DAMAGE, 0, BalanceConfig.BASIC_ATTACK_SPEED,
        List.of(), "A simple hit. It costs no energy, so you can always use it.", 0);

    // Name, damage, energy cost, speed, effects, description, CP price.
    private static final List<Ability> PERKS = List.of(
        new Ability("Copy & Paste", 24, 5, 7, List.of(),
            "Copy the answers from an LLM of your liking. Fast and cheap.", 25),
        new Ability("Deadline Panic", 34, 9, 8, List.of(),
            "Panic before the deadline unleashes a huge hit. Very fast, but very expensive.", 50),
        new Ability("Mensa Special", 15, 4, 3, List.of(EFFECT_MENSA_HEAL),
            "Hit slowly, then eat a hot meal to heal yourself.", 35),
        new Ability("All-Nighter", 34, 8, 4, List.of(),
            "Study through the night for a heavy hit. Strong, but slow.", 40),
        new Ability("Power Nap", 0, 4, 1, List.of(EFFECT_LIGHT_DMG_AMP, EFFECT_LIGHT_HEAL),
            "You fell asleep in the middle of the day but you feel stronger and healthier than ever", 0),
        new Ability("Cheating a Test", 14, 3, 7, List.of(EFFECT_LIGHT_HEAL),
            "You copy the answers of your opponent, bringing him in danger and benefiting you", 0),
        // no damage reduction for now: it stacked with every use, damage fell to 0 and fights never ended
        new Ability("Devour Energy Drinks", 0, 0, 5, List.of(EFFECT_SINGULAR_ENERGY_GAIN),
            "You consume a high amount of energy drinks, granting you extra energy"
            , 0),
        new Ability("Locking in", 0, 3, 10, List.of(EFFECT_HEAL_ON_DMG),
            "You lock in. Every rock that gets thrown in your way only makes you stronger", 0)
    );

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

        //+1 Energy Regen für gesamtes game
        effectSystem.getRegistry().register(new Effect(EFFECT_ENERGY_REGEN,
            EFFECT_ENERGY_REGEN_DESCRIPTION, EffectType.ENERGY_GAIN,
            EffectTiming.AFTER_TURN, WHOLE_FIGHT, BalanceConfig.ENERGY_REGEN_PER_TURN));

        //bis auf Name und Beschreibung identisch zu ENERGY_REGEN
        effectSystem.getRegistry().register(new Effect(EFFECT_SHORTCUTS,
            EFFECT_SHORTCUTS_DESCRIPTION, EffectType.ENERGY_GAIN, EffectTiming.AFTER_TURN,
            WHOLE_FIGHT, BalanceConfig.HACKER_PASSIVE_ENERGY));

        //Heilung für gesamtes game
        effectSystem.getRegistry().register(new Effect(EFFECT_CYNICISM,
            EFFECT_CYNICISM_DESCRIPTION, EffectType.HEAL, EffectTiming.AFTER_TURN,
            WHOLE_FIGHT, BalanceConfig.BITTER_ONE_PASSIVE_HEAL));

        //einmalige Mensa-Heilung
        effectSystem.getRegistry().register(new Effect(EFFECT_MENSA_HEAL,
            EFFECT_MENSA_HEAL_DESCRIPTION, EffectType.HEAL, EffectTiming.AFTER_ABILITY, 1,
            BalanceConfig.MENSA_SPECIAL_HEAL));

        //einmalig Heal um 10
        effectSystem.getRegistry().register(new Effect(EFFECT_LIGHT_HEAL, EFFECT_LIGHT_HEAL_DESCRIPTION,
            EffectType.HEAL, EffectTiming.AFTER_ABILITY, 1, BalanceConfig.LIGHT_HEAL));

        //DMG für rest des Matches steigern
        effectSystem.getRegistry().register(new Effect(EFFECT_LIGHT_DMG_AMP, EFFECT_LIGHT_DMG_AMP_DESCRIPTION,
            EffectType.DMG_AMPLIFICATION, EffectTiming.AFTER_ABILITY, 1, BalanceConfig.LIGHT_DMG_AMP));

        //DMG um Faktor 0.85 für den rest des Matches senken
        effectSystem.getRegistry().register(new Effect(EFFECT_LIGHT_DMG_REDUCTION, EFFECT_LIGHT_DMG_REDUCTION_DESCRIPTION,
            EffectType.DMG_REDUCTION, EffectTiming.AFTER_ABILITY, 1, BalanceConfig.LIGHT_DMG_REDUCTION));

        //Einmalig Energie bekommen
        effectSystem.getRegistry().register(new Effect(EFFECT_SINGULAR_ENERGY_GAIN, EFFECT_SINGULAR_ENERGY_GAIN_DESCRIPTION,
            EffectType.ENERGY_GAIN, EffectTiming.AFTER_ABILITY, 1, BalanceConfig.SINGULAR_ENERGY_GAIN));

        //Heilung nach Treffern bis zum Kampfende, nicht stapelbar
        effectSystem.getRegistry().register(new Effect(EFFECT_HEAL_ON_DMG, EFFECT_HEAL_ON_DMG_DESCRIPTION,
            EffectType.HEAL, EffectTiming.AFTER_DMG_TAKEN, 1000, BalanceConfig.HEAL_ON_DMG_HEAL));

        effectSystem.getRegistry().register(new Effect(EFFECT_BURN_ON_DMG, EFFECT_BURN_ON_DMG_DESCRIPTION,
            EffectType.DMG, EffectTiming.AFTER_DMG_TAKEN, WHOLE_FIGHT, BalanceConfig.DMG_ON_DMG_RECEIVED ));

        effectSystem.getRegistry().register(new Effect(EFFECT_INCREASE_MAX_HEALTH, EFFECT_INCREASE_MAX_HEALTH_DESCRIPTION,
            EffectType.MAX_HEALTH_INCREASE, EffectTiming.BEFORE_TURN, 1, BalanceConfig.MAX_HEALTH_INCREASE_FOREVER_STUDENT));

        effectSystem.getRegistry().register(new Effect(EFFECT_INCREASE_MAX_ENERGY, EFFECT_INCREASE_MAX_ENERGY_DESCRIPTION,
            EffectType.MAX_ENERGY_INCREASE, EffectTiming.BEFORE_TURN, 1, BalanceConfig.MAX_ENERGY_INCREASE_SLEEPING_PILL));

        effectSystem.getRegistry().register(new Effect(EFFECT_INCREASE_MAX_HP_ON_HIT, EFFECT_INCREASE_MAX_HP_ON_HIT_DESCRIPTION,
            EffectType.MAX_HEALTH_INCREASE, EffectTiming.AFTER_DMG_TAKEN, WHOLE_FIGHT, BalanceConfig.MAX_HEALTH_INCREASE_SWEET_GRANDMA));

        effectSystem.getRegistry().register(new Effect(EFFECT_DMG_ON_ROUND, EFFECT_DMG_ON_ROUND_DESCRIPTION,
            EffectType.DMG, EffectTiming.AFTER_TURN, WHOLE_FIGHT, BalanceConfig.DMG_ON_ROUND_GHOST));

        effectSystem.getRegistry().register(new Effect(EFFECT_HEAL_ON_ATTACK, EFFECT_HEAL_ON_ATTACK_DESCRIPTION,
            EffectType.HEAL, EffectTiming.AFTER_ATTACK_USED, WHOLE_FIGHT, BalanceConfig.HEAL_ON_ATTACK_ALCOHOLIC));

        return effectSystem;
    }

    /** True if the character with this id exists in the game logic yet. */
    public static boolean isImplemented(int characterId) {
        return IMPLEMENTED_CHARACTERS.contains(characterId);
    }

    /** The fixed template of a character. Starting stats include permanent HP and energy bonuses. */
    public static Character character(int characterId) {
        return switch (characterId) {
            case HACKER -> new Character("The Hacker", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case ESOTERIC -> new Character("The Esoteric", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case BITTER_ONE -> new Character("The Bitter One", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case ALCOHOLIC -> new Character("The Alcoholic", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case GHOST -> new Character("The Ghost", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case SLEEPING_PILL -> new Character("The Sleeping Pill", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY + (int) BalanceConfig.MAX_ENERGY_INCREASE_SLEEPING_PILL, BASIC_ATTACK);
            case SWEET_GRANDMA -> new Character("The Sweet Grandma", BalanceConfig.MAX_HP,
                BalanceConfig.MAX_ENERGY, BASIC_ATTACK);
            case FOREVER_STUDENT -> new Character("The Forever Student", BalanceConfig.MAX_HP + (int) BalanceConfig.MAX_HEALTH_INCREASE_FOREVER_STUDENT,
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
        for(String s: passiveOf(characterId)){
            instance.putActiveEffect(new ActiveEffect(s, WHOLE_FIGHT));
        }
        return instance;
    }

    /** The passive effects of a character with name, description and value, e.g. for the client. */
    public static List<Effect> passiveEffects(int characterId) {
        return lookUp(passiveOf(characterId));
    }

    /** The effects an ability triggers, with name, description and value, e.g. for the client. */
    public static List<Effect> effectsOf(Ability ability) {
        return lookUp(ability.effects());
    }

    private static List<Effect> lookUp(List<String> effectNames) {
        EffectRegistry registry = createEffectSystem().getRegistry();
        List<Effect> effects = new ArrayList<>();
        for (String name : effectNames) {
            Effect effect = registry.getEffect(name);
            if (effect == null) {
                throw new IllegalStateException("Effect is not registered: " + name);
            }
            effects.add(effect);
        }
        return effects;
    }

    /** The name of the passive effect of a character. Every new character gets its own case. */
    private static List<String> passiveOf(int characterId) {
        return switch (characterId) {
            case HACKER -> List.of(EFFECT_SHORTCUTS);
            case ESOTERIC -> List.of(EFFECT_BURN_ON_DMG);
            case BITTER_ONE -> List.of(EFFECT_CYNICISM);
            case ALCOHOLIC -> List.of(EFFECT_HEAL_ON_ATTACK);
            case GHOST -> List.of(EFFECT_DMG_ON_ROUND);
            case SLEEPING_PILL ->  List.of(EFFECT_INCREASE_MAX_ENERGY);
            case SWEET_GRANDMA -> List.of(EFFECT_INCREASE_MAX_HP_ON_HIT);
            case FOREVER_STUDENT -> List.of(EFFECT_INCREASE_MAX_HEALTH);
            default -> throw new IllegalArgumentException(
                "Character is not implemented yet: " + characterId);
        };
    }
}
