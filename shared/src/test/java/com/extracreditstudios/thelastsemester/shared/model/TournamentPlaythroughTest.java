package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.BracketDTO;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Exercises the real lobby loop with a virtual clock, without HTTP or waiting. */
class TournamentPlaythroughTest {
    private long now = 1_000_000L;

    @Test
    void eightPlayersPlayQuarterfinalsSemifinalsAndFinalAndThenTheLobbyExpires() {
        Lobby lobby = fullLobby();
        Tournament tournament = lobby.getTournament();
        BracketDTO initialBracket = lobby.toLobbyDto().bracket();
        assertEquals(1, initialBracket.currentRound());
        assertEquals(1, initialBracket.rounds().size());

        Set<TournamentParticipation> firstRoundPlayers = new HashSet<>();
        for (Match match : tournament.getCurrentBracket()) {
            assertTrue(firstRoundPlayers.add(match.getParticipantA()));
            assertTrue(firstRoundPlayers.add(match.getParticipantB()));
        }
        assertEquals(new HashSet<>(tournament.getParticipants()), firstRoundPlayers);

        Set<String> matchIds = new HashSet<>();
        for (int round = 1; round <= 3; round++) {
            assertEquals(round, tournament.getCurrentRound());
            assertEquals(GamePhase.SHOP, lobby.getPhase());
            chooseOffers(lobby);
            List<Match> matches = List.copyOf(tournament.getCurrentBracket());
            assertEquals(8 >> round, matches.size());
            for (Match match : matches) {
                assertTrue(matchIds.add(match.getMatchId()));
                assertEquals(now + Match.TURN_DURATION_MILLIS, match.getTurnDeadlineMillis().longValue());
            }

            playBasicAttacksUntilRoundEnds(lobby);
            assertEquals(8 - (8 >> round), tournament.getParticipants().stream()
                .filter(TournamentParticipation::isEliminated).count());

            if (round < 3) {
                List<Match> next = tournament.getCurrentBracket();
                for (int i = 0; i < next.size(); i++) {
                    // Winners keep their bracket positions and their acquired abilities.
                    assertSame(matches.get(2 * i).determineWinner(), next.get(i).getParticipantA());
                    assertSame(matches.get(2 * i + 1).determineWinner(), next.get(i).getParticipantB());
                }
                for (Match match : next) {
                    for (TournamentParticipation participant : List.of(match.getParticipantA(), match.getParticipantB())) {
                        CharacterInstance character = participant.getCharacterInstance();
                        assertEquals(character.getMaxHP(), character.getCurrentHP());
                        assertEquals(character.getMaxEnergy(), character.getCurrentEnergy());
                        assertEquals(round + 1, character.getAbilities().size());
                    }
                }
                for (TournamentParticipation participant : tournament.getParticipants()) {
                    if (participant.isEliminated()) {
                        assertTrue(lobby.getShopState(participant.getPlayer()).offers().isEmpty());
                    }
                }
            }
        }

        assertEquals(7, matchIds.size());
        assertFinishedBracket(lobby);
        // An earlier polling snapshot does not change when later rounds are added.
        assertEquals(1, initialBracket.rounds().size());
        assertFalse(lobby.isFinished());
        long cleanupDeadline = lobby.getDeadlineMillis();
        lobby.tick(cleanupDeadline - 1);
        assertFalse(lobby.isFinished());
        lobby.tick(cleanupDeadline);
        assertTrue(lobby.isFinished());
    }

    @Test
    void onePlayerAndSevenActiveBotsCompleteTheTournamentWithoutClientActions() {
        Lobby lobby = new Lobby("BOTS", 60000L, false, 8);
        addPlayer(lobby, "Human");
        now = lobby.getDeadlineMillis();
        lobby.tick(now);

        assertEquals(8, lobby.getPlayerList().size());
        assertEquals(7, lobby.getPlayerList().stream().filter(Player::isBot).count());
        assertEquals(8, lobby.getPlayerList().stream().map(Player::getUsername).distinct().count());
        assertEquals(GamePhase.SHOP, lobby.getPhase());
        for (TournamentParticipation participant : lobby.getTournament().getParticipants()) {
            if (participant.getPlayer().isBot()) {
                assertNotNull(participant.getSelectedOfferIndex());
                assertEquals(2, participant.getCharacterInstance().getAbilities().size());
            }
        }

        now = lobby.getDeadlineMillis();
        lobby.tick(now);
        assertEquals(GamePhase.FIGHT, lobby.getPhase());
        List<Match> botMatches = lobby.getTournament().getCurrentBracket().stream()
            .filter(match -> match.getParticipantA().getPlayer().isBot()
                && match.getParticipantB().getPlayer().isBot())
            .toList();
        assertEquals(3, botMatches.size());
        lobby.tick(++now);
        for (Match match : botMatches) {
            assertTrue(match.getTurnNumber() > 1 || match.getStatus() == MatchStatus.FINISHED);
        }

        // Advance time instead of sleeping; an AFK human also gets fallback actions.
        for (int tick = 0; tick < 600 && lobby.getPhase() != GamePhase.FINISHED; tick++) {
            now += 1000L;
            lobby.tick(now);
        }
        assertFinishedBracket(lobby);
    }

    @Test
    void fightTimeoutsAdvanceEveryRoundEvenWhenAllPlayersAreAfk() {
        Lobby lobby = fullLobby();
        for (int round = 1; round <= 3; round++) {
            assertEquals(GamePhase.SHOP, lobby.getPhase());
            now = lobby.getDeadlineMillis();
            lobby.tick(now);
            assertEquals(GamePhase.FIGHT, lobby.getPhase());
            List<Match> matches = List.copyOf(lobby.getTournament().getCurrentBracket());

            now = lobby.getDeadlineMillis();
            lobby.tick(now);
            for (Match match : matches) {
                assertEquals(MatchStatus.FINISHED, match.getStatus());
                assertNotNull(match.determineWinner());
            }
        }
        assertFinishedBracket(lobby);
    }

    @Test
    void aForfeitWinnerAdvancesAndTheOpponentGetsNoFurtherOffers() {
        Lobby lobby = fullLobby();
        chooseOffers(lobby);
        Match forfeited = lobby.getTournament().getCurrentBracket().get(0);
        TournamentParticipation winner = forfeited.getParticipantA();
        TournamentParticipation loser = forfeited.getParticipantB();
        forfeited.determineAutoWinner(winner);

        playBasicAttacksUntilRoundEnds(lobby);

        assertEquals(GamePhase.SHOP, lobby.getPhase());
        assertSame(winner, lobby.getTournament().getCurrentBracket().get(0).getParticipantA());
        assertTrue(loser.isEliminated());
        assertTrue(lobby.getShopState(loser.getPlayer()).offers().isEmpty());
        assertEquals(winner.getPlayer().getUsername(),
            lobby.toLobbyDto().bracket().rounds().get(0).get(0).winnerName());
    }

    @Test
    void advancingAnUnfinishedRoundOrTheFinalIsRejectedWithoutChangingTheBracket() {
        Lobby lobby = fullLobby();
        Tournament tournament = lobby.getTournament();
        BracketDTO initial = tournament.getBracketDTO();
        assertThrows(IllegalStateException.class, () -> tournament.advanceRound(now));
        assertEquals(initial, tournament.getBracketDTO());

        Match firstMatch = tournament.getCurrentBracket().get(0);
        TournamentParticipation firstWinner = firstMatch.getParticipantA();
        firstMatch.determineAutoWinner(firstWinner);
        firstWinner.getCharacterInstance().takeDamage(10);
        int hpBefore = firstWinner.getCharacterInstance().getCurrentHP();
        BracketDTO partiallyFinished = tournament.getBracketDTO();
        assertThrows(IllegalStateException.class, () -> tournament.advanceRound(now));
        assertEquals(partiallyFinished, tournament.getBracketDTO());
        assertEquals(hpBefore, firstWinner.getCharacterInstance().getCurrentHP());

        // Finish matches explicitly to isolate round-management rules from combat.
        for (int round = 1; round <= 3; round++) {
            for (Match match : tournament.getCurrentBracket()) {
                match.determineAutoWinner(match.getParticipantA());
            }
            if (round < 3) {
                tournament.advanceRound(now);
            }
        }
        BracketDTO finalBracket = tournament.getBracketDTO();
        assertThrows(IllegalStateException.class, () -> tournament.advanceRound(now));
        assertEquals(finalBracket, tournament.getBracketDTO());
    }

    @Test
    void unsupportedLobbySizesAndAddingANinthPlayerAreRejected() {
        for (int size : List.of(0, 1, 3, 5, 16)) {
            assertThrows(IllegalArgumentException.class, () -> new Lobby("INVALID", 60000L, false, size));
        }
        Lobby lobby = fullLobby();
        assertThrows(IllegalArgumentException.class, () -> addPlayer(lobby, "Ninth"));
        assertEquals(8, lobby.getPlayerList().size());
    }

    private Lobby fullLobby() {
        Lobby lobby = new Lobby("EIGHT", 60000L, false, 8);
        for (int i = 0; i < 8; i++) {
            addPlayer(lobby, "Player " + i);
        }
        lobby.tick(now);
        assertEquals(GamePhase.SHOP, lobby.getPhase());
        return lobby;
    }

    private void addPlayer(Lobby lobby, String name) {
        Player player = new Player(null, name);
        player.setLobby(lobby);
        player.setCharacterInstance(GameContent.newCharacterInstance(GameContent.HACKER));
        lobby.addPlayer(player);
    }

    private void chooseOffers(Lobby lobby) {
        for (TournamentParticipation participant : lobby.getTournament().getParticipants()) {
            if (!participant.isEliminated() && !participant.getShopOffers().isEmpty()) {
                assertTrue(lobby.selectShopAbility(participant.getPlayer(),
                    participant.getShopStateVersion(), 0, now));
            }
        }
        lobby.tick(++now);
        assertEquals(GamePhase.FIGHT, lobby.getPhase());
    }

    private void playBasicAttacksUntilRoundEnds(Lobby lobby) {
        for (int turn = 0; turn < 50 && lobby.getPhase() == GamePhase.FIGHT; turn++) {
            for (Match match : lobby.getTournament().getCurrentBracket()) {
                if (match.getStatus() == MatchStatus.IN_PROGRESS) {
                    assertTrue(match.submitAbility(match.getParticipantA(), GameContent.basicAttack()));
                    assertTrue(match.submitAbility(match.getParticipantB(), GameContent.basicAttack()));
                }
            }
            lobby.tick(++now);
        }
        assertTrue(lobby.getPhase() != GamePhase.FIGHT, "Round did not end after 50 turns");
    }

    private void assertFinishedBracket(Lobby lobby) {
        assertEquals(GamePhase.FINISHED, lobby.getPhase());
        assertEquals(TournamentStatus.FINISHED, lobby.getTournament().getStatus());
        BracketDTO bracket = lobby.toLobbyDto().bracket();
        assertEquals(3, bracket.currentRound());
        assertEquals(List.of(4, 2, 1), bracket.rounds().stream().map(List::size).toList());
        assertTrue(bracket.rounds().stream().flatMap(List::stream)
            .allMatch(match -> match.status() == MatchStatus.FINISHED && match.winnerName() != null));
        List<TournamentParticipation> remaining = lobby.getTournament().getParticipants().stream()
            .filter(participant -> !participant.isEliminated()).toList();
        assertEquals(1, remaining.size());
        assertEquals(remaining.get(0).getPlayer().getUsername(), bracket.rounds().get(2).get(0).winnerName());
    }
}
