package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

// Gelber Zettel mit roter Stecknadel wie auf der Charakter-Auswahl, für Texte beliebiger Länge.
// Der Zettel ist ein NinePatch: Ecken und Rand bleiben beim Dehnen gleich dick.
//     Table note = PinnedNote.create(kit, 330);
//     PinnedNote.addText(note, kit.label(...), 0);
final class PinnedNote {

    private static final String NOTE = "finaldesign_data/zettel_light.png";
    private static final String PIN = "finaldesign_data/stecknadel.png";

    private static final int EDGE = 16;          // Rand im Zettelbild (Pixel), der nicht gedehnt wird
    private static final float PIN_WIDTH = 20f;

    // Innenabstand: das Papier beginnt erst ein paar Pixel innerhalb des Bildes
    private static final float PAD_TOP = 22f;
    private static final float PAD_LEFT = 24f;
    private static final float PAD_BOTTOM = 18f;
    private static final float PAD_RIGHT = 18f;

    private PinnedNote() {
    }

    // Zettel mit fester Breite, die Höhe ergibt sich aus den Zeilen (getPrefHeight)
    static Table create(DesignKit kit, float width) {
        Image pin = pin(kit);
        Table note = new Table() {
            @Override
            public void layout() {
                super.layout();
                pin.setPosition((getWidth() - pin.getWidth()) / 2f, getHeight() - pin.getHeight() * 0.55f);
            }
        };
        // ohne kleinere Mindestgröße wäre jeder Zettel mindestens so hoch wie das Bild (197 px)
        NinePatchDrawable background = new NinePatchDrawable(new NinePatch(kit.texture(NOTE), EDGE, EDGE, EDGE, EDGE));
        background.setMinSize(2 * EDGE, 2 * EDGE);
        note.setBackground(background);
        note.top().left().pad(PAD_TOP, PAD_LEFT, PAD_BOTTOM, PAD_RIGHT);
        note.setWidth(width);
        note.addActor(pin);
        return note;
    }

    // linksbündige Zeile mit Umbruch. Die Breite wird vorher gesetzt, sonst stimmt die Höhe nicht.
    static void addText(Table note, Label label, float padTop) {
        float width = note.getWidth() - PAD_LEFT - PAD_RIGHT;
        label.setWrap(true);
        label.setAlignment(Align.left);
        label.setWidth(width);
        note.add(label).width(width).left().padTop(padTop).row();
    }

    private static Image pin(DesignKit kit) {
        Texture texture = kit.texture(PIN);
        Image pin = new Image(texture);
        pin.setScaling(Scaling.fit);
        pin.setSize(PIN_WIDTH, PIN_WIDTH * DesignKit.aspect(texture));
        return pin;
    }
}
