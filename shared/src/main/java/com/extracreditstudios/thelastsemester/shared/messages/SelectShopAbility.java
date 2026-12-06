package com.extracreditstudios.thelastsemester.shared.messages;

/** Selects an offer from the participant's current shop. */
public final class SelectShopAbility {

    private SelectShopAbility() {
    }

    public record Request(
        String lobbyId,
        long stateVersion,
        int offerIndex
    ) {
    }
}