package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;


public class ExamPaper extends Group {

    // eine Linie ist 44 bei 430 x 932
    public static final float LINE_RATIO = 44f / 430f;
    public static final float LINE_RATIO_HEIGHT = 44f / 932f;   // für kurze Handys
    public static final int HEADER_LINES = 2;

    // Blau = was der Spieler geschrieben hat
    public static final Color INK = Color.valueOf("323C55");
    public static final Color GREY_INK = Color.valueOf("A5A9B2");

    private static final Color PAPER = Color.valueOf("F7F3EB");
    private static final Color PAPER_LINE = Color.valueOf("E4DED2");
    private static final Color MARGIN_LINE = Color.valueOf("E8A9A4");
    private static final Color HEADER = Color.valueOf("E4E3C2");
    private static final Color HEADER_EDGE = Color.valueOf("D3D1A9");

    private static final float MARGIN_X = 44f / 430f;   // roter Randstrich, Anteil der Breite

    private final DesignKit kit;

    public ExamPaper(DesignKit kit, float w, float h, float line) {
        this.kit = kit;
        setSize(w, h);
        setTouchable(Touchable.disabled);

        float headerH = HEADER_LINES * line;

        addRect(PAPER, 0, 0, w, h);

        for (float top = headerH + line; top < h; top += line) {
            addRect(PAPER_LINE, 0, h - top, w, 1);
        }

        addRect(MARGIN_LINE, w * MARGIN_X, 0, 2, h - headerH);
        addRect(HEADER, 0, h - headerH, w, headerH);
        addRect(HEADER_EDGE, 0, h - headerH, w, 2);
    }


    public static float lineFor(float w, float h) {
        return Math.min(w * LINE_RATIO, h * LINE_RATIO_HEIGHT);
    }


    public static Label onLine(DesignKit kit, String text, float scale, int align, Color color) {
        Label label = kit.whiteLabel(text, color, scale);
        label.setAlignment(align);
        return label;
    }

    private void addRect(Color color, float x, float y, float width, float height) {
        Image rect = new Image(kit.solidTexture(color));
        rect.setBounds(x, y, width, height);
        addActor(rect);
    }
}
