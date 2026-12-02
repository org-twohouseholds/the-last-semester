package com.extracreditstudios.thelastsemester.battleScreen;

// "game over" animation, played once when a fighter reaches 0 hp:
// the loser flashes red, gets squashed flat and fades away, a skull pops up
// in its place, the screen darkens, "K.O.!" appears and the winner jumps for joy

import static com.badlogic.gdx.scenes.scene2d.actions.Actions.alpha;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.color;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.delay;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.fadeOut;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.forever;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.moveBy;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.parallel;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.run;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.scaleTo;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.sequence;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;

public class KnockoutAnimation implements Disposable {

    // waits for the last hit animation (PerkAnimation) to finish before the K.O. starts
    private static final float START_DELAY = 0.9f;

    // how long the whole animation takes; BattleScreen waits this long before leaving
    public static final float TOTAL_DURATION = START_DELAY + 2.6f;

    private static final Color HIT_COLOR = new Color(1f, 0.3f, 0.3f, 1f);
    private static final Color KO_YELLOW = new Color(249 / 255f, 244 / 255f, 189 / 255f, 1f);
    private static final Color WIN_GREEN = new Color(0.4f, 0.9f, 0.45f, 1f);
    private static final Color LOSE_RED = new Color(1f, 0.35f, 0.35f, 1f);
    private static final float OVERLAY_ALPHA = 0.55f;
    private static final float SKULL_SIZE = 90f;

    private final Stage stage;
    private final BitmapFont font;
    private final Texture skullTexture;
    private final Texture pixelTexture;

    public KnockoutAnimation(Stage stage, BitmapFont font) {
        this.stage = stage;
        this.font = font;
        this.skullTexture = createSkullTexture();

        // 1x1 white pixel, tinted black for the darkening overlay
        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        pixelTexture = new Texture(pixel);
        pixel.dispose();
    }

    // loser = fighter with 0 hp, winner = the other one, playerWon decides the subtitle
    public void play(Image loser, Image winner, boolean playerWon) {
        darkenScreen();

        // fighters stay visible above the dark overlay
        winner.toFront();
        loser.toFront();

        squashAndFade(loser);
        skull(loser);
        winnerJump(winner);

        bigText("K.O.!", KO_YELLOW, 3.2f, 0.62f, START_DELAY + 0.6f);
        bigText(playerWon ? "YOU WIN!" : "GAME OVER",
            playerWon ? WIN_GREEN : LOSE_RED, 1.8f, 0.52f, START_DELAY + 1.1f);
    }

    // ---------- parts of the animation ----------

    // flashes red, shakes, then gets pressed flat and fades out
    private void squashAndFade(Image loser) {
        loser.addAction(sequence(
            delay(START_DELAY),
            run(() -> loser.setOrigin(Align.bottom)),
            color(HIT_COLOR, 0.1f),
            moveBy(10f, 0f, 0.04f),
            moveBy(-20f, 0f, 0.04f),
            moveBy(20f, 0f, 0.04f),
            moveBy(-10f, 0f, 0.04f),
            parallel(
                scaleTo(1.4f, 0.08f, 0.5f, Interpolation.pow3In),
                sequence(delay(0.2f), fadeOut(0.4f))
            )
        ));
    }

    // skull pops up where the loser stood and then floats gently
    private void skull(Image loser) {
        Image skull = new Image(skullTexture);
        skull.setSize(SKULL_SIZE, SKULL_SIZE);
        skull.setOrigin(Align.center);
        skull.setPosition(
            loser.getX() + (loser.getWidth() - SKULL_SIZE) / 2f,
            loser.getY() + loser.getHeight() * 0.25f
        );
        skull.setScale(0f);
        skull.getColor().a = 0f;
        skull.setTouchable(Touchable.disabled);
        stage.addActor(skull);

        skull.addAction(sequence(
            delay(START_DELAY + 0.55f),
            parallel(
                alpha(1f, 0.15f),
                scaleTo(1.25f, 1.25f, 0.25f, Interpolation.swingOut)
            ),
            scaleTo(1f, 1f, 0.12f),
            forever(sequence(
                moveBy(0f, 8f, 0.6f, Interpolation.sine),
                moveBy(0f, -8f, 0.6f, Interpolation.sine)
            ))
        ));
    }

    // winner hops twice
    private void winnerJump(Image winner) {
        winner.addAction(sequence(
            delay(START_DELAY + 0.9f),
            moveBy(0f, 25f, 0.15f, Interpolation.pow2Out),
            moveBy(0f, -25f, 0.15f, Interpolation.pow2In),
            moveBy(0f, 25f, 0.15f, Interpolation.pow2Out),
            moveBy(0f, -25f, 0.15f, Interpolation.pow2In)
        ));
    }

    // dark layer over the whole screen (also dims the buttons and bars)
    private void darkenScreen() {
        Image overlay = new Image(pixelTexture);
        overlay.setBounds(0, 0,
            stage.getViewport().getWorldWidth(), stage.getViewport().getWorldHeight());
        overlay.setColor(0f, 0f, 0f, 0f);
        overlay.setTouchable(Touchable.disabled);
        stage.addActor(overlay);

        overlay.addAction(sequence(
            delay(START_DELAY + 0.3f),
            alpha(OVERLAY_ALPHA, 0.5f)
        ));
    }

    // text with a black shadow that pops in at the given height (0 = bottom, 1 = top)
    private void bigText(String text, Color color, float fontScale, float heightFactor,
                         float startDelay) {
        float centerX = stage.getViewport().getWorldWidth() / 2f;
        float centerY = stage.getViewport().getWorldHeight() * heightFactor;

        Label shadow = label(text, Color.BLACK, fontScale);
        Label front = label(text, color, fontScale);
        popIn(shadow, centerX + 3f, centerY - 3f, startDelay);
        popIn(front, centerX, centerY, startDelay);
    }

    private Label label(String text, Color color, float fontScale) {
        Label label = new Label(text, new Label.LabelStyle(font, Color.WHITE));
        label.setFontScale(fontScale);
        label.setColor(color);
        label.pack();
        return label;
    }

    // labels can't be scaled directly, so they are wrapped in a transform container
    private void popIn(Label label, float centerX, float centerY, float startDelay) {
        Container<Label> box = new Container<>(label);
        box.setTransform(true);
        box.pack();
        box.setOrigin(Align.center);
        box.setPosition(centerX - box.getWidth() / 2f, centerY - box.getHeight() / 2f);
        box.setScale(0f);
        box.setTouchable(Touchable.disabled);
        stage.addActor(box);

        box.addAction(sequence(
            delay(startDelay),
            scaleTo(1f, 1f, 0.35f, Interpolation.swingOut)
        ));
    }

    // ---------- skull drawing ----------

    // simple comic skull with a black outline, drawn once into a texture
    private static Texture createSkullTexture() {
        Pixmap p = new Pixmap(128, 128, Pixmap.Format.RGBA8888);

        // black outline (slightly bigger shapes underneath)
        p.setColor(Color.BLACK);
        p.fillCircle(64, 54, 50);
        p.fillRectangle(30, 66, 68, 50);
        p.fillCircle(36, 110, 8);
        p.fillCircle(92, 110, 8);

        // white head and jaw
        p.setColor(Color.WHITE);
        p.fillCircle(64, 54, 45);
        p.fillRectangle(35, 70, 58, 40);
        p.fillCircle(40, 108, 5);
        p.fillCircle(88, 108, 5);

        // eyes, nose and teeth
        p.setColor(Color.BLACK);
        p.fillCircle(45, 58, 13);
        p.fillCircle(83, 58, 13);
        p.fillTriangle(64, 72, 56, 86, 72, 86);
        p.fillRectangle(36, 95, 56, 3);
        for (int x = 47; x <= 81; x += 11) {
            p.fillRectangle(x, 95, 3, 18);
        }

        Texture texture = new Texture(p);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose();
        return texture;
    }

    @Override
    public void dispose() {
        skullTexture.dispose();
        pixelTexture.dispose();
    }
}
