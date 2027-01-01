package com.extracreditstudios.thelastsemester.screens.character;

import com.extracreditstudios.thelastsemester.screens.Session;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.extracreditstudios.thelastsemester.screens.character.CharacterApi.SaveResult.*;
import static org.junit.jupiter.api.Assertions.*;

class CharacterSyncTest {
    private final List<Integer> sent = new ArrayList<>();
    private final List<Consumer<CharacterApi.SaveResult>> responses = new ArrayList<>();
    private final List<CharacterApi.SaveResult> results = new ArrayList<>();
    private final CharacterSync sync = new CharacterSync((token, index, result) -> {
        sent.add(index);
        responses.add(result);
    });

    @AfterEach
    void reset() {
        Session.end();
    }

    @Test
    void waitsForLatestChoiceAndRetriesAfterFailure() {
        Session.start("first");
        for (int id : new int[]{1, 2, 3}) {
            Session.setSelectedCharacterId(id);
            sync.save(null);
        }
        sync.save(results::add);
        assertEquals(List.of(1), sent);
        responses.get(0).accept(SAVED);
        assertEquals(List.of(1, 3), sent);
        assertTrue(results.isEmpty());
        assertFalse(Session.isCharacterSynced());
        responses.get(1).accept(FAILED);
        assertEquals(List.of(FAILED), results);
        assertFalse(Session.isCharacterSynced());

        sync.save(results::add);
        responses.get(2).accept(SAVED);
        assertTrue(Session.isCharacterSynced());
        assertEquals(List.of(FAILED, SAVED), results);
        Session.setSelectedCharacterId(4);
        assertFalse(Session.isCharacterSynced());
    }

    @Test
    void previousSessionCannotAuthorizeJoin() {
        Session.start("first");
        sync.save(results::add);
        Session.end();
        responses.get(0).accept(SAVED);
        assertEquals(List.of(LOGIN_REQUIRED), results);
        assertFalse(Session.isCharacterSynced());
    }

    @Test
    void rejectedTokenReachesWaitingJoinWithoutConfirmingSelection() {
        Session.start("first");
        sync.save(null);
        sync.save(results::add);
        responses.get(0).accept(CharacterApi.fromStatus(401));
        assertEquals(List.of(LOGIN_REQUIRED), results);
        assertFalse(Session.isCharacterSynced());
        assertEquals(FAILED, CharacterApi.fromStatus(500));
        assertEquals(SAVED, CharacterApi.fromStatus(204));
    }

    @Test
    void outdatedClientCannotConfirmTheCharacterBeforeJoining() {
        Session.start("first");
        sync.save(results::add);
        responses.get(0).accept(CharacterApi.fromStatus(426));
        assertEquals(List.of(UPDATE_REQUIRED), results);
        assertFalse(Session.isCharacterSynced());
    }

    @Test
    void switchingAccountsDoesNotSaveOrJoinForTheNewAccount() {
        Session.start("first");
        sync.save(results::add);
        Session.start("second");
        responses.get(0).accept(SAVED);
        assertEquals(1, sent.size());
        assertTrue(results.isEmpty());
        assertFalse(Session.isCharacterSynced());
    }

    @Test
    void rejectedOldTokenCannotRejectNewAccountsPendingJoin() {
        Session.start("first");
        sync.save(result -> fail("Stale callback"));
        Session.start("second");
        sync.save(results::add);
        responses.get(0).accept(LOGIN_REQUIRED);
        assertTrue(results.isEmpty());
        assertFalse(Session.isCharacterSynced());
        responses.get(1).accept(SAVED);
        assertEquals(List.of(SAVED), results);
        assertTrue(Session.isCharacterSynced());
    }
}
