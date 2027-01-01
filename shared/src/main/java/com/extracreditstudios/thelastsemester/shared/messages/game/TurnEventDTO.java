package com.extracreditstudios.thelastsemester.shared.messages.game;

/** A deferred heal activates with HEAL amount zero. Later HP changes carry the effect name. */
public record TurnEventDTO(int sequence, EventType type, String actorId, String targetId,
                           String abilityName, int amount, int targetHpAfter, int targetEnergyAfter) {
    // Protocol 2 clients display these effects without starting an attack animation.
    public static final String PASSIVE_PREFIX = "Passive: ";
}
