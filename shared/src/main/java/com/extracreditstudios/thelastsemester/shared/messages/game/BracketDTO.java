package com.extracreditstudios.thelastsemester.shared.messages.game;

import java.util.List;

public record BracketDTO(int currentRound, List<List<BracketMatchDTO>> rounds) {
    public BracketDTO {
        rounds = rounds.stream().map(List::copyOf).toList();
    }
}
