package com.extracreditstudios.thelastsemester.shared.messages.game;

/** A deferred heal activates with HEAL amount zero. Later HP changes carry the effect name. */
public record TurnEventDTO(int sequence, EventType type, String actorId, String targetId,
                           String abilityName, int amount, int targetHpAfter, int targetEnergyAfter) {
    // Keep the existing event types and JSON shape for clients using protocol 1.0.0.
    public static final String PASSIVE_PREFIX = "Passive: ";
}
