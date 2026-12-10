package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;

public final class CharacterApi {

    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String SELECT_URL = BASE_URL + "/character/select";
    private static final String PROTOCOL_VERSION = "1.0.0";
    private static final int TIMEOUT_MS = 10000;

    private static final int STATUS_OK = 204;

    private CharacterApi() {

    }

    public static void select(GameCharacter character, Runnable whenDone) {
        Session.setSelectedCharacterId(character.index);

        String token = Session.getToken();
        if (token == null) {
            Gdx.app.log("CharacterApi",
                "Not logged in, saved character locally: " + character.index);
            finish(whenDone);
            return;
        }
        Session.markCharacterSynced();

        // Server zählt die Charaktere anders als GameCharacter -> IDs aus GameContent nehmen
        int serverId = switch (character.displayName) {
            case "The Hacker" -> GameContent.HACKER;
            case "The Bitter One" -> GameContent.BITTER_ONE;
            case "The Esoteric" -> GameContent.ESOTERIC;
            default -> GameContent.ALCOHOLIC;
        };
        String jsonBody = "{\"character_id\":" + serverId + "}";
        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(SELECT_URL)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .content(jsonBody)
            .timeout(TIMEOUT_MS)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                if (code == STATUS_OK) {
                    Gdx.app.log("CharacterApi",
                        "Selected " + character.displayName + " (server id " + serverId + ") on server (204)");
                } else {
                    Gdx.app.error("CharacterApi",
                        "Select character " + character.index + " failed with status: " + code);
                }
                finish(whenDone);
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("CharacterApi", "Select character request failed", t);
                finish(whenDone);
            }

            @Override
            public void cancelled() {
                finish(whenDone);
            }
        });
    }

    private static void finish(Runnable whenDone) {
        if (whenDone != null) {
            Gdx.app.postRunnable(whenDone);
        }
    }
}
