package com.extracreditstudios.thelastsemester.shared.data;

/**
 * Balancing numbers of the first game version that apply to every character, plus the values of
 * the passive and perk effects and the lengths of the timers. Damage, energy cost and speed of
 * each perk are in the perk table of GameContent.
 *
 * <p>These are start values from the Game Logic team, not final rules. Everything is balanced
 * for {@value #MAX_HP} life points, so damage and healing can be read as percent of the HP. If
 * the HP change, all damage and healing values must change by the same factor. The perk names
 * and CP prices come from the UI prototype (ShopScreen). The values were tuned with
 * BalanceSimulationTest until fights were neither endless nor over after a few turns and no
 * character or perk was clearly better.
 */
public final class BalanceConfig {

    /** Life points of every character. */
    public static final int MAX_HP = 100;

    /** Size of the energy bar of every character (combat rules: bar of 5 to 10). */
    public static final int MAX_ENERGY = 10;

    /** Energy every character regains at the end of each turn (combat rules: 1 to 2). */
    public static final int ENERGY_REGEN_PER_TURN = 1;

    /** The basic attack is the same for every character and costs no energy. */
    public static final int BASIC_ATTACK_DAMAGE = 15;

    /** Speed of the basic attack. */
    public static final int BASIC_ATTACK_SPEED = 5;

    /** Passive of The Hacker: extra energy at the end of each turn (on top of the regeneration). */
    public static final int HACKER_PASSIVE_ENERGY = 1;

    /** Passive of The Bitter One: HP regained at the end of each turn. */
    public static final int BITTER_ONE_PASSIVE_HEAL = 4;

    /** Perk Mensa Special: HP regained once when the perk is used. */
    public static final int MENSA_SPECIAL_HEAL = 22;

    public static final double LIGHT_HEAL = 10;

    public static final double LIGHT_DMG_AMP = 1.2;

    public static final double LIGHT_DMG_REDUCTION = 0.85;

    public static final double SINGULAR_ENERGY_GAIN = 5;

    public static final double HEAL_ON_DMG_HEAL= 5;

    public static final double DMG_ON_DMG_RECEIVED = 5;

    public static final double MAX_HEALTH_INCREASE_FOREVER_STUDENT = 20;

    public static final double MAX_ENERGY_INCREASE_SLEEPING_PILL = 4;

    public static final double MAX_HEALTH_INCREASE_SWEET_GRANDMA = 1;

    public static final double DMG_ON_ROUND_GHOST = 4;

    public static final double HEAL_ON_ATTACK_ALCOHOLIC = 6;

    /** Time to see the full lobby after bots join, allowing for one-second client polls. */
    public static final long LOBBY_BOT_PREVIEW_MILLIS = 3000L;

    /** Length of the shop phase in milliseconds. */
    public static final long SHOP_MILLIS = 15000L;

    /** Length of the fight phase in milliseconds. */
    public static final long FIGHT_MILLIS = 150000L;

    /** Wait after the last fight of a round, so every client can see how its own fight ended. */
    public static final long ROUND_END_PAUSE_MILLIS = 4500L;

    /** Time to display the finished tournament before removing its lobby. */
    public static final long TOURNAMENT_FINISHED_MILLIS = 60000L;

    /** Most turns of a fight between two bots. Then the bot with more HP wins. */
    public static final int BOT_MATCH_MAX_TURNS = 100;

    /** Share of turns in which a bot plays sensibly; in the other turns it picks at random. */
    public static final double BOT_SENSIBLE_CHANCE = 0.7;

    /** Below this share of its max HP (in percent) a bot heals, if it can. */
    public static final int BOT_LOW_HP_PERCENT = 35;

    /** A bot against a human waits a random time in this range before it chooses, like a person thinking. */
    public static final long BOT_THINK_MIN_MILLIS = 2000L;
    public static final long BOT_THINK_MAX_MILLIS = 7000L;

    /** Length of one turn in milliseconds. */
    public static final long TURN_MILLIS = 12000L;

    /** Length of animation on switching to the shop in milliseconds*/
    public static final long ANIMATION_TO_SHOP_MILLIS = 4500L;

    /** Length of animation on switching to the fight in milliseconds*/
    public static final long ANIMATION_TO_FIGHT_MILLIS = 9500L;

    private BalanceConfig() {
    }
}
