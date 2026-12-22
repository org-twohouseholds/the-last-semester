package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;

public class SceneView {

    private static final String[] BACKGROUNDS = {
        "backgrounds/elevator.png",
        "backgrounds/campus_2.png",
        "backgrounds/lecture_hall.png",
        "backgrounds/party_kitchen.png"
    };
    private final Stage stage;
    private Texture backgroundTexture;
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
        backgroundTexture = new Texture(Gdx.files.internal(BACKGROUNDS[0]));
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

    // Chooses the arena from the match ID, so both players see the same one
    public void setArena(String matchId) {
        int index = Math.floorMod(matchId.hashCode(), BACKGROUNDS.length);
        Texture newTexture = new Texture(Gdx.files.internal(BACKGROUNDS[index]));
        background.setDrawable(new TextureRegionDrawable(new TextureRegion(newTexture)));
        backgroundTexture.dispose();
        backgroundTexture = newTexture;
    }

    // Positions the background and the characters to fit the screen size
    public void layout(float worldWidth, float worldHeight) {
        background.setBounds(0, 0, worldWidth, worldHeight);

        // characters stand at 22 % of the height, but always above the attack buttons
        // (on shorter screens like 9:16 phones 22 % would be behind the buttons).
        // If the feet have to move up, the characters get smaller by the same amount,
        // so their heads stay where they were and don't reach the HP bars.
        float defaultGroundY = worldHeight * 0.22f;
        float groundY = Math.max(defaultGroundY, AttackButtonsView.AREA_HEIGHT);
        float baseHeight = worldHeight * 0.52f - (groundY - defaultGroundY);
        float playerGroundY = groundY;
        float enemyGroundY = groundY;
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
