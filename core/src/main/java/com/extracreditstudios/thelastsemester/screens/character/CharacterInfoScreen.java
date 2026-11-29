package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.*;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;

// Charakter-Info: großer Charakter links, Sprechblase mit Beschreibung, schräger Name.
// Charakter, Blase, Text und Name liegen in einer SceneView (Design-Rahmen 400 x 800),
// Back-Pfeil und Choose-Button im Overlay am Bildschirmrand.
// Positionen sind Mittelpunkte, von oben gemessen.
public class CharacterInfoScreen extends BaseScreen {

    private static final String TAG = "CharacterInfoScreen";

    private final DesignKit kit = new DesignKit();
    private final GameCharacter character;

    public CharacterInfoScreen(TheLastSemesterGame game, GameCharacter character) {
        super(game);
        this.character = character;
    }

    @Override
    protected void buildUi() {
        SceneView scene = new SceneView(400, 800, kit.texture("finaldesign_data/background_character.png"));

        // Reihenfolge = Ebenen, was später kommt, liegt weiter vorne
        addCharacter(scene);
        addSpeechBubble(scene);
        addDescription(scene);
        addNameTag(scene);

        stage.addActor(scene);
        scene.toBack();

        stage.addActor(createOverlay());
    }

    // groß und unten angeschnitten, mit individueller Verschiebung pro Charakter
    private void addCharacter(SceneView scene) {
        Texture texture = kit.textureOrNull(character.imagePath());

        if (texture == null) {
            Gdx.app.error(TAG, "Kein Charakterbild gefunden: " + character.imagePath());
            return;
        }

        Image image = new Image(texture);
        image.setScaling(Scaling.fit);

        scene.add(image);
        scene.placeCentered(image, 96 + character.infoOffsetX, 752 + character.infoOffsetY, 836, 1800);
    }

    private void addSpeechBubble(SceneView scene) {
        Texture texture = kit.texture("finaldesign_data/Sprechblase.png");

        Image bubble = new Image(texture);
        bubble.setScaling(Scaling.fit);

        scene.add(bubble);
        scene.placeCentered(bubble, 200, 221.6f, 360, 360 * DesignKit.aspect(texture));
    }

    // Beschreibung linksbündig auf der Sprechblase
    private void addDescription(SceneView scene) {
        Label text = kit.label(character.description, DesignKit.TEXT_DARK, 1.0f);
        text.setWrap(true);
        text.setAlignment(Align.left);

        scene.add(text);
        scene.placeCentered(text, 212, 193.6f, 272, 136);
    }

    // weiß, nach jedem Wort ein Zeilenumbruch, leicht gedreht
    private void addNameTag(SceneView scene) {
        Label name = kit.whiteLabel(character.displayName.replace(" ", "\n"), Color.WHITE, character.infoNameScale);

        Table tag = new Table();
        tag.setTransform(true);
        tag.add(name).center();
        tag.pack();
        tag.setOrigin(tag.getWidth() / 2f, tag.getHeight() / 2f);
        tag.setRotation(3f);

        scene.add(tag);
        scene.placeCentered(tag, character.infoNameX, 496);
    }

    // Back-Pfeil oben links, Choose-Button unten, beide am Rand
    private Table createOverlay() {
        Texture arrowTexture = kit.texture(DesignKit.BACK_ARROW);
        Texture chooseTexture = kit.texture(DesignKit.BUTTON_YELLOW);

        float arrowHeight = 68 * DesignKit.aspect(arrowTexture);
        float chooseHeight = 332 * DesignKit.aspect(chooseTexture);

        Table overlay = new Table();
        overlay.setFillParent(true);

        overlay.add(kit.imageOnly(arrowTexture, this::onBack))
            .width(68)
            .height(arrowHeight)
            .expandX()
            .left()
            .padLeft(26)
            .padTop(Math.max(0f, 56 - arrowHeight / 2f));

        overlay.row();
        overlay.add().expand();

        overlay.row();
        overlay.add(kit.imageButton("Choose", chooseTexture, Color.BLACK, 1.2f, this::onChoose))
            .width(332)
            .height(chooseHeight)
            .padLeft(20)
            .padBottom(Math.max(0f, 96 - chooseHeight / 2f));

        return overlay;
    }

    private void onChoose() {
        // TODO: gewählten Charakter speichern (character), dann weiter
        game.goTo(new HomeScreen(game));
    }

    @Override
    protected void onBack() {
        game.goTo(new CharacterSelectionScreen(game));
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
