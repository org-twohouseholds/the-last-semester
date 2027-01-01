package com.extracreditstudios.thelastsemester.screens.settings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegisterTokenTest {
    @Test
    void acceptsServerTokenAndRejectsMissingOrMalformedResponses() {
        String token = "A".repeat(43) + "=";
        assertEquals(token, RegisterScreen.readSessionToken("{\"session_token\":\"" + token + "\"}"));
        for (String body : new String[]{"", "{}", "{", "{\"session_token\":null}",
                "{\"session_token\":\"\"}", "{\"session_token\":\"invalid\"}"}) {
            assertNull(RegisterScreen.readSessionToken(body));
        }
    }
}
