package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.SerializationException;
import com.badlogic.gdx.utils.Timer;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public final class LobbyPoller {

    public static final String POLL_URL = "https://the-last-semester.twohouseholds.com/api/lobby";
    public static final float POLL_INTERVAL_SECONDS = 1f;
    public static final int TIMEOUT_MILLIS = 5000;
    public static final int DEFAULT_CHARACTER_ID = 1;

    private static final String TAG = "LobbyPoller";
    private static final Set<String> GAME_STARTED_PHASES = Set.of("FIGHT", "SHOP", "FINISHED");

    public record Snapshot(List<LobbyPlayer> players, Long deadlineMillis, int maxPlayers,
                           String lobbyId, boolean isPrivate) {}

    private final Consumer<Snapshot> onUpdate;
    private final Runnable onGameStart;
    private final IntConsumer onError;

    private boolean running;
    private int run;
    private long lastVersion = -1L;
    private Timer.Task nextPoll;

    /** onError bekommt den HTTP-Code, wenn das Polling wegen eines Fehlers endet (401, 409, 426). */
    public LobbyPoller(Consumer<Snapshot> onUpdate, Runnable onGameStart, IntConsumer onError) {
        this.onUpdate = onUpdate;
        this.onGameStart = onGameStart;
        this.onError = onError;
    }

    public void start() {
        if (running) return;
        if (!hasToken()) {
            log("Skipping lobby polling: no active session token.", null);
            return;
        }
        running = true;
        run++;
        lastVersion = -1L;
        pollOnce();
    }

    public void stop() {
        running = false;
        run++;
        if (nextPoll != null) nextPoll.cancel();
    }

    public boolean isRunning() {
        return running;
    }

    private void pollOnce() {
        if (!running) return;
        if (!hasToken()) {
            stop();
            return;
        }
        int thisRun = run;
        Gdx.net.sendHttpRequest(buildRequest(Session.getToken()), new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString();
                Gdx.app.postRunnable(() -> onAnswer(thisRun, code, body, null));
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.postRunnable(() -> onAnswer(thisRun, -1, null, t));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> onAnswer(thisRun, -1, null, null));
            }
        });
    }

    private void onAnswer(int answerRun, int code, String body, Throwable error) {
        if (answerRun != run) return; // stop() wurde inzwischen aufgerufen
        if (error != null) log("Lobby poll request failed, retrying.", error);
        boolean keepPolling = code < 0 || handleResponse(code, body);
        if (answerRun != run) return; // ein Callback hat gestoppt oder neu gestartet
        if (!keepPolling) {
            stop();
            return;
        }
        nextPoll = Timer.schedule(new Timer.Task() {
            @Override
            public void run() {
                pollOnce();
            }
        }, POLL_INTERVAL_SECONDS);
    }

    static Net.HttpRequest buildRequest(String token) {
        return new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(POLL_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(TIMEOUT_MILLIS)
            .build();
    }

    boolean handleResponse(int code, String body) {
        // 401: Token ungÃ¼ltig, 409: nicht (mehr) in einer Lobby, 426: Protokoll-Version veraltet
        if (code == 401 || code == 409 || code == 426) {
            log("Stopping lobby polling due to HTTP " + code, null);
            onError.accept(code);
            return false;
        }
        if (code == 204 || body == null) return true;
        if (code != 200) {
            log("Lobby poll returned HTTP " + code + ", retrying.", null);
            return true;
        }

        JsonValue lobby;
        try {
            lobby = new JsonReader().parse(body);
        } catch (SerializationException e) {
            log("Failed to parse lobby response JSON", e);
            return true;
        }
        if (lobby == null || !lobby.isObject()) return true;

        boolean started = GAME_STARTED_PHASES.contains(
            lobby.getString("phase", "").trim().toUpperCase(Locale.ROOT));
        Long version = number(lobby, "stateVersion");
        if (!started && version != null && version == lastVersion) return true; // nichts Neues
        lastVersion = version == null ? -1L : version;

        Long maxPlayers = number(lobby, "maxPlayers");
        onUpdate.accept(new Snapshot(
            toPlayers(lobby.get("players"), Session.getUsername()),
            number(lobby, "deadlineMillis"),
            maxPlayers == null ? LobbyClassroom.SLOTS : maxPlayers.intValue(),
            lobby.getString("lobbyId", null),
            //TODO: isPrivate anpassen
            // je nach Server-Version heißt das Feld "isPrivate" oder "private"
            lobby.getBoolean("isPrivate", lobby.getBoolean("private", false))));
        if (!started) return true;
        onGameStart.run();
        return false;
    }

    static List<LobbyPlayer> toPlayers(JsonValue players, String me) {
        List<LobbyPlayer> out = new ArrayList<>();
        if (players == null || !players.isArray()) return out;
        for (JsonValue p : players) {
            if (!p.isObject()) continue;
            String name = p.getString("username", "Player");
            boolean isMe = !p.getBoolean("bot", false) && me != null && me.equalsIgnoreCase(name);
            out.add(new LobbyPlayer(name, isMe, characterId(p.getString("characterName", null))));
        }
        return out;
    }

    static int characterId(String characterName) {
        String name = characterName == null ? "" : characterName.trim();
        for (GameCharacter c : GameCharacter.ALL) {
            if (c.displayName.equalsIgnoreCase(name)) return c.index + 1;
        }
        return DEFAULT_CHARACTER_ID;
    }

    private static Long number(JsonValue object, String name) {
        JsonValue value = object.get(name);
        return value != null && value.isNumber() ? value.asLong() : null;
    }

    private static boolean hasToken() {
        String token = Session.getToken();
        return token != null && !token.isBlank();
    }

    private static void log(String message, Throwable error) {
        if (Gdx.app == null) return;
        if (error != null) Gdx.app.error(TAG, message, error);
        else Gdx.app.log(TAG, message);
    }
}
