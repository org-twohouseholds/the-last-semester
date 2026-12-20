package com.extracreditstudios.thelastsemester.screens.character;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectTiming;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;
import org.junit.jupiter.api.Test;

class EffectTextTest {

    private static Effect effect(EffectType type, EffectTiming timing, double value) {
        return new Effect("name", "description", type, timing, -1, value);
    }

    @Test
    void passivesShowTheirValueAndWhenTheyTrigger() {
        assertEquals("+1 energy every turn",
            EffectText.value(GameContent.passiveEffects(GameContent.HACKER).get(0)));
        assertEquals("+4 HP every turn",
            EffectText.value(GameContent.passiveEffects(GameContent.BITTER_ONE).get(0)));
        assertEquals("5 damage to the opponent when you are hit",
            EffectText.value(GameContent.passiveEffects(GameContent.ESOTERIC).get(0)));
        assertEquals("+6 HP per attack",
            EffectText.value(GameContent.passiveEffects(GameContent.ALCOHOLIC).get(0)));
    }

    @Test
    void multipliersAreShownAsPercent() {
        assertEquals("+20% damage for the rest of the fight",
            EffectText.value(effect(EffectType.DMG_AMPLIFICATION, EffectTiming.AFTER_ABILITY, 1.2)));
        assertEquals("-15% damage taken for the rest of the fight",
            EffectText.value(effect(EffectType.DMG_REDUCTION, EffectTiming.AFTER_ABILITY, 0.85)));
    }

    @Test
    void oneTimeEffectsOfAttacksHaveNoTrigger() {
        assertEquals("+5 energy",
            EffectText.value(effect(EffectType.ENERGY_GAIN, EffectTiming.AFTER_ABILITY, 5)));
    }
}
