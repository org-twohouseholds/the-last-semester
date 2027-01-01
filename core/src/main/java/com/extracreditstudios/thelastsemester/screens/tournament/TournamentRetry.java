package com.extracreditstudios.thelastsemester.screens.tournament;

/** One window per continuous outage, including time spent waiting for HTTP responses. */
public final class TournamentRetry {
    private static final long WINDOW_NANOS = 30_000_000_000L;
    private Long firstFailure;

    public boolean canRetry(long now) {
        if (firstFailure == null) firstFailure = now;
        return now - firstFailure < WINDOW_NANOS;
    }

    public void reset() {
        firstFailure = null;
    }
}
