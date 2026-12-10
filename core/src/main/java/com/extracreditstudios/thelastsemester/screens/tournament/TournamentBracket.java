package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;

public class TournamentBracket {

    private static final String FOLDER = "finaldesign_data/";
    private static final String BG_FILE = FOLDER + "tree_bg.png";
    private static final String CARD_FILE = FOLDER + "cardtree.png";
    private static final String CARD_YOU_FILE = FOLDER + "cardtreeyou.png";

    private static final Color LINE_COLOR = new Color(
        90f / 255f, 100f / 255f, 62f / 255f, 1f
    ); // #5A643E

    private static final Color TEXT_COLOR = new Color(
        67f / 255f, 75f / 255f, 46f / 255f, 1f
    ); // #434B2E

    private static final float LINE_W = 2.5f;

    // Festes Koordinatensystem (wie Figma)
    private static final float FRAME_W = 400f;
    private static final float FRAME_H = 800f;

    // Kartengröße in festen Koordinaten
    private static final float CARD_W = 200f;

    // Länge der Verbindungsstummel
    private static final float STUB = 38f;

    // Slot-Positionen: {centerX, centerY von oben}
    private static final float[][] SLOTS_8 = {
        {120, 145}, {120, 210},
        {120, 295}, {120, 360},
        {120, 455}, {120, 520},
        {120, 605}, {120, 670}
    };

    private static final float[][] SLOTS_4 = {
        {120, 210}, {120, 360},
        {120, 490}, {120, 640}
    };

    private static final float[][] SLOTS_2 = {
        {200, 300}, {200, 530}
    };

    private final SceneView scene;

    public TournamentBracket(DesignKit kit, String[] players) {
        float[][] slots;
        if (players.length >= 8) slots = SLOTS_8;
        else if (players.length >= 4) slots = SLOTS_4;
        else slots = SLOTS_2;

        Texture bgTex = kit.texture(BG_FILE);
        Texture cardTex = kit.texture(CARD_FILE);
        Texture cardYouTex = kit.texture(CARD_YOU_FILE);

        scene = new SceneView(FRAME_W, FRAME_H, bgTex);

        float cardAspect = (float) cardTex.getHeight() / (float) cardTex.getWidth();
        float cardH = CARD_W * cardAspect;

        Texture lineTex = kit.solidTexture(LINE_COLOR);

        // Sammle Positionen für Linien
        int count = Math.min(players.length, slots.length);
        float[] cx = new float[count];
        float[] cy = new float[count];
        for (int i = 0; i < count; i++) {
            cx[i] = slots[i][0];
            cy[i] = slots[i][1];
        }

        // Erst Linien (liegen unter den Karten)
        drawBracketLines(lineTex, cx, cy);

        // Dann Karten
        for (int i = 0; i < count; i++) {
            boolean isYou = "You".equalsIgnoreCase(players[i]);
            Texture tex = isYou ? cardYouTex : cardTex;

            Table card = new Table();
            card.setBackground(new TextureRegionDrawable(new TextureRegion(tex)));
            card.setTouchable(Touchable.disabled);

            Label nameLabel = kit.whiteLabel(players[i], TEXT_COLOR, 1.1f);
            nameLabel.setAlignment(Align.center);
            card.add(nameLabel).expand().fill().center();

            scene.add(card);
            scene.placeCentered(card, slots[i][0], slots[i][1], CARD_W, cardH);
        }
    }

    private void drawBracketLines(Texture lineTex, float[] cx, float[] cy) {
        if (cx.length < 2) return;

        int numPairs = cx.length / 2;
        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];

        for (int i = 0; i < numPairs; i++) {
            float topCy = cy[i * 2];
            float botCy = cy[i * 2 + 1];

            // Rechter Rand der Karten
            float topRightX = cx[i * 2] + CARD_W / 2f;
            float botRightX = cx[i * 2 + 1] + CARD_W / 2f;
            float endX = Math.max(topRightX, botRightX) + STUB;

            addHLine(lineTex, topRightX, topCy, endX - topRightX);
            addHLine(lineTex, botRightX, botCy, endX - botRightX);
            addVLine(lineTex, endX, topCy, botCy);

            float mY = (topCy + botCy) / 2f;
            addHLine(lineTex, endX, mY, STUB);

            midX[i] = endX + STUB;
            midY[i] = mY;
        }

        if (midX.length >= 2) {
            connectPoints(lineTex, midX, midY);
        }
    }

    private void connectPoints(Texture lineTex, float[] px, float[] py) {
        if (px.length < 2) return;

        int numPairs = px.length / 2;
        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];

        for (int i = 0; i < numPairs; i++) {
            float topX = px[i * 2];
            float topY = py[i * 2];
            float botX = px[i * 2 + 1];
            float botY = py[i * 2 + 1];

            float endX = Math.max(topX, botX);
            if (topX < endX) addHLine(lineTex, topX, topY, endX - topX);
            if (botX < endX) addHLine(lineTex, botX, botY, endX - botX);
            addVLine(lineTex, endX, topY, botY);

            float mY = (topY + botY) / 2f;

            // Stummel nur wenn es danach noch weitergeht
            if (numPairs >= 2) {
                addHLine(lineTex, endX, mY, STUB);
                midX[i] = endX + STUB;
            } else {
                midX[i] = endX;
            }
            midY[i] = mY;
        }

        if (midX.length >= 2) {
            connectPoints(lineTex, midX, midY);
        }
    }

    private void addHLine(Texture tex, float x, float cy, float length) {
        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);
        scene.add(line);
        scene.placeTopLeft(line, x, cy - LINE_W / 2f, length, LINE_W);
    }

    private void addVLine(Texture tex, float cx, float topY, float botY) {
        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);
        scene.add(line);
        scene.placeTopLeft(line, cx - LINE_W / 2f, topY, LINE_W, botY - topY);
    }

    public SceneView getScene() {
        return scene;
    }
}
