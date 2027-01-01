package com.extracreditstudios.thelastsemester.shared.messages.game;

import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;

/** Data for a combat animation; filling these events is a separate task. */
public record TurnEventDTO(int sequence, EffectType type, String actorId, String targetId,
                           String abilityName, double amount, int targetHpAfter, int targetEnergyAfter) {
}
