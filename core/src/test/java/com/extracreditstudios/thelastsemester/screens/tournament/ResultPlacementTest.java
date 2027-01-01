package com.extracreditstudios.thelastsemester.screens.tournament;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResultPlacementTest {
    @Test
    void latestResultIsAnchoredToTheCurrentBracket() {
        assertArrayEquals(new int[]{-1, -1, 0}, ResultScreen.placeHpAtRound(new int[]{0}, 2));
        assertArrayEquals(new int[]{-1, 45, -1}, ResultScreen.placeHpAtRound(new int[]{45}, 4));
        assertArrayEquals(new int[]{-1, 45, 0}, ResultScreen.placeHpAtRound(new int[]{45, 0}, 2));
        assertArrayEquals(new int[]{60, 45, 0}, ResultScreen.placeHpAtRound(new int[]{60, 45, 0}, 2));
        assertArrayEquals(new int[]{60, -1, -1}, ResultScreen.placeHpAtRound(new int[]{60}, 8));
        assertArrayEquals(new int[]{21, -1, -1}, ResultScreen.placeHpAtRound(new int[]{60, 45, 0, 21}, 8));
    }
}
