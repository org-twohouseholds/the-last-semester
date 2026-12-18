package com.extracreditstudios.thelastsemester.screens.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Net;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LobbyPollerTest {

    private final List<LobbyPoller.Snapshot> updates = new ArrayList<>();
    private final List<String> events = new ArrayList<>();
    private final LobbyPoller poller = new LobbyPoller(snapshot -> {
        updates.add(snapshot);
        events.add("update");
    }, () -> events.add("start"), code -> events.add("error " + code));

    private boolean respond(int status, String body) {
        return poller.handleResponse(status, body, 0L);
    }

    @AfterEach
    void tearDown() {
        Session.end();
    }

    @Test
    void mapsPlayersAndMarksCurrentUserButNotBots() {
        Session.start("token", "alice");
        assertTrue(respond(200, """
            {
              "stateVersion": 3,
              "phase": "LOBBY",
              "deadlineMillis": 1700000000000,
              "maxPlayers": 2,
              "players": [
                {"username": "Alice", "characterName": "The Alcoholic", "bot": false},
                {"username": "Bob", "characterName": "the hacker ", "bot": false},
                {"username": "Carol", "characterName": "Unknown"},
                {"username": "Alice", "characterName": null, "bot": true}
              ]
            }"""));

        LobbyPoller.Snapshot s = updates.get(0);
        assertEquals(1700000000000L, s.deadlineMillis());
        assertEquals(2, s.maxPlayers());
        List<LobbyPlayer> p = s.players();
        assertEquals(4, p.size());
        assertTrue(p.get(0).isMe);
        assertEquals("The Alcoholic", p.get(0).character().displayName);
        assertFalse(p.get(1).isMe);
        assertEquals("The Hacker", p.get(1).character().displayName);
        assertEquals(LobbyPoller.DEFAULT_CHARACTER_ID, p.get(2).characterId);
        assertFalse(p.get(3).isMe);
        assertEquals(LobbyPoller.DEFAULT_CHARACTER_ID, p.get(3).characterId);
    }

    @Test
    void mapsEveryCharacterByDisplayName() {
        for (GameCharacter c : GameCharacter.ALL) {
            assertEquals(c.index + 1, LobbyPoller.characterId(c.displayName));
        }
    }

    @Test
    void countdownUsesServerTimeAndElapsedTimeSinceReceipt() {
        assertTrue(poller.handleResponse(200, """
            {"serverTimeMillis":1700000000000,"deadlineMillis":1700000003500}
            """, 50_000));

        assertEquals(4, poller.secondsRemaining(50_000));
        assertEquals(3, poller.secondsRemaining(50_500));
        assertEquals(1, poller.secondsRemaining(53_499));
        assertEquals(0, poller.secondsRemaining(53_500));
        assertEquals(0, poller.secondsRemaining(60_000));
        assertEquals(List.of("update"), events);
    }

    @Test
    void unchangedVersionResyncsCountdownWithoutRedrawingPlayers() {
        assertTrue(poller.handleResponse(200, """
            {"stateVersion":7,"serverTimeMillis":1000,"deadlineMillis":11000}
            """, 500));
        assertEquals(10, poller.secondsRemaining(500));

        assertTrue(poller.handleResponse(200, """
            {"stateVersion":7,"serverTimeMillis":4000,"deadlineMillis":11000}
            """, 1_500));
        assertEquals(7, poller.secondsRemaining(1_500));
        assertTrue(poller.handleResponse(204, "", 2_500));
        assertEquals(6, poller.secondsRemaining(2_500));
        assertEquals(List.of("update"), events);
    }

    @Test
    void hidesCountdownWithoutTimingDataAndClampsExpiredDeadlines() {
        assertTrue(respond(200, "{\"serverTimeMillis\":2000,\"deadlineMillis\":1000}"));
        assertEquals(0, poller.secondsRemaining(0));
        assertTrue(respond(200, "{\"deadlineMillis\":1700000003500}"));
        assertEquals(-1, poller.secondsRemaining(0));
        assertTrue(respond(200, "{\"serverTimeMillis\":2000,\"deadlineMillis\":null}"));
        assertEquals(-1, poller.secondsRemaining(0));
    }

    @Test
    void deduplicatesVersionsAndStartsGameAfterFinalRoster() {
        String v0 = "{\"stateVersion\":0,\"phase\":\"LOBBY\",\"players\":[{\"username\":\"Alice\"}]}";
        String v1 = "{\"stateVersion\":1,\"phase\":\"LOBBY\",\"players\":[{\"username\":\"Alice\"},{\"username\":\"Bob\"}]}";
        String shopSameVersion = "{\"stateVersion\":1,\"phase\":\"shop\",\"players\":[{\"username\":\"Alice\"},{\"username\":\"Bot 1\",\"bot\":true}]}";

        assertTrue(respond(200, v0));
        assertTrue(respond(200, v0));
        assertTrue(respond(204, ""));
        assertTrue(respond(200, v1));
        assertEquals(List.of("update", "update"), events);
        assertNull(updates.get(1).deadlineMillis());
        assertEquals(LobbyClassroom.SLOTS, updates.get(1).maxPlayers());

        assertFalse(respond(200, shopSameVersion));
        assertEquals(List.of("update", "update", "update", "start"), events);
        assertEquals("Bot 1", updates.get(2).players().get(1).name);
    }

    @Test
    void finishedPhaseAlsoStartsGame() {
        assertFalse(respond(200, "{\"phase\":\"FINISHED\",\"players\":[]}"));
        assertEquals(List.of("update", "start"), events);
    }

    @Test
    void retriesOnBadAnswersAndStopsOnAuthLobbyOrVersionErrors() {
        for (String body : new String[] {"", "null", "{invalid", "[1,2,3]", null}) {
            assertTrue(respond(200, body), String.valueOf(body));
        }
        assertTrue(respond(500, "<html>Bad Gateway</html>"));
        assertTrue(events.isEmpty());

        // falsche Typen dürfen nicht abstürzen: Zahl fehlt dann einfach
        assertTrue(respond(200,
            "{\"stateVersion\":\"x\",\"deadlineMillis\":{},\"maxPlayers\":\"8\",\"players\":42}"));
        LobbyPoller.Snapshot s = updates.get(0);
        assertNull(s.deadlineMillis());
        assertEquals(LobbyClassroom.SLOTS, s.maxPlayers());
        assertTrue(s.players().isEmpty());

        assertFalse(respond(401, null));
        assertFalse(respond(409, ""));
        assertFalse(respond(426, ""));
        assertEquals(List.of("update", "error 401", "error 409", "error 426"), events);
    }

    @Test
    void doesNotStartWithoutToken() {
        poller.start();
        assertFalse(poller.isRunning());
    }

    @Test
    void buildsAuthorizedGetRequest() {
        Net.HttpRequest request = LobbyPoller.buildRequest("secret-token");

        assertEquals(Net.HttpMethods.GET, request.getMethod());
        assertEquals(LobbyPoller.POLL_URL, request.getUrl());
        assertEquals(Protocol.VERSION, request.getHeaders().get("protocol-version"));
        assertEquals("Bearer secret-token", request.getHeaders().get("Authorization"));
        assertEquals(LobbyPoller.TIMEOUT_MILLIS, request.getTimeOut());
    }
}
