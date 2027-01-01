package com.extracreditstudios.thelastsemester.screens;

import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ShopClockTest {
    @Test
    void remainingTimeUsesOnlyTheServerClockAndLocalElapsedTime() {
        for (long offset : new long[]{-20_000, 20_000}) {
            long server = 100_000 + offset;
            var shop = ShopApi.parseShop("{serverTimeMillis:" + server
                + ",deadlineMillis:" + (server + 15_000) + ",offers:[]}");
            assertEquals(15_000_000_042L, ShopScreen.localDeadline(shop, 42L, 100_000L).longValue());
        }
        var expired = ShopApi.parseShop("{serverTimeMillis:200,deadlineMillis:100,offers:[]}");
        assertEquals(42L, ShopScreen.localDeadline(expired, 42L, 100_000L).longValue());
    }

    @Test
    void legacyDeadlineUsesOnlyTheTimeRemainingAtReceipt() {
        var shop = ShopApi.parseShop("{deadlineMillis:115000,offers:[]}");
        assertEquals(2_500_000_042L, ShopScreen.localDeadline(shop, 42L, 112_500L).longValue());
        assertEquals(42L, ShopScreen.localDeadline(shop, 42L, 115_000L).longValue());
        assertEquals(42L, ShopScreen.localDeadline(shop, 42L, 115_001L).longValue());
        assertNull(ShopScreen.localDeadline(ShopApi.parseShop("{offers:[]}"), 42L, 112_500L));
    }

    @Test
    void sleepCountsEvenWhenTheResponseWaitsForTheRenderThread() {
        var elapsed = new AtomicLong(42L);
        var game = new TheLastSemesterGame(elapsed::get);
        long received = game.elapsedNanos();
        elapsed.addAndGet(14_500_000_000L);
        for (String timing : new String[]{"serverTimeMillis:100000,", ""}) {
            var shop = ShopApi.parseShop("{" + timing + "deadlineMillis:115000,offers:[]}");
            long deadline = ShopScreen.localDeadline(shop, received, 100_000L);
            assertEquals(0.5f, ShopScreen.secondsRemaining(deadline, game.elapsedNanos()));
        }
        elapsed.addAndGet(1_000_000_000L);
        var shop = ShopApi.parseShop("{serverTimeMillis:100000,deadlineMillis:115000,offers:[]}");
        long deadline = ShopScreen.localDeadline(shop, received, 0L);
        float remaining = ShopScreen.secondsRemaining(deadline, game.elapsedNanos());
        assertEquals(0f, remaining);
        assertFalse(ShopScreen.inAutoPickWindow(remaining));
    }

    @Test
    void autoPickRunsOnlyInTheLastSecondBeforeExpiry() {
        assertFalse(ShopScreen.inAutoPickWindow(1.001f));
        assertTrue(ShopScreen.inAutoPickWindow(1f));
        assertTrue(ShopScreen.inAutoPickWindow(0.001f));
        assertFalse(ShopScreen.inAutoPickWindow(0f));
        assertFalse(ShopScreen.inAutoPickWindow(-0.001f));
    }
}
