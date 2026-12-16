
package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

public class SceneView {

    private static final String BACKGROUND_PATH = "backgrounds/lecture_hall.png";
    private final Stage stage;
    private final Texture backgroundTexture;
    private final Image background;
    private final CharacterRenderer characterRenderer;
    private Image player;
    private Image enemy;
    private GameCharacter playerCharacter;
    private GameCharacter enemyCharacter;

    public SceneView(
        Stage stage,
        GameCharacter playerCharacter,
        GameCharacter enemyCharacter
    ) {
        this.stage = stage;
        // load the background image and put it on the lowest layer of the stage
        backgroundTexture = new Texture(Gdx.files.internal(BACKGROUND_PATH));
        background = new Image(backgroundTexture);
        stage.addActor(background);

        characterRenderer = new CharacterRenderer();
        // create the player (left) and the enemy (right)
        setCharacters(playerCharacter, enemyCharacter);
    }

    // Creates the characters that are shown in the battle
    public void setCharacters(
        GameCharacter newPlayer,
        GameCharacter newEnemy
    ) {
        if (newPlayer == null || newEnemy == null) {
            return;
        }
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

    // Positions the background and the characters to fit the screen size
    public void layout(float worldWidth, float worldHeight) {
        background.setBounds(0, 0, worldWidth, worldHeight);

        float baseHeight = worldHeight * 0.52f;
        float playerGroundY = worldHeight * 0.22f;
        float enemyGroundY = worldHeight * 0.22f;
        float margin = worldWidth * 0.04f;

        // Player: left. Height = base height * relative size of the character * correction value.
        CharacterVisualConfig playerConfig =
            CharacterVisualConfig.forCharacter(playerCharacter);

        float playerHeight = baseHeight * characterRenderer.getRelativeHeight(playerCharacter)
            * playerConfig.getHeightScale();
        float playerWidth =
            playerHeight * characterRenderer.getAspectRatio(playerCharacter);

        player.setBounds(
            margin + playerConfig.getOffsetX(),
            playerGroundY + playerConfig.getOffsetY(),
            playerWidth,
            playerHeight
        );

        // Enemy: right, aligned to the right edge (same calculation as for the player)
        CharacterVisualConfig enemyConfig =
            CharacterVisualConfig.forCharacter(enemyCharacter);

        float enemyHeight = baseHeight * characterRenderer.getRelativeHeight(enemyCharacter)
            * enemyConfig.getHeightScale();
        float enemyWidth =
            enemyHeight * characterRenderer.getAspectRatio(enemyCharacter);

        enemy.setBounds(
            worldWidth - enemyWidth - margin + enemyConfig.getOffsetX(),
            enemyGroundY + enemyConfig.getOffsetY(),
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

    public void dispose() {
        backgroundTexture.dispose();
        characterRenderer.dispose();
    }
}

