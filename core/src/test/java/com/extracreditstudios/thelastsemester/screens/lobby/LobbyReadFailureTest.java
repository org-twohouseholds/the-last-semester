package com.extracreditstudios.thelastsemester.screens.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LobbyReadFailureTest {
    @Test
    void onlyConflictConfirmsMissingMembership() {
        List<String> events = new ArrayList<>();
        LobbyApi.LobbyReadListener listener = new LobbyApi.LobbyReadListener() {
            @Override
            public void failed(String message) {
                events.add(message);
            }

            @Override
            public void noLobby(String message) {
                events.add("gone");
            }
        };
        LobbyApi.reportLobbyReadFailure(listener, 503, "unavailable");
        LobbyApi.reportLobbyReadFailure(listener, 401, "unauthorized");
        LobbyApi.reportLobbyReadFailure(listener, 409, "conflict");
        assertEquals(List.of("unavailable", "unauthorized", "gone"), events);
    }

    @Test
    void existingListenersStillReceiveConflictAsFailure() {
        List<String> failures = new ArrayList<>();
        LobbyApi.reportLobbyReadFailure(failures::add, 409, "conflict");
        assertEquals(List.of("conflict"), failures);
    }
}
