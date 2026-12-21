package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * How a bot picks its ability. Simple rules, not a perfect player: most turns it plays sensibly,
 * the rest of the time it picks at random, so it can be beaten and feels like a person.
 */
public final class BotChoice {

    private BotChoice() {
    }

    public static Ability pick(CharacterInstance self, CharacterInstance opponent) {
        List<Ability> usable = self.getAbilities().stream().filter(self::canUse).toList();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        if (random.nextDouble() >= BalanceConfig.BOT_SENSIBLE_CHANCE) {
            return usable.get(random.nextInt(usable.size()));
        }

        // 1. Can it finish the opponent now? Take the hit that does it.
        Ability strongest = usable.stream()
            .max(Comparator.comparingInt(a -> damage(self, opponent, a)))
            .orElseThrow();
        if (damage(self, opponent, strongest) >= opponent.getCurrentHP()) {
            return strongest;
        }

        // 2. Low on HP? Heal if it can.
        boolean lowHp = self.getCurrentHP() * 100 < self.getMaxHP() * BalanceConfig.BOT_LOW_HP_PERCENT;
        if (lowHp) {
            for (Ability ability : usable) {
                if (heals(ability)) {
                    return ability;
                }
            }
        }

        // 3. Otherwise the strongest hit it can pay for.
        return strongest;
    }

    private static int damage(CharacterInstance self, CharacterInstance opponent, Ability ability) {
        return Match.calculateDamage(self, opponent, ability.baseDamage());
    }

    private static boolean heals(Ability ability) {
        for (String name : ability.effects()) {
            Effect effect = Lobby.effectSystem.getRegistry().getEffect(name);
            if (effect != null && effect.type() == EffectType.HEAL) {
                return true;
            }
        }
        return false;
    }
}
