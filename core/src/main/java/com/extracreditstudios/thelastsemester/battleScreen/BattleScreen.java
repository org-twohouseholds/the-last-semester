package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;

public class BattleScreen extends ScreenAdapter {

    // minimum visible world size. ExtendViewport grows the world beyond this size.
    private static final float WORLD_W = 400f;
    private static final float WORLD_H = 700f;
    // the world never gets wider than this (0 = no limit for the height). On wider screens
    // (tablets) the battle is shown in the middle with bars on the sides, so the arena and
    // the characters look the same as on a phone.
    private static final float MAX_WORLD_W = WORLD_W;

    private static final String FONT_PATH = "finaldesign_data/PatrickHand-Regular.fnt";
    private static final String BUTTON_PATH = "finaldesign_data/button_yellow.png";
    private static final String FONT_PNG_PATH = "finaldesign_data/PatrickHand-Regular.png";

    private static final float ATTACK_FONT_SCALE = 0.7f;
    private static final float ROUND_DURATION = BalanceConfig.FIGHT_MILLIS / 1000f;

    private static final float POLL_INTERVAL = 0.5f;
    private final GameCharacter playerCharacter;
    private final GameCharacter enemyCharacter;
    private final TheLastSemesterGame game;
    private final String[] players;

    // Scene2D (one shared viewport)
    private Viewport viewport;
    private Stage stage;
    private UiDrawableFactory drawables;
    private BitmapFont attackFont;
    private Texture fontTexture;
    private Texture attackButtonTexture;
    private SceneView sceneView;
    private MatchTimerView matchTimerView;
    private StatusBarsView statusBarsView;
    private CountdownView countdownView;
    private AttackButtonsView attackButtonsView;
    private PerkAnimation perkAnimation;
    private PassiveAnimation passiveAnimation;
    private TurnLabel turnLabel;
    private KnockoutAnimation knockoutAnimation;

    // plays the attacks of a turn / handles the end of the battle (created with the first snapshot)
    private AttackPhase attackPhase;
    private BattleEnding ending;

    // server state
    private MatchDTO snapshot;
    private long clockOffset;          // serverTime - local time
    private float pollTimer = 0f;

    private boolean actionPending = false;
    // matchId of the last match whose result was already shown (survives new BattleScreens)
    private static String lastFinishedMatchId = null;

    private String lobbyId;

    private BattleRecovery recovery;
    private Table timeoutMenu;
    private static final String WAITING_TEXT = "Waiting for the next round...";

    public BattleScreen(TheLastSemesterGame game, String[] players, GameCharacter playerCharacter,
                        GameCharacter enemyCharacter) {
        this.game = game;
        this.players = players;
        this.playerCharacter = playerCharacter;
        this.enemyCharacter = enemyCharacter;
    }

    @Override
    public void show() {

        recovery = new BattleRecovery(System.nanoTime(), LobbyApi::quit, () -> {
            if (game.getScreen() != this) return;
            Session.setLobbyId(null);
            game.goTo(new HomeScreen(game));
        });
        viewport = new ExtendViewport(WORLD_W, WORLD_H, MAX_WORLD_W, 0);
        stage = new Stage(viewport);
        drawables = new UiDrawableFactory();
        loadResources();

        sceneView = new SceneView(stage, playerCharacter, enemyCharacter);
        sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());

        matchTimerView = new MatchTimerView(stage, drawables, ROUND_DURATION);
        statusBarsView = new StatusBarsView(stage, drawables, attackFont);

        // put both bars at the same height, just above the head of the taller character
        float top = Math.max(sceneView.getPlayer().getTop(), sceneView.getEnemy().getTop());
        statusBarsView.layout(viewport.getWorldHeight(), top);

        countdownView = new CountdownView(stage, attackFont);
        perkAnimation = new PerkAnimation(stage, attackFont);
        passiveAnimation = new PassiveAnimation(stage, attackFont);
        Gdx.input.setInputProcessor(stage);

        lobbyId = Session.getLobbyId();
        if (lobbyId == null || lobbyId.isBlank()) {
            lobbyId = null;
            requestLobbyId();
        } else {
            BattleEnding.setLobby(lobbyId);
        }
    }

    private boolean active() {
        return game.getScreen() == this && recovery.active();
    }

    private void requestLobbyId() {
        if (!active()) return;
        LobbyApi.getLobbyId(new LobbyApi.LobbyIdListener() {
            @Override
            public void received(String lobbyId) {
                if (!active()) return;
                if (lobbyId == null || lobbyId.isBlank()) {
                    failed("Missing lobby ID");
                    return;
                }
                BattleScreen.this.lobbyId = lobbyId;
                Session.setLobbyId(lobbyId);
                BattleEnding.setLobby(lobbyId);
            }

            @Override
            public void noLobby(String message) {
                if (!active()) return;
                if (snapshot == null) recovery.lobbyGone();
                else failed(message);
            }

            @Override
            public void failed(String message) {
                if (!active()) return;
                Gdx.app.error("BattleScreen", message);
                // Only retry after the previous request completes. Stage actions
                // stop when we leave the battle, and never replay a tap.
                stage.addAction(com.badlogic.gdx.scenes.scene2d.actions.Actions.delay(
                    1f, com.badlogic.gdx.scenes.scene2d.actions.Actions.run(BattleScreen.this::requestLobbyId)));
            }
        });
    }

    private void loadResources() {

        // Load the font page, make the letters white
        Pixmap pixmap = new Pixmap(Gdx.files.internal(FONT_PNG_PATH));

        for (int y = 0; y < pixmap.getHeight(); y++) {
            for (int x = 0; x < pixmap.getWidth(); x++) {
                int alpha = pixmap.getPixel(x, y) & 0xFF;
                pixmap.drawPixel(x, y, 0xFFFFFF00 | alpha);
            }
        }

        // loads font and button textures used by battle screen
        fontTexture = new Texture(pixmap);
        pixmap.dispose();
        fontTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        attackFont = new BitmapFont(
            Gdx.files.internal(FONT_PATH),
            new TextureRegion(fontTexture),
            false
        );
        attackFont.getData().setScale(ATTACK_FONT_SCALE);
        attackButtonTexture = new Texture(Gdx.files.internal(BUTTON_PATH));
    }

    // Keep the initial wait visible and bounded, even when requests time out.
    @Override
    public void render(float delta) {

        ScreenUtils.clear(0, 0, 0, 1);
        delta = Math.min(delta, 0.05f);

        if (recovery.leaving()) {
            drawWaitingText("Leaving...");
            return;
        }
        if (snapshot == null && recovery.timeout(System.nanoTime())) {
            if (timeoutMenu == null) showTimeoutMenu();
            stage.act(delta);
            stage.draw();
            return;
        }
        if (recovery.canPoll()) pollServer(delta);

        if (snapshot == null) {
            stage.act(delta);
            drawWaitingText(recovery.betweenRounds() ? WAITING_TEXT : "Connecting to match...");
            return;
        }

        updateUi();
        checkBattleEnd();
        stage.act(delta);
        stage.draw();
        if (lobbyId == null) {
            Batch batch = stage.getBatch();
            batch.begin();
            attackFont.draw(batch, "Reconnecting to lobby...", 0f, viewport.getWorldHeight() / 2f,
                viewport.getWorldWidth(), Align.center, false);
            batch.end();
        }
    }

    // asks the server for the current match state a few times per second
    private void pollServer(float delta) {
        if ((ending != null && ending.isStarted())
            || (snapshot != null && snapshot.status() == MatchStatus.FINISHED)) {
            return;
        }

        pollTimer += delta;
        if (pollTimer < POLL_INTERVAL) {
            return;
        }
        pollTimer = 0f;

        boolean initialPoll = snapshot == null;
        FightApi.poll(new FightApi.PollListener() {
            @Override
            public void onSnapshot(MatchDTO m) {
                if (active()) applySnapshot(m);
            }

            @Override
            public void onNoMatch() {
                if (!active()) return;
                if (snapshot == null) {
                    checkMembership();
                } else if (!initialPoll && ending != null) {
                    ending.matchGone(snapshot);
                }
            }

            @Override
            public void onError(String msg) {
                if (active()) Gdx.app.error("BattleScreen", msg);
            }
        });
    }

    // A fight 409 can race a round transition. Keep the original deadline.
    private void checkMembership() {
        if (!recovery.canPoll()) return;
        recovery.checkBracket();
        LobbyApi.getBracket(new LobbyApi.BracketListener() {
            @Override
            public void received(LobbyApi.BracketInfo info) {
                if (active() && snapshot == null) {
                    recovery.bracketReceived(info, Session.getUsername());
                }
            }

            @Override
            public void noLobby(String message) {
                if (active() && snapshot == null) recovery.lobbyGone();
            }

            @Override
            public void failed(String message) {
                if (!active() || snapshot != null) return;
                recovery.finishBracketCheck();
                Gdx.app.error("BattleScreen", message);
            }
        });
    }

    private void showTimeoutMenu() {
        timeoutMenu = new Table();
        timeoutMenu.setFillParent(true);
        timeoutMenu.setBackground(drawables.solid(Color.BLACK, 0));
        timeoutMenu.add(new Label("Match connection timed out", new Label.LabelStyle(attackFont, Color.WHITE)))
            .padBottom(20).row();
        addTimeoutButton("Retry", () -> recovery.retry(() ->
            game.goTo(new BattleScreen(game, players, playerCharacter, enemyCharacter))));
        addTimeoutButton("Quit tournament", recovery::leave);
        stage.addActor(timeoutMenu);
    }

    private void addTimeoutButton(String text, Runnable action) {
        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
        style.up = new TextureRegionDrawable(new TextureRegion(attackButtonTexture));
        style.font = attackFont;
        style.fontColor = Color.BLACK;
        TextButton button = new TextButton(text, style);
        button.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (game.getScreen() == BattleScreen.this) action.run();
            }
        });
        timeoutMenu.add(button).size(240, 70).pad(5).row();
    }

    private void drawWaitingText(String text) {
        viewport.apply();
        Batch batch = stage.getBatch();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.begin();
        attackFont.draw(batch, text, 0f, viewport.getWorldHeight() / 2f,
            viewport.getWorldWidth(), Align.center, false);
        batch.end();
    }

    // stores a new snapshot, ignores outdated ones
    private void applySnapshot(MatchDTO m) {
        if (m.myAbilities() == null) {
            return;
        }

        // this match is finished and its result was already shown: ignore it and wait for the next match
        if (m.status() == MatchStatus.FINISHED && m.matchId().equals(lastFinishedMatchId)) {
            if (snapshot == null) recovery.previousMatchSeen();
            return;
        }

        // a new match appears: we won the old one, the server already prepared the next round
        if (snapshot != null && !m.matchId().equals(snapshot.matchId())) {
            ending.roundWon(snapshot);
            return;
        }

        if (snapshot != null && m.stateVersion() <= snapshot.stateVersion()) {
            return;
        }
        if (snapshot != null && m.turnNumber() != snapshot.turnNumber()) {
            actionPending = false;
        }
        if (m.mySubmittedAbility() != null) {
            actionPending = false;
        }
        // store the new state and compare the server clock with the local clock
        if (m.status() == MatchStatus.FINISHED) lastFinishedMatchId = m.matchId();
        snapshot = m;
        recovery.finishBracketCheck();
        clockOffset = m.serverTimeMillis() - System.currentTimeMillis();

        // a new perk from the shop: build the buttons again
        if (attackButtonsView != null && attackButtonsView.size() != m.myAbilities().size()) {
            attackButtonsView.remove();
            attackButtonsView = new AttackButtonsView(
                stage, attackButtonTexture, attackFont,
                m.myAbilities(), this::onAttackClicked
            );
        }

        // the buttons need the abilities, so they are created with the first snapshot
        if (attackButtonsView == null) {
            attackButtonsView = new AttackButtonsView(
                stage, attackButtonTexture, attackFont,
                m.myAbilities(), this::onAttackClicked
            );

            sceneView.setArena(m.matchId());
            turnLabel = new TurnLabel(stage, attackFont);
            knockoutAnimation = new KnockoutAnimation(stage, attackFont);
            attackPhase = new AttackPhase(stage, sceneView, statusBarsView, perkAnimation, turnLabel);
            ending = new BattleEnding(game, players, playerCharacter, stage, sceneView,
                knockoutAnimation, attackPhase);

            if (!m.self().characterName().isEmpty()
                && !m.opponent().characterName().isEmpty()) {
                sceneView.setCharacters(
                    GameCharacter.byName(m.self().characterName()),
                    GameCharacter.byName(m.opponent().characterName()));
                sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());
            }

            // TODO: Play them when passive actually triggers or delete them?
            String playerName = m.self().characterName().isEmpty()
                ? playerCharacter.displayName : m.self().characterName();
            String enemyName = m.opponent().characterName().isEmpty()
                ? enemyCharacter.displayName : m.opponent().characterName();

            passiveAnimation.play(sceneView.getPlayer(), playerName);
            passiveAnimation.play(sceneView.getEnemy(), enemyName);
        }

        // new events of a resolved turn: play them once
        attackPhase.playIfNew(m);
    }

    // Calculates how many seconds are left until a deadline from the server
    private float secondsUntil(Long deadline) {
        if (deadline == null) {
            return 0f;
        }
        long serverNow = System.currentTimeMillis() + clockOffset;
        return Math.max(0f, (deadline - serverNow) / 1000f);
    }

    // updates all UI elements with the latest server data
    private void updateUi() {
        MatchDTO m = snapshot;
        if (m == null) {
            return;
        }
        float turnLeft = secondsUntil(m.turnDeadlineMillis());

        statusBarsView.update(m);
        attackButtonsView.update(m, lobbyId == null || turnLeft <= 0f);
        countdownView.update(turnLeft);
        matchTimerView.update(secondsUntil(m.matchDeadlineMillis()));
    }

    // Called when an attack button is clicked, sends the chosen attack to the server
    private void onAttackClicked(int index) {
        MatchDTO m = snapshot;

        if (m == null
            || m.status() == MatchStatus.FINISHED
            || actionPending
            || m.mySubmittedAbility() != null) {
            return;
        }

        AbilityDTO ability = m.myAbilities().get(index);

        if (m.self().currentEnergy() < ability.energyCost()) {
            return;
        }

        if (lobbyId == null) {
            Gdx.app.error("BattleScreen", "Lobby ID is not loaded yet.");
            return;
        }
        actionPending = true;

        FightApi.selectAction(
            lobbyId,
            m.matchId(),
            m.turnNumber(),
            ability,
            new FightApi.SelectListener() {
                @Override
                public void onSuccess() {
                    Gdx.app.log("BattleScreen", "Ability sent successfully");
                    // the next poll returns the updated state
                }

                @Override
                public void onError(int statusCode) {
                    Gdx.app.error("BattleScreen",
                        "Ability could not be sent: " + statusCode);

                    actionPending = false;
                }

                @Override
                public void onFailure(String message) {
                    Gdx.app.error("BattleScreen", message);
                    actionPending = false;
                }
            }
        );
    }

    // when the match is finished, the ending (K.O., next screen) takes over
    private void checkBattleEnd() {
        if (ending == null || ending.isStarted() || snapshot == null
            || snapshot.status() != MatchStatus.FINISHED) {
            return;
        }
        ending.matchFinished(snapshot);
    }

    // Adjusts viewport, characters and bars when the window size changes
    @Override
    public void resize(int width, int height) {
        if (viewport != null) {
            viewport.update(width, height, true);

            if (sceneView != null) {
                sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());

                // put the bars above the taller character again (only after the characters are laid out)
                if (statusBarsView != null) {
                    float top = Math.max(sceneView.getPlayer().getTop(), sceneView.getEnemy().getTop());
                    statusBarsView.layout(viewport.getWorldHeight(), top);
                }
            }
        }
    }

    @Override
    public void dispose() {
        if (stage != null) stage.dispose();
        if (sceneView != null) sceneView.dispose();
        if (drawables != null) drawables.dispose();
        if (perkAnimation != null) perkAnimation.dispose();
        if (knockoutAnimation != null) knockoutAnimation.dispose();
        if (turnLabel != null) turnLabel.remove();
        if (passiveAnimation != null) passiveAnimation.dispose();
        if (attackFont != null) attackFont.dispose();
        if (attackButtonTexture != null) attackButtonTexture.dispose();
        if (fontTexture != null) fontTexture.dispose();
    }
}
