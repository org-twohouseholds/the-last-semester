package com.extracreditstudios.thelastsemester.shared.messages.game;

import com.extracreditstudios.thelastsemester.shared.model.GamePhase;

public record GameStateDTO(
    String tournamentId,
    GamePhase phase,
    long stateVersion,
    Long deadlineMillis,
    LobbyDTO lobby,
    MatchDTO fight
) {
}