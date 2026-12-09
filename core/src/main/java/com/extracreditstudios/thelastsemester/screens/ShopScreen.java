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
import com.extracreditstudios.thelastsemester.battleScreen.Attack;
import com.extracreditstudios.thelastsemester.battleScreen.BattleScreen;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;
import com.extracreditstudios.thelastsemester.shared.model.Ability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ShopScreen extends BaseScreen {

    private Texture backgroundTexture;
    private Texture buttonTexture;

    private final String[] players;
    private AbilityDTO selectedPerk = null;
    private TextButton selectedButton = null;
    private TextButton.TextButtonStyle buttonStyle;

    private Label timerLabel;
    private Label title;
    private Table cpTable;
    private Table buttonTable;

    private float timeLeft = 15f;
    private boolean selectionMade = false; // shop is over, battle starts
    private boolean picked = false;        // an offer was chosen, buttons are locked
    private boolean disposed = false;

    // server connection (see ShopApi); without server the shop uses local offers
    private static final int NUMBER_OF_OFFERS = 2;
    private static final int MAX_LOAD_TRIES = 3;
    private static final float AUTO_PICK_SECONDS = 1f; // pick before the server deadline
    private static final float CHECK_INTERVAL_SECONDS = 1f;
    private boolean online = false;
    private int loadTries = 0;
    private boolean autoPickDone = false;
    private float checkTimer = 0f;
    private boolean checkRunning = false;
    private boolean closedByServer = false; // server ended the shop early (everyone picked)
    private String lobbyId;
    private long stateVersion;
    private Long deadlineMillis;

    // UI positions as a share of the screen height (0 = bottom, 1 = top).
    // They match the shop background: chalkboard, small CP sign, pinboard.
    private static final float TITLE_Y = 0.91f;
    private static final float TIMER_Y = 0.845f;
    private static final float CP_Y = 0.72f;
    private static final float BUTTONS_Y = 0.47f;

    private final List<AbilityDTO> offers = new ArrayList<>();

    public ShopScreen(TheLastSemesterGame game, String[] players) {
        super(game);
        this.players = players;
    }

    // offers without server: random perks from the game logic (GameContent), without ones you already have
    private List<AbilityDTO> localOffers() {
        List<AbilityDTO> pool = new ArrayList<>();
        for (Ability perk : GameContent.perkPool()) {
            boolean owned = game.getUnlockedAttacks().stream()
                .anyMatch(attack -> attack.name.equals(perk.name()));
            if (!owned) {
                pool.add(perk.toDTO());
            }
        }
        Collections.shuffle(pool);
        return pool.subList(0, Math.min(NUMBER_OF_OFFERS, pool.size()));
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

        // CP display
        Label.LabelStyle cpStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        cpStyle.fontColor = Color.WHITE;

        Label cpLabel = new Label("CP: " + game.getCP(), cpStyle);
        cpLabel.setFontScale(1.8f);

        // the CP sign is part of the background image now, no extra box needed
        cpTable = new Table();
        cpTable.add(cpLabel).expand().center();
        cpTable.setSize(160, 50);
        stage.addActor(cpTable);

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

        layoutUi();
        loadOffers();
    }

    // ---------- offers ----------

    // asks the server for this player's offers; falls back to local offers if that fails
    private void loadOffers() {
        loadTries++;
        ShopApi.load(new ShopApi.LoadListener() {
            @Override
            public void loaded(ShopDTO shop) {
                if (disposed || selectionMade) {
                    return;
                }
                if (shop.offers().isEmpty()) {
                    Gdx.app.log("ShopScreen", "Server sent no offers, using local offers");
                    showOffers(localOffers());
                    return;
                }
                online = true;
                lobbyId = shop.lobbyId();
                stateVersion = shop.stateVersion();
                deadlineMillis = shop.deadlineMillis();
                showOffers(shop.offers());

                // already picked earlier in this shop phase (e.g. screen opened again)
                Integer selected = shop.selectedOfferIndex();
                if (selected != null && selected >= 0 && selected < buttonTable.getChildren().size) {
                    markPicked(offers.get(selected), (TextButton) buttonTable.getChildren().get(selected));
                }
            }

            @Override
            public void failed(int code, String message) {
                if (disposed || selectionMade) {
                    return;
                }
                // 409 right at the start: the server may not have opened the shop yet -> try again
                if (code == 409 && loadTries < MAX_LOAD_TRIES) {
                    Timer.schedule(new Timer.Task() {
                        @Override
                        public void run() {
                            if (!disposed && !selectionMade) {
                                loadOffers();
                            }
                        }
                    }, 1f);
                    return;
                }
                Gdx.app.log("ShopScreen", "Shop offline (" + message + "), using local offers");
                showOffers(localOffers());
            }
        });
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

    // a tap picks the offer; the server only accepts one pick per shop phase
    private void pick(AbilityDTO perk, TextButton button) {
        if (picked || selectionMade) {
            return;
        }
        markPicked(perk, button);

        if (!online) {
            return; // local shop: the pick is used when the timer ends
        }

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
        ShopApi.load(new ShopApi.LoadListener() {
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
    private void markPicked(AbilityDTO perk, TextButton button) {
        picked = true;
        selectedPerk = perk;
        selectedButton = button;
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
        selectedPerk = null;
        selectedButton = null;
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

    // places title, timer, CP and the offers on the matching parts of the background
    private void layoutUi() {
        if (title == null) {
            return;
        }

        float w = stage.getViewport().getWorldWidth();
        float h = stage.getViewport().getWorldHeight();

        title.setPosition((w - title.getWidth()) / 2, h * TITLE_Y - title.getHeight() / 2);
        timerLabel.setPosition((w - timerLabel.getWidth()) / 2, h * TIMER_Y - timerLabel.getHeight() / 2);
        cpTable.setPosition((w - cpTable.getWidth()) / 2, h * CP_Y - cpTable.getHeight() / 2);
        buttonTable.setPosition((w - buttonTable.getWidth()) / 2, h * BUTTONS_Y - buttonTable.getHeight() / 2);
    }

    // countdown and screen transition
    @Override
    public void render(float delta) {

        super.render(delta);

        if (selectionMade) {
            return;
        }

        // with server: count down to the server's deadline, otherwise 15 local seconds
        if (online && deadlineMillis != null) {
            timeLeft = Math.max(0f, (deadlineMillis - System.currentTimeMillis()) / 1000f);
        } else {
            timeLeft -= delta;
        }

        // nothing picked shortly before the end -> take the first offer once (sent before the deadline)
        if (!picked && !autoPickDone && !offers.isEmpty() && timeLeft <= AUTO_PICK_SECONDS) {
            autoPickDone = true;
            pick(offers.get(0), (TextButton) buttonTable.getChildren().get(0));
        }

        // after picking, ask the server once per second if the shop is still open
        if (online && picked && !checkRunning) {
            checkTimer += delta;
            if (checkTimer >= CHECK_INTERVAL_SECONDS) {
                checkTimer = 0f;
                checkShopStillOpen();
            }
        }

        if (timeLeft <= 0 || closedByServer) {
            timeLeft = 0;
            selectionMade = true;

            // the battle screen still uses its own Attack list (no speed yet)
            if (selectedPerk != null) {
                game.addAttack(new Attack(
                    selectedPerk.name(), selectedPerk.baseDamage(), selectedPerk.energyCost()));
            }

            game.goTo(
                new BattleScreen(game, players));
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
