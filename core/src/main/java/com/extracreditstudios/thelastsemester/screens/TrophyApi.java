package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

/**
 * Trophies of the logged-in player.
 * GET /api/account/trophies -> { "trophyCount": n }
 * createBadge() gives a ready-made icon + number that loads itself (used on the home screen).
 * Results always come back on the main thread.
 */
public final class TrophyApi {

    private static final String TAG = "TrophyApi";
    private static final String TROPHY_URL =
        "https://the-last-semester.twohouseholds.com/api/account/trophies";
    private static final int TIMEOUT_MS = 10000;

    private static final int STATUS_OK = 200;
    private static final int STATUS_UNAUTHORIZED = 401;
    private static final int STATUS_OUTDATED = 426;

    private static final float ICON_SIZE = 64f;
    private static final float COUNT_SCALE = 1.3f;
    private static final String NO_VALUE = "-";

    // last known value, only valid for the account (token) it was loaded for
    private static String cachedToken;
    private static int cachedCount = -1;

    /** Result of loading the trophy count. */
    public interface LoadListener {
        void loaded(int trophyCount);
        void failed(int code, String message); // code 0 = no connection / not logged in
    }

    private TrophyApi() {
    }

    /** Icon and number side by side. Shows the last known value (or "-") and refreshes itself. */
    public static Table createBadge(DesignKit kit) {
        return createBadge(kit, null);
    }

    /** Wie oben. onSessionExpired läuft, wenn der Server den Token ablehnt (401). */
    public static Table createBadge(DesignKit kit, Runnable onSessionExpired) {
        Image icon = new Image(kit.texture(DesignKit.TROPHY));
        icon.setScaling(Scaling.fit);

        int known = getCachedCount();
        Label count = kit.whiteLabel(known >= 0 ? String.valueOf(known) : NO_VALUE,
            Color.WHITE, COUNT_SCALE);

        Table badge = new Table();
        badge.add(icon).size(ICON_SIZE);
        badge.add(count).padLeft(6);

        load(new LoadListener() {
            @Override
            public void loaded(int trophyCount) {
                count.setText(String.valueOf(trophyCount));
            }

            @Override
            public void failed(int code, String message) {
                // the old value (or "-") stays; nothing to show the player
                count.setText(NO_VALUE);
                Gdx.app.log(TAG, "Trophies not loaded: " + message);
                if (code == STATUS_UNAUTHORIZED && onSessionExpired != null) {
                    onSessionExpired.run();
                }
            }
        });

        return badge;
    }

    /** Last loaded value for the current account, -1 if unknown. */
    public static int getCachedCount() {
        String token = Session.getToken();
        if (token == null || !token.equals(cachedToken)) {
            return -1; // other account or logged out
        }
        return cachedCount;
    }

    /** Loads the trophy count from the server. */
    public static void load(LoadListener listener) {
        final String token = Session.getToken();
        if (token == null || token.isBlank()) {
            loadFailed(listener, 0, "Not logged in.");
            return;
        }

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.GET)
            .url(TROPHY_URL)
            .header("protocol-version", Protocol.VERSION)
            .header("Authorization", "Bearer " + token)
            .timeout(TIMEOUT_MS)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String body = response.getResultAsString(); // read on the network thread
                Gdx.app.log(TAG, "Response code: " + code);

                if (code != STATUS_OK) {
                    loadFailed(listener, code, errorMessage(code));
                    return;
                }

                int count;
                try {
                    count = new JsonReader().parse(body).getInt("trophyCount", -1);
                } catch (Exception e) {
                    Gdx.app.error(TAG, "Invalid trophy data", e);
                    count = -1;
                }
                if (count < 0) {
                    loadFailed(listener, code, "Invalid trophy data from the server.");
                    return;
                }

                final int result = count;
                Gdx.app.postRunnable(() -> {
                    cachedToken = token;
                    cachedCount = result;
                    listener.loaded(result);
                });
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error(TAG, "No connection", t);
                loadFailed(listener, 0, "No connection to the server.");
            }

            @Override
            public void cancelled() {
                loadFailed(listener, 0, "Request cancelled.");
            }
        });
    }

    public static String errorMessage(int code) {
        return switch (code) {
            case STATUS_UNAUTHORIZED -> "Session expired. Please log in again.";
            case STATUS_OUTDATED -> "Please update your game.";
            default -> "Server error " + code + ".";
        };
    }

    // Own name, because failed() of the HTTP listener would hide it inside the anonymous class
    private static void loadFailed(LoadListener listener, int code, String message) {
        Gdx.app.postRunnable(() -> listener.failed(code, message));
    }
}
