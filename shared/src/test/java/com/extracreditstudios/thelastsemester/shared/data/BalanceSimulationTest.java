package com.extracreditstudios.thelastsemester.shared.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;
import com.extracreditstudios.thelastsemester.shared.model.Player;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * Plays many fights between The Hacker and The Bitter One with random perks and checks that the
 * start values are in a sensible range. Both sides choose a random valid action, like the bots of
 * the PID. The random generator has a fixed seed, so the numbers are the same on every run.
 *
 * <p>The limits are guard rails for the start values, not a proof of balance: real players choose
 * better than random bots. Every pairing is played in both positions, because at equal speed
 * combatant A currently goes first.
 */
class BalanceSimulationTest {

    private static final long SEED = 42;
    private static final int FIGHTS_PER_STAGE = 6000;
    private static final int TURN_LIMIT = 100;

    /** Result of one simulated fight. */
    private record FightResult(int turns, boolean hackerWon, boolean bitterWon,
                               List<Ability> hackerPerks, List<Ability> bitterPerks) {
    }

    /** Collected numbers of one stage (a stage is the number of perks each character owns). */
    private static final class Stage {
        private int hackerWins;
        private int unfinished;
        private long totalTurns;
        private final Map<String, int[]> perkWinsAndGames = new LinkedHashMap<>();
    }

    private static FightResult fight(Random random, boolean hackerIsA, int perkCount,
                                     EffectSystem effectSystem) {
        CharacterInstance hackerInstance = GameContent.newCharacterInstance(GameContent.HACKER);
        CharacterInstance bitterInstance = GameContent.newCharacterInstance(GameContent.BITTER_ONE);
        List<Ability> hackerPerks = equipRandomPerks(random, hackerInstance, perkCount);
        List<Ability> bitterPerks = equipRandomPerks(random, bitterInstance, perkCount);
        TournamentParticipation hacker =
            new TournamentParticipation(hackerInstance, new Player(null, "Hacker"));
        TournamentParticipation bitter =
            new TournamentParticipation(bitterInstance, new Player(null, "Bitter"));

        Match match = hackerIsA
            ? new Match(hacker, bitter, null)
            : new Match(bitter, hacker, null);

        int turns = 0;
        while (match.getStatus() == MatchStatus.IN_PROGRESS && turns < TURN_LIMIT) {
            match.submitAbility(hacker, randomValidAction(random, hackerInstance, hackerPerks));
            match.submitAbility(bitter, randomValidAction(random, bitterInstance, bitterPerks));
            match.resolveTurn(System.currentTimeMillis());
            turns++;
        }
        boolean finished = match.getStatus() == MatchStatus.FINISHED;
        boolean hackerWon = finished && match.determineWinner() == hacker;
        boolean bitterWon = finished && match.determineWinner() == bitter;
        return new FightResult(turns, hackerWon, bitterWon, hackerPerks, bitterPerks);
    }

    private static List<Ability> equipRandomPerks(Random random, CharacterInstance instance,
                                                  int perkCount) {
        List<Ability> pool = new ArrayList<>(GameContent.perkPool());
        Collections.shuffle(pool, random);
        List<Ability> chosen = new ArrayList<>(pool.subList(0, perkCount));
        for (Ability perk : chosen) {
            instance.addPerk(perk);
        }
        return chosen;
    }

    private static Ability randomValidAction(Random random, CharacterInstance instance,
                                             List<Ability> perks) {
        List<Ability> usable = new ArrayList<>();
        usable.add(GameContent.basicAttack());
        for (Ability perk : perks) {
            if (instance.canUse(perk)) {
                usable.add(perk);
            }
        }
        return usable.get(random.nextInt(usable.size()));
    }

    private static Stage simulate(int perkCount) {
        Random random = new Random(SEED + perkCount);
        EffectSystem effectSystem = GameContent.createEffectSystem();
        Stage stage = new Stage();
        for (Ability perk : GameContent.perkPool()) {
            stage.perkWinsAndGames.put(perk.name(), new int[2]);
        }
        for (int i = 0; i < FIGHTS_PER_STAGE; i++) {
            FightResult result = fight(random, i % 2 == 0, perkCount, effectSystem);
            stage.totalTurns += result.turns();
            if (result.hackerWon()) {
                stage.hackerWins++;
            } else if (!result.bitterWon()) {
                stage.unfinished++;
            }
            count(stage, result.hackerPerks(), result.hackerWon());
            count(stage, result.bitterPerks(), result.bitterWon());
        }
        return stage;
    }

    private static void count(Stage stage, List<Ability> perks, boolean won) {
        for (Ability perk : perks) {
            int[] winsAndGames = stage.perkWinsAndGames.get(perk.name());
            winsAndGames[1]++;
            if (won) {
                winsAndGames[0]++;
            }
        }
    }

    private static double perkWinRate(Stage stage, String perkName) {
        int[] winsAndGames = stage.perkWinsAndGames.get(perkName);
        return (double) winsAndGames[0] / winsAndGames[1];
    }

    @Disabled("Balancing for the 8 characters and new perks is still open")
    @Test
    void theStartValuesStayInASensibleRange() {
        // A stage is the number of perks each character owns: 1 before the first fight (the free
        // perk), 2 after the first shop, 3 after the second shop.
        List<Stage> stages = new ArrayList<>();
        for (int perkCount = 1; perkCount <= 3; perkCount++) {
            Stage stage = simulate(perkCount);
            stages.add(stage);
            double hackerRate = (double) stage.hackerWins / FIGHTS_PER_STAGE;
            double averageTurns = (double) stage.totalTurns / FIGHTS_PER_STAGE;

            StringBuilder report = new StringBuilder(String.format(
                "%nBALANCE %d perk(s) each: Hacker wins %.1f%%, avg %.1f turns, unfinished %d",
                perkCount, hackerRate * 100, averageTurns, stage.unfinished));
            for (String perkName : stage.perkWinsAndGames.keySet()) {
                report.append(String.format("%n  %-15s fighters with it win %.1f%%",
                    perkName, perkWinRate(stage, perkName) * 100));
            }
            System.out.println(report);
        }

        for (Stage stage : stages) {
            double hackerRate = (double) stage.hackerWins / FIGHTS_PER_STAGE;
            double averageTurns = (double) stage.totalTurns / FIGHTS_PER_STAGE;
            assertEquals(0, stage.unfinished, "every fight must end");
            assertTrue(hackerRate > 0.40 && hackerRate < 0.60, "character balance " + hackerRate);
            assertTrue(averageTurns > 5 && averageTurns < 10, "fight length " + averageTurns);
            for (String perkName : stage.perkWinsAndGames.keySet()) {
                double rate = perkWinRate(stage, perkName);
                assertTrue(rate > 0.40 && rate < 0.60, perkName + " " + rate);
            }
        }
    }
}
