package com.extracreditstudios.thelastsemester.shared.messages.game;

import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;

public record BracketMatchDTO(String playerAName, String playerBName, MatchStatus status, String winnerName,
                              String playerACharacter, String playerBCharacter) {
    public BracketMatchDTO(String playerAName, String playerBName, MatchStatus status, String winnerName) {
        this(playerAName, playerBName, status, winnerName, null, null);
    }
}
