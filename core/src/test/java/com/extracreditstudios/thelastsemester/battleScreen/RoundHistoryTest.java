package com.extracreditstudios.thelastsemester.battleScreen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoundHistoryTest {
    @Test
    void newLobbyResetsHistoryBeforeTheBattleLookup() {
        BattleEnding.setLobby("old");
        BattleEnding.recordRound("q", 80);
        BattleEnding.recordRound("s", 50);
        BattleEnding.recordRound("f", 0);
        BattleEnding.setLobby("new");
        assertArrayEquals(new int[]{70}, BattleEnding.recordRound("new-q", 70));
        BattleEnding.setLobby("new");
        assertArrayEquals(new int[]{70}, BattleEnding.recordRound("new-q", 70));
        assertArrayEquals(new int[]{70, 0}, BattleEnding.recordRound("new-s", 0));
    }

    @Test
    void fourthMatchWithoutAnyLobbyUpdateIsSafe() {
        BattleEnding.setLobby(null);
        BattleEnding.recordRound("q", 80);
        BattleEnding.recordRound("s", 50);
        BattleEnding.recordRound("f", 0);
        assertArrayEquals(new int[]{25}, BattleEnding.recordRound("next", 25));
    }
}
