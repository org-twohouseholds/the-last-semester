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
    private static final int EARNED_POINTS = 30;    // TODO: klaeren
    private GameCharacter playerCharacter;
    private GameCharacter enemyCharacter;
    private final int playerCharacterId;
    private final int enemyCharacterId;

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

    // TODO: take the character names from the character selection
    //private static final String PLAYER_CHARACTER = "The Bitter One";
    //private static final String ENEMY_CHARACTER = "The Hacker";

    private final String PLAYER_CHARACTER =
        GameCharacter.ALL.get(Session.getSelectedCharacterId()).displayName;
    private final String ENEMY_CHARACTER =
        GameCharacter.ALL.get((Session.getSelectedCharacterId() + 1) % GameCharacter.ALL.size()).displayName;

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

    private String lobbyId;


    public BattleScreen(TheLastSemesterGame game, String[] players, int playerCharacterId, int enemyCharacterId) {
        this.game = game;
        this.players = players;
        this.playerCharacterId = playerCharacterId;
        this.enemyCharacterId = enemyCharacterId;
    }

    public BattleScreen(TheLastSemesterGame game, String[] players) {
        this(game, players, 2, 4);
    }

    @Override
    public void show() {

        viewport = new ExtendViewport(WORLD_W, WORLD_H);
        stage = new Stage(viewport);
        drawables = new UiDrawableFactory();
        loadResources();

        playerCharacter = GameCharacter.ALL.get(playerCharacterId - 1);
        enemyCharacter = GameCharacter.ALL.get(enemyCharacterId - 1);

        sceneView = new SceneView(stage, playerCharacter, enemyCharacter);
        sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());

        roundTimerView = new RoundTimerView(stage, drawables, ROUND_DURATION);
        statusBarsView = new StatusBarsView(stage, drawables, attackFont);
        countdownView = new CountdownView(stage, attackFont);
        perkAnimation = new PerkAnimation(stage, attackFont);
        passiveAnimation = new PassiveAnimation(stage, attackFont);
        Gdx.input.setInputProcessor(stage);

        LobbyApi.getLobbyId(new LobbyApi.LobbyIdListener() {
            @Override
            public void received(String lobbyId) {
                BattleScreen.this.lobbyId = lobbyId;
                Gdx.app.log("BattleScreen", "Echte Lobby-ID: " + BattleScreen.this.lobbyId);
            }

            @Override
            public void failed(String message) {
                Gdx.app.error("BattleScreen", message);
            }
        });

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
        if (battleFinished
            || (snapshot != null && snapshot.status() == MatchStatus.FINISHED)) {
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
                Gdx.app.log("BattleScreen", "MATCH SNAPSHOT EMPFANGEN");
                Gdx.app.log("BattleScreen", "Abilities: " +
                    (m.myAbilities() == null ? "NULL" : m.myAbilities().size()));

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
        snapshot = m;
        clockOffset = m.serverTimeMillis() - System.currentTimeMillis();

        // the buttons need the abilities, so they are created with the first snapshot
        if (attackButtonsView == null) {
            attackButtonsView = new AttackButtonsView(
                stage, attackButtonTexture, attackFont,
                m.myAbilities(), this::onAttackClicked
            );
            passiveAnimation.play(sceneView.getPlayer(), playerCharacter.displayName);
            passiveAnimation.play(sceneView.getEnemy(), enemyCharacter.displayName);
        }
    }

    // seconds until a server deadline, based on the server clock
    private float secondsUntil(Long deadline) {
        if (deadline == null) {
            return 0f;
        }
        long serverNow = System.currentTimeMillis() + clockOffset;
        return Math.max(0f, (deadline - serverNow) / 1000f);
    }

    private void finishBattle(boolean userWon) {
        game.goTo(new ResultScreen(game,
            userWon ? ResultScreen.ResultType.ROUND_WON : ResultScreen.ResultType.ELIMINATED,
            players));
    }

  /*  private void finishBattle() {
        // TournamentScreen zum testen entfernt
        game.addCP(10);
        if (players.length > 2) {


            String[] nextPlayers = new String[players.length / 2];

        if (m.mySubmittedAbility() != null) {
            actionPending = false;
        }

        snapshot = m;
        clockOffset = m.serverTimeMillis() - System.currentTimeMillis();

        // the buttons need the abilities, so they are created with the first snapshot
        if (attackButtonsView == null) {
            attackButtonsView = new AttackButtonsView(
                stage, attackButtonTexture, attackFont,
                m.myAbilities(), this::onAttackClicked
            );
            passiveAnimation.play(sceneView.getPlayer(), playerCharacter.displayName);
            passiveAnimation.play(sceneView.getEnemy(), enemyCharacter.displayName);
        }
    }
        } else {
*/
           /* boolean isUserWinner = true;
            String winnerName = players[0];
            int earnedPoints = 30;
            */

       // boolean userWon = true;

        /*game.goTo(new ResultScreen(game,
            userWon ? ResultScreen.ResultType.ROUND_WON : ResultScreen.ResultType.ELIMINATED,
            players));


        //game.goTo(new FinalWinner(game));
        // UI
        game.goTo(new ResultScreen(game,
            userWon ? ResultScreen.ResultType.ROUND_WON : ResultScreen.ResultType.ELIMINATED,
            players));
    }
    */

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
    private boolean actionPending = false;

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

        if (USE_FAKE) {
            return;
        }

        if (lobbyId == null) {
            Gdx.app.error("BattleScreen", "Lobby-ID ist noch nicht geladen.");
            return;
        }

        // Debug-Ausgabe
        Gdx.app.log("BattleScreen", "Lobby-ID: " + lobbyId);
        Gdx.app.log("BattleScreen", "Match-ID: " + m.matchId());
        Gdx.app.log("BattleScreen", "Turn: " + m.turnNumber());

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
    // goes to the end screen shortly after the match is finished
    private void checkBattleEnd(float delta) {
        if (battleFinished || snapshot == null
            || snapshot.status() != MatchStatus.FINISHED) {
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
        game.addCP(EARNED_POINTS);   // nur wenn es addCP gibt, sonst weglassen
        game.goTo(new FinalWinner(game, winner));
    }

    // test data, used while USE_FAKE is true
    private static MatchDTO fakeMatch() {
        long now = System.currentTimeMillis();
        return new MatchDTO("m1", 1, MatchStatus.IN_PROGRESS, 1, now,
            now + BalanceConfig.TURN_MILLIS, now + BalanceConfig.FIGHT_MILLIS,
            new CombatantDTO("p1", "Du", BalanceConfig.MAX_HP, 80,
                BalanceConfig.MAX_ENERGY, 6),
            new CombatantDTO("p2", "Gegner", BalanceConfig.MAX_HP, 50,
                BalanceConfig.MAX_ENERGY, BalanceConfig.MAX_ENERGY),
            List.of(
                new AbilityDTO("Basic Attack", 15, 0, 5, "", 0),
                new AbilityDTO("Copy & Paste", 30, 4, 7, "", 25),
                new AbilityDTO("Deadline Panic", 50, 8, 8, "", 50),
                new AbilityDTO("All-Nighter", 45, 7, 4, "", 40)),
        null, false, List.of(), null);
    }

    // updates viewport and scene layout when screen is resized
    @Override
    public void resize(int width, int height) {
        if (viewport != null) {
            viewport.update(width, height, true);

            if (sceneView != null) {
                sceneView.layout(viewport.getWorldWidth(), viewport.getWorldHeight());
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
