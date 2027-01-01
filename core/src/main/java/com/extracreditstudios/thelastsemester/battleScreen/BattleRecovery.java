package com.extracreditstudios.thelastsemester.battleScreen;

import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.BracketInfo;
import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import java.util.function.Consumer;

// One initial connection attempt per screen. Retry opens a fresh screen so
// responses from the previous attempt cannot affect the new one.
final class BattleRecovery {
    private static final long CONNECTION_NANOS = 15_000_000_000L;
    private static final long ROUND_NANOS = (BalanceConfig.FIGHT_MILLIS + BalanceConfig.SHOP_MILLIS
        + BalanceConfig.ANIMATION_TO_SHOP_MILLIS + BalanceConfig.ANIMATION_TO_FIGHT_MILLIS) * 1_000_000L;

    private final long started;
    private final Consumer<Runnable> quit;
    private final Runnable home;
    private boolean betweenRounds;
    private boolean checking;
    private boolean timedOut;
    private boolean leaving;

    BattleRecovery(long started, Consumer<Runnable> quit, Runnable home) {
        this.started = started;
        this.quit = quit;
        this.home = home;
    }

    boolean active() {
        return !timedOut && !leaving;
    }

    boolean leaving() {
        return leaving;
    }

    boolean canPoll() {
        return active() && !checking;
    }

    boolean betweenRounds() {
        return betweenRounds;
    }

    void previousMatchSeen() {
        betweenRounds = true;
    }

    boolean timeout(long now) {
        long limit = CONNECTION_NANOS + (betweenRounds ? ROUND_NANOS : 0);
        if (active() && now - started >= limit) timedOut = true;
        return timedOut;
    }

    void checkBracket() {
        checking = true;
    }

    void finishBracketCheck() {
        checking = false;
    }

    void bracketReceived(BracketInfo info, String me) {
        if (!active() || !checking) return;
        checking = false;
        if (me == null || me.isBlank() || info.rounds().isEmpty()
            || info.currentRound() != info.rounds().size()) return;

        var round = info.rounds().get(info.currentRound() - 1);
        for (var match : round) {
            if (!me.equalsIgnoreCase(match.playerA()) && !me.equalsIgnoreCase(match.playerB())) continue;
            if ("FINISHED".equals(match.status())) {
                if (me.equalsIgnoreCase(match.winner())) {
                    previousMatchSeen();
                } else if (match.winner() != null && !match.winner().isBlank()
                    && (match.winner().equalsIgnoreCase(match.playerA())
                        || match.winner().equalsIgnoreCase(match.playerB()))) {
                    leave();
                }
            }
            return;
        }
        // An empty or partially populated round is not proof of elimination.
        if (!round.isEmpty() && round.stream().allMatch(m ->
            !m.playerA().isBlank() && !m.playerB().isBlank())) leave();
    }

    void retry(Runnable restart) {
        if (!timedOut || leaving) return;
        leaving = true;
        restart.run();
    }

    void lobbyGone() {
        if (!active()) return;
        // Quit targets the current lobby, which may have changed since the GET.
        leaving = true;
        home.run();
    }

    void leave() {
        if (leaving) return;
        leaving = true;
        quit.accept(home);
    }
}
