package com.extracreditstudios.thelastsemester.shared.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Names for bots, so in the lobby and the bracket they look like real players. */
public final class BotNames {

    // Same rules as a username: 3 to 20 letters, digits or "_".
    private static final List<String> NAMES = List.of(
        "lena_k", "maxi03", "jonas_b", "sophie_w", "leon2004", "mia_s", "emma_hd", "paul_m",
        "hannah_r", "luca_01", "marie_t", "noah_b", "lea_sch", "ben_w", "clara_m", "elias_k",
        "anna_lu", "felix_h", "laura_p", "nico_r", "julia_s", "tom_ks", "sara_m", "david_r",
        "nina_k", "moritz_f", "lisa_b", "jan_ol", "amelie_k", "kevin_m", "sina_r", "jakob_t"
    );

    private BotNames() {
    }

    /** A random name that is not in {@code taken} (case does not matter). */
    public static String pick(Collection<String> taken) {
        List<String> free = new ArrayList<>();
        for (String name : NAMES) {
            if (!containsIgnoreCase(taken, name)) {
                free.add(name);
            }
        }
        if (free.isEmpty()) {
            // only possible with far more players than a lobby has
            return "player_" + ThreadLocalRandom.current().nextInt(1000, 10000);
        }
        return free.get(ThreadLocalRandom.current().nextInt(free.size()));
    }

    private static boolean containsIgnoreCase(Collection<String> names, String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String n : names) {
            if (n != null && n.toLowerCase(Locale.ROOT).equals(lower)) {
                return true;
            }
        }
        return false;
    }
}
