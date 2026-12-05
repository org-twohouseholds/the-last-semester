
package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;

import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

public class SceneView {

    private static final String BACKGROUND_PATH =
        "backgrounds/campus_2.png";

    private static final float PLAYER_X = -10f;
    private static final float PLAYER_HEIGHT = 340f;
    private static final float PLAYER_Y = 120f;

    private static final float ENEMY_X = 245f;
    private static final float ENEMY_HEIGHT = 315f;
    private static final float ENEMY_Y = 155f;

    private final Stage stage;
    private final Texture backgroundTexture;
    private final Image background;

    private final CharacterRenderer characterRenderer;

    private Image player;
    private Image enemy;

    private GameCharacter playerCharacter;
    private GameCharacter enemyCharacter;

    public SceneView(Stage stage) {
        this(stage, GameCharacter.ALL.get(1), GameCharacter.ALL.get(3));
    }

    public SceneView(
        Stage stage,
        GameCharacter playerCharacter,
        GameCharacter enemyCharacter
    ) {
        this.stage = stage;

        backgroundTexture = new Texture(Gdx.files.internal(BACKGROUND_PATH));
        background = new Image(backgroundTexture);
        stage.addActor(background);

        characterRenderer = new CharacterRenderer();

        setCharacters(playerCharacter, enemyCharacter);
    }

    /**
     * Tauscht die beiden Charaktere aus.
     * Kann später mit den Charakter-IDs aus dem Server-Snapshot
     * aufgerufen werden.
     */
    public void setCharacters(
        GameCharacter newPlayer,
        GameCharacter newEnemy
    ) {
        if (newPlayer == null || newEnemy == null) {
            return;
        }

        int playerIndex = player == null
            ? stage.getActors().size
            : stage.getActors().indexOf(player, true);

        int enemyIndex = enemy == null
            ? stage.getActors().size
            : stage.getActors().indexOf(enemy, true);

        if (player != null) {
            player.remove();
        }

        if (enemy != null) {
            enemy.remove();
        }

        playerCharacter = newPlayer;
        enemyCharacter = newEnemy;

        player = characterRenderer.createImage(playerCharacter, false);
        enemy = characterRenderer.createImage(enemyCharacter, true);

        stage.addActor(player);
        stage.addActor(enemy);
    }

    public void layout(float worldWidth, float worldHeight) {
        background.setBounds(0, 0, worldWidth, worldHeight);

        CharacterVisualConfig playerConfig =
            CharacterVisualConfig.forCharacter(playerCharacter);

        CharacterVisualConfig enemyConfig =
            CharacterVisualConfig.forCharacter(enemyCharacter);

        float playerHeight =
            PLAYER_HEIGHT * playerConfig.getHeightScale();

        float playerWidth =
            playerHeight * characterRenderer.getAspectRatio(playerCharacter);

        player.setBounds(
            PLAYER_X + playerConfig.getOffsetX(),
            PLAYER_Y + playerConfig.getOffsetY(),
            playerWidth,
            playerHeight
        );

        float enemyHeight =
            ENEMY_HEIGHT * enemyConfig.getHeightScale();

        float enemyWidth =
            enemyHeight * characterRenderer.getAspectRatio(enemyCharacter);

        enemy.setBounds(
            ENEMY_X + enemyConfig.getOffsetX(),
            ENEMY_Y + enemyConfig.getOffsetY(),
            enemyWidth,
            enemyHeight
        );
    }

    public Image getPlayer() {
        return player;
    }

    public Image getEnemy() {
        return enemy;
    }

    public GameCharacter getPlayerCharacter() {
        return playerCharacter;
    }

    public GameCharacter getEnemyCharacter() {
        return enemyCharacter;
    }

    public void dispose() {
        backgroundTexture.dispose();
        characterRenderer.dispose();
    }
}

