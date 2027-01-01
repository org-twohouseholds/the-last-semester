package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

public final class Logout {


    private static final String LOGOUT_URL = "https://the-last-semester.twohouseholds.com/api/auth/logout";

    private static final String TOKEN_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Bearer ";

    // ====================================================================================

    private Logout() {

    }

    public static void run(Runnable whenDone) {
        String token = Session.getToken();

        if (token == null) {
            finish(whenDone);
            return;
        }

        // Anfrage zusammenbauen
        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(LOGOUT_URL)
            .header("protocol-version", Protocol.VERSION)
            .header(TOKEN_HEADER, TOKEN_PREFIX + token)
            .timeout(10000) // nach 10 Sekunden aufgeben
            .build();

        // Abschicken
        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                // Nur den Code loggen, nie den Token
                Gdx.app.log("Logout", "Antwort-Code: " + response.getStatus().getStatusCode());
                finish(whenDone);
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("Logout", "Server nicht erreichbar, melde trotzdem lokal ab", t);
                finish(whenDone);
            }

            @Override
            public void cancelled() {
                finish(whenDone);
            }
        });
    }

    /** Token im Spiel vergessen und zurück in den UI-Thread, dort "whenDone" ausführen. */
    private static void finish(Runnable whenDone) {
        Gdx.app.postRunnable(() -> {
            Session.end();
            if (whenDone != null) {
                whenDone.run();
            }
        });
    }
}
