package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;

public final class LobbyApi {
    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String JOIN_URL = BASE_URL + "/lobby/join";
    private static final String QUIT_URL = BASE_URL + "/lobby/quit";

    private static final String PROTOCOL_VERSION = "1.0.0";

    private static final int STATUS_OK = 204;
    private static final int STATUS_UNAUTHORIZED = 401;
    private static final int STATUS_CONFLICT = 409;
    private static final int STATUS_OUTDATED = 426;

    /** Für Lobby-Screen... */
    public interface JoinListener {
        void joined();                 // geklappt -> Polling läuft, Spielerliste kommt von dort
        void failed(String message);   // nicht geklappt -> Meldung anzeigen
    }

    private LobbyApi() {

    }

    /** Lobby beitreten. Ergebnis kommt über den listener in Haupt Thread */
    public static void join(JoinListener listener) {
        String token = Session.getToken();
        if (token == null) {
            joinFailed(listener, "Please log in first.");
            return;
        }

        Gdx.net.sendHttpRequest(buildRequest(JOIN_URL, token), new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                Gdx.app.log("LobbyApi", "Join Antwort-Code: " + code); // nur Code loggen

                // 409: schon in einer Lobby (z.B. nach Neustart der App), dann diese weiter anzeigen
                if (code == STATUS_OK || code == STATUS_CONFLICT) {
                    joinSucceeded(listener);
                } else {
                    joinFailed(listener, errorMessage(code));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("LobbyApi", "Join: keine Verbindung", t);
                joinFailed(listener, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                joinFailed(listener, "Request cancelled.");
            }
        });
    }

    /** Join geklappt... */
    private static void joinSucceeded(JoinListener listener) {
        Gdx.app.postRunnable(listener::joined); // zurück in den Haupt-Thread
    }

    /** Join nicht geklappt  */
    private static void joinFailed(JoinListener listener, String message) {
        Gdx.app.postRunnable(() -> listener.failed(message)); // zurück in Haupt-Thread
    }

    public static void quit(Runnable whenDone) {
        String token = Session.getToken();


        if (token == null) {
            quitFinished(whenDone);
            return;
        }

        Gdx.net.sendHttpRequest(buildRequest(QUIT_URL, token), new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                Gdx.app.log("LobbyApi", "Quit Antwort-Code: " + response.getStatus().getStatusCode());
                quitFinished(whenDone);
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("LobbyApi", "Quit: keine Verbindung, verlasse trotzdem lokal", t);
                quitFinished(whenDone);
            }

            @Override
            public void cancelled() {
                quitFinished(whenDone);
            }
        });
    }

    /** Polling stoppen */
    private static void quitFinished(Runnable whenDone) {
        Gdx.app.postRunnable(() -> {
            if (whenDone != null) {
                whenDone.run();
            }
        });
    }


    /** Meldung für einen Fehler-Code der Lobby-Endpunkte (409 beim Polling: nicht mehr in einer Lobby). */
    public static String errorMessage(int code) {
        return switch (code) {
            case STATUS_UNAUTHORIZED -> "Please log in again.";
            case STATUS_CONFLICT -> "You are no longer in a lobby.";
            case STATUS_OUTDATED -> "Please update the game.";
            default -> "Server error (" + code + ").";
        };
    }

    // Hilfsmethode
    /** POST-Anfrage OHNE Inhalt, nur mit Token im Header */
    private static Net.HttpRequest buildRequest(String url, String token) {
        return new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(url)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();
    }
}
