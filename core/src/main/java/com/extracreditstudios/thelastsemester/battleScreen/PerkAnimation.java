package com.extracreditstudios.thelastsemester.battleScreen;

// animations for the shop perks, one method per attack
// attacks that hit the opponent start with a short step towards it (lunge)
// attacks on the user itself (Power Nap, Devour Energy Drinks, Locking in) stay in place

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
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Disposable;
import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;

public class PerkAnimation implements Disposable {

    private static final Color HIT_COLOR = new Color(1f, 0.4f, 0.4f, 1f);
    private static final Color GHOST_COLOR = new Color(0.6f, 0.85f, 1f, 0.6f);
    private static final Color LEAFY_GREEN = new Color(0.4f, 0.8f, 0.185f, 1f);
    private static final Color ENERGY_BLUE = new Color(0.3f, 0.6f, 1f, 1f);
    // glow colour for All-Nighter (the attacker goes from black to this)
    private static final Color SUN_YELLOW = new Color(1f, 0.9f, 0.4f, 1f);

    private final Stage stage;
    private final BitmapFont font;

    private final Texture dotTexture;
    private final Texture paperTexture;
    private final Texture canTexture;
    private final Texture clockTexture;
    private final Texture clockHandTexture;
    private final Texture burgerTexture;
    private final Texture friesTexture;
    private final Texture donutTexture;
    private final Texture moonTexture;
    private final Texture sunTexture;
    private final Texture lockOpenTexture;
    private final Texture lockClosedTexture;

    public PerkAnimation(Stage stage, BitmapFont font) {
        this.stage = stage;
        this.font = font;

        // small white circle, tinted per effect
        Pixmap pixmap = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
        pixmap.setColor(Color.WHITE);
        pixmap.fillCircle(8, 8, 7);
        dotTexture = new Texture(pixmap);
        pixmap.dispose();

        // small white sheet of paper with a few grey lines
        Pixmap paper = new Pixmap(14, 18, Pixmap.Format.RGBA8888);
        paper.setColor(Color.WHITE);
        paper.fill();
        paper.setColor(Color.LIGHT_GRAY);
        paper.drawLine(2, 4, 11, 4);
        paper.drawLine(2, 8, 11, 8);
        paper.drawLine(2, 12, 11, 12);
        paperTexture = new Texture(paper);
        paper.dispose();

        // small can shape (white with a grey band), tinted when used
        Pixmap can = new Pixmap(12, 20, Pixmap.Format.RGBA8888);
        can.setColor(Color.WHITE);
        can.fill();
        can.setColor(Color.LIGHT_GRAY);
        can.fillRectangle(0, 7, 12, 6);
        canTexture = new Texture(can);
        can.dispose();

        // alarm clock: red body, white face, tick marks, two bells on top
        Pixmap clock = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        clock.setColor(Color.RED);
        clock.fillCircle(12, 8, 7);
        clock.fillCircle(52, 8, 7);
        clock.fillCircle(32, 34, 28);
        clock.setColor(Color.WHITE);
        clock.fillCircle(32, 34, 22);
        clock.setColor(Color.DARK_GRAY);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            clock.drawLine(
                (int) (32 + Math.sin(angle) * 17), (int) (34 - Math.cos(angle) * 17),
                (int) (32 + Math.sin(angle) * 21), (int) (34 - Math.cos(angle) * 21));
        }
        clockTexture = new Texture(clock);
        clock.dispose();

        // clock hand: thin dark bar, turned around its lower end
        Pixmap hand = new Pixmap(4, 22, Pixmap.Format.RGBA8888);
        hand.setColor(Color.DARK_GRAY);
        hand.fill();
        clockHandTexture = new Texture(hand);
        hand.dispose();

        // pixel food for Mensa Special: burger, fries, donut
        Pixmap burger = new Pixmap(20, 16, Pixmap.Format.RGBA8888);
        burger.setColor(0.85f, 0.55f, 0.2f, 1f);   // top bun
        burger.fillRectangle(3, 0, 14, 1);
        burger.fillRectangle(1, 1, 18, 4);
        burger.setColor(0.3f, 0.75f, 0.2f, 1f);    // lettuce
        burger.fillRectangle(0, 5, 20, 2);
        burger.setColor(1f, 0.85f, 0.2f, 1f);      // cheese
        burger.fillRectangle(1, 7, 18, 2);
        burger.setColor(0.4f, 0.2f, 0.1f, 1f);     // patty
        burger.fillRectangle(1, 9, 18, 3);
        burger.setColor(0.85f, 0.55f, 0.2f, 1f);   // bottom bun
        burger.fillRectangle(1, 12, 18, 3);
        burger.fillRectangle(3, 15, 14, 1);
        burgerTexture = pixelTexture(burger);

        Pixmap fries = new Pixmap(16, 20, Pixmap.Format.RGBA8888);
        fries.setColor(1f, 0.85f, 0.2f, 1f);       // yellow sticks
        for (int i = 0; i < 5; i++) {
            fries.fillRectangle(2 + i * 3, (i % 2) * 2, 2, 12);
        }
        fries.setColor(0.85f, 0.1f, 0.1f, 1f);     // red box
        fries.fillRectangle(1, 10, 14, 10);
        friesTexture = pixelTexture(fries);

        Pixmap donut = new Pixmap(18, 18, Pixmap.Format.RGBA8888);
        donut.setColor(0.85f, 0.6f, 0.3f, 1f);     // dough
        donut.fillCircle(9, 9, 8);
        donut.setColor(0.95f, 0.5f, 0.7f, 1f);     // pink icing
        donut.fillCircle(9, 8, 7);
        donut.setColor(1f, 1f, 1f, 1f);            // sprinkles
        donut.drawPixel(5, 5);
        donut.drawPixel(12, 4);
        donut.drawPixel(13, 9);
        donut.drawPixel(4, 10);
        donut.drawPixel(10, 13);
        donut.setBlending(Pixmap.Blending.None);   // hole: fully transparent
        donut.setColor(0f, 0f, 0f, 0f);
        donut.fillCircle(9, 9, 2);
        donutTexture = pixelTexture(donut);

        // moon (crescent) and sun (disc with rays) for All-Nighter
        Pixmap moon = new Pixmap(40, 40, Pixmap.Format.RGBA8888);
        moon.setColor(0.95f, 0.95f, 0.7f, 1f);
        moon.fillCircle(20, 20, 16);
        moon.setBlending(Pixmap.Blending.None);    // cut out a second circle: crescent
        moon.setColor(0f, 0f, 0f, 0f);
        moon.fillCircle(27, 16, 13);
        moonTexture = pixelTexture(moon);

        Pixmap sun = new Pixmap(48, 48, Pixmap.Format.RGBA8888);
        sun.setColor(1f, 0.85f, 0.2f, 1f);
        for (int i = 0; i < 12; i++) {             // rays
            double angle = i * Math.PI / 6;
            int x1 = 24 + (int) (Math.sin(angle) * 15);
            int y1 = 24 - (int) (Math.cos(angle) * 15);
            int x2 = 24 + (int) (Math.sin(angle) * 23);
            int y2 = 24 - (int) (Math.cos(angle) * 23);
            sun.drawLine(x1, y1, x2, y2);
            sun.drawLine(x1 + 1, y1, x2 + 1, y2);
        }
        sun.fillCircle(24, 24, 12);
        sunTexture = pixelTexture(sun);

        // padlock for Locking in: the open one has its shackle raised and detached
        lockClosedTexture = pixelTexture(lockPixmap(14));
        lockOpenTexture = pixelTexture(lockPixmap(7));
    }

    // draws a padlock; shackleY is the height of the shackle ring (14 = closed, 7 = open)
    private static Pixmap lockPixmap(int shackleY) {
        Pixmap lock = new Pixmap(24, 32, Pixmap.Format.RGBA8888);
        lock.setColor(0.7f, 0.72f, 0.77f, 1f);     // shackle: silver ring
        lock.fillCircle(12, shackleY, 7);
        lock.setBlending(Pixmap.Blending.None);    // cut the inside of the ring
        lock.setColor(0f, 0f, 0f, 0f);
        lock.fillCircle(12, shackleY, 4);
        lock.setBlending(Pixmap.Blending.SourceOver);
        lock.setColor(0.82f, 0.84f, 0.88f, 1f);    // body: silver
        lock.fillRectangle(4, 16, 16, 14);
        lock.setColor(0.25f, 0.2f, 0.1f, 1f);      // keyhole
        lock.fillCircle(12, 21, 2);
        lock.fillRectangle(11, 22, 2, 4);
        return lock;
    }

    // attacker attacks target with the given attack; damage is the HP the target lost
    public void play(Image attacker, Image target, String attackName, int damage) {
        switch (attackName) {
            case "Copy & Paste":
                copyPaste(attacker, target, damage);
                break;
            case "Mensa Special":
                mensaSpecial(attacker, target, damage, BalanceConfig.MENSA_SPECIAL_HEAL);
                break;
            case "Deadline Panic":
                deadlinePanic(attacker, target, damage);
                break;
            case "All-Nighter":
                allNighter(attacker, target, damage);
                break;
            case "Cheating a Test":
                cheatingATest(attacker, target, damage);
                break;
            case "Power Nap":
                powerNap(attacker);
                break;
            case "Devour Energy Drinks":
                devourEnergyDrinks(attacker);
                break;
            case "Locking in":
                lockingIn(attacker);
                break;
            default:
                basicAttack(attacker, target, damage);
                break;
        }
    }

    // ---------- attacks ----------

    // short step towards the target and back
    private void basicAttack(Image attacker, Image target, int damage) {
        lunge(attacker, target);
        hit(target, damage, 0.12f);
    }

    // a transparent copy of the attacker slides to the target ("Ctrl+C" -> "Ctrl+V")
    private void copyPaste(Image attacker, Image target, int damage) {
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
        hit(target, damage, 0.55f);
    }

    // step towards the target and hit, then burger, fries and a donut fall onto the attacker and heal
    private void mensaSpecial(Image attacker, Image target, int damage, int damageHealed) {
        lunge(attacker, target);
        hit(target, damage, 0.12f);

        // like rain: left and right start high, the middle one lower, all falling together
        fallingObject(burgerTexture, 40f, 32f, Color.WHITE, attacker, -30f, 20f, 0.5f, 0.5f, 0.1f, 200f);
        fallingObject(friesTexture, 32f, 40f, Color.WHITE, attacker, 0f, -20f, 0.5f, 0.5f, 0.1f, 130f);
        fallingObject(donutTexture, 36f, 36f, Color.WHITE, attacker, 30f, 20f, 0.5f, 0.5f, 0.1f, 200f);

        healed(attacker, damageHealed, 1.05f);
    }

    // alarm clock with a racing hand above the attacker, the attacker turns black,
    // then steps forward and hits hard
    private void deadlinePanic(Image attacker, Image target, int damage) {
        float dir = direction(attacker, target);

        alarmClock(attacker, 0f, 1.0f, 4f);

        attacker.addAction(sequence(
            color(Color.BLACK, 0.9f),
            moveBy(dir * 45f, 0f, 0.1f, Interpolation.pow2In),
            moveBy(-dir * 45f, 0f, 0.2f, Interpolation.pow2Out),
            color(Color.WHITE, 0.3f)
        ));
        hit(target, damage, 1.0f);
    }

    // from night to day: a big moon sinks while a big sun rises, the attacker goes through
    // glow from black to yellow, then steps forward and hits hard
    private void allNighter(Image attacker, Image target, int damage) {
        float dir = direction(attacker, target);

        Image moon = overhead(moonTexture, 80f, 80f, attacker);
        Image sun = overhead(sunTexture, 96f, 96f, attacker);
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
        hit(target, damage, 1.35f);
    }

    // step towards the target, papers (the test answers) rain down on it, attacker heals
    private void cheatingATest(Image attacker, Image target, int damage) {
        popText("Psst!", attacker, Color.WHITE, 0f);
        lunge(attacker, target);

        fallingObject(paperTexture, 21f, 27f, Color.WHITE, target, -30f, 180f, 0.3f, 0.5f, 0f);
        fallingObject(paperTexture, 21f, 27f, Color.WHITE, target, 0f, 180f, 0.45f, 0.5f, 0f);
        fallingObject(paperTexture, 21f, 27f, Color.WHITE, target, 30f, 180f, 0.6f, 0.5f, 0f);
        fallingObject(paperTexture, 21f, 27f, Color.WHITE, target, -15f, 180f, 0.75f, 0.5f, 0f);

        hit(target, damage, 0.9f);
        healed(attacker, 0, 1.3f);
    }

    // a clock above the attacker moves on by one hour, "Zzz" next to it, the attacker turns
    // grey while dozing off, then wakes up (green flash); no target involved
    private void powerNap(Image attacker) {
        alarmClock(attacker, 0f, 0.9f, 1f / 12f);
        popText("Zzz...", attacker, Color.LIGHT_GRAY, 0f, 55f);

        attacker.addAction(sequence(
            color(Color.GRAY, 0.3f),
            delay(0.4f),
            color(Color.WHITE, 0.2f)
        ));

        healed(attacker, 0, 1.1f);

    }

    // a can floats above the attacker and tips over it, blue liquid runs down onto the
    // attacker, who glows blue (charges up) and jitters
    private void devourEnergyDrinks(Image attacker) {
        // the can floats a bit to the right of the attacker and tips to the lower left
        tippingObject(canTexture, 24f, 40f, ENERGY_BLUE, attacker, 40f, 110f, 0f, 0.4f, 0.8f);

        for (int i = 0; i < 8; i++) {
            drip(attacker, ENERGY_BLUE, 10f - (i % 3) * 8f, 0.4f + i * 0.08f);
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

    // an open padlock appears above the attacker and snaps shut, the attacker lights up grey
    // and rises for a moment; no target involved
    private void lockingIn(Image attacker) {
        Image open = overhead(lockOpenTexture, 54f, 72f, attacker);
        Image closed = overhead(lockClosedTexture, 54f, 72f, attacker);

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

    // target flashes red, shakes and shows the damage number
    private void hit(Image target, int damage, float startDelay) {
        target.addAction(sequence(
            delay(startDelay),
            color(HIT_COLOR, 0.05f),
            moveBy(8f, 0f, 0.04f),
            moveBy(-16f, 0f, 0.04f),
            moveBy(16f, 0f, 0.04f),
            moveBy(-8f, 0f, 0.04f),
            color(Color.WHITE, 0.25f)
        ));
        if (damage > 0) {
            popText("-" + damage, target, Color.RED, startDelay);
        }
    }

    // shows the health gained as a number above the user (the bar lights up in StatusBarsView)
    private void healed(Image attacker, int damageHealed, float startDelay) {
        if (damageHealed > 0) {
            popText("+" + damageHealed, attacker, Color.GREEN, startDelay);
        }
    }

    // text that appears above an actor, rises and fades out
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

    // an object falls from above onto the actor and turns by "turn" degrees while falling,
    // stays for "hold" seconds, then fades out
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

    // a small drop that runs down the actor (liquid)
    private void drip(Image onto, Color color, float xOffset, float startDelay) {
        Image drop = new Image(dotTexture);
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

    // an alarm clock appears above the actor, its hand turns "turns" times in "duration" seconds
    private void alarmClock(Image above, float startDelay, float duration, float turns) {
        float size = 64f;
        float x = above.getX() + (above.getWidth() - size) / 2f;
        float y = above.getY() + above.getHeight() + 5f;

        Image clock = new Image(clockTexture);
        clock.setSize(size, size);
        clock.setPosition(x, y);
        clock.setColor(1f, 1f, 1f, 0f);
        clock.setTouchable(Touchable.disabled);
        stage.addActor(clock);

        // the centre of the clock face is 30 px above the bottom of the 64 px texture
        Image hand = new Image(clockHandTexture);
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

    // an invisible image centred above the actor's head (fade it in with an action)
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

    // an object appears above the actor, tips over by "turn" degrees, stays for "hold"
    // seconds, then fades out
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

    // makes a texture from a pixmap with sharp pixels (no blurring) and frees the pixmap
    private static Texture pixelTexture(Pixmap pixmap) {
        Texture texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pixmap.dispose();
        return texture;
    }

    // +1 if the target is to the right of the attacker, otherwise -1
    private float direction(Image attacker, Image target) {
        return target.getX() > attacker.getX() ? 1f : -1f;
    }

    @Override
    public void dispose() {
        dotTexture.dispose();
        paperTexture.dispose();
        canTexture.dispose();
        clockTexture.dispose();
        clockHandTexture.dispose();
        burgerTexture.dispose();
        friesTexture.dispose();
        donutTexture.dispose();
        moonTexture.dispose();
        sunTexture.dispose();
        lockOpenTexture.dispose();
        lockClosedTexture.dispose();
    }
}
