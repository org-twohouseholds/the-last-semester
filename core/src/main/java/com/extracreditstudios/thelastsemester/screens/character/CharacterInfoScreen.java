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
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;
import java.util.List;

// Charakter-Info: großer Charakter links, Sprechblase mit Beschreibung, schräger Name,
// darunter ein angepinnter Zettel mit dem Passiv des Charakters.
// Charakter, Blase, Text, Name und Zettel liegen in einer SceneView (Design-Rahmen 400 x 800),
// Back-Pfeil und Choose-Button im Overlay am Bildschirmrand.
// Positionen sind Mittelpunkte, von oben gemessen.
public class CharacterInfoScreen extends BaseScreen {

    private static final String TAG = "CharacterInfoScreen";

    // Name sitzt höher als früher (496), damit auch ein langer Passiv-Zettel (Esoteric) über dem Choose-Button Platz hat
    private static final float NAME_Y = 380f;

    // Passiv-Zettel rechts unter dem Namen: linke obere Ecke und Breite, Höhe ergibt sich aus dem Text
    private static final float PASSIVE_LEFT = 202f;
    private static final float PASSIVE_TOP = 456f;
    private static final float PASSIVE_WIDTH = 192f;
    private static final Color PASSIVE_VALUE_COLOR = new Color(0.16f, 0.36f, 0.27f, 1f); // Tafelgrün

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
        addPassiveNote(scene);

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
        scene.placeCentered(tag, character.infoNameX, NAME_Y);
    }

    // Zettel mit Stecknadel: "Passive: <Name>", Wert (z.B. "+1 energy every turn") und Beschreibung.
    // Die Texte kommen aus GameContent, also dieselben wie in der Spiellogik.
    private void addPassiveNote(SceneView scene) {
        List<Effect> passive = GameContent.passiveEffects(character.contentId());
        if (passive.isEmpty()) {
            return;
        }

        Table note = PinnedNote.create(kit, PASSIVE_WIDTH);
        for (Effect effect : passive) {
            PinnedNote.addText(note, kit.label("Passive: " + effect.name(), DesignKit.TEXT_DARK, 0.86f), 0);
            PinnedNote.addText(note, kit.whiteLabel(EffectText.value(effect), PASSIVE_VALUE_COLOR, 0.74f), 2);
            PinnedNote.addText(note, kit.label(effect.description(), DesignKit.TEXT_DARK, 0.68f), 4);
        }

        scene.add(note);
        scene.placeTopLeft(note, PASSIVE_LEFT, PASSIVE_TOP, PASSIVE_WIDTH, note.getPrefHeight());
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
        CharacterApi.select(character, () -> game.goTo(new HomeScreen(game)));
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
