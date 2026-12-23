package com.extracreditstudios.thelastsemester.battleScreen;

// the pictures (textures) of the attack animations, drawn with code (no image files)

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;

public class AnimationTextures implements Disposable {

    public final Texture dotTexture;
    public final Texture paperTexture;
    public final Texture canTexture;
    public final Texture clockTexture;
    public final Texture clockHandTexture;
    public final Texture burgerTexture;
    public final Texture friesTexture;
    public final Texture donutTexture;
    public final Texture moonTexture;
    public final Texture sunTexture;
    public final Texture lockOpenTexture;
    public final Texture lockClosedTexture;

    public AnimationTextures() {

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

    // makes a texture from a pixmap with sharp pixels (no blurring) and frees the pixmap
    private static Texture pixelTexture(Pixmap pixmap) {
        Texture texture = new Texture(pixmap);
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        pixmap.dispose();
        return texture;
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
