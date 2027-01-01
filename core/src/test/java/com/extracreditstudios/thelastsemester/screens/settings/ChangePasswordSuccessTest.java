package com.extracreditstudios.thelastsemester.screens.settings;

import com.extracreditstudios.thelastsemester.screens.Session;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ChangePasswordSuccessTest {
    private static final String TOKEN = "A".repeat(43) + "=";
    private static final String VALID_BODY = "{\"session_token\":\"" + TOKEN + "\"}";
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void signIn() {
        Session.start("original", "Alice");
    }

    @AfterEach
    void tearDown() {
        Session.end();
    }

    private void complete(String replacement) {
        ChangePasswordScreen.applySuccess("original", replacement,
            () -> events.add("clear"),
            () -> events.add("success"),
            () -> {
                assertFalse(Session.isLoggedIn());
                events.add("login");
            });
    }

    @Test
    void legacySuccessClearsPasswordsBeforeOpeningLogin() {
        complete(ChangePasswordScreen.readReplacement(204, () -> fail("No body on 204")));
        assertEquals(List.of("clear", "login"), events);
        assertNull(Session.getUsername());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "{}", "{\"session_token\":null}", "{\"session_token\":\"invalid\"}"})
    void unusableResponseRequiresLogin(String body) {
        complete(ChangePasswordScreen.readReplacement(200, () -> body));
        assertEquals(List.of("clear", "login"), events);
    }

    @Test
    void validReplacementKeepsUserSignedIn() {
        complete(ChangePasswordScreen.readReplacement(200, () -> VALID_BODY));
        assertEquals(List.of("clear", "success"), events);
        assertEquals(TOKEN, Session.getToken());
        assertEquals("Alice", Session.getUsername());
    }

    @Test
    void lateSuccessCannotRestoreOrReplaceAnotherSession() {
        Session.end();
        complete(TOKEN);
        complete(null);
        assertFalse(Session.isLoggedIn());

        Session.start("other", "Bob");
        complete(TOKEN);
        complete(null);
        assertEquals("other", Session.getToken());
        assertEquals("Bob", Session.getUsername());
        assertTrue(events.isEmpty());
    }
}
