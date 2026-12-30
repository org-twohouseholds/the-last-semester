package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;

import java.util.ArrayList;

import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;

/**
 * Zeichnet die Verbindungslinien und Nodes des Tournament-Baums.
 */
public class BracketLineDrawer {

    private static final float LINE_W = 4f;
    private static final float STUB = 32f;
    private static final float NOD_SIZE = 18f;
    private static final float CARD_W = 240f;

    private final SceneView scene;
    private final ArrayList<Image> highlightedLines = new ArrayList<>();
    private final ArrayList<float[]> pendingNodes = new ArrayList<>();

    private float finalX;
    private float finalY;

    public BracketLineDrawer(SceneView scene) {
        this.scene = scene;
    }

    /**
     * Zeichnet den kompletten Bracket-Baum: Linien, Nodes, Hervorhebung der eigenen Paarung.
     */
    public void draw(
        DesignKit kit,
        Texture lineTex,
        Texture highlightTex,
        Texture nodTex,
        float[] cx,
        float[] cy,
        int myPairIndex
    ) {
        drawBracketLines(kit, lineTex, highlightTex, nodTex, cx, cy, myPairIndex);
        flushNodes(kit, nodTex);
    }

    private void drawBracketLines(
        DesignKit kit,
        Texture lineTex,
        Texture highlightTex,
        Texture nodTex,
        float[] cx,
        float[] cy,
        int myPairIndex
    ) {

        if (cx.length < 2) return;

        int numPairs = cx.length / 2;

        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];
        boolean[] midIsMyPath = new boolean[numPairs];

        for (int i = 0; i < numPairs; i++) {

            boolean isMyPair = (i == myPairIndex);

            Texture tex = isMyPair ? highlightTex : lineTex;

            float topCy = cy[i * 2];
            float botCy = cy[i * 2 + 1];

            float topRightX = cx[i * 2] + CARD_W / 2f;
            float botRightX = cx[i * 2 + 1] + CARD_W / 2f;

            float endX = Math.max(topRightX, botRightX) + STUB;
            float mY = (topCy + botCy) / 2f;

            addHLine(tex, topRightX, topCy, endX - topRightX, isMyPair);
            addHLine(tex, botRightX, botCy, endX - botRightX, isMyPair);
            addVLine(tex, endX, topCy, botCy, isMyPair);
            addHLine(tex, endX, mY, STUB, isMyPair);

            addNode(endX, mY);

            midX[i] = endX + STUB;
            midY[i] = mY;
            midIsMyPath[i] = isMyPair;
        }

        if (midX.length >= 2) {
            connectPoints(kit, lineTex, highlightTex, nodTex, midX, midY, midIsMyPath);
        } else {
            finalX = midX[0];
            finalY = midY[0];
        }
    }

    private void connectPoints(
        DesignKit kit,
        Texture lineTex,
        Texture highlightTex,
        Texture nodTex,
        float[] px,
        float[] py,
        boolean[] isMyPath
    ) {

        int numPairs = px.length / 2;

        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];
        boolean[] midIsMyPath = new boolean[numPairs];

        for (int i = 0; i < numPairs; i++) {

            Texture tex = lineTex;

            float topX = px[i * 2];
            float topY = py[i * 2];
            float botX = px[i * 2 + 1];
            float botY = py[i * 2 + 1];

            float endX = Math.max(topX, botX);
            float mY = (topY + botY) / 2f;

            if (topX < endX) {
                addHLine(tex, topX, topY, endX - topX, false);
            }

            if (botX < endX) {
                addHLine(tex, botX, botY, endX - botX, false);
            }

            addVLine(tex, endX, topY, botY, false);

            if (numPairs >= 2) {
                addNode(endX, mY);
                addHLine(tex, endX, mY, STUB, false);
                midX[i] = endX + STUB;
            } else {
                midX[i] = endX;
            }

            midY[i] = mY;
            midIsMyPath[i] = false;
        }

        if (midX.length >= 2) {
            connectPoints(kit, lineTex, highlightTex, nodTex, midX, midY, midIsMyPath);
        } else {
            finalX = midX[0];
            finalY = midY[0];
        }
    }

    private void addHLine(Texture tex, float x, float cy, float length, boolean highlighted) {
        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);
        scene.add(line);
        scene.placeTopLeft(line, x, cy - LINE_W / 2f, length, LINE_W);
        if (highlighted) {
            highlightedLines.add(line);
        }
    }

    private void addVLine(Texture tex, float cx, float topY, float botY, boolean highlighted) {
        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);
        scene.add(line);
        scene.placeTopLeft(line, cx - LINE_W / 2f, topY, LINE_W, botY - topY);
        if (highlighted) {
            highlightedLines.add(line);
        }
    }

    private void addNode(float cx, float cy) {
        pendingNodes.add(new float[]{cx, cy});
    }

    private void flushNodes(DesignKit kit, Texture nodTex) {
        for (float[] pos : pendingNodes) {
            Image nod = new Image(nodTex);
            nod.setTouchable(Touchable.disabled);
            scene.add(nod);
            scene.placeCentered(nod, pos[0], pos[1], NOD_SIZE, NOD_SIZE);
        }
        pendingNodes.clear();
    }

    public ArrayList<Image> getHighlightedLines() {
        return highlightedLines;
    }

    public float getFinalX() {
        return finalX;
    }

    public float getFinalY() {
        return finalY;
    }
}
