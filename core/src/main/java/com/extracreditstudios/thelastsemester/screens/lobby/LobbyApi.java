package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.util.ArrayList;
import java.util.List;

public final class LobbyApi {
    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String JOIN_URL = BASE_URL + "/lobby/join";
    private static final String QUIT_URL = BASE_URL + "/lobby/quit";

    private static final String GET_LOBBY_URL = BASE_URL + "/lobby";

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
    public interface LobbyListener {
        void received(String id);
        void failed(String message);
    }

    public interface LobbyIdListener {
        void received(String id);
        void failed(String message);
    }

    public static void getLobby(LobbyListener listener) {
        getLobbyId(new LobbyIdListener() {
            @Override
            public void received(String id) {
                listener.received(id);
            }

            @Override
            public void failed(String message) {
                listener.failed(message);
            }
        });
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

        Net.HttpRequest request = buildRequest(JOIN_URL, token);

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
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

    /**
     * Aktuelle Lobby abfragen und ihre ID zurückgeben.
     */
    public static void getLobbyId(LobbyIdListener listener) {
        String token = Session.getToken();

        if (token == null) {
            Gdx.app.postRunnable(() ->
                listener.failed("Bitte zuerst einloggen")
            );
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder()
            .newRequest()
            .method(Net.HttpMethods.GET)
            .url(GET_LOBBY_URL)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString();

                Gdx.app.log("LobbyApi", "Lobby-Abfrage: " + code);
                Gdx.app.log("LobbyApi", "Antwort: " + body);

                if (code != 200) {
                    Gdx.app.postRunnable(() ->
                        listener.failed("Lobby konnte nicht geladen werden: " + code)
                    );
                    return;
                }

                try {
                    JsonValue json = new JsonReader().parse(body);

                    JsonValue id = json.get("id");
                    if (id == null) {
                        id = json.get("lobbyId");
                    }

                    if (id == null) {
                        Gdx.app.postRunnable(() ->
                            listener.failed("Keine Lobby-ID in der Serverantwort gefunden")
                        );
                        return;
                    }

                    String lobbyId = id.asString();

                    Gdx.app.postRunnable(() -> {
                        Gdx.app.log("LobbyApi", "Echte Lobby-ID: " + lobbyId);
                        listener.received(lobbyId);
                    });

                } catch (Exception e) {
                    Gdx.app.error("LobbyApi", "Lobby-Antwort konnte nicht gelesen werden", e);
                    Gdx.app.postRunnable(() ->
                        listener.failed("Ungültige Lobby-Antwort")
                    );
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("LobbyApi", "Lobby-Abfrage fehlgeschlagen", t);
                Gdx.app.postRunnable(() ->
                    listener.failed("Keine Verbindung zum Server")
                );
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() ->
                    listener.failed("Lobby-Abfrage abgebrochen")
                );
            }
        });
    }

    public interface LobbyInfoListener {
        void received(String lobbyId, List<String[]> players); // je Spieler {username, characterName}
        void failed(String message);
    }

    public static void getLobbyInfo(LobbyInfoListener listener) {
        String token = Session.getToken();
        if (token == null) {
            Gdx.app.postRunnable(() -> listener.failed("Bitte zuerst einloggen"));
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(GET_LOBBY_URL)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString();

                if (code != 200) {
                    Gdx.app.postRunnable(() -> listener.failed("Lobby-Fehler: " + code));
                    return;
                }
                try {
                    JsonValue json = new JsonReader().parse(body);
                    String lobbyId = json.getString("lobbyId", null);

                    List<String[]> players = new ArrayList<>();
                    JsonValue arr = json.get("players");
                    if (arr != null) {
                        for (JsonValue p = arr.child; p != null; p = p.next) {
                            players.add(new String[]{
                                p.getString("username", ""),
                                p.getString("characterName", "")
                            });
                        }
                    }
                    Gdx.app.postRunnable(() -> listener.received(lobbyId, players));
                } catch (Exception e) {
                    Gdx.app.error("LobbyApi", "Lobby-Antwort ungültig", e);
                    Gdx.app.postRunnable(() -> listener.failed("Ungültige Lobby-Antwort"));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.postRunnable(() -> listener.failed("Keine Verbindung zum Server"));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> listener.failed("Abgebrochen"));
            }
        });
    }


    public interface TournamentEndListener {
        void received(boolean tournamentFinished);
        void failed(String message);
    }

    /**
     * Asks the server if the tournament is over. The server sets the phase FINISHED
     * in the same tick in which the final match ends.
     */
    public static void isTournamentFinished(TournamentEndListener listener) {
        String token = Session.getToken();
        if (token == null) {
            Gdx.app.postRunnable(() -> listener.failed("Bitte zuerst einloggen"));
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(GET_LOBBY_URL)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString();
                if (code != 200) {
                    Gdx.app.postRunnable(() -> listener.failed("Lobby-Fehler: " + code));
                    return;
                }
                try {
                    String phase = new JsonReader().parse(body).getString("phase", "");
                    boolean finished = "FINISHED".equals(phase);
                    Gdx.app.postRunnable(() -> listener.received(finished));
                } catch (Exception e) {
                    Gdx.app.error("LobbyApi", "Lobby-Antwort ungültig", e);
                    Gdx.app.postRunnable(() -> listener.failed("Ungültige Lobby-Antwort"));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.postRunnable(() -> listener.failed("Keine Verbindung zum Server"));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> listener.failed("Abgebrochen"));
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
