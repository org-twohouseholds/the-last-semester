package com.extracreditstudios.thelastsemester.screens.settings;

import org.junit.jupiter.api.Test;

import static com.extracreditstudios.thelastsemester.screens.settings.ChangePasswordScreen.validatePasswords;
import static org.junit.jupiter.api.Assertions.*;

class ChangePasswordValidationTest {
    @Test
    void identifiesTheInvalidField() {
        String valid = "a".repeat(15);
        String longest = "b".repeat(128);
        for (int length : new int[]{0, 14, 129}) {
            String invalid = "z".repeat(length);
            assertEquals("Old password must be 15-128 characters.", validatePasswords(invalid, valid, valid));
            assertEquals("New password must be 15-128 characters.", validatePasswords(valid, invalid, invalid));
        }
        assertEquals("New passwords do not match.", validatePasswords(valid, longest, valid));
        assertNull(validatePasswords(valid, longest, longest));
        assertNull(validatePasswords(longest, valid, valid));
    }
}
