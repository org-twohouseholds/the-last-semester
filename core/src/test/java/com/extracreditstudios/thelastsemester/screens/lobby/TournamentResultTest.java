package com.extracreditstudios.thelastsemester.screens.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import com.badlogic.gdx.utils.JsonReader;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;

class TournamentResultTest {
    @Test
    void onlyTheConfirmedChampionSeesTheTrophy() {
        var reader = new JsonReader();
        String finalLobby = """
            {"phase":"FINISHED","bracket":{"rounds":[[
              {"playerAName":"Alex","playerBName":"Pat","status":"FINISHED","winnerName":"Pat"}
            ]]}}
            """;
        assertEquals(WON, LobbyApi.tournamentResult(reader.parse(finalLobby), "Pat"));
        assertEquals(LOST, LobbyApi.tournamentResult(reader.parse(finalLobby), "Alex"));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResult(reader.parse(finalLobby), null));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResult(reader.parse("{phase:FINISHED}"), "Pat"));
        assertEquals(RUNNING, LobbyApi.tournamentResult(reader.parse("{phase:FIGHT}"), "Pat"));
    }

    @Test
    void expiredMembershipIsDistinctFromTemporaryOrInvalidResponses() {
        assertEquals(EXPIRED, LobbyApi.tournamentResponse(409, "", "Pat"));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(503, "{phase:FIGHT}", "Pat"));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{", "Pat"));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{}", "Pat"));
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{phase:LOBBY}", "Pat"));
        assertEquals(RUNNING, LobbyApi.tournamentResponse(200, "{phase:ANIMATION}", "Pat"));
        assertEquals(RUNNING, LobbyApi.tournamentResponse(200, "{phase:SHOP}", "Pat"));
    }

    @Test
    void invalidWinnerIsNeitherAVictoryNorAnElimination() {
        String body = """
            {"phase":"FINISHED","bracket":{"rounds":[[
              {"playerAName":"Alex","playerBName":"Pat","status":"FINISHED","winnerName":"Someone else"}
            ]]}}
            """;
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, body, "Pat"));
    }
}
