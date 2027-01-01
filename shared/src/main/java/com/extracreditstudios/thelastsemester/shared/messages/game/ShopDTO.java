package com.extracreditstudios.thelastsemester.shared.messages.game;

import java.util.List;

public record ShopDTO(
    String lobbyId,
    long stateVersion,
    Long deadlineMillis,
    List<AbilityDTO> offers,
    Integer selectedOfferIndex,
    Long serverTimeMillis
) {
    public ShopDTO(String lobbyId, long stateVersion, Long deadlineMillis,
                   List<AbilityDTO> offers, Integer selectedOfferIndex) {
        this(lobbyId, stateVersion, deadlineMillis, offers, selectedOfferIndex, null);
    }

    public ShopDTO {
        offers = List.copyOf(offers);
    }
}
    

