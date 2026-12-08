package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;

import java.util.Random;

// Draws the shop background in code (no image file needed):
// pale green wall, chalkboard for title + timer, small sign for the CP,
// cork pinboard for the offers and a kiosk counter with coffee machine and cups.
// Positions use the same height shares as ShopScreen (0 = bottom, 1 = top).
public final class ShopBackground {

    private static final int W = 860;
    private static final int H = 1864;

    // colours (r, g, b)
    private static final int[] WALL = {214, 219, 170};
    private static final int[] WALL_DARK = {200, 205, 156};
    private static final int[] WOOD = {176, 137, 104};
    private static final int[] WOOD_D = {154, 106, 67};
    private static final int[] WOOD_DD = {110, 74, 48};
    private static final int[] BOARD = {92, 118, 104};
    private static final int[] SMUDGE = {97, 123, 109};
    private static final int[] CORK = {201, 160, 108};
    private static final int[] CORK_SPOTS_1 = {176, 134, 86};
    private static final int[] CORK_SPOTS_2 = {212, 175, 124};
    private static final int[] CORK_SPOTS_3 = {186, 145, 95};
    private static final int[] LINE = {90, 62, 44};
    private static final int[] PIN = {214, 52, 52};
    private static final int[] PIN_SHINE = {255, 150, 150};
    private static final int[] WHITE = {250, 248, 240};
    private static final int[] GREY = {120, 120, 120};

    private ShopBackground() {
    }

    // creates the texture; dispose it when the screen is disposed
    public static Texture create() {
        Pixmap p = new Pixmap(W, H, Pixmap.Format.RGBA8888);
        Random random = new Random(7); // fixed seed = same picture every time

        drawWall(p);
        drawChalkboard(p, random);
        drawCpSign(p);
        drawPinboard(p, random);
        drawCounter(p);

        Texture texture = new Texture(p);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        p.dispose();
        return texture;
    }

    // ---------- parts ----------

    private static void drawWall(Pixmap p) {
        color(p, WALL);
        p.fill();
        color(p, WALL_DARK);
        for (int x = 0; x < W; x += 86) {
            p.fillRectangle(x, 0, 43, H);
        }
        // wooden rail behind the counter
        color(p, WOOD);
        p.fillRectangle(0, y(0.25f), W, y(0.235f) - y(0.25f));
        color(p, LINE);
        p.fillRectangle(0, y(0.25f) - 1, W, 3);
    }

    // chalkboard for "Choose Your Attack" and the timer
    private static void drawChalkboard(Pixmap p, Random random) {
        int x0 = 120, x1 = 740, y0 = y(0.985f), y1 = y(0.83f);
        framedRect(p, x0 - 22, y0 - 22, x1 + 22, y1 + 22, WOOD, 4);
        framedRect(p, x0, y0, x1, y1, BOARD, 3);

        color(p, SMUDGE);
        for (int i = 0; i < 28; i++) {
            int r = 10 + random.nextInt(31);
            int cx = between(random, x0 + r + 4, x1 - r - 4);
            int cy = between(random, y0 + r / 3 + 4, y1 - r / 3 - 4);
            fillEllipse(p, cx, cy, r, r / 3);
        }

        framedRect(p, x0 + 60, y1 + 22, x1 - 60, y1 + 36, WOOD_D, 3); // chalk tray
        color(p, WHITE);
        p.fillRectangle(x0 + 120, y1 + 12, 50, 12);                    // piece of chalk
    }

    // small sign that holds the "CP: ..." label
    private static void drawCpSign(Pixmap p) {
        int sx0 = 255, sx1 = 605, sy = y(0.70f);

        color(p, LINE);
        thickLine(p, 300, sy - 58, 330, sy - 110, 4);
        thickLine(p, 560, sy - 58, 530, sy - 110, 4);
        framedCircle(p, 330, sy - 110, 8, GREY, 2);
        framedCircle(p, 530, sy - 110, 8, GREY, 2);

        framedRect(p, sx0 - 16, sy - 74, sx1 + 16, sy + 74, WOOD, 4);
        framedRect(p, sx0, sy - 58, sx1, sy + 58, BOARD, 3);
    }

    // cork pinboard where the two offers hang
    private static void drawPinboard(Pixmap p, Random random) {
        int bx0 = 70, bx1 = 790, by0 = y(0.645f), by1 = y(0.29f);
        framedRect(p, bx0 - 26, by0 - 26, bx1 + 26, by1 + 26, WOOD_D, 4);
        framedRect(p, bx0, by0, bx1, by1, CORK, 3);

        int[][] spots = {CORK_SPOTS_1, CORK_SPOTS_2, CORK_SPOTS_3};
        int[] sizes = {1, 2, 2, 3};
        for (int i = 0; i < 2600; i++) {
            color(p, spots[random.nextInt(spots.length)]);
            p.fillCircle(between(random, bx0 + 4, bx1 - 4), between(random, by0 + 4, by1 - 4),
                sizes[random.nextInt(sizes.length)]);
        }

        // decorative notes in the corners (outside the button area)
        note(p, bx0 + 28, by0 + 30, 90, 80, new int[]{247, 240, 180}, -8);
        note(p, bx1 - 110, by1 - 102, 95, 85, new int[]{200, 225, 240}, 6);

        int[][] pins = {{bx0 + 62, by0 + 30}, {bx1 - 70, by1 - 100}, {bx0 + 20, by1 - 30}, {bx1 - 20, by0 + 24}};
        for (int[] pin : pins) {
            framedCircle(p, pin[0], pin[1], 13, PIN, 3);
            color(p, PIN_SHINE);
            p.fillCircle(pin[0] - 3, pin[1] - 5, 3);
        }
    }

    // kiosk counter with coffee machine, croissant and cups
    private static void drawCounter(Pixmap p) {
        int ct = y(0.20f);

        color(p, WOOD_D);
        p.fillRectangle(0, ct, W, H - ct);
        color(p, WOOD_DD);
        for (int x = 0; x < W; x += 108) {
            p.fillRectangle(x - 2, ct + 40, 4, H - ct - 40);
        }
        framedRect(p, 0, ct, W, ct + 40, WOOD, 4);

        // coffee machine
        int mx0 = 40, mx1 = 210, mtop = ct - 240;
        framedRect(p, mx0, mtop, mx1, ct, new int[]{120, 128, 124}, 4);
        framedRect(p, mx0 + 20, mtop + 25, mx1 - 20, mtop + 90, new int[]{70, 80, 78}, 3);
        color(p, PIN);
        p.fillCircle(mx1 - 45, mtop + 50, 10);
        color(p, new int[]{60, 64, 62});
        p.fillRectangle(mx0 + 55, mtop + 120, mx1 - mx0 - 110, 30);
        framedRect(p, mx0 + 60, ct - 75, mx1 - 60, ct - 2, WHITE, 3);   // cup
        color(p, WOOD);
        p.fillRectangle(mx0 + 63, ct - 72, mx1 - mx0 - 126, 12);

        // croissant on a plate
        color(p, LINE);
        fillEllipse(p, 495, ct - 7, 66, 16);
        color(p, new int[]{240, 240, 232});
        fillEllipse(p, 495, ct - 7, 62, 12);
        color(p, LINE);
        fillUpperHalfEllipse(p, 495, ct - 12, 43, 39);
        color(p, new int[]{222, 170, 90});
        fillUpperHalfEllipse(p, 495, ct - 12, 39, 35);

        // paper cups
        int[][] sleeves = {PIN, BOARD, WOOD};
        int[] cups = {600, 660, 720};
        for (int i = 0; i < cups.length; i++) {
            int cx = cups[i];
            color(p, LINE);
            quad(p, cx - 28, ct - 82, cx + 28, ct - 82, cx + 22, ct, cx - 22, ct);
            color(p, WHITE);
            quad(p, cx - 25, ct - 79, cx + 25, ct - 79, cx + 19, ct - 2, cx - 19, ct - 2);
            color(p, sleeves[i]);
            p.fillRectangle(cx - 23, ct - 55, 46, 20);
        }
    }

    // pinned paper note, slightly rotated, with three lines of "writing"
    private static void note(Pixmap p, int x, int y, int w, int h, int[] paper, float degrees) {
        float cx = x + w / 2f, cy = y + h / 2f;
        color(p, LINE);
        rotatedRect(p, cx, cy, w + 4, h + 4, degrees);
        color(p, paper);
        rotatedRect(p, cx, cy, w, h, degrees);

        color(p, new int[]{150, 150, 150});
        for (int k = 0; k < 3; k++) {
            float offset = -h / 2f + 22 + k * 18;
            rotatedLine(p, cx, cy, -w / 2f + 12, offset, w / 2f - 16, offset, degrees);
        }
    }

    // ---------- drawing helpers ----------

    // height share (0 = bottom, 1 = top) -> pixel row from the top
    private static int y(float share) {
        return Math.round((1 - share) * H);
    }

    private static int between(Random random, int min, int max) {
        return min + random.nextInt(Math.max(1, max - min + 1));
    }

    private static void color(Pixmap p, int[] rgb) {
        p.setColor(rgb[0] / 255f, rgb[1] / 255f, rgb[2] / 255f, 1f);
    }

    // filled rectangle with a dark outline (corners given as x0,y0 - x1,y1)
    private static void framedRect(Pixmap p, int x0, int y0, int x1, int y1, int[] fill, int border) {
        color(p, LINE);
        p.fillRectangle(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
        color(p, fill);
        p.fillRectangle(x0 + border, y0 + border, x1 - x0 + 1 - 2 * border, y1 - y0 + 1 - 2 * border);
    }

    private static void framedCircle(Pixmap p, int x, int y, int r, int[] fill, int border) {
        color(p, LINE);
        p.fillCircle(x, y, r);
        color(p, fill);
        p.fillCircle(x, y, r - border);
    }

    private static void fillEllipse(Pixmap p, int cx, int cy, int rx, int ry) {
        for (int dy = -ry; dy <= ry; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1 - (dy / (double) ry) * (dy / (double) ry)));
            p.fillRectangle(cx - half, cy + dy, 2 * half + 1, 1);
        }
    }

    private static void fillUpperHalfEllipse(Pixmap p, int cx, int cy, int rx, int ry) {
        for (int dy = -ry; dy <= 0; dy++) {
            int half = (int) Math.round(rx * Math.sqrt(1 - (dy / (double) ry) * (dy / (double) ry)));
            p.fillRectangle(cx - half, cy + dy, 2 * half + 1, 1);
        }
    }

    // four corners in order, filled as two triangles
    private static void quad(Pixmap p, int x1, int y1, int x2, int y2, int x3, int y3, int x4, int y4) {
        p.fillTriangle(x1, y1, x2, y2, x3, y3);
        p.fillTriangle(x1, y1, x3, y3, x4, y4);
    }

    private static void thickLine(Pixmap p, int x1, int y1, int x2, int y2, int width) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        int nx = (int) Math.round(-(y2 - y1) / len * width / 2);
        int ny = (int) Math.round((x2 - x1) / len * width / 2);
        quad(p, x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny);
    }

    private static void rotatedRect(Pixmap p, float cx, float cy, float w, float h, float degrees) {
        float[][] c = {{-w / 2, -h / 2}, {w / 2, -h / 2}, {w / 2, h / 2}, {-w / 2, h / 2}};
        int[] xs = new int[4], ys = new int[4];
        for (int i = 0; i < 4; i++) {
            int[] r = rotate(cx, cy, c[i][0], c[i][1], degrees);
            xs[i] = r[0];
            ys[i] = r[1];
        }
        quad(p, xs[0], ys[0], xs[1], ys[1], xs[2], ys[2], xs[3], ys[3]);
    }

    private static void rotatedLine(Pixmap p, float cx, float cy, float ax, float ay, float bx, float by,
                                    float degrees) {
        int[] a = rotate(cx, cy, ax, ay, degrees);
        int[] b = rotate(cx, cy, bx, by, degrees);
        thickLine(p, a[0], a[1], b[0], b[1], 3);
    }

    private static int[] rotate(float cx, float cy, float dx, float dy, float degrees) {
        double rad = Math.toRadians(degrees);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        return new int[]{
            (int) Math.round(cx + dx * cos - dy * sin),
            (int) Math.round(cy + dx * sin + dy * cos)
        };
    }
}
