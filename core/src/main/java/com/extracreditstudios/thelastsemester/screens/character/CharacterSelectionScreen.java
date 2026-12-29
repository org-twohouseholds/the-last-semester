package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.*;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;


public class CharacterSelectionScreen extends BaseScreen {

    // Größe des kleinen Zettels und der Figur darauf
    private static final float CARD_WIDTH = 180f;
    private static final float CARD_HEIGHT = 210f;
    private static final float CARD_CHAR_WIDTH = 156f;
    private static final float CARD_CHAR_HEIGHT = 190f;


    // nur 2 character
    // MVP: nur diese Charaktere sind sichtbar (Index in GameCharacter.ALL). Für alle vier: {0, 1, 2, 3}
    //private static final int[] VISIBLE = {0,2};

    // Sichtbar sind automatisch alle Charaktere, die der Server schon kann (GameContent)
    public static final int[] VISIBLE = GameCharacter.ALL.stream()
        .filter(c -> GameContent.isImplemented(c.contentId()))
        .mapToInt(c -> c.index)
        .toArray();

    // Bei mehr als 4 Charakteren: 4 Reihen, Zettel dafür kleiner
    private static final boolean MANY = VISIBLE.length > 4;
    private static final float CARD_SCALE = MANY ? 0.58f : 1f;
    private static final float FIRST_ROW_Y = 205f; // Mitte der obersten Reihe (von oben)
    private static final float ROW_GAP = 155f;     // Abstand zwischen den Reihen

    // MVP: die zwei Zettel um so viel nach oben schieben (0 = wie vorher)
    private static final float CARDS_UP = 100f;

    private final DesignKit kit = new DesignKit();

    private Texture noteTexture;
    private Texture noteBigTexture;
    private Texture pinTexture;
    private Texture arrowTexture;
    private Texture chooseTexture;
    private Texture plateTexture;

    private final TextureRegionDrawable[] characterDrawables =
        new TextureRegionDrawable[GameCharacter.ALL.size()];

    private Image backButton;
    private Label title;

    private Group popupGroup;
    private boolean popupVisible = false;

    // Lage des großen Zettels im Popup (wird in showPopup berechnet)
    private float noteX, noteY, noteW, noteH, noteVisibleH;

    public CharacterSelectionScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected void buildUi() {
        noteTexture = kit.texture("finaldesign_data/zettel_light.png");
        noteBigTexture = kit.texture(DesignKit.POPUP_NOTE);
        pinTexture = kit.texture("finaldesign_data/stecknadel.png");
        arrowTexture = kit.texture(DesignKit.BACK_ARROW);
        chooseTexture = kit.texture(DesignKit.BUTTON_YELLOW);
        plateTexture = kit.texture(DesignKit.BUTTON_PLATE);

        for (GameCharacter character : GameCharacter.ALL) {
            String path = character.imagePath();
            characterDrawables[character.index] = DesignKit.cropFigure(path, kit.texture(path), character.cropFactor);
        }

        SceneView scene = new SceneView(400, 800, kit.texture("finaldesign_data/tafel.png"));

        title = kit.whiteLabel("Characters:", Color.WHITE, 1.6f);
        scene.add(title);
        scene.placeCentered(title, 200, 96, 250, 45);

        // Zettel im Raster, 2 Spalten x 2 Reihen
        float anchorHeight = 144 * DesignKit.aspect(noteTexture);

        /*
        for (GameCharacter character : GameCharacter.ALL) {
            Group card = buildCard(character);
            DesignKit.onClick(card, () -> showPopup(character));

            float x = character.index % 2 == 0 ? 92 : 284;
            float y = character.index / 2 == 0 ? 544 : 272;

            scene.add(card);
            scene.placeCentered(card, x, y, 144, anchorHeight);
        }

         */

        int slot = 0;
        for (GameCharacter character : GameCharacter.ALL) {
            if (!isVisible(character)) {
                continue;
            }

            Group card = buildCard(character);
            DesignKit.onClick(card, () -> showPopup(character));

            float x = slot % 2 == 0 ? 92 : 284;
            // float y = slot / 2 == 0 ? 544 : 272;
            float y = MANY ? FIRST_ROW_Y + (slot / 2) * ROW_GAP
                : (slot / 2 == 0 ? 544 : 272) - CARDS_UP;
            slot++;

            scene.add(card);
            scene.placeCentered(card, x, y, 144, anchorHeight);
            card.setOrigin(Align.center);
            card.setScale(CARD_SCALE);
        }

        stage.addActor(scene);
        scene.toBack();

        // Back-Pfeil oben links am Rand
        float arrowHeight = 56 * DesignKit.aspect(arrowTexture);
        backButton = kit.imageOnly(arrowTexture, this::onBack);

        Table overlay = new Table();
        overlay.setFillParent(true);
        overlay.top().left();
        overlay.add(backButton)
            .width(56)
            .height(arrowHeight)
            .padLeft(20)
            .padTop(Math.max(0f, 96 - arrowHeight / 2f));
        stage.addActor(overlay);

        popupGroup = new Group();
        popupGroup.setVisible(false);
        stage.addActor(popupGroup);
    }

    // kleiner Zettel mit Figur, Stecknadel und Name
    private Group buildCard(GameCharacter character) {
        Group group = new Group();
        group.setTouchable(Touchable.enabled);

        Image note = new Image(noteTexture);
        note.setScaling(Scaling.stretch);
        note.setBounds(0, 0, CARD_WIDTH, CARD_HEIGHT);
        group.addActor(note);

        float boxW = CARD_CHAR_WIDTH * character.cardZoom;
        float boxH = CARD_CHAR_HEIGHT * character.cardZoom;

        Image figure = new Image(characterDrawables[character.index]);
        figure.setScaling(Scaling.fit);
        figure.setAlign(Align.bottom);
        figure.setBounds(CARD_WIDTH / 2f - boxW / 2f + character.cardOffsetX, 8, boxW, boxH);
        group.addActor(figure);

        Image pin = new Image(pinTexture);
        pin.setScaling(Scaling.fit);
        pin.setBounds(75, 195, 30, 30);
        group.addActor(pin);

        Label name = kit.whiteLabel(character.displayName, Color.WHITE, 1.1f);
        name.setBounds(-20, -32, 220, 30);
        group.addActor(name);

        return group;
    }

    private void showPopup(GameCharacter character) {
        if (popupVisible) {
            return;
        }

        popupVisible = true;
        backButton.setVisible(false);
        title.setVisible(false);

        popupGroup.clearChildren();
        popupGroup.setVisible(true);

        float screenW = stage.getWidth();
        float screenH = stage.getHeight();

        // großer Zettel: 88 % der Breite, Mitte bei 40 % der Höhe von oben
        noteW = screenW * 0.88f;
        noteH = noteW * DesignKit.aspect(noteBigTexture);
        noteVisibleH = noteH * 0.92f; // oben ist etwas Rand im Bild
        noteX = (screenW - noteW) / 2f;
        noteY = screenH * 0.60f - noteH / 2f;

        popupGroup.addActor(kit.dimOverlay(screenW, screenH, this::hidePopup));
        popupGroup.addActor(buildBigNote(character));

        // "Learn more" und "Choose" untereinander unter dem Zettel
        float btnW = screenW * 0.65f;
        float btnH = btnW * DesignKit.aspect(chooseTexture);
        float btnX = (screenW - btnW) / 2f;
        float learnY = noteY - btnH - 16;

        addButton("Learn more", plateTexture, btnX, learnY, btnW, btnH,
            () -> game.goTo(new CharacterInfoScreen(game, character)));

        addButton("Choose", chooseTexture, btnX, learnY - btnH - 10, btnW, btnH,
            () -> CharacterApi.select(character, () -> game.goTo(new HomeScreen(game))));

        // Zurück-Pfeil und Name über dem Zettel
        float backW = screenW * 0.12f;
        float backH = backW * DesignKit.aspect(arrowTexture);
        float nameY = noteY + noteVisibleH + noteH * 0.01f;

        Image popupBack = kit.imageOnly(arrowTexture, this::hidePopup);
        popupBack.setBounds(noteX + noteW * 0.035f, nameY + 20 - backH / 2f, backW, backH);
        popupGroup.addActor(popupBack);

        float nameIndent = backW * 0.65f;
        Label name = kit.whiteLabel(character.displayName, Color.WHITE, 1.5f);
        name.setBounds(noteX + nameIndent, nameY, noteW - nameIndent, 40);
        popupGroup.addActor(name);
    }

    // großer Zettel mit der Figur drauf
    private Group buildBigNote(GameCharacter character) {
        Group group = new Group();
        group.setBounds(noteX, noteY, noteW, noteH);

        Image note = new Image(noteBigTexture);
        note.setScaling(Scaling.stretch);
        note.setBounds(0, 0, noteW, noteVisibleH);
        group.addActor(note);

        float boxW = noteW * (CARD_CHAR_WIDTH / CARD_WIDTH) * character.cardZoom;
        float boxH = noteH * 0.78f * character.cardZoom;
        float offsetX = character.cardOffsetX / CARD_WIDTH * noteW;
        float baseY = noteH * (0.04f + character.popupLift);

        Image figure = new Image(characterDrawables[character.index]);
        figure.setScaling(Scaling.fit);
        figure.setAlign(Align.bottom);
        figure.setBounds(noteW / 2f - boxW / 2f + offsetX, baseY, boxW, boxH);
        group.addActor(figure);

        return group;
    }

    private void addButton(String text, Texture texture, float x, float y, float w, float h, Runnable action) {
        Table button = kit.whiteImageButton(text, texture, Color.BLACK, 1.2f, action);
        button.setBounds(x, y, w, h);
        popupGroup.addActor(button);
    }

    private void hidePopup() {
        popupVisible = false;
        popupGroup.setVisible(false);
        popupGroup.clearChildren();

        backButton.setVisible(true);
        title.setVisible(true);
    }
    private boolean isVisible(GameCharacter character) {
        for (int index : VISIBLE) {
            if (index == character.index) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onBack() {
        if (popupVisible) {
            hidePopup();
        } else {
            game.goTo(new HomeScreen(game));
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
