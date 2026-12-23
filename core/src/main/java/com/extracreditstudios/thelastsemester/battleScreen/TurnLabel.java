package com.extracreditstudios.thelastsemester.battleScreen;

// light box over the attack buttons that tells who did what in the last turn

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

public class TurnLabel {

    // space between the box and the edge of the screen / the buttons area
    private static final float MARGIN_SIDE = 12f;
    private static final float MARGIN_BOTTOM = 6f;
    // space between the box and the text
    private static final float SIDE_PAD = 20f;
    private static final float TEXT_SCALE = 1.4f;
    // fully opaque, the buttons behind it can not be seen (light beige, a bit lighter than the buttons)
    private static final Color BG_COLOR = new Color(0.98f, 0.93f, 0.75f, 1f);
    private static final Color TEXT_COLOR = Color.BLACK;
    private static final float FADE_TIME = 0.2f;

    private final Table box;
    private final Label label;
    private final Texture background;

    // creates the box (hidden): as wide as the screen, as high as the area of the attack buttons
    public TurnLabel(Stage stage, BitmapFont font) {
        Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixmap.setColor(BG_COLOR);
        pixmap.fill();
        background = new Texture(pixmap);
        pixmap.dispose();

        label = new Label("", new Label.LabelStyle(font, TEXT_COLOR));
        label.setWrap(true);
        label.setAlignment(Align.center);
        label.setFontScale(TEXT_SCALE);

        box = new Table();
        box.setBackground(new TextureRegionDrawable(new TextureRegion(background)));
        float boxWidth = stage.getWidth() - 2 * MARGIN_SIDE;
        box.add(label).width(boxWidth - 2 * SIDE_PAD);
        box.setSize(boxWidth, AttackButtonsView.BLOCK_H);
        box.setPosition(MARGIN_SIDE, AttackButtonsView.BLOCK_Y);
        box.setTouchable(Touchable.enabled);
        box.setVisible(false);
        stage.addActor(box);
    }

    // shows the text for the given time, then fades out
    public void show(String text, float seconds) {
        label.setText(text);
        box.clearActions();
        box.setColor(1f, 1f, 1f, 1f);
        box.setVisible(true);
        box.toFront();
        box.addAction(Actions.sequence(
            Actions.delay(Math.max(0f, seconds - FADE_TIME)),
            Actions.fadeOut(FADE_TIME),
            Actions.visible(false)
        ));
    }

    // removes the box from the stage and frees its texture
    public void remove() {
        box.remove();
        background.dispose();
    }
}
