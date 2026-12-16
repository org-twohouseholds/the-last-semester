package com.extracreditstudios.thelastsemester.shared.model.effectsystem;

import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Match;

public record Effect(String name, String description, EffectType type, EffectTiming timing, int turnDuration,
                     double value) {

    public void apply(CharacterInstance source, CharacterInstance target) {
        if (source.isDefeated() || target.isDefeated()) {
            return;
        }
        switch (type) {
            case HEAL:
                source.flatHeal((int) this.value);
                break;
            case ENERGY_GAIN:
                source.flatEnergyGain((int) this.value);
                break;
            case DMG:
                target.takeDamage(Match.calculateDamage(source, target, this.value), source);
                break;
            case MAX_HEALTH_INCREASE: {
                source.setMaxHP((int) this.value);
                source.flatHeal((int) this.value);
            }
            break;

            case MAX_ENERGY_INCREASE: {
                source.setMaxEnergy((int) this.value);
                source.flatEnergyGain((int) this.value);
            }
            break;

            //BOTH DMG AMPLIFICATION AS WELL AS DMG REDUCTION ARE MULTIPLIED --> PROBABLY NEEDS SOME SORT OF BALANCING
            case DMG_AMPLIFICATION:
                source.setDmgAmplification((source.getDmgAmplification() * this.value));
                break;
            case DMG_REDUCTION:
                source.setDmgReduction((source.getDmgReduction() * this.value));
                break;
        }
    }
}
