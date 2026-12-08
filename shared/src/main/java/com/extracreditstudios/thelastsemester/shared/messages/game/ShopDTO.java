package com.extracreditstudios.thelastsemester.shared.messages.game;

import java.util.List;

public record ShopDTO(
    String lobbyId,
    long stateVersion,
    Long deadlineMillis,
    List<AbilityDTO> offers,
    Integer selectedOfferIndex
) {
    public ShopDTO {
        offers = List.copyOf(offers);
    }
}
    

