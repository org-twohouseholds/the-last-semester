package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;

import java.util.ArrayList;
import java.util.List;

import com.badlogic.gdx.utils.JsonWriter;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;

import java.util.concurrent.atomic.AtomicBoolean;

// Handles communication between the client and the server during a fight
// Retrieves match data and sends the player's selected abilities
public final class FightApi {

    // Base URL of the game server API.
    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String FIGHT_URL = BASE_URL + "/fight";
    private static final String SELECT_URL = BASE_URL + "/fight/select";
    private static final AtomicBoolean inFlight = new AtomicBoolean(false);

    public interface PollListener {
        void onSnapshot(MatchDTO match);

        void onNoMatch();

        void onError(String message);
    }

    public interface SelectListener {
        void onSuccess();

        void onError(int statusCode);

        void onFailure(String message);
    }

    private FightApi() {
    }

    // Asks the server for the current match state. Only one request runs at a time
    public static void poll(PollListener listener) {
        String token = Session.getToken();
        if (token == null) {
            listener.onError("Bitte neu einloggen");
            return;
        }
        if (!inFlight.compareAndSet(false, true)) return;

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET).url(FIGHT_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(5000).build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse r) {
                int code = r.getStatus().getStatusCode();
                String body = r.getResultAsString();

                inFlight.set(false);
                if (code == 200) {
                    try {
                        MatchDTO m = parseMatch(new JsonReader().parse(body));
                        Gdx.app.postRunnable(() -> listener.onSnapshot(m));
                    } catch (RuntimeException e) {
                        Gdx.app.postRunnable(() -> listener.onError("Ungültige Serverantwort"));
                    }
                } else if (code == 409) {
                    Gdx.app.postRunnable(listener::onNoMatch);
                } else {
                    Gdx.app.postRunnable(() -> listener.onError("Serverfehler (" + code + ")"));
                }
            }

            @Override
            public void failed(Throwable t) {
                inFlight.set(false);
                Gdx.app.postRunnable(() -> listener.onError("Keine Verbindung"));
            }

            @Override
            public void cancelled() {
                inFlight.set(false);
            }
        });
    }

    // Sends the chosen ability for the current turn to the server
    public static void selectAction(
        String lobbyId,
        String matchId,
        int turn,
        AbilityDTO ability,
        SelectListener listener
    ) {

        if (ability == null || listener == null) {
            return;
        }
        String token = Session.getToken();

        if (token == null) {
            Gdx.app.postRunnable(() -> listener.onFailure("Bitte neu einloggen"));
            return;
        }

        JsonValue body = new JsonValue(JsonValue.ValueType.object);

        body.addChild("lobbyId", new JsonValue(lobbyId));
        body.addChild("matchId", new JsonValue(matchId));
        body.addChild("turn", new JsonValue(turn));

        JsonValue abilityJson = new JsonValue(JsonValue.ValueType.object);
        abilityJson.addChild("name", new JsonValue(ability.name()));
        abilityJson.addChild("baseDamage", new JsonValue(ability.baseDamage()));
        abilityJson.addChild("energyCost", new JsonValue(ability.energyCost()));
        abilityJson.addChild("speed", new JsonValue(ability.speed()));
        abilityJson.addChild("description", new JsonValue(ability.description()));


        body.addChild("ability", abilityJson);

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(SELECT_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .content(body.toJson(JsonWriter.OutputType.json))
            .timeout(5000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse r) {
                int code = r.getStatus().getStatusCode();

                String response = r.getResultAsString();

                Gdx.app.log("FightApi", "Select-URL: " + SELECT_URL);
                Gdx.app.log("FightApi", "Select-HTTP-Status: " + code);
                Gdx.app.log("FightApi", "Select-Serverantwort: " + response);

                Gdx.app.postRunnable(() -> {
                    if (code == 200 || code == 204) {
                        listener.onSuccess();
                    } else {
                        listener.onError(code);
                    }
                });
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.postRunnable(() ->
                    listener.onFailure("Keine Verbindung zum Server"));
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() ->
                    listener.onFailure("Anfrage abgebrochen"));
            }
        });

    }

    // Builds a MatchDTO from the servers JSON answer
    private static MatchDTO parseMatch(JsonValue j) {
        List<AbilityDTO> abilities = new ArrayList<>();
        JsonValue abilityArray = j.get("myAbilities");
        if (abilityArray != null && !abilityArray.isNull()) {
            for (JsonValue a = abilityArray.child; a != null; a = a.next) {
                abilities.add(parseAbility(a));
            }
        }

        List<TurnEventDTO> turnEvents = new ArrayList<>();
        JsonValue eventArray = j.get("lastTurnEvents");
        if (eventArray != null && !eventArray.isNull()) {
            for (JsonValue e = eventArray.child; e != null; e = e.next) {
                turnEvents.add(parseTurnEvent(e));
            }
        }

        JsonValue submitted = j.get("mySubmittedAbility");

        return new MatchDTO(
            j.getString("matchId", null),
            j.getLong("stateVersion", 0),
            MatchStatus.valueOf(j.getString("status", "IN_PROGRESS")),
            j.getInt("turnNumber", 0),
            j.getLong("serverTimeMillis", 0),
            optLong(j, "turnDeadlineMillis"),
            optLong(j, "matchDeadlineMillis"),
            parseCombatant(j.get("self")),
            parseCombatant(j.get("opponent")),
            abilities,
            (submitted == null || submitted.isNull()) ? null : parseAbility(submitted),
            j.getBoolean("opponentHasSubmitted", false),
            turnEvents,
            j.getString("winnerId", null)
        );
    }

    // Reads one resolved turn event from the JSON.
    private static TurnEventDTO parseTurnEvent(JsonValue e) {
        return new TurnEventDTO(
            e.getInt("sequence", 0),
            EffectType.valueOf(e.getString("type")),
            e.getString("actorId", null),
            e.getString("targetId", null),
            e.getString("abilityName", ""),
            e.getDouble("amount", 0),
            e.getInt("targetHpAfter", 0),
            e.getInt("targetEnergyAfter", 0)
        );
    }

    // Reads fighter (self or opponent) from the JSON.
    private static CombatantDTO parseCombatant(JsonValue c) {
        return new CombatantDTO(
            c.getString("combatantId", null),
            c.getString("characterName", ""),
            c.getString("name", ""),
            c.getInt("maxHP", 0),
            c.getInt("currentHP", 0),
            c.getInt("maxEnergy", 0),
            c.getInt("currentEnergy", 0));
    }

    // Reads one ability from the JSON.
    private static AbilityDTO parseAbility(JsonValue a) {
        return new AbilityDTO(
            a.getString("name", ""),
            a.getInt("baseDamage", 0),
            a.getInt("energyCost", 0),
            a.getInt("speed", 0),
            a.getString("description", ""));

    }

    // Reads a number that may be missing or null. Returns null in that case.
    private static Long optLong(JsonValue j, String name) {
        JsonValue v = j.get(name);
        return (v == null || v.isNull()) ? null : v.asLong();

    }
}
