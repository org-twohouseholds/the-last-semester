package com.extracreditstudios.thelastsemester.screens.lobby;

import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.CharacterApi.SaveResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JoinLobbyScreenTest {
    @AfterEach
    void reset() {
        Session.end();
    }

    @Test
    void rejectedTokenPromptsLoginWhileOtherFailuresOfferRetry() {
        Session.start("expired");
        List<String> errors = new ArrayList<>();
        var callback = JoinLobbyScreen.afterSave(() -> true, () -> fail("Unexpected join"), errors::add);
        callback.accept(SaveResult.LOGIN_REQUIRED);
        callback.accept(SaveResult.FAILED);
        Session.end();
        callback.accept(SaveResult.LOGIN_REQUIRED);
        assertEquals(List.of("Please log in again.", "Could not save your character. Please try again.",
            "Please log in first."), errors);
    }

    @Test
    void versionMismatchPromptsAnUpdateInsteadOfJoining() {
        List<String> errors = new ArrayList<>();
        var callback = JoinLobbyScreen.afterSave(() -> true, () -> fail("Unexpected join"), errors::add);
        callback.accept(SaveResult.UPDATE_REQUIRED);
        assertEquals(List.of("Please update the game."), errors);
    }

    @Test
    void leavingScreenSuppressesBothJoinAndError() {
        var callback = JoinLobbyScreen.afterSave(() -> false, () -> fail("Unexpected join"),
            message -> fail(message));
        for (SaveResult result : SaveResult.values()) callback.accept(result);
    }
}
