package com.extracreditstudios.thelastsemester.screens.character;

import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;

// Kurzer Text mit dem Wert eines Effekts für die Info-Screens, z.B. "+1 energy every turn".
// Die Werte kommen aus GameContent/BalanceConfig, damit der Text beim Balancing stimmt.
public final class EffectText {

    private EffectText() {
    }

    public static String value(Effect effect) {
        String when = when(effect);
        return when.isEmpty() ? amount(effect) : amount(effect) + " " + when;
    }

    private static String amount(Effect effect) {
        long value = Math.round(effect.value());
        return switch (effect.type()) {
            case HEAL -> "+" + value + " HP";
            case ENERGY_GAIN -> "+" + value + " energy";
            case DMG -> value + " damage to the opponent";
            case SELF_DMG -> value + " damage to yourself";
            case MAX_HEALTH_INCREASE -> "+" + value + " max HP";
            case MAX_ENERGY_INCREASE -> "+" + value + " max energy";
            case DMG_AMPLIFICATION -> "+" + percent(effect.value() - 1) + " damage";
            case DMG_REDUCTION -> "-" + percent(1 - effect.value()) + " damage taken";
        };
    }

    private static String percent(double share) {
        return Math.round(share * 100) + "%";
    }

    // Passive laufen den ganzen Kampf, Effekte von Attacken greifen einmal nach dem Einsatz.
    // Schaden-Boni und -Reduktion von Attacken halten aber bis Kampfende und stapeln sich.
    // BEFORE_TURN löst die Kampflogik nie aus, der Bonus steckt im Startwert (GameContent.character).
    private static String when(Effect effect) {
        return switch (effect.timing()) {
            case BEFORE_TURN -> "";
            case AFTER_TURN -> "every turn";
            case AFTER_ATTACK_USED -> "per attack";
            case AFTER_ATTACK_RECEIVED, AFTER_DMG_TAKEN -> "when you are hit";
            case AFTER_DMG_DELT -> "when you deal damage";
            case BEFORE_ABILITY, AFTER_ABILITY -> isMultiplier(effect) ? "for the rest of the fight" : "";
        };
    }

    private static boolean isMultiplier(Effect effect) {
        return switch (effect.type()) {
            case DMG_AMPLIFICATION, DMG_REDUCTION -> true;
            default -> false;
        };
    }
}
