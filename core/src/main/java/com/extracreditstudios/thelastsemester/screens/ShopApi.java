package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.SerializationException;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Communication between the shop screen and the server.
 * GET  /api/shop     -> this player's offers for the current shop phase (ShopDTO)
 * POST /api/shop/buy -> picks one offer (SelectShopAbility.Request), only once per shop phase
 * Results always come back on the main thread.
 */
public final class ShopApi {

    private static final String BASE_URL = "https://the-last-semester.twohouseholds.com/api";
    private static final String SHOP_URL = BASE_URL + "/shop";
    private static final String BUY_URL = BASE_URL + "/shop/buy";
    private static final int TIMEOUT_MS = 10000;

    private static final String TAG = "ShopApi";

    static final int LOAD_CANCELLED = -1;

    private static final int STATUS_OK = 200;
    private static final int STATUS_NO_CONTENT = 204;
    private static final int STATUS_UNAUTHORIZED = 401;
    private static final int STATUS_CONFLICT = 409;
    private static final int STATUS_OUTDATED = 426;

    /** Result of loading the shop. */
    public interface LoadListener {
        void loaded(ShopDTO shop);        // offers from the server
        default void loadedAt(ShopDTO shop, long receivedNanos, long receivedMillis) {
            loaded(shop);
        }
        void failed(int code, String message); // code 0 = no connection / not logged in
    }

    /** Result of picking an offer. */
    public interface SelectListener {
        void selected();                  // server accepted the pick (204)
        void failed(int code, String message);
    }

    private ShopApi() {
    }

    /** Loads this player's shop offers from the server. */
    public static void load(LongSupplier elapsedNanos, LoadListener listener) {
        String token = Session.getToken();
        if (token == null || token.isBlank()) {
            loadFailed(listener, STATUS_UNAUTHORIZED, "Not logged in.");
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(SHOP_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(TIMEOUT_MS)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                long receivedNanos = elapsedNanos.getAsLong();
                long receivedMillis = System.currentTimeMillis();
                String body = response.getResultAsString(); // read on the network thread
                Gdx.app.log(TAG, "Load response code: " + code);

                if (code != STATUS_OK) {
                    loadFailed(listener, code, errorMessage(code));
                    return;
                }

                ShopDTO shop = parseShop(body);
                if (shop == null) {
                    loadFailed(listener, code, "Invalid shop data from the server.");
                    return;
                }
                Gdx.app.postRunnable(() -> listener.loadedAt(shop, receivedNanos, receivedMillis));
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error(TAG, "Load: no connection", t);
                loadFailed(listener, 0, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                loadFailed(listener, LOAD_CANCELLED, "Request cancelled.");
            }
        });
    }

    /** Sends the picked offer to the server. stateVersion must come from the last load. */
    public static void select(String lobbyId, long stateVersion, int offerIndex, SelectListener listener) {
        String token = Session.getToken();
        if (token == null || token.isBlank()) {
            selectFailed(listener, 0, "Not logged in.");
            return;
        }

        // same fields as SelectShopAbility.Request
        JsonValue json = new JsonValue(JsonValue.ValueType.object);
        json.addChild("lobbyId", new JsonValue(lobbyId));
        json.addChild("stateVersion", new JsonValue(stateVersion));
        json.addChild("offerIndex", new JsonValue(offerIndex));

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.POST)
            .url(BUY_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .content(json.toJson(JsonWriter.OutputType.json))
            .timeout(TIMEOUT_MS)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                Gdx.app.log(TAG, "Select response code: " + code);

                if (code == STATUS_NO_CONTENT) {
                    Gdx.app.postRunnable(listener::selected);
                } else {
                    selectFailed(listener, code, errorMessage(code));
                }
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error(TAG, "Select: no connection", t);
                selectFailed(listener, 0, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                selectFailed(listener, 0, "Request cancelled.");
            }
        });
    }

    /** Message for an error code of the shop endpoints. */
    public static String errorMessage(int code) {
        return switch (code) {
            case STATUS_UNAUTHORIZED -> "Please log in again.";
            case STATUS_CONFLICT -> "The shop is not open (anymore).";
            case STATUS_OUTDATED -> "Please update the game.";
            default -> "Server error (" + code + ").";
        };
    }

    /** Turns the JSON answer of GET /api/shop into a ShopDTO, or null if it is broken. */
    static ShopDTO parseShop(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonValue root = new JsonReader().parse(body);
            if (root == null || !root.isObject()) {
                return null;
            }

            List<AbilityDTO> offers = new ArrayList<>();
            JsonValue list = root.get("offers");
            if (list != null && list.isArray()) {
                for (JsonValue o : list) {
                    offers.add(new AbilityDTO(
                        o.getString("name", "?"),
                        o.getInt("baseDamage", 0),
                        o.getInt("energyCost", 0),
                        o.getInt("speed", 0),
                        o.getString("description", "")));
                }
            }

            JsonValue serverTime = root.get("serverTimeMillis");
            JsonValue deadline = root.get("deadlineMillis");
            JsonValue selected = root.get("selectedOfferIndex");
            return new ShopDTO(
                root.getString("lobbyId", ""),
                root.getLong("stateVersion", 0L),
                deadline != null && deadline.isNumber() ? deadline.asLong() : null,
                offers,
                selected != null && selected.isNumber() ? selected.asInt() : null,
                serverTime != null && serverTime.isNumber() ? serverTime.asLong() : null);
        } catch (SerializationException | IllegalArgumentException e) {
            Gdx.app.error(TAG, "Could not read shop JSON", e);
            return null;
        }
    }

    private static void loadFailed(LoadListener listener, int code, String message) {
        Gdx.app.postRunnable(() -> listener.failed(code, message));
    }

    private static void selectFailed(SelectListener listener, int code, String message) {
        Gdx.app.postRunnable(() -> listener.failed(code, message));
    }
}
