package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;


// Die Lobby: 8 Tische in 4 Reihen, an jedem sitzt ein Spieler (Figur und Namensschild)
// oder der Tisch ist leer. Alles liegt in der SceneView, hat also auf jedem Gerät dieselbe Lage.
public class LobbyClassroom extends SceneView {

    // MVP: nur 2 Tische. Für die volle Lobby mit 8 Tischen auf false setzen.
    public static final boolean MVP_TWO_PLAYERS = false;
    public static final int SLOTS = MVP_TWO_PLAYERS ? 2 : 8;

    // MVP: eigener Hintergrund (Holzboden) und die 2 Tische nebeneinander auf dem Boden.
    // Bei 8 Tischen gilt MVP_SCALE = 1 und der normale Hintergrund mit den 4 Reihen unten.
    private static final String MVP_BACKGROUND = "finaldesign_data/background_lobby_mvp.png";

    // private static final float MVP_SCALE = 1.2f; // vorher (Hintergrund mit hoher Wand)
    private static final float MVP_SCALE = 1.4f;
    // private static final float[] MVP_X = {4f, 186f}; // vorher
    private static final float[] MVP_X = {0f, 170f};
    private static final float[] MVP_ROW_SCALE = {0.92f, 1.0f}; // Perspektive: hinterer Tisch kleiner, vorderer größer
    // private static final float[] MVP_TOP = {500f, 650f}; // vorher
    // private static final float[] MVP_TOP = {465f, 615f}; // vorher
    private static final float[] MVP_TOP = {380f, 570f};
    // Alternative: normal große Tische (für den neuen Hintergrund mit niedriger Wand)
    // private static final float MVP_SCALE = 1.0f;
    // private static final float[] MVP_X = {16f, 224f};
    // private static final float[] MVP_TOP = {500f, 620f};
    private static final float S = MVP_TWO_PLAYERS ? MVP_SCALE : 1f;

    private static final float TABLE_W = 180f;
    private static final float TABLE_EXTRA_WIDTH = 20f;   // Tischbild so viel breiter, nur nach rechts
    private static final float TABLE_DRAW_W = TABLE_W + TABLE_EXTRA_WIDTH;   // sichtbare Breite des Tisches
    private static final float[] TABLE_X = {16f, 224f};
    private static final float[] ROW_Y = {226f, 391f, 581f, 751f};
    private static final float[] ROW_SCALE = {0.90f, 0.93f, 0.97f, 1.00f}; // hinten kleiner

    private static final float CHAR_W = 126f;

    // Namensschild: höchstens so breit wie der Tisch. Höhe, Abstand von der Tischkante (negativ = höher)
    private static final float TAG_HEIGHT = 30f;
    private static final float TAG_OFFSET_Y = -1f;
    private static final float TAG_PADDING = 40f;   // Platz links und rechts vom Text zusammen
    private static final float TAG_MIN_WIDTH = 65f;

    // Schrift: Normalgröße, und wie klein sie bei langen Namen höchstens wird
    private static final float NAME_SCALE = 1.1f;
    private static final float NAME_MIN_SCALE = 0.85f;
    private static final Color NAME_COLOR = new Color(0.25f, 0.19f, 0.12f, 1f);

    private final DesignKit kit;
    private final Texture tableTexture;
    private final Texture layerTexture;
    private final Texture playerX1Texture;
    private final Texture nameplateTexture;

    private final TextureRegionDrawable[] bodies = new TextureRegionDrawable[GameCharacter.ALL.size()];
    private final TextureRegionDrawable[] feet = new TextureRegionDrawable[GameCharacter.ALL.size()];

    private final Seat[] seats = new Seat[SLOTS];
    private final LobbyPlayer[] players = new LobbyPlayer[SLOTS];

    public LobbyClassroom(DesignKit kit) {
        super(430f, 932f, kit.texture(MVP_TWO_PLAYERS ? MVP_BACKGROUND : DesignKit.LOBBY_BACKGROUNDS2));
        this.kit = kit;

        tableTexture = kit.texture(DesignKit.TABLE);
        layerTexture = kit.texture("finaldesign_data/layer.png");
        playerX1Texture = kit.texture("finaldesign_data/playerx1.png");
        nameplateTexture = kit.texture("finaldesign_data/namenschild.png");

        // Oberkörper und Füße jeder Figur einmal zuschneiden
        for (GameCharacter c : GameCharacter.ALL) {
            Texture image = kit.texture(c.imagePath());
            bodies[c.index] = DesignKit.cropFigure(c.imagePath(), image, 0.45f);
            feet[c.index] = DesignKit.cropFeet(c.imagePath(), image, 0.30f);
        }

        for (int i = 0; i < SLOTS; i++) {
            seats[i] = new Seat(i);
            seats[i].show(null);
        }
    }

    // setzt einen Spieler an einen Tisch (null = Tisch leeren)
    public void setPlayer(int slot, LobbyPlayer player) {
        players[slot] = player;
        seats[slot].show(player);
    }

    public int joinedCount() {
        int count = 0;
        for (LobbyPlayer p : players) {
            if (p != null) count++;
        }
        return count;
    }

    // ein Tisch, von hinten nach vorne: Füße, Figur, PlayerX1, Tisch, Overlay, Namensschild
    private class Seat {

        private final int index;
        private final Image feetImage = image(null, Scaling.fit);
        private final Image bodyImage = image(null, Scaling.fit);
        private final Image playerX1 = image(playerX1Texture, Scaling.fit);
        private final Image table = image(tableTexture, Scaling.stretch);
        private final Image overlay = image(layerTexture, Scaling.stretch);
        private final Label name = kit.label("", NAME_COLOR, NAME_SCALE);
        private float figureScale = 1f;

        Seat(int index) {
            this.index = index;

            // Namensschild: Label mit dem Bild als Hintergrund
            Label.LabelStyle style = new Label.LabelStyle(name.getStyle());
            TextureRegionDrawable plate = new TextureRegionDrawable(new TextureRegion(nameplateTexture));
            plate.setMinWidth(0);   // sonst nimmt das Label die Bildgröße als Mindestbreite
            plate.setMinHeight(0);
            style.background = plate;
            name.setStyle(style);
            name.setAlignment(Align.center);
            name.setEllipsis(true);
            name.setTouchable(Touchable.disabled);

            add(feetImage);
            add(bodyImage);
            add(playerX1);
            add(table);
            add(overlay);
            add(name);
        }

        void show(LobbyPlayer player) {
            boolean occupied = player != null;

            feetImage.setVisible(occupied);
            bodyImage.setVisible(occupied);
            name.setVisible(occupied);
            overlay.setVisible(!occupied);
            playerX1.setVisible(!occupied);

            if (occupied) {
                GameCharacter c = player.character();
                bodyImage.setDrawable(bodies[c.index]);
                feetImage.setDrawable(feet[c.index]);
                figureScale = c.lobbyScale;

                name.setText(player.isMe ? player.name + " (you)" : player.name);
                fitNameToTag();
            }
            layout();
        }

        // ist der Name zu breit für das Schild, wird die Schrift kleiner (aber nicht unter NAME_MIN_SCALE)
        private void fitNameToTag() {
            float maxTextWidth = TABLE_DRAW_W * S - TAG_PADDING * S;

            name.setFontScale(NAME_SCALE * S);
            float textWidth = name.getPrefWidth();

            if (textWidth > maxTextWidth) {
                float scale = NAME_SCALE * S * maxTextWidth / textWidth;
                name.setFontScale(Math.max(scale, NAME_MIN_SCALE * S));
            }
        }

        private void layout() {
            int row = index / 2;
            float x = MVP_TWO_PLAYERS ? MVP_X[index] : TABLE_X[index % 2];
            float top = MVP_TWO_PLAYERS ? MVP_TOP[index] : ROW_Y[row] + 6;
            float tableW = TABLE_W * S;
            float tableDrawW = TABLE_DRAW_W * S;
            float tableH = tableW * tableTexture.getHeight() / tableTexture.getWidth();

            placeTopLeft(table, x, top, tableDrawW, tableH);

            // leerer Tisch
            float overlayW = tableDrawW * 0.86f;
            float overlayX = x + (tableDrawW - overlayW) / 2f - 3 * S;
            placeTopLeft(overlay, overlayX, top, overlayW, tableH);
            placeTopLeft(playerX1, overlayX, top - 105 * S, overlayW, tableH);

            // Figur sitzt 25 hinter dem Tisch, die Füße direkt darunter
            // float rowScale = MVP_TWO_PLAYERS ? 1f : ROW_SCALE[row];
            float rowScale = MVP_TWO_PLAYERS ? MVP_ROW_SCALE[index] : ROW_SCALE[row]; // MVP: hinten kleiner, vorne größer
            float w = CHAR_W * S * figureScale * rowScale;
            float h = heightFor(bodyImage.getDrawable(), w);
            float figureX = x + (tableW - w) / 2f;
            float figureTop = top + 25 * S - h;

            placeTopLeft(feetImage, figureX, figureTop + h, w, heightFor(feetImage.getDrawable(), w));
            placeTopLeft(bodyImage, figureX, figureTop, w, h);

            // Namensschild: mittig auf dem Tisch, Breite passt sich dem Namen an (höchstens Tischbreite)
            float tagW = Math.min(name.getPrefWidth() + TAG_PADDING * S, tableDrawW);
            tagW = Math.max(tagW, TAG_MIN_WIDTH * S);
            placeTopLeft(name, x + (tableDrawW - tagW) / 2f, top + TAG_OFFSET_Y * S, tagW, TAG_HEIGHT * S);
        }
    }

    private static float heightFor(Drawable drawable, float width) {
        return drawable == null ? 0f : width * drawable.getMinHeight() / drawable.getMinWidth();
    }

    private static Image image(Texture texture, Scaling scaling) {
        Image image = texture == null ? new Image() : new Image(texture);
        image.setScaling(scaling);
        image.setTouchable(Touchable.disabled);
        return image;
    }
}
