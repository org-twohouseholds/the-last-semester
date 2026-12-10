package com.extracreditstudios.thelastsemester.shared.messages.game;

import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;
import java.util.List;

/**
 * Fight information from one player's perspective, following the UML.
 * Only that player's selected ability is included; the opponent has a readiness flag.
 * Deadlines are nullable Unix epoch milliseconds when no timer has been set.
 * winnerId is the winning Player UUID as a string (including a win by forfeit),
 * or null while the match is running. lastTurnEvents is empty until event generation is added.
 */
public record MatchDTO(String matchId, long stateVersion, MatchStatus status, int turnNumber,
                       long serverTimeMillis, Long turnDeadlineMillis, Long matchDeadlineMillis,
                       CombatantDTO self, CombatantDTO opponent, String characterNameSelf, String characterNameOpponent, List<AbilityDTO> myAbilities,
                       AbilityDTO mySubmittedAbility, boolean opponentHasSubmitted,
                       List<TurnEventDTO> lastTurnEvents, String winnerId) {
    public MatchDTO {
        myAbilities = List.copyOf(myAbilities);
        lastTurnEvents = List.copyOf(lastTurnEvents);
    }
}
