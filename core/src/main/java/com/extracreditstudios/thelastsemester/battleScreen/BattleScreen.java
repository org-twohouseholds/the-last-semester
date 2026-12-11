package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.tournament.FinalWinner;
import com.extracreditstudios.thelastsemester.screens.tournament.ResultScreen;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;

import java.util.List;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;

public class BattleScreen extends ScreenAdapter {

    // minimum visible world size. ExtendViewport grows the world beyond this size.
    private static final float WORLD_W = 400f;
    private static final float WORLD_H = 700f;

    private static final String FONT_PATH =
        "finaldesign_data/PatrickHand-Regular.fnt";
    private static final String BUTTON_PATH =
        "finaldesign_data/button_yellow.png";
    private static final String FONT_PNG_PATH =
        "finaldesign_data/PatrickHand-Regular.png";

    private static final float ATTACK_FONT_SCALE = 0.7f;
    private static final float ROUND_DURATION = BalanceConfig.FIGHT_MILLIS / 1000f;

    private static final float POLL_INTERVAL = 0.5f;
    private static final boolean USE_FAKE = false;   // false = echter Server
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
    private RoundTimerView roundTimerView;
    private StatusBarsView statusBarsView;
    private CountdownView countdownView;
    private AttackButtonsView attackButtonsView;
    private PerkAnimation perkAnimation;
    private PassiveAnimation passiveAnimation;

    // server state
    private MatchDTO snapshot;
    private long clockOffset;          // serverTime - local time
    private float pollTimer = 0f;
    private boolean hadSnapshot = false;

    // short pause after the last hit, so the final animation is visible
    private float finishDelay = 1.5f;
    private boolean battleFinished = false;
    private boolean actionPending = false;

    private String lobbyId;


    public BattleScreen(TheLastSemesterGame game, String[] players, GameCharacter playerCharacter,
                        GameCharacter enemyCharacter) {
        this.game = game;
        this.players = players;
        this.playerCharacter = playerCharacter;
        this.enemyCharacter = enemyCharacter;
    }

    @Override
    public void show() {

        viewport = new ExtendViewport(WORLD_W, WORLD_H);
        stage = new Stage(viewport);
        drawables = new UiDrawableFactory();
        loadResources();

        sceneView = new SceneView(stage, playerCharacter, enemyCharacter);
        sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());

        roundTimerView = new RoundTimerView(stage, drawables, ROUND_DURATION);
        statusBarsView = new StatusBarsView(stage, drawables, attackFont);

        // beide Balken auf gleiche Höhe setzen, knapp über dem Kopf der größeren Figur
        float top = Math.max(sceneView.getPlayer().getTop(), sceneView.getEnemy().getTop());
        statusBarsView.layout(viewport.getWorldHeight(), top);

        countdownView = new CountdownView(stage, attackFont);
        perkAnimation = new PerkAnimation(stage, attackFont);
        passiveAnimation = new PassiveAnimation(stage, attackFont);
        Gdx.input.setInputProcessor(stage);

        // Lobby-ID vom Server holen, wird beim Senden einer Attacke gebraucht
        LobbyApi.getLobbyId(new LobbyApi.LobbyIdListener() {
            @Override
            public void received(String lobbyId) {
                BattleScreen.this.lobbyId = lobbyId;
                //Debug Ausgabe, später löschen
                Gdx.app.log("BattleScreen", "Echte Lobby-ID: " + BattleScreen.this.lobbyId);
            }

            @Override
            public void failed(String message) {
                Gdx.app.error("BattleScreen", message);
            }
        });
        //fürs testen, später löschen
        if (USE_FAKE) {
            applySnapshot(fakeMatch());
        }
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

    // updates battle state and UI, then renders the screen
    @Override
    public void render(float delta) {

        ScreenUtils.clear(0, 0, 0, 1);
        delta = Math.min(delta, 0.05f);

        //if Abfrage fürs testen, später löschen
        if (!USE_FAKE) {
            pollServer(delta);
        }
        updateUi();
        checkBattleEnd(delta);

        stage.act(delta);
        stage.draw();
    }

    // asks the server for the current match state a few times per second
    private void pollServer(float delta) {
        if (battleFinished || (snapshot != null && snapshot.status() == MatchStatus.FINISHED)) {
            return;
        }

        pollTimer += delta;
        if (pollTimer < POLL_INTERVAL) {
            return;
        }
        pollTimer = 0f;

        FightApi.poll(new FightApi.PollListener() {
            @Override
            public void onSnapshot(MatchDTO m) {
                hadSnapshot = true;
                applySnapshot(m);
            }
            @Override
            public void onNoMatch() {
                // TODO: if (hadSnapshot) zurueck zur Lobby / zum Hauptmenue
            }
            @Override
            public void onError(String msg) {
                Gdx.app.error("BattleScreen", msg);
            }
        });
    }

    // stores a new snapshot, ignores outdated ones
    private void applySnapshot(MatchDTO m) {
        if (m.myAbilities() == null) {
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
        // neuen Stand speichern und Serveruhr gegen lokale Uhr abgleichen
        snapshot = m;
        clockOffset = m.serverTimeMillis() - System.currentTimeMillis();

        // the buttons need the abilities, so they are created with the first snapshot
        if (attackButtonsView == null) {
            attackButtonsView = new AttackButtonsView(
                stage, attackButtonTexture, attackFont,
                m.myAbilities(), this::onAttackClicked
            );

            if (!USE_FAKE
                && !m.self().characterName().isEmpty()
                    && !m.opponent().characterName().isEmpty()) {
                sceneView.setCharacters(
                    GameCharacter.byName(m.self().characterName()),
                    GameCharacter.byName(m.opponent().characterName()));
                sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());
            }
            //TODo: kommt wahrscheinlich an eine andere Stelle
            String playerName = m.self().characterName().isEmpty()
                ? playerCharacter.displayName : m.self().characterName();
            String enemyName = m.opponent().characterName().isEmpty()
                ? enemyCharacter.displayName : m.opponent().characterName();

            passiveAnimation.play(sceneView.getPlayer(), playerName);
            passiveAnimation.play(sceneView.getEnemy(), enemyName);
        }
    }


    // Rechnet aus, wie viele Sekunden noch bis zu einem Zeitpunkt vom Server übrig sind
    private float secondsUntil(Long deadline) {
        if (deadline == null) {
            return 0f;
        }
        long serverNow = System.currentTimeMillis() + clockOffset;
        return Math.max(0f, (deadline - serverNow) / 1000f);
    }

    // TODO: Wechselt nach dem Kampf zum Ergebnis-Screen?
    private void finishBattle(boolean userWon) {
        int myHp = snapshot.self().currentHP();
        int enemyHp = snapshot.opponent().currentHP();

        game.goTo(new ResultScreen(game,
            userWon ? ResultScreen.ResultType.ROUND_WON : ResultScreen.ResultType.ELIMINATED,
            GameCharacter.ALL.get(Session.getSelectedCharacterId()),
            new int[]{myHp},
            userWon ? -1 : enemyHp,
            players));
    }

    // updates all UI elements with the latest server data
    private void updateUi() {
        MatchDTO m = snapshot;
        if (m == null) {
            return;
        }
        float turnLeft = secondsUntil(m.turnDeadlineMillis());

        statusBarsView.update(m);
        attackButtonsView.update(m, turnLeft <= 0f);
        countdownView.update(turnLeft);
        roundTimerView.update(secondsUntil(m.matchDeadlineMillis()));
        // TODO: animations from m.lastTurnEvents() once the server fills them
    }

    // Wird beim Klick auf einen Attack-Button aufgerufen, schickt gewählte Attacke an Server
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
        //später löschen
        if (USE_FAKE) {
            return;
        }

        if (lobbyId == null) {
            Gdx.app.error("BattleScreen", "Lobby-ID ist noch nicht geladen.");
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
                    Gdx.app.log("BattleScreen", "Fähigkeit erfolgreich gesendet");
                    // Der nächste Poll liefert den aktualisierten Zustand.
                }

                @Override
                public void onError(int statusCode) {
                    Gdx.app.error("BattleScreen",
                        "Fähigkeit konnte nicht gesendet werden: " + statusCode);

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
    // Wartet nach dem Kampfende kurz, damit der letzte Schlag sichtbar bleibt
    // wechselt dann zum Endscreen mit dem Gewinner
    private void checkBattleEnd(float delta) {
        if (battleFinished || snapshot == null || snapshot.status() != MatchStatus.FINISHED) {
            return;
        }
        finishDelay -= delta;
        if (finishDelay > 0f) {
            return;
        }
        battleFinished = true;

        MatchDTO m = snapshot;
        boolean won = m.winnerId() != null && m.winnerId().equals(m.self().combatantId());
        GameCharacter winner = won ? playerCharacter : enemyCharacter;

        game.goTo(new FinalWinner(game, winner));
    }

    // test data, used while USE_FAKE is true, delete later
    private static MatchDTO fakeMatch() {
        long now = System.currentTimeMillis();
        return new MatchDTO("m1", 1, MatchStatus.IN_PROGRESS, 1, now,
            now + BalanceConfig.TURN_MILLIS, now + BalanceConfig.FIGHT_MILLIS,
            new CombatantDTO("p1", "The Bitter One", "Du", BalanceConfig.MAX_HP, 80,
                BalanceConfig.MAX_ENERGY, 6),
            new CombatantDTO("p2","The Hacker", "Gegner", BalanceConfig.MAX_HP, 50,
                BalanceConfig.MAX_ENERGY, BalanceConfig.MAX_ENERGY),
            List.of(
                new AbilityDTO("Basic Attack", 15, 0, 5, ""),
                new AbilityDTO("Copy & Paste", 30, 4, 7, ""),
                new AbilityDTO("Deadline Panic", 50, 8, 8, ""),
                new AbilityDTO("All-Nighter", 45, 7, 4, "")),
        null, false, List.of(), null);
    }

    // Passt Viewport, Figuren und Balken an, wenn sich die Fenstergröße ändert.
    @Override
    public void resize(int width, int height) {
        if (viewport != null) {
            viewport.update(width, height, true);

            if (sceneView != null) {
                sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());

                // Balken neu über die größere Figur setzen (erst nach dem Layout der Figuren)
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
        if (passiveAnimation != null) passiveAnimation.dispose();
        if (attackFont != null) attackFont.dispose();
        if (attackButtonTexture != null) attackButtonTexture.dispose();
        if (fontTexture != null) fontTexture.dispose();
    }
}
