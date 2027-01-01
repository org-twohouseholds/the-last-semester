package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

import java.util.ArrayList;
import java.util.List;

public final class LobbyApi {
    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String JOIN_URL = BASE_URL + "/lobby/join";
    private static final String QUIT_URL = BASE_URL + "/lobby/quit";

    private static final String GET_LOBBY_URL = BASE_URL + "/lobby";

    static final int CONNECTION_LOST = -1;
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

    public interface LobbyReadListener {
        void failed(String message);

        default void noLobby(String message) {
            failed(message);
        }
    }

    static void reportLobbyReadFailure(LobbyReadListener listener, int code, String message) {
        if (code == STATUS_CONFLICT) listener.noLobby(message);
        else listener.failed(message);
    }

    public interface LobbyIdListener extends LobbyReadListener {
        void received(String id);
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

    // Private Lobbys: neue Lobby erstellen und einer Lobby per Code beitreten
    private static final String CREATE_URL = BASE_URL + "/lobby/create";
    private static final int STATUS_CREATED = 201;
    private static final int STATUS_NOT_FOUND = 404;

    /** Neue private Lobby erstellen. Der Server setzt einen dabei direkt in die Lobby (201). */
    public static void create(JoinListener listener) {
        String token = Session.getToken();
        if (token == null) {
            joinFailed(listener, "Please log in first.");
            return;
        }

        Gdx.net.sendHttpRequest(buildRequest(CREATE_URL, token), new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                Gdx.app.log("LobbyApi", "Create Antwort-Code: " + code); // nur Code loggen

                if (code == STATUS_CREATED) {
                    joinSucceeded(listener);
                } else if (code == STATUS_CONFLICT) {
                    joinFailed(listener, "You are already in a lobby.");
                } else {
                    joinFailed(listener, errorMessage(code));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("LobbyApi", "Create: keine Verbindung", t);
                joinFailed(listener, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                joinFailed(listener, "Request cancelled.");
            }
        });
    }

    /** Einer bestimmten Lobby über ihren Code (die Lobby-ID) beitreten. */
    public static void joinById(String lobbyId, JoinListener listener) {
        String token = Session.getToken();
        if (token == null) {
            joinFailed(listener, "Please log in first.");
            return;
        }

        // nur Buchstaben, Ziffern und "-" erlaubt, dann kann der Code direkt in die Adresse
        String id = lobbyId == null ? "" : lobbyId.trim();
        if (!id.matches("[A-Za-z0-9-]+")) {
            joinFailed(listener, "Please enter a valid lobby code.");
            return;
        }

        String url = BASE_URL + "/lobby/" + id + "/join";
        Gdx.net.sendHttpRequest(buildRequest(url, token), new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String answer = response.getResultAsString(); // Fehlertext vom Server, kein Token drin
                Gdx.app.log("LobbyApi", "Join-by-ID Antwort-Code: " + code); // nur Code loggen

                if (code == STATUS_OK) {
                    joinSucceeded(listener);
                } else if (code == STATUS_NOT_FOUND) {
                    joinFailed(listener, "No lobby found with this code.");
                } else if (code == STATUS_CONFLICT) {
                    joinFailed(listener, conflictMessage(answer));
                } else {
                    joinFailed(listener, errorMessage(code));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("LobbyApi", "Join-by-ID: keine Verbindung", t);
                joinFailed(listener, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                joinFailed(listener, "Request cancelled.");
            }
        });
    }

    /** 409 hat beim Beitritt per Code drei Gründe, der Server schreibt ihn in die Antwort. */
    static String conflictMessage(String answer) {
        String text = answer == null ? "" : answer.toLowerCase(java.util.Locale.ROOT);
        if (text.contains("full")) {
            return "This lobby is already full.";
        }
        if (text.contains("started")) {
            return "The game in this lobby has already started.";
        }
        return "You are already in a lobby.";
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
            .header("protocol-version", Protocol.VERSION)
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
                        reportLobbyReadFailure(listener, code, "Lobby konnte nicht geladen werden: " + code)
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
            .header("protocol-version", Protocol.VERSION)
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


    public enum TournamentResult { RUNNING, ACTIVE_FIGHT, WON, LOST, EXPIRED, UNREACHABLE, UNVERIFIED }

    // Keep the roster from the same snapshot that confirmed the player's fight.
    // The results screen uses its size to place HP in the correct round.
    public record TournamentStatus(TournamentResult result, List<String> players) {
        public TournamentStatus(TournamentResult result) {
            this(result, List.of());
        }
    }

    static TournamentStatus tournamentResponse(int code, String body, String username) {
        if (code == STATUS_CONFLICT) return new TournamentStatus(TournamentResult.EXPIRED);
        if (code == 0 || code == 408 || (code >= 500 && code < 600)) {
            return new TournamentStatus(TournamentResult.UNREACHABLE);
        }
        if (code != 200) return new TournamentStatus(TournamentResult.UNVERIFIED);
        try {
            return tournamentResult(new JsonReader().parse(body), username);
        } catch (RuntimeException invalidResponse) {
            return new TournamentStatus(TournamentResult.UNVERIFIED);
        }
    }

    static TournamentStatus tournamentResult(JsonValue lobby, String username) {
        switch (lobby.getString("phase", "")) {
            case "FIGHT": return fightStatus(lobby.get("bracket"), username);
            case "SHOP", "ANIMATION": return new TournamentStatus(TournamentResult.RUNNING);
            case "FINISHED": return new TournamentStatus(finalResult(lobby, username));
            default: return new TournamentStatus(TournamentResult.UNVERIFIED);
        }
    }

    private static TournamentStatus fightStatus(JsonValue bracket, String username) {
        var waiting = new TournamentStatus(TournamentResult.RUNNING);
        if (username == null || username.isBlank() || bracket == null) return waiting;
        JsonValue rounds = bracket.get("rounds");
        if (rounds == null || !rounds.isArray() || rounds.size == 0
            || bracket.getInt("currentRound", 0) != rounds.size) return waiting;
        JsonValue current = rounds.get(rounds.size - 1);
        if (!current.isArray()) return waiting;

        List<String> players = new ArrayList<>();
        boolean playing = false;
        for (JsonValue match : current) {
            String a = match.getString("playerAName", "");
            String b = match.getString("playerBName", "");
            if (a.isBlank() || b.isBlank()) return waiting;
            players.add(a);
            players.add(b);
            if (username.equalsIgnoreCase(a) || username.equalsIgnoreCase(b)) {
                // Other matches can still be running after we won ours.
                if (!"IN_PROGRESS".equals(match.getString("status", ""))) return waiting;
                playing = true;
            }
        }
        return playing ? new TournamentStatus(TournamentResult.ACTIVE_FIGHT, List.copyOf(players)) : waiting;
    }

    private static TournamentResult finalResult(JsonValue lobby, String username) {
        JsonValue bracket = lobby.get("bracket");
        JsonValue rounds = bracket == null ? null : bracket.get("rounds");
        if (username == null || username.isBlank() || rounds == null || !rounds.isArray() || rounds.size == 0) {
            return TournamentResult.UNVERIFIED;
        }
        JsonValue last = rounds.get(rounds.size - 1);
        if (!last.isArray() || last.size != 1) return TournamentResult.UNVERIFIED;
        JsonValue match = last.get(0);
        String winner = match.getString("winnerName", "");
        if (!"FINISHED".equals(match.getString("status", "")) || winner.isBlank()
            || !(winner.equalsIgnoreCase(match.getString("playerAName", null))
                || winner.equalsIgnoreCase(match.getString("playerBName", null)))) {
            return TournamentResult.UNVERIFIED;
        }
        return username.equalsIgnoreCase(winner) ? TournamentResult.WON : TournamentResult.LOST;
    }

    public interface TournamentEndListener {
        void received(TournamentStatus status);
    }

    /**
     * Asks the server if the tournament is over. The server sets the phase FINISHED
     * in the same tick in which the final match ends.
     */
    public static void getTournamentResult(TournamentEndListener listener) {
        String token = Session.getToken();
        if (token == null) {
            Gdx.app.postRunnable(() -> listener.received(new TournamentStatus(TournamentResult.UNVERIFIED)));
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(GET_LOBBY_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                TournamentStatus result = tournamentResponse(code, response.getResultAsString(), Session.getUsername());
                Gdx.app.postRunnable(() -> listener.received(result));
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.postRunnable(() -> listener.received(new TournamentStatus(TournamentResult.UNREACHABLE)));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> listener.received(new TournamentStatus(TournamentResult.UNVERIFIED)));
            }
        });
    }


    // Für Baum:
    /** Ein Match im Turnierbaum, so wie der Server es schickt. */
    public record BracketMatch(String playerA, String playerB, String status, String winner) {}

    /** Alle Runden des Turniers plus die Figur jedes Spielers (Name -> characterName). */
    public record BracketInfo(int currentRound, List<List<BracketMatch>> rounds,
                              java.util.Map<String, String> characters) {}

    public interface BracketListener extends LobbyReadListener {
        void received(BracketInfo info);
    }

    /** Holt den echten Turnierbaum vom Server (GET /api/lobby -> "bracket"). */
    public static void getBracket(BracketListener listener) {
        String token = Session.getToken();
        if (token == null) {
            Gdx.app.postRunnable(() -> listener.failed("Bitte zuerst einloggen"));
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(GET_LOBBY_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString();
                if (code != 200) {
                    Gdx.app.postRunnable(() ->
                        reportLobbyReadFailure(listener, code, "Lobby-Fehler: " + code));
                    return;
                }
                try {
                    JsonValue root = new JsonReader().parse(body);

                    java.util.Map<String, String> characters = new java.util.HashMap<>();
                    JsonValue players = root.get("players");
                    if (players != null) {
                        for (JsonValue p = players.child; p != null; p = p.next) {
                            characters.put(p.getString("username", ""), p.getString("characterName", ""));
                        }
                    }

                    int currentRound = 0;
                    List<List<BracketMatch>> rounds = new ArrayList<>();
                    JsonValue bracket = root.get("bracket");
                    if (bracket != null && bracket.isObject()) {
                        currentRound = bracket.getInt("currentRound", 0);
                        JsonValue rs = bracket.get("rounds");
                        if (rs != null) {
                            for (JsonValue r = rs.child; r != null; r = r.next) {
                                List<BracketMatch> round = new ArrayList<>();
                                for (JsonValue m = r.child; m != null; m = m.next) {
                                    // Eliminated players may already have left the live roster.
                                    String a = m.getString("playerACharacter", null);
                                    String b = m.getString("playerBCharacter", null);
                                    if (a != null && !a.isBlank()) characters.put(m.getString("playerAName"), a);
                                    if (b != null && !b.isBlank()) characters.put(m.getString("playerBName"), b);
                                    round.add(new BracketMatch(
                                        m.getString("playerAName", ""),
                                        m.getString("playerBName", ""),
                                        m.getString("status", ""),
                                        m.getString("winnerName", null)));
                                }
                                rounds.add(round);
                            }
                        }
                    }

                    BracketInfo info = new BracketInfo(currentRound, rounds, characters);
                    Gdx.app.postRunnable(() -> listener.received(info));
                } catch (Exception e) {
                    Gdx.app.error("LobbyApi", "Bracket ungültig", e);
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
            case CONNECTION_LOST -> "Lost connection to the server.";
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
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(10000)
            .build();
    }
}
