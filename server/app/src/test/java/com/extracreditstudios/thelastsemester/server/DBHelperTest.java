package com.extracreditstudios.thelastsemester.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientException;
import java.util.concurrent.atomic.AtomicInteger;

import com.extracreditstudios.thelastsemester.server.db.DBHelper;
import org.junit.jupiter.api.Test;

class DBHelperTest {

    @Test
    void successOnFirstAttemptRunsOnce() throws SQLException {
        AtomicInteger attempts = new AtomicInteger();

        String result = DBHelper.runWithRetry(() -> {
            attempts.incrementAndGet();
            return "ok";
        });

        assertEquals("ok", result);
        assertEquals(1, attempts.get());
    }

    @Test
    void transientFailuresAreRetriedWithBackoff() throws SQLException {
        AtomicInteger attempts = new AtomicInteger();
        long start = System.nanoTime();

        String result = DBHelper.runWithRetry(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new SQLTransientException("temporary");
            }
            return "ok";
        });

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertEquals("ok", result);
        assertEquals(3, attempts.get());
        assertTrue(elapsedMs >= 550, "expected backoff, took " + elapsedMs + " ms");
    }

    @Test
    void recoverableFailureIsRetried() throws SQLException {
        AtomicInteger attempts = new AtomicInteger();

        String result = DBHelper.runWithRetry(() -> {
            if (attempts.incrementAndGet() == 1) {
                throw new SQLRecoverableException("connection lost");
            }
            return "ok";
        });

        assertEquals("ok", result);
        assertEquals(2, attempts.get());
    }

    @Test
    void givesUpAfterThreeAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        SQLTransientException failure = new SQLTransientException("still down");

        SQLException thrown = assertThrows(SQLException.class, () -> DBHelper.runWithRetry(() -> {
            attempts.incrementAndGet();
            throw failure;
        }));

        assertSame(failure, thrown);
        assertEquals(3, attempts.get());
    }

    @Test
    void otherSqlExceptionsAreNotRetried() {
        AtomicInteger attempts = new AtomicInteger();
        SQLException failure = new SQLException("syntax error");

        SQLException thrown = assertThrows(SQLException.class, () -> DBHelper.runWithRetry(() -> {
            attempts.incrementAndGet();
            throw failure;
        }));

        assertSame(failure, thrown);
        assertEquals(1, attempts.get());
    }

    @Test
    void interruptStopsRetryingAndKeepsInterruptFlag() {
        AtomicInteger attempts = new AtomicInteger();
        SQLTransientException failure = new SQLTransientException("temporary");

        try {
            SQLException thrown = assertThrows(SQLException.class, () -> DBHelper.runWithRetry(() -> {
                attempts.incrementAndGet();
                Thread.currentThread().interrupt();
                throw failure;
            }));

            assertSame(failure, thrown);
            assertEquals(1, attempts.get());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted(); // clear the flag for later tests
        }
    }
}
