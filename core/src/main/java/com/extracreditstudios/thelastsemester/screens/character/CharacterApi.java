package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

import java.util.function.Consumer;

public final class CharacterApi {

    private static final CharacterSync SYNC = new CharacterSync(CharacterApi::send);

    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String SELECT_URL = BASE_URL + "/character/select";
    private static final int TIMEOUT_MS = 10000;

    public enum SaveResult { SAVED, LOGIN_REQUIRED, UPDATE_REQUIRED, FAILED }

    static SaveResult fromStatus(int code) {
        return switch (code) {
            case 204 -> SaveResult.SAVED;
            case 401 -> SaveResult.LOGIN_REQUIRED;
            case 426 -> SaveResult.UPDATE_REQUIRED;
            default -> SaveResult.FAILED;
        };
    }

    private CharacterApi() {

    }

    public static void select(GameCharacter character, Runnable whenDone) {
        Session.setSelectedCharacterId(character.index);

        SYNC.save(null);
        // Return to Home immediately. Lobby entry waits for the server acknowledgement.
        if (whenDone != null) Gdx.app.postRunnable(whenDone);
    }

    public static void beforeJoin(Consumer<SaveResult> result) {
        SYNC.save(result);
    }

    private static void send(String token, int index, Consumer<SaveResult> result) {
        GameCharacter character = GameCharacter.ALL.get(index);
        // Server zählt die Charaktere anders als GameCharacter -> ID aus GameContent nehmen
        int serverId = character.contentId();
        String jsonBody = "{\"character_id\":" + serverId + "}";
        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(SELECT_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .content(jsonBody)
            .timeout(TIMEOUT_MS)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                Gdx.app.postRunnable(() -> result.accept(fromStatus(code)));
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("CharacterApi", "Select character request failed", t);
                Gdx.app.postRunnable(() -> result.accept(SaveResult.FAILED));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> result.accept(SaveResult.FAILED));
            }
        });
    }
}
