package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BalanceSimulationTest {
    private static final int PAIRS = 100;
    private final Map<String, Results> characters = new LinkedHashMap<>();
    private final Map<String, Results> perks = new LinkedHashMap<>();

    private static class Results {
        int games;
        int wins;

        void record(boolean won) {
            games++;
            if (won) {
                wins++;
            }
        }

        double percent() {
            return 100.0 * wins / games;
        }
    }

    @Test
    void compareAllMatchups() {
        List<Integer> ids = GameContent.IMPLEMENTED_CHARACTERS;
        Random deals = new Random(42);
        for (int count = 1; count <= 3; count++) {
            int games = 0;
            int turns = 0;
            int capped = 0;
            for (int a : ids) {
                for (int b : ids) {
                    if (a >= b) {
                        continue;
                    }
                    for (int i = 0; i < PAIRS; i++) {
                        List<Ability> left = draw(deals, count);
                        List<Ability> right = draw(deals, count);
                        long seed = deals.nextLong();
                        // Swap characters across the same perk sets and initiative rolls.
                        for (int side = 0; side < 2; side++) {
                            TournamentParticipation first = fighter(side == 0 ? a : b, left);
                            TournamentParticipation second = fighter(side == 0 ? b : a, right);
                            Match match = new Match(first, second, null);
                            int length = play(match, new Random(seed));
                            games++;
                            turns += length;
                            if (match.getStatus() != MatchStatus.FINISHED) {
                                capped++;
                                continue;
                            }
                            record(first, left, match.getWinner() == first);
                            record(second, right, match.getWinner() == second);
                        }
                    }
                }
            }
            System.out.printf(Locale.ROOT, "%d perks: %d fights, %.2f turns, %d capped%n",
                count, games, (double) turns / games, capped);
            assertEquals(0, capped, "Fights still open at the bot turn limit");
        }
        // Wide regression bounds for this bot strategy, not targets for human play.
        checkRates(characters, 43, 57);
        checkRates(perks, 37, 63);
    }

    private static List<Ability> draw(Random random, int count) {
        List<Ability> pool = new ArrayList<>(GameContent.perkPool());
        Collections.shuffle(pool, random);
        return pool.subList(0, count);
    }

    private static TournamentParticipation fighter(int id, List<Ability> loadout) {
        CharacterInstance instance = GameContent.newCharacterInstance(id);
        loadout.forEach(instance::addPerk);
        return new TournamentParticipation(instance, new Player(null, GameContent.character(id).name()));
    }

    private static int play(Match match, Random random) {
        TournamentParticipation a = match.getParticipantA();
        TournamentParticipation b = match.getParticipantB();
        CharacterInstance left = a.getCharacterInstance();
        CharacterInstance right = b.getCharacterInstance();
        int turns = 0;
        while (match.getStatus() == MatchStatus.IN_PROGRESS && turns < BalanceConfig.BOT_MATCH_MAX_TURNS) {
            assertTrue(match.submitAbility(a, BotChoice.pick(left, right, random)));
            assertTrue(match.submitAbility(b, BotChoice.pick(right, left, random)));
            match.resolveTurn(++turns * Match.TURN_DURATION_MILLIS, random);
        }
        return turns;
    }

    private void record(TournamentParticipation player, List<Ability> loadout, boolean won) {
        characters.computeIfAbsent(player.getPlayer().getUsername(), key -> new Results()).record(won);
        for (Ability perk : loadout) {
            perks.computeIfAbsent(perk.name(), key -> new Results()).record(won);
        }
    }

    private static void checkRates(Map<String, Results> results, int min, int max) {
        results.forEach((name, result) -> {
            System.out.printf(Locale.ROOT, "%s %.2f%%%n", name, result.percent());
            assertTrue(result.percent() >= min && result.percent() <= max,
                () -> name + " win rate: " + result.percent());
        });
    }
}
