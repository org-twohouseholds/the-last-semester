package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

/** Shows a short text box over the attack buttons, e.g. "You attacked with Copy & Paste". */
public class TurnLabel {
    private static final float BOX_BOTTOM = 20f;

    private final Stage stage;
    private final Table box;
    private final Label label;
    private final Texture background;

    public TurnLabel(Stage stage, BitmapFont font) {
        this.stage = stage;

        // dark, slightly see-through background (1x1 pixel, stretched)
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(0f, 0f, 0f, 0.75f);
        pixmap.fill();
        background = new Texture(pixmap);
        pixmap.dispose();

        label = new Label("", new Label.LabelStyle(font, Color.WHITE));
        label.setWrap(true);
        label.setAlignment(Align.center);

        box = new Table();
        box.setBackground(new TextureRegionDrawable(background));
        box.add(label).width(340f).pad(12f);
        box.setVisible(false);
        stage.addActor(box);
    }

    /** Shows the text for the given time, then hides it again. */
    public void show(String text, float seconds) {
        label.setText(text);
        box.pack();
        box.setPosition((stage.getWidth() - box.getWidth()) / 2f, BOX_BOTTOM);
        box.toFront();
        box.clearActions();
        box.setVisible(true);
        box.addAction(Actions.sequence(Actions.delay(seconds), Actions.visible(false)));
    }

    public void remove() {
        box.remove();
        background.dispose();
    }
}
