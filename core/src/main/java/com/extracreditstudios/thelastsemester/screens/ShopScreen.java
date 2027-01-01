package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Timer;

import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.battleScreen.BattleScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.tournament.FinalWinner;
import com.extracreditstudios.thelastsemester.screens.tournament.ResultUnavailableScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentRetry;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentScreen;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;

import java.util.ArrayList;
import java.util.List;

public class ShopScreen extends BaseScreen {

    private Texture backgroundTexture;
    private Texture buttonTexture;

    private final String[] players;
    private final int[] losers; // nur zwischen den Runden gesetzt, sonst null
    private TextButton.TextButtonStyle buttonStyle;

    private Label timerLabel;
    private Label title;
    private Table buttonTable;

    private float timeLeft = 15f;
    private boolean selectionMade = false; // shop is over, battle starts
    private boolean picked = false;        // an offer was chosen, buttons are locked
    private boolean disposed = false;

    // server connection (see ShopApi)
    private static final int MAX_LOAD_TRIES = 3;
    private static final int BETWEEN_ROUND_TRIES = 180;
    private static final float AUTO_PICK_SECONDS = 1f; // pick before the server deadline
    private static final float CHECK_INTERVAL_SECONDS = 1f;
    private int loadTries = 0;
    private boolean resolvingConflict;
    private final TournamentRetry offerRetry = new TournamentRetry();
    private boolean autoPickDone = false;
    private float checkTimer = 0f;
    private boolean checkRunning = false;
    private boolean closedByServer = false; // server ended the shop early (everyone picked)
    private String lobbyId;
    private Label errorLabel; // shown instead of the offers if the shop could not be loaded
    private long stateVersion;
    private Long deadlineNanos;

    static Long localDeadline(ShopDTO shop, long receivedNanos, long receivedMillis) {
        if (shop.deadlineMillis() == null) return null;
        // Legacy servers send only the absolute deadline. Sample both clocks at receipt.
        long nowMillis = shop.serverTimeMillis() != null ? shop.serverTimeMillis() : receivedMillis;
        long remaining = Math.max(0L, shop.deadlineMillis() - nowMillis);
        return receivedNanos + remaining * 1_000_000L;
    }

    static float secondsRemaining(long deadlineNanos, long nowNanos) {
        return Math.max(0f, (deadlineNanos - nowNanos) / 1_000_000_000f);
    }

    static boolean inAutoPickWindow(float secondsLeft) {
        return secondsLeft > 0f && secondsLeft <= AUTO_PICK_SECONDS;
    }

    // UI positions as a share of the screen height (0 = bottom, 1 = top).
    // They match the shop background: chalkboard and pinboard.
    private static final float TITLE_Y = 0.91f;
    private static final float TIMER_Y = 0.845f;
    private static final float BUTTONS_Y = 0.47f;

    private final List<AbilityDTO> offers = new ArrayList<>();

    public ShopScreen(TheLastSemesterGame game, String[] players) {
        this(game, players, null);
    }

    // zwischen den Runden: der Baum danach zeigt die Verlierer ausgegraut
    public ShopScreen(TheLastSemesterGame game, String[] players, int[] losers) {
        super(game);
        this.players = players;
        this.losers = losers;
    }
    @Override
    protected void buildUi() {

        // background is drawn in code, see ShopBackground
        backgroundTexture = ShopBackground.create();

        Image background = new Image(backgroundTexture);
        background.setFillParent(true);
        stage.addActor(background);
        background.toBack();

        buttonTexture = new Texture(
            Gdx.files.internal("finaldesign_data/button_yellow.png")
        );

        // title
        Label.LabelStyle titleStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        // white "chalk" text on the chalkboard
        titleStyle.fontColor = Color.WHITE;

        title = new Label("Choose Your Attack", titleStyle);
        title.setFontScale(1.9f); // fits on the chalkboard
        title.pack();
        stage.addActor(title);

        // countdown timer
        Label.LabelStyle timerStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        // light red, so it is readable on the dark chalkboard
        timerStyle.fontColor = new Color(1f, 0.45f, 0.45f, 1f);

        timerLabel = new Label("15", timerStyle);
        timerLabel.setFontScale(2.6f);
        timerLabel.pack();
        // keeps the number centred when it goes from "10" to "9"
        timerLabel.setAlignment(Align.center);
        stage.addActor(timerLabel);

        // Button style
        buttonStyle =
            new TextButton.TextButtonStyle(skin.get(TextButton.TextButtonStyle.class));

        TextureRegionDrawable yellowButton =
            new TextureRegionDrawable(new TextureRegion(buttonTexture));

        buttonStyle.up = yellowButton;
        buttonStyle.down = yellowButton;
        buttonStyle.over = yellowButton;

        buttonStyle.fontColor = Color.BLACK;
        buttonStyle.downFontColor = Color.BLACK;
        buttonStyle.overFontColor = Color.BLACK;

        // perk buttons are added when the offers are known (server or local)
        buttonTable = new Table();
        stage.addActor(buttonTable);

        // between rounds the shop opens only after all matches are done -> tell the player we are waiting
        if (losers != null) {
            Label.LabelStyle waitStyle = new Label.LabelStyle(skin.get(Label.LabelStyle.class));
            waitStyle.fontColor = Color.BLACK;
            Label waiting = new Label("Waiting for other matches...", waitStyle);
            waiting.setFontScale(1.3f);
            waiting.setWrap(true);
            waiting.setAlignment(Align.center);
            buttonTable.add(waiting).width(250);
            buttonTable.pack();
        }

        layoutUi();
        loadOffers();
    }

    // ---------- offers ----------

    // asks the server for this player's offers; shows an error message if that fails
    private void loadOffers() {
        int attempt = ++loadTries;
        ShopApi.load(game::elapsedNanos, new ShopApi.LoadListener() {
            @Override
            public void loaded(ShopDTO shop) {
                loadedAt(shop, game.elapsedNanos(), System.currentTimeMillis());
            }

            @Override
            public void loadedAt(ShopDTO shop, long receivedNanos, long receivedMillis) {
                if (disposed || selectionMade || picked || loadTries != attempt) {
                    return;
                }
                resolvingConflict = false;
                if (shop.offers().isEmpty()) {
                    showError("The server sent no offers.");
                    return;
                }
                lobbyId = shop.lobbyId();
                stateVersion = shop.stateVersion();
                deadlineNanos = localDeadline(shop, receivedNanos, receivedMillis);
                if (deadlineNanos == null) timeLeft = 15f; // no deadline supplied
                showOffers(shop.offers());

                // already picked earlier in this shop phase (e.g. screen opened again)
                Integer selected = shop.selectedOfferIndex();
                if (selected != null && selected >= 0 && selected < buttonTable.getChildren().size) {
                    markPicked((TextButton) buttonTable.getChildren().get(selected));
                }
            }

            @Override
            public void failed(int code, String message) {
                if (disposed || selectionMade) {
                    return;
                }
                if (code == 409) {
                    offerRetry.reset();
                    resolvingConflict = true;
                    LobbyApi.getTournamentResult(status -> {
                        if (disposed || selectionMade) return;
                        switch (conflictAction(status.result(), loadTries, losers != null)) {
                            case RETRY_OFFERS -> retryOffers();
                            case SHOW_ERROR -> showError(message);
                            case ROUTE_RESULT -> {
                                selectionMade = true;
                                routeResult(status);
                            }
                        }
                    });
                    return;
                }
                switch (loadFailureAction(code, losers != null, offerRetry.canRetry(System.nanoTime()), loadTries)) {
                    case RETRY_OFFERS -> retryOffers();
                    case SHOW_ERROR -> showError(message);
                    case ROUTE_RESULT -> {
                        selectionMade = true;
                        routeResult(new LobbyApi.TournamentStatus(LobbyApi.TournamentResult.UNVERIFIED));
                    }
                }
            }
        });
    }

    static LoadAction loadFailureAction(int code, boolean betweenRounds, boolean withinWindow, int tries) {
        boolean temporary = code == 0 || code == 408 || (code >= 500 && code < 600);
        if (!betweenRounds || !temporary) return LoadAction.SHOW_ERROR;
        // A persistent outage must not start a fight on a local error countdown.
        return withinWindow && tries < BETWEEN_ROUND_TRIES
            ? LoadAction.RETRY_OFFERS : LoadAction.ROUTE_RESULT;
    }

    private void routeResult(LobbyApi.TournamentStatus status) {
        switch (status.result()) {
            case ACTIVE_FIGHT -> TournamentScreen.resumeFight(game, status.players());
            // A manual retry replaces the old shop, which has already been disposed.
            case RUNNING -> game.goTo(new ShopScreen(game, players, losers));
            case WON -> game.goTo(new FinalWinner(game));
            case LOST -> {
                var current = game.getScreen();
                LobbyApi.quit(() -> {
                    if (game.getScreen() == current) game.goTo(new HomeScreen(game));
                });
            }
            case EXPIRED -> game.goTo(new HomeScreen(game));
            case UNREACHABLE, UNVERIFIED -> game.goTo(new ResultUnavailableScreen(game,
                LobbyApi.TournamentResult.UNVERIFIED, this::routeResult));
        }
    }

    enum LoadAction { RETRY_OFFERS, SHOW_ERROR, ROUTE_RESULT }

    static LoadAction conflictAction(LobbyApi.TournamentResult result, int tries, boolean betweenRounds) {
        int maxTries = betweenRounds ? BETWEEN_ROUND_TRIES : MAX_LOAD_TRIES;
        return switch (result) {
            case RUNNING -> tries < maxTries ? LoadAction.RETRY_OFFERS : LoadAction.SHOW_ERROR;
            // An unknown outcome must end at manual recovery, never the timed error screen.
            case UNREACHABLE, UNVERIFIED -> tries < maxTries ? LoadAction.RETRY_OFFERS : LoadAction.ROUTE_RESULT;
            case ACTIVE_FIGHT, EXPIRED, WON, LOST -> LoadAction.ROUTE_RESULT;
        };
    }

    private void retryOffers() {
        Timer.schedule(new Timer.Task() {
            @Override
            public void run() {
                if (!disposed && !selectionMade) {
                    loadOffers();
                }
            }
        }, 1f);
    }

    // creates one button per offer with damage, energy and speed
    private void showOffers(List<AbilityDTO> newOffers) {
        offers.clear();
        offers.addAll(newOffers);
        buttonTable.clearChildren();

        for (AbilityDTO perk : offers) {

            String text =
                perk.name()
                    + "\nDamage: " + perk.baseDamage()
                    + "   Energy: " + perk.energyCost()
                    + "\nSpeed: " + perk.speed();

            TextButton perkButton = new TextButton(text, buttonStyle);

            perkButton.getLabel().setFontScale(1.1f);

            perkButton.addListener(new ChangeListener() {

                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    pick(perk, perkButton);
                }
            });

            buttonTable.add(perkButton)
                .width(230)
                .height(85)
                .padBottom(30)
                .row();
        }

        buttonTable.pack();
        layoutUi();
    }

    // shown on the pinboard instead of the offers when the shop could not be loaded
    private void showError(String message) {
        resolvingConflict = false;
        Gdx.app.error("ShopScreen", "Shop could not be loaded: " + message);
        offers.clear();
        buttonTable.clearChildren();

        if (errorLabel == null) {
            Label.LabelStyle errorStyle = new Label.LabelStyle(skin.get(Label.LabelStyle.class));
            errorStyle.fontColor = Color.BLACK;
            errorLabel = new Label("", errorStyle);
            errorLabel.setFontScale(1.3f);
            errorLabel.setWrap(true);
            errorLabel.setAlignment(Align.center);
            errorLabel.setWidth(280);
            stage.addActor(errorLabel);
        }
        errorLabel.setText("Shop could not be loaded.\n" + message);
        errorLabel.setHeight(errorLabel.getPrefHeight());
        layoutUi();
    }

    // a tap picks the offer; the server only accepts one pick per shop phase
    private void pick(AbilityDTO perk, TextButton button) {
        // Queued input can arrive before the first render after wake.
        if (disposed || picked || selectionMade || closedByServer
            || (deadlineNanos != null && secondsRemaining(deadlineNanos, game.elapsedNanos()) == 0f)) {
            return;
        }
        markPicked(button);

        ShopApi.select(lobbyId, stateVersion, offers.indexOf(perk), new ShopApi.SelectListener() {
            @Override
            public void selected() {
                Gdx.app.log("ShopScreen", "Server accepted pick: " + perk.name());
            }

            @Override
            public void failed(int code, String message) {
                Gdx.app.error("ShopScreen", "Pick not accepted: " + message);
                // no connection -> let the player try again; 409 -> shop is over or already picked
                if (code == 0 && !disposed && !selectionMade) {
                    unmarkPicked();
                }
            }
        });
    }

    // the server closes the shop early when everyone picked; then GET /api/shop answers 409
    private void checkShopStillOpen() {
        checkRunning = true;
        ShopApi.load(game::elapsedNanos, new ShopApi.LoadListener() {
            @Override
            public void loaded(ShopDTO shop) {
                checkRunning = false; // still open, keep waiting
            }

            @Override
            public void failed(int code, String message) {
                checkRunning = false;
                if (code == 409) {
                    closedByServer = true; // shop is over -> battle starts in render()
                }
            }
        });
    }

    // greys out the picked button and locks the others
    private void markPicked(TextButton button) {
        picked = true;
        for (Actor child : buttonTable.getChildren()) {
            if (child == button) {
                child.setColor(0.55f, 0.55f, 0.55f, 1f); // picked: grey
            } else {
                child.setColor(1f, 1f, 1f, 0.6f);         // not picked: faded
            }
        }
    }

    private void unmarkPicked() {
        picked = false;
        for (Actor child : buttonTable.getChildren()) {
            child.setColor(1f, 1f, 1f, 1f);
        }
    }

    // the screen height is only known after resize, so positions are set here
    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        layoutUi();
    }

    // places title, timer and the offers on the matching parts of the background
    private void layoutUi() {
        if (title == null) {
            return;
        }

        float w = stage.getViewport().getWorldWidth();
        float h = stage.getViewport().getWorldHeight();

        title.setPosition((w - title.getWidth()) / 2, h * TITLE_Y - title.getHeight() / 2);
        timerLabel.setPosition((w - timerLabel.getWidth()) / 2, h * TIMER_Y - timerLabel.getHeight() / 2);
        buttonTable.setPosition((w - buttonTable.getWidth()) / 2, h * BUTTONS_Y - buttonTable.getHeight() / 2);
        if (errorLabel != null) {
            errorLabel.setPosition((w - errorLabel.getWidth()) / 2, h * BUTTONS_Y - errorLabel.getHeight() / 2);
        }
    }

    // countdown and screen transition
    @Override
    public void render(float delta) {

        super.render(delta);

        if (selectionMade || resolvingConflict) {
            return;
        }

        // count down to the server's deadline (15 local seconds until the offers are loaded)
        if (deadlineNanos != null) {
            timeLeft = secondsRemaining(deadlineNanos, game.elapsedNanos());
        } else if (losers == null || errorLabel != null || !offers.isEmpty()) {
            // between rounds: do not count down while we wait for the server to open the shop
            timeLeft -= delta;
        }

        // nothing picked shortly before the end -> take the first offer once (sent before the deadline)
        if (!picked && !autoPickDone && !offers.isEmpty() && inAutoPickWindow(timeLeft)) {
            autoPickDone = true;
            pick(offers.get(0), (TextButton) buttonTable.getChildren().get(0));
        }

        // after picking, ask the server once per second if the shop is still open
        if (picked && !checkRunning && timeLeft > 0f && !closedByServer) {
            checkTimer += delta;
            if (checkTimer >= CHECK_INTERVAL_SECONDS) {
                checkTimer = 0f;
                checkShopStillOpen();
            }
        }

        if (timeLeft <= 0 || closedByServer) {
            timeLeft = 0;
            selectionMade = true;

            // own character and a placeholder enemy; the battle screen replaces them with the server's characters
            GameCharacter own = GameCharacter.ALL.get(Session.getSelectedCharacterId());
            GameCharacter enemy = GameCharacter.ALL.get(
                (own.index + 1) % GameCharacter.ALL.size());
            if (losers != null) {
                // zwischen den Runden: alten Baum mit ausgegrauten Verlierern zeigen
                game.goTo(new TournamentScreen(game, players, losers));
            } else {
                game.goTo(new TournamentScreen(game, players));
            }
        }

        if (timerLabel != null) {
            timerLabel.setText((int) Math.ceil(timeLeft));
        }
    }

    @Override
    public void dispose() {

        disposed = true;
        super.dispose();

        if (backgroundTexture != null) {
            backgroundTexture.dispose();
        }

        if (buttonTexture != null) {
            buttonTexture.dispose();
        }
    }
}
