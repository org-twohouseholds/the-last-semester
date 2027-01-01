package com.extracreditstudios.thelastsemester.screens.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import com.badlogic.gdx.utils.JsonReader;
import static com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult.*;

class TournamentResultTest {
    private static final String SECOND_ROUND = """
        {"phase":"FIGHT","bracket":{"currentRound":2,"rounds":[
          [{"playerAName":"Alex","playerBName":"Pat","status":"FINISHED","winnerName":"Pat"}],
          [{"playerAName":"Kim","playerBName":"Jo","status":"FINISHED","winnerName":"Kim"},
           {"playerAName":"Sam","playerBName":"Pat","status":"IN_PROGRESS"}]
        ]}}
        """;

    @Test
    void resumeOnlyThePlayersOwnLiveMatchWithTheCurrentRoster() {
        var snapshot = LobbyApi.tournamentResponse(200, SECOND_ROUND, "pat");
        assertEquals(ACTIVE_FIGHT, snapshot.result());
        assertEquals(java.util.List.of("Kim", "Jo", "Sam", "Pat"), snapshot.players());
        assertEquals(ACTIVE_FIGHT, LobbyApi.tournamentResponse(200, SECOND_ROUND, "Sam").result());
        for (String user : new String[]{"Kim", "Jo", "Alex", "", null}) {
            assertEquals(RUNNING, LobbyApi.tournamentResponse(200, SECOND_ROUND, user).result());
        }
    }

    @Test
    void preparedMatchesAndStaleOrIncompleteBracketsCannotStartCombat() {
        for (String body : new String[]{
            SECOND_ROUND.replace("FIGHT", "ANIMATION"),
            SECOND_ROUND.replace("FIGHT", "SHOP"),
            SECOND_ROUND.replace("\"currentRound\":2", "\"currentRound\":1"),
            SECOND_ROUND.replace("\"Sam\"", "\"\""),
            SECOND_ROUND.replace("IN_PROGRESS", "FINISHED")
        }) {
            assertEquals(RUNNING, LobbyApi.tournamentResponse(200, body, "Pat").result());
        }
    }

    @Test
    void automaticResultChecksOnlyRetryTransportErrorsAndTemporaryStatuses() {
        for (int code : new int[]{0, 408, 500, 503, 599}) {
            assertEquals(UNREACHABLE, LobbyApi.tournamentResponse(code, SECOND_ROUND, "Pat").result());
        }
        for (int code : new int[]{401, 403, 426}) {
            assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(code, SECOND_ROUND, "Pat").result());
        }
    }

    @Test
    void onlyTheConfirmedChampionSeesTheTrophy() {
        var reader = new JsonReader();
        String finalLobby = """
            {"phase":"FINISHED","bracket":{"rounds":[[
              {"playerAName":"Alex","playerBName":"Pat","status":"FINISHED","winnerName":"Pat"}
            ]]}}
            """;
        assertEquals(WON, LobbyApi.tournamentResult(reader.parse(finalLobby), "Pat").result());
        assertEquals(LOST, LobbyApi.tournamentResult(reader.parse(finalLobby), "Alex").result());
        assertEquals(UNVERIFIED, LobbyApi.tournamentResult(reader.parse(finalLobby), null).result());
        assertEquals(UNVERIFIED, LobbyApi.tournamentResult(reader.parse("{phase:FINISHED}"), "Pat").result());
        assertEquals(RUNNING, LobbyApi.tournamentResult(reader.parse("{phase:FIGHT}"), "Pat").result());
    }

    @Test
    void expiredMembershipIsDistinctFromTemporaryOrInvalidResponses() {
        assertEquals(EXPIRED, LobbyApi.tournamentResponse(409, "", "Pat").result());
        assertEquals(UNREACHABLE, LobbyApi.tournamentResponse(503, "{phase:FIGHT}", "Pat").result());
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{", "Pat").result());
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{}", "Pat").result());
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, "{phase:LOBBY}", "Pat").result());
        assertEquals(RUNNING, LobbyApi.tournamentResponse(200, "{phase:ANIMATION}", "Pat").result());
        assertEquals(RUNNING, LobbyApi.tournamentResponse(200, "{phase:SHOP}", "Pat").result());
    }

    @Test
    void invalidWinnerIsNeitherAVictoryNorAnElimination() {
        String body = """
            {"phase":"FINISHED","bracket":{"rounds":[[
              {"playerAName":"Alex","playerBName":"Pat","status":"FINISHED","winnerName":"Someone else"}
            ]]}}
            """;
        assertEquals(UNVERIFIED, LobbyApi.tournamentResponse(200, body, "Pat").result());
    }
}
