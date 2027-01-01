package com.extracreditstudios.thelastsemester.screens.character;

import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.CharacterApi.SaveResult;

import java.util.function.Consumer;

/** Render-thread only. One write at a time, coalescing carousel changes to the latest choice. */
final class CharacterSync {
    interface Sender {
        void send(String token, int index, Consumer<SaveResult> result);
    }

    private final Sender sender;
    private boolean saving;
    private String queuedToken;
    private Consumer<SaveResult> waiting;
    private String waitingToken;

    CharacterSync(Sender sender) {
        this.sender = sender;
    }

    void save(Consumer<SaveResult> beforeJoin) {
        String token = Session.getToken();
        if (beforeJoin != null) {
            waiting = beforeJoin;
            waitingToken = token;
        }
        if (token == null || Session.isCharacterSynced()) {
            finish(token == null ? SaveResult.LOGIN_REQUIRED : SaveResult.SAVED);
            return;
        }
        if (saving) {
            queuedToken = token;
            return;
        }
        saving = true;
        int index = Session.getSelectedCharacterId();
        sender.send(token, index, result -> {
            saving = false;
            String currentToken = Session.getToken();
            boolean queuedForCurrent = currentToken != null && currentToken.equals(queuedToken);
            queuedToken = null;
            if (!token.equals(currentToken)) {
                // Only write for a new account if it requested a save while this one was pending.
                if (queuedForCurrent) {
                    save(null);
                } else {
                    finish(SaveResult.LOGIN_REQUIRED);
                }
                return;
            }
            if (index != Session.getSelectedCharacterId()) {
                // A stale response cannot confirm or reject a newer selection.
                save(null);
                return;
            }
            if (result == SaveResult.SAVED) Session.markCharacterSynced();
            finish(result);
        });
    }

    private void finish(SaveResult result) {
        Consumer<SaveResult> listener = waiting;
        boolean sameSession = Session.getToken() == null || Session.getToken().equals(waitingToken);
        waiting = null;
        waitingToken = null;
        if (listener != null && sameSession) listener.accept(result);
    }
}
