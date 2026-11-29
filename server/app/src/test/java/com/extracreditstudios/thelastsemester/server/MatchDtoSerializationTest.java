package com.extracreditstudios.thelastsemester.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.Character;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.Player;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests the polling payload without requiring a running server or database. */
class MatchDtoSerializationTest {
    @Test
    void pollingJsonContainsOwnAbilityDetailsAndTheForfeitWinnerButNoOpponentSelection() throws Exception {
        Ability basic = new Ability("Basic", 10, 0, 5, List.of(), "Basic description", 0);
        Ability own = new Ability("Own Perk", 20, 5, 9, List.of(), "Own description", 7);
        Ability secret = new Ability("Opponent Secret", 15, 3, 8, List.of(), "Secret description", 4);
        TournamentParticipation alice = new TournamentParticipation(
            new CharacterInstance(new Character("A", 100, 50, basic)), new Player("Alice"));
        TournamentParticipation bob = new TournamentParticipation(
            new CharacterInstance(new Character("B", 100, 50, basic)), new Player("Bob"));
        alice.getCharacter().addPerk(own);
        bob.getCharacter().addPerk(secret);
        Match match = new Match(alice, bob, new EffectSystem());
        assertTrue(match.submitAbility(alice, own));
        assertTrue(match.submitAbility(bob, secret));

        ObjectMapper json = new ObjectMapper();
        MatchDTO selected = match.getState(alice);
        String encoded = json.writeValueAsString(selected);
        assertEquals(selected, json.readValue(encoded, MatchDTO.class));
        var tree = json.readTree(encoded);
        assertEquals("Own description", tree.get("mySubmittedAbility").get("description").asText());
        assertEquals(7, tree.get("myAbilities").get(1).get("cpCost").asInt());
        assertTrue(tree.get("opponentHasSubmitted").asBoolean());
        assertFalse(encoded.contains("Opponent Secret"));
        assertFalse(encoded.contains("Secret description"));
        assertFalse(encoded.contains("pendingActions"));

        match.determineAutoWinner(bob);
        MatchDTO finished = match.getState(alice);
        String finishedJson = json.writeValueAsString(finished);
        assertEquals(finished, json.readValue(finishedJson, MatchDTO.class));
        var result = json.readTree(finishedJson);
        assertEquals("FINISHED", result.get("status").asText());
        assertEquals(result.get("opponent").get("combatantId").asText(), result.get("winnerId").asText());
        assertTrue(result.get("mySubmittedAbility").isNull());
        assertTrue(result.get("turnDeadlineMillis").isNull());
        assertTrue(result.get("matchDeadlineMillis").isNull());
        assertTrue(result.get("lastTurnEvents").isEmpty());
    }
}
