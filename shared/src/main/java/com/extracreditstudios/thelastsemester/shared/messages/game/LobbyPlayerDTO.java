package com.extracreditstudios.thelastsemester.shared.messages.game;

/** Public player information displayed in the lobby. */
public record LobbyPlayerDTO(
    String username,
    String characterName,
    boolean bot
) {
}
