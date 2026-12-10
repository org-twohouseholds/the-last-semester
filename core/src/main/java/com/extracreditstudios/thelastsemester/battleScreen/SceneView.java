
package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

public class SceneView {

    private static final String BACKGROUND_PATH = "backgrounds/campus_2.png";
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
        // Hintergrundbild laden und als unterste Ebene in die Stage legen
        backgroundTexture = new Texture(Gdx.files.internal(BACKGROUND_PATH));
        background = new Image(backgroundTexture);
        stage.addActor(background);

        characterRenderer = new CharacterRenderer();
        // Spieler (links) und Gegner (rechts) anlegen
        setCharacters(playerCharacter, enemyCharacter);
    }

    //Legt die Figuren an, die im Kampf zu sehen sind
    //TODO: Wenn Server den Charakter im Kampf-Snapshot mitschickt (CombatantDTO), hier die Charaktere setzen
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

    // Positioniert Hintergrund und Figuren passend zur Displaygröße
    public void layout(float worldWidth, float worldHeight) {
        background.setBounds(0, 0, worldWidth, worldHeight);

        float baseHeight    = worldHeight * 0.38f;
        float playerGroundY = worldHeight * 0.26f;
        float enemyGroundY  = worldHeight * 0.26f;
        float margin        = worldWidth * 0.08f;

        // Spieler: links. Höhe = Basishöhe * relative Größe der Figur * Korrekturwert.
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

        // Gegner: rechts, am rechten Rand ausgerichtet (gleiche Rechnung wie beim Spieler)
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

