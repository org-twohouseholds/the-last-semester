package com.extracreditstudios.thelastsemester.battleScreen;

// animations for the shop perks, one method per attack
// attacks that hit the opponent start with a short step towards it (lunge)
// attacks on the user itself (Power Nap, Devour Energy Drinks, Locking in) stay in place
// the pictures used here are drawn in AnimationTextures

import static com.badlogic.gdx.scenes.scene2d.actions.Actions.alpha;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.color;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.delay;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.fadeOut;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.moveBy;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.moveTo;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.parallel;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.removeActor;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.rotateBy;
import static com.badlogic.gdx.scenes.scene2d.actions.Actions.sequence;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Disposable;

public class PerkAnimation implements Disposable {

    private static final Color HIT_COLOR = new Color(1f, 0.4f, 0.4f, 1f);
    private static final Color GHOST_COLOR = new Color(0.6f, 0.85f, 1f, 0.6f);
    private static final Color ENERGY_BLUE = new Color(0.3f, 0.6f, 1f, 1f);
    // glow colour for All-Nighter (the attacker goes from black to this)
    private static final Color SUN_YELLOW = new Color(1f, 0.9f, 0.4f, 1f);

    private final Stage stage;
    private final BitmapFont font;
    private final AnimationTextures textures;

    public PerkAnimation(Stage stage, BitmapFont font) {
        this.stage = stage;
        this.font = font;
        this.textures = new AnimationTextures();
    }

    // attacker attacks target with the given attack; damage is the HP the target lost
    public void play(Image attacker, Image target, String attackName, int damage, Action feedback) {
        switch (attackName) {
            case "Copy & Paste":
                copyPaste(attacker, target);
                break;
            case "Mensa Special":
                mensaSpecial(attacker, target);
                break;
            case "Deadline Panic":
                deadlinePanic(attacker, target);
                break;
            case "All-Nighter":
                allNighter(attacker, target);
                break;
            case "Cheating a Test":
                cheatingATest(attacker, target);
                break;
            case "Power Nap":
                powerNap(attacker);
                attacker.addAction(sequence(delay(1.1f), feedback));
                return;
            case "Devour Energy Drinks":
                devourEnergyDrinks(attacker, target);
                attacker.addAction(sequence(delay(1.1f), feedback));
                return;
            case "Locking in":
                lockingIn(attacker);
                attacker.addAction(sequence(delay(1.1f), feedback));
                return;
            default:
                basicAttack(attacker, target);
                break;
        }
        float impact = impactDelay(attackName);
        target.addAction(hit(impact, feedback));
        if (damage > 0) {
            popText("-" + damage, target, Color.RED, impact);
        }
    }

    static float impactDelay(String attackName) {
        return switch (attackName) {
            case "Copy & Paste" -> 0.55f;
            case "Deadline Panic" -> 1.0f;
            case "All-Nighter" -> 1.35f;
            case "Cheating a Test" -> 0.9f;
            default -> 0.12f; // Basic attack and Mensa Special lunge
        };
    }

    void playPassive(Image affected, String effect, int hpChange) {
        String change = hpChange > 0 ? "+" + hpChange : Integer.toString(hpChange);
        popText(effect + " " + change, affected, hpChange > 0 ? Color.GREEN : Color.RED, 0f);
    }

    // ---------- attacks ----------

    // short step towards the target and back
    private void basicAttack(Image attacker, Image target) {
        lunge(attacker, target);
    }

    // a transparent copy of the attacker slides to the target ("Ctrl+C" -> "Ctrl+V")
    private void copyPaste(Image attacker, Image target) {
        popText("Ctrl+C", attacker, Color.WHITE, 0f);

        Image ghost = new Image(attacker.getDrawable());
        ghost.setBounds(attacker.getX(), attacker.getY(),
            attacker.getWidth(), attacker.getHeight());
        ghost.setColor(GHOST_COLOR.r, GHOST_COLOR.g, GHOST_COLOR.b, 0f);
        ghost.setTouchable(Touchable.disabled);
        stage.addActor(ghost);

        float targetX = target.getX() + (target.getWidth() - ghost.getWidth()) / 2f;
        ghost.addAction(sequence(
            alpha(GHOST_COLOR.a, 0.2f),
            moveTo(targetX, ghost.getY(), 0.35f, Interpolation.pow2In),
            fadeOut(0.2f),
            removeActor()
        ));

        popText("Ctrl+V", target, Color.WHITE, 0.55f);
    }

    // step towards the target and hit, then burger, fries and a donut fall onto the attacker
    // (the healing is shown at the status bar)
    private void mensaSpecial(Image attacker, Image target) {
        lunge(attacker, target);

        // like rain: left and right start high, the middle one lower, all falling together
        fallingObject(textures.burgerTexture, 40f, 32f, Color.WHITE, attacker, -30f, 20f, 0.5f, 0.5f, 0.1f, 200f);
        fallingObject(textures.friesTexture, 32f, 40f, Color.WHITE, attacker, 0f, -20f, 0.5f, 0.5f, 0.1f, 130f);
        fallingObject(textures.donutTexture, 36f, 36f, Color.WHITE, attacker, 30f, 20f, 0.5f, 0.5f, 0.1f, 200f);
    }

    // alarm clock with a racing hand above the attacker, the attacker turns black,
    // then steps forward and hits hard
    private void deadlinePanic(Image attacker, Image target) {
        float dir = direction(attacker, target);

        alarmClock(attacker, 0f, 1.0f, 4f);

        attacker.addAction(sequence(
            color(Color.BLACK, 0.9f),
            moveBy(dir * 45f, 0f, 0.1f, Interpolation.pow2In),
            moveBy(-dir * 45f, 0f, 0.2f, Interpolation.pow2Out),
            color(Color.WHITE, 0.3f)
        ));
    }

    // from night to day: a big moon sinks while a big sun rises, the attacker goes through
    // glow from black to yellow, then steps forward and hits hard
    private void allNighter(Image attacker, Image target) {
        float dir = direction(attacker, target);

        Image moon = overhead(textures.moonTexture, 80f, 80f, attacker);
        Image sun = overhead(textures.sunTexture, 96f, 96f, attacker);
        sun.setY(sun.getY() - 30f);   // the sun starts lower and rises

        moon.addAction(sequence(
            alpha(1f, 0.2f),
            delay(0.3f),
            parallel(moveBy(0f, -30f, 0.7f), fadeOut(0.7f)),
            removeActor()
        ));
        sun.addAction(sequence(
            delay(0.5f),
            parallel(alpha(1f, 0.7f), moveBy(0f, 30f, 0.7f)),
            delay(0.2f),
            fadeOut(0.2f),
            removeActor()
        ));

        attacker.addAction(sequence(
            color(Color.BLACK, 0.2f),
            delay(0.3f),
            color(SUN_YELLOW, 0.6f),
            color(Color.WHITE, 0.15f),
            moveBy(dir * 45f, 0f, 0.1f, Interpolation.pow2In),
            moveBy(-dir * 45f, 0f, 0.2f, Interpolation.pow2Out)
        ));
    }

    // step towards the target, papers (the test answers) rain down on it
    // (the healing is shown at the status bar)
    private void cheatingATest(Image attacker, Image target) {
        popText("Psst!", attacker, Color.WHITE, 0f);
        lunge(attacker, target);

        fallingObject(textures.paperTexture, 21f, 27f, Color.WHITE, target, -30f, 180f, 0.3f, 0.5f, 0f);
        fallingObject(textures.paperTexture, 21f, 27f, Color.WHITE, target, 0f, 180f, 0.45f, 0.5f, 0f);
        fallingObject(textures.paperTexture, 21f, 27f, Color.WHITE, target, 30f, 180f, 0.6f, 0.5f, 0f);
        fallingObject(textures.paperTexture, 21f, 27f, Color.WHITE, target, -15f, 180f, 0.75f, 0.5f, 0f);

    }

    // a clock above the attacker moves on by one hour, "Zzz" next to it, the attacker turns
    // grey while dozing off, then wakes up; no target involved
    private void powerNap(Image attacker) {
        alarmClock(attacker, 0f, 0.9f, 1f / 12f);
        popText("Zzz...", attacker, Color.LIGHT_GRAY, 0f, 55f);

        attacker.addAction(sequence(
            color(Color.GRAY, 0.3f),
            delay(0.4f),
            color(Color.WHITE, 0.2f)
        ));
    }

    // a can floats above the attacker and tips over, blue liquid runs down onto the attacker
    private void devourEnergyDrinks(Image attacker, Image target) {
        float dir = direction(attacker, target);

        // the can floats a bit to the side of the attacker and tips towards the middle of the screen
        tippingObject(textures.canTexture, 24f, 40f, ENERGY_BLUE, attacker, 20f * dir, 110f * dir, 0f, 0.4f, 0.8f);

        for (int i = 0; i < 8; i++) {
            drip(attacker, ENERGY_BLUE, (10f - (i % 3) * 8f) * dir, 0.4f + i * 0.08f);
        }

        attacker.addAction(sequence(
            delay(0.5f),
            color(ENERGY_BLUE, 0.2f),
            moveBy(4f, 0f, 0.03f),
            moveBy(-8f, 0f, 0.03f),
            moveBy(8f, 0f, 0.03f),
            moveBy(-8f, 0f, 0.03f),
            moveBy(8f, 0f, 0.03f),
            moveBy(-4f, 0f, 0.03f),
            color(Color.WHITE, 0.3f)
        ));
        popText("Energy!", attacker, ENERGY_BLUE, 0.9f);
    }

    // an open lock appears above the attacker and snaps shut, the attacker lights up grey
    private void lockingIn(Image attacker) {
        Image open = overhead(textures.lockOpenTexture, 54f, 72f, attacker);
        Image closed = overhead(textures.lockClosedTexture, 54f, 72f, attacker);

        open.addAction(sequence(
            alpha(1f, 0.2f),
            delay(0.3f),
            alpha(0f),
            removeActor()
        ));
        closed.addAction(sequence(
            delay(0.5f),
            alpha(1f),
            moveBy(0f, -6f, 0.05f),
            moveBy(0f, 6f, 0.1f),
            delay(0.5f),
            fadeOut(0.2f),
            removeActor()
        ));

        attacker.addAction(sequence(
            delay(0.5f),
            color(Color.GRAY, 0.1f),
            moveBy(0f, 12f, 0.2f, Interpolation.pow2Out),
            delay(0.3f),
            moveBy(0f, -12f, 0.2f, Interpolation.pow2In),
            color(Color.WHITE, 0.25f)
        ));
    }

    // ---------- building blocks ----------

    // short step towards the target and back (start of every attack that hits the opponent)
    private void lunge(Image attacker, Image target) {
        float dir = direction(attacker, target);
        attacker.addAction(sequence(
            moveBy(dir * 35f, 0f, 0.12f, Interpolation.pow2Out),
            moveBy(-dir * 35f, 0f, 0.18f, Interpolation.pow2In)
        ));
    }

    // Run the first bar update on the same frame as the flash.
    static Action hit(float impact, Action feedback) {
        return sequence(delay(impact), parallel(feedback, sequence(
            color(HIT_COLOR, 0.05f),
            moveBy(8f, 0f, 0.04f),
            moveBy(-16f, 0f, 0.04f),
            moveBy(16f, 0f, 0.04f),
            moveBy(-8f, 0f, 0.04f),
            color(Color.WHITE, 0.25f)
        )));
    }

    // text that appears above a player, rises and fades out
    private void popText(String text, Image above, Color color, float startDelay) {
        popText(text, above, color, startDelay, 0f);
    }

    // same, but moved sideways by xOffset (to show several texts side by side)
    private void popText(String text, Image above, Color color, float startDelay, float xOffset) {
        Label label = new Label(text, new Label.LabelStyle(font, Color.WHITE));
        label.setFontScale(1.6f);
        label.pack();
        label.setColor(color.r, color.g, color.b, 0f);
        label.setPosition(
            above.getX() + (above.getWidth() - label.getWidth()) / 2f + xOffset,
            above.getY() + above.getHeight() * 0.85f
        );
        stage.addActor(label);

        label.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            parallel(
                moveBy(0f, 60f, 0.9f, Interpolation.pow2Out),
                sequence(delay(0.5f), fadeOut(0.4f))
            ),
            removeActor()
        ));
    }

    // an object falls from above onto the player
    private void fallingObject(Texture texture, float width, float height, Color tint,
                               Image onto, float xOffset, float turn,
                               float startDelay, float fallTime, float hold) {
        fallingObject(texture, width, height, tint, onto, xOffset, turn,
            startDelay, fallTime, hold, 140f);
    }

    // same, but startHeight says how far above the landing spot the object starts
    private void fallingObject(Texture texture, float width, float height, Color tint,
                               Image onto, float xOffset, float turn,
                               float startDelay, float fallTime, float hold,
                               float startHeight) {
        Image obj = new Image(texture);
        obj.setSize(width, height);
        obj.setOrigin(width / 2f, height / 2f);
        obj.setColor(tint.r, tint.g, tint.b, 0f);
        obj.setTouchable(Touchable.disabled);

        float x = onto.getX() + onto.getWidth() * 0.5f - width / 2f + xOffset;
        float endY = onto.getY() + onto.getHeight() * 0.65f;
        obj.setPosition(x, endY + startHeight);
        stage.addActor(obj);

        obj.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            parallel(
                moveTo(x, endY, fallTime, Interpolation.pow2In),
                rotateBy(turn, fallTime)
            ),
            delay(hold),
            fadeOut(0.15f),
            removeActor()
        ));
    }

    // a small drop that runs down the player (liquid)
    private void drip(Image onto, Color color, float xOffset, float startDelay) {
        Image drop = new Image(textures.dotTexture);
        drop.setSize(10f, 10f);
        drop.setColor(color.r, color.g, color.b, 0f);
        drop.setTouchable(Touchable.disabled);

        float x = onto.getX() + onto.getWidth() * 0.5f - 5f + xOffset;
        float startY = onto.getY() + onto.getHeight() * 0.95f;
        drop.setPosition(x, startY);
        stage.addActor(drop);

        drop.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            moveTo(x, onto.getY() + onto.getHeight() * 0.1f, 0.5f, Interpolation.pow2In),
            fadeOut(0.1f),
            removeActor()
        ));
    }

    // an alarm clock appears above the player
    private void alarmClock(Image above, float startDelay, float duration, float turns) {
        float size = 64f;
        float x = above.getX() + (above.getWidth() - size) / 2f;
        float y = above.getY() + above.getHeight() + 5f;

        Image clock = new Image(textures.clockTexture);
        clock.setSize(size, size);
        clock.setPosition(x, y);
        clock.setColor(1f, 1f, 1f, 0f);
        clock.setTouchable(Touchable.disabled);
        stage.addActor(clock);

        // the centre of the clock face is 30 px above the bottom of the 64 px texture
        Image hand = new Image(textures.clockHandTexture);
        hand.setSize(4f, 22f);
        hand.setOrigin(2f, 0f);
        hand.setPosition(x + size / 2f - 2f, y + 30f);
        hand.setColor(1f, 1f, 1f, 0f);
        hand.setTouchable(Touchable.disabled);
        stage.addActor(hand);

        clock.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            delay(duration),
            fadeOut(0.2f),
            removeActor()
        ));
        hand.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            rotateBy(-360f * turns, duration),
            fadeOut(0.2f),
            removeActor()
        ));
    }

    // an invisible image centred above the player's head (fade it in with an action)
    private Image overhead(Texture texture, float width, float height, Image above) {
        Image image = new Image(texture);
        image.setSize(width, height);
        image.setPosition(
            above.getX() + (above.getWidth() - width) / 2f,
            above.getY() + above.getHeight() + 5f);
        image.setColor(1f, 1f, 1f, 0f);
        image.setTouchable(Touchable.disabled);
        stage.addActor(image);
        return image;
    }

    // an object appears above the player
    private void tippingObject(Texture texture, float width, float height, Color tint,
                               Image above, float xOffset, float turn, float startDelay,
                               float turnTime, float hold) {
        Image obj = new Image(texture);
        obj.setSize(width, height);
        obj.setOrigin(width / 2f, height / 2f);
        obj.setColor(tint.r, tint.g, tint.b, 0f);
        obj.setTouchable(Touchable.disabled);
        obj.setPosition(
            above.getX() + (above.getWidth() - width) / 2f + xOffset,
            above.getY() + above.getHeight() + 5f);
        stage.addActor(obj);

        obj.addAction(sequence(
            delay(startDelay),
            alpha(1f),
            rotateBy(turn, turnTime),
            delay(hold),
            fadeOut(0.15f),
            removeActor()
        ));
    }

    // +1 if the target is to the right of the attacker, otherwise -1
    private float direction(Image attacker, Image target) {
        return target.getX() > attacker.getX() ? 1f : -1f;
    }

    @Override
    public void dispose() {
        textures.dispose();
    }
}
