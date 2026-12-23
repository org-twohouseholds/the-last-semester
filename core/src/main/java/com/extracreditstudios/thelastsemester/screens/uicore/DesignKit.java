package com.extracreditstudios.thelastsemester.screens.uicore;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

// Gemeinsame Bausteine für alle Screens: Bilder, Labels, Buttons, Textfelder, Popup.
// Jeder Screen macht sein eigenes "new DesignKit()" und ruft am Ende dispose() auf.
// Skin und Schrift liegen einmal in UiAssets, die Bilder lädt der AssetManager.
public class DesignKit implements Disposable {

    public static final Color TEXT_DARK = new Color(0.1f, 0.1f, 0.1f, 1f);
    public static final Color TEXT_LIGHT = new Color(0.95f, 0.93f, 0.82f, 1f);
    public static final Color HINT_COLOR = new Color(0.88f, 0.88f, 0.88f, 1f);

    private static final String FOLDER = "finaldesign_data/";

    public static final String HOME_BACKGROUND = FOLDER + "home_background.png";
    public static final String LOBBY_BACKGROUND = FOLDER + "lobby_backgrounds.png";
    public static final String LOBBY_BACKGROUNDS2 = FOLDER + "lobby_backgrounds2.png";
    public static final String SETTINGS_BACKGROUND = FOLDER + "setting_background.png";
    public static final String LOG_BACKGROUND = FOLDER + "background_character.png";
    public static final String TABLE = FOLDER + "table.png";
    public static final String BANNER_Y = FOLDER + "banner_y.png";

    public static final String TITLE = FOLDER + "The Last Semester.png";
    public static final String GEAR = FOLDER + "settings.png";
    public static final String ARROW = FOLDER + "Polygon 2.png";
    public static final String BACK_ARROW = FOLDER + "arrow.png";

    public static final String EYE_OPEN = FOLDER + "eye_open.png";
    public static final String EYE_CLOSED = FOLDER + "eye_closed.png";

    public static final String BUTTON_GREEN = FOLDER + "button_green2.png";
    public static final String BUTTON_YELLOW = FOLDER + "button_new_yellow.png";
    public static final String BUTTON_RED = FOLDER + "button_red.png";
    public static final String BUTTON_PLATE = FOLDER + "button_setting.png";

    public static final String TEXT_FIELD = FOLDER + "Rectangle 259.png";
    public static final String POPUP_NOTE = FOLDER + "zettel_big.png";
    public static final String TROPHY = FOLDER + "trophy.png";

 /*   public static final String[] CHAMPION_IMAGES = {
        FOLDER + "the_esoteric.png",
        FOLDER + "the_bitter_one.png",
        FOLDER + "the_alcoholic.png",
        FOLDER + "the_hacker.png"
    };

  */

    public static final String[] CHAMPION_IMAGES = {
        FOLDER + "the_bitter_one.png",
        FOLDER + "the_esoteric.png",
        FOLDER + "the_hacker.png",
        FOLDER + "the_alcoholic.png",
        FOLDER + "the_forever_student.png",
        FOLDER + "the_ghost.png",
        FOLDER + "the_sleeping_pill.png",
        FOLDER + "the_sweet_grandma.png"
    };

    public static final String[] PROFILE_PICS = {
        FOLDER + "pb_alcoholic.png",
        FOLDER + "pb_anonym.png",
        FOLDER + "pb_bitter.png",
        FOLDER + "pb_esoteric.png",
        FOLDER + "pb_placeholder.png"
    };

    // sichtbare Ränder je Bilddatei, einmal berechnet
    private static final Map<String, int[]> BOUNDS_CACHE = new HashMap<>();

    private static final TextureLoader.TextureParameter TEXTURE_PARAMS = new TextureLoader.TextureParameter();

    static {
        TEXTURE_PARAMS.minFilter = Texture.TextureFilter.Linear;
        TEXTURE_PARAMS.magFilter = Texture.TextureFilter.Linear;
    }

    private final AssetManager assets;
    private final Skin skin;
    private final BitmapFont font;
    private final Label.LabelStyle labelStyle;
    private final Label.LabelStyle whiteLabelStyle;

    // Bilddateien dieses Screens, werden im dispose() wieder freigegeben
    private final Set<String> usedPaths = new HashSet<>();

    // einfarbige 1x1-Bilder, nach Farbe gespeichert
    private final Map<Integer, Texture> solidTextures = new HashMap<>();

    public DesignKit() {
        UiAssets ui = ((TheLastSemesterGame) Gdx.app.getApplicationListener()).ui();

        assets = ui.assets;
        skin = ui.skin;
        font = ui.font;
        labelStyle = ui.labelStyle;
        whiteLabelStyle = ui.whiteLabelStyle;
    }

    public Skin skin() {
        return skin;
    }

    public BitmapFont font() {
        return font;
    }

    // claude :Bild laden: der AssetManager lädt jede Datei nur einmal, auch wenn mehrere Screens sie brauchen
    public Texture texture(String path) {
        if (usedPaths.add(path)) { // pro Screen nur einmal anmelden, damit der Zähler stimmt
            assets.load(path, Texture.class, TEXTURE_PARAMS);
            assets.finishLoadingAsset(path);
        }

        return assets.get(path, Texture.class);
    }

    public Texture textureOrNull(String path) {
        return Gdx.files.internal(path).exists() ? texture(path) : null;
    }

    // Höhe / Breite eines Bildes
    public static float aspect(Texture t) {
        return t.getHeight() / (float) t.getWidth();
    }

    // einfarbiges 1x1-Bild, wird gestreckt für Linien und Abdunkelung
    public Texture solidTexture(Color color) {
        int key = Color.rgba8888(color);
        Texture t = solidTextures.get(key);

        if (t == null) {
            Pixmap pixmap = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            pixmap.setColor(color);
            pixmap.fill();

            t = new Texture(pixmap);
            pixmap.dispose();
            solidTextures.put(key, t);
        }

        return t;
    }

    // abgedunkelter Vollbild-Hintergrund, Klick darauf ruft onDismiss auf
    public Image dimOverlay(float screenW, float screenH, Runnable onDismiss) {
        Image overlay = new Image(solidTexture(new Color(0f, 0f, 0f, 0.65f)));
        overlay.setSize(screenW, screenH);
        onClick(overlay, onDismiss);

        return overlay;
    }

    // Figuren zuschneiden: der transparente Rand wird entfernt

    // kleinstes Rechteck mit sichtbaren Pixeln {minX, minY, maxX, maxY}, null wenn leer
    private static int[] visibleBounds(String path) {
        if (BOUNDS_CACHE.containsKey(path)) {
            return BOUNDS_CACHE.get(path);
        }

        Pixmap pm = new Pixmap(Gdx.files.internal(path));

        int minX = pm.getWidth();
        int minY = pm.getHeight();
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < pm.getHeight(); y++) {
            for (int x = 0; x < pm.getWidth(); x++) {
                if ((pm.getPixel(x, y) & 0xff) > 10) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        pm.dispose();

        int[] bounds = maxX < 0 ? null : new int[]{minX, minY, maxX, maxY};
        BOUNDS_CACHE.put(path, bounds);

        return bounds;
    }

    // oberer Teil der Figur, heightFactor = Anteil der sichtbaren Höhe (z.B. 0.45f)
    public static TextureRegionDrawable cropFigure(String path, Texture texture, float heightFactor) {
        int[] b = visibleBounds(path);

        if (b == null) {
            return new TextureRegionDrawable(new TextureRegion(texture));
        }

        int w = b[2] - b[0] + 1;
        int h = Math.max(1, Math.round((b[3] - b[1] + 1) * heightFactor));

        return new TextureRegionDrawable(new TextureRegion(texture, b[0], b[1], w, h));
    }

    // unterer Teil der Figur (Füße), feetFactor = Anteil der sichtbaren Höhe
    public static TextureRegionDrawable cropFeet(String path, Texture texture, float feetFactor) {
        int[] b = visibleBounds(path);

        if (b == null) {
            return new TextureRegionDrawable(new TextureRegion(texture));
        }

        int w = b[2] - b[0] + 1;
        int feetHeight = Math.round((b[3] - b[1] + 1) * feetFactor);

        if (feetHeight <= 0) {
            return new TextureRegionDrawable(new TextureRegion(texture));
        }

        return new TextureRegionDrawable(new TextureRegion(texture, b[0], b[3] - feetHeight + 1, w, feetHeight));
    }

    // Labels

    public Label label(String text, Color color, float scale) {
        return makeLabel(text, labelStyle, color, scale);
    }

    public Label whiteLabel(String text, Color color, float scale) {
        return makeLabel(text, whiteLabelStyle, color, scale);
    }

    private Label makeLabel(String text, Label.LabelStyle base, Color color, float scale) {
        Label.LabelStyle style = new Label.LabelStyle(base);
        style.fontColor = color;

        Label l = new Label(text, style);
        l.setFontScale(scale);
        l.setAlignment(Align.center);

        return l;
    }

    // Label mit Stil aus dem Skin
    public Label label(String text, String skinStyleName) {
        Label.LabelStyle style = new Label.LabelStyle(skin.get(skinStyleName, Label.LabelStyle.class));
        style.font = font;

        Label l = new Label(text, style);
        l.setAlignment(Align.center);

        return l;
    }

    // Buttons und Links

    public TextButton button(String text, String styleName) {
        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle(
            skin.get(styleName, TextButton.TextButtonStyle.class)
        );
        style.font = font;

        return new TextButton(text, style);
    }

    // Bild als Hintergrund, Text mittig drauf
    private Table buttonWithLabel(Texture texture, Label label, Runnable action) {
        Table button = new Table();
        button.setBackground(new TextureRegionDrawable(new TextureRegion(texture)));
        button.add(label).expand().center();

        onClick(button, action);

        return button;
    }

    public Table imageButton(String text, Texture texture, Color textColor, float fontScale, Runnable action) {
        return buttonWithLabel(texture, label(text, textColor, fontScale), action);
    }

    public Table whiteImageButton(String text, Texture texture, Color textColor, float fontScale, Runnable action) {
        return buttonWithLabel(texture, whiteLabel(text, textColor, fontScale), action);
    }

    public Table whiteImageButton(String text, Texture texture, float fontScale, Runnable action) {
        return whiteImageButton(text, texture, Color.WHITE, fontScale, action);
    }

    public Image imageOnly(Texture texture, Runnable action) {
        Image image = new Image(texture);
        image.setScaling(Scaling.fit);

        onClick(image, action);

        return image;
    }

    public Label link(String text, float fontScale, Runnable action) {
        Label l = whiteLabel(text, TEXT_LIGHT, fontScale);
        onClick(l, action);

        return l;
    }

    // klickbarer Text mit einer Linie darunter
    public Table underlinedLink(String text, Color color, float fontScale, Runnable action) {
        Image line = new Image(solidTexture(Color.WHITE));
        line.setColor(color);

        Table link = new Table();
        link.add(whiteLabel(text, color, fontScale)).row();
        link.add(line).height(2).fillX();
        link.pack();

        onClick(link, action);

        return link;
    }

    // Textfelder

    public TextField textField(Texture background, String hint, boolean password, int maxLength,
                               TextField.TextFieldStyle base) {
        TextureRegionDrawable drawable = new TextureRegionDrawable(new TextureRegion(background));
        drawable.setLeftWidth(24);

        TextField.TextFieldStyle style = new TextField.TextFieldStyle(base);
        style.background = drawable;
        style.focusedBackground = drawable;
        style.font = font;
        style.messageFont = font;
        style.fontColor = TEXT_DARK;
        style.messageFontColor = HINT_COLOR;

        Texture cursorTexture = solidTexture(TEXT_DARK);
        BaseDrawable cursor = new BaseDrawable() {
            @Override
            public void draw(Batch batch, float x, float y, float width, float height) {
                // Strich etwas kürzer: unten 25 % weglassen, damit er die Meldung nicht berührt
                batch.draw(cursorTexture, x, y + height * 0.25f, width, height * 0.75f);
            }
        };
        cursor.setMinWidth(2);
        style.cursor = cursor;
        style.selection = new TextureRegionDrawable(
            new TextureRegion(solidTexture(new Color(0.65f, 0.80f, 1f, 0.7f))));

        TextField field = new TextField("", style);
        field.setMessageText(hint);
        field.setMaxLength(maxLength);

        field.setBlinkTime(0.5f);

        if (password) {
            field.setPasswordMode(true);
            field.setPasswordCharacter('*');
        }

        return field;
    }

    public TextField textField(Texture background, String hint, boolean password, int maxLength) {
        TextField.TextFieldStyle base = new TextField.TextFieldStyle(skin.get("default", TextField.TextFieldStyle.class));
        base.font = font;
        base.messageFont = font;
        base.messageFontColor = HINT_COLOR;

        return textField(background, hint, password, maxLength, base);
    }

    // weißes Feld mit Cursor und Auswahl, für ChangePasswordScreen
    public TextField.TextFieldStyle passwordFieldStyle() {
        TextureRegionDrawable background = new TextureRegionDrawable(new TextureRegion(solidTexture(Color.WHITE)));
        background.setLeftWidth(12);
        background.setRightWidth(12);

        TextureRegionDrawable cursor = new TextureRegionDrawable(new TextureRegion(solidTexture(TEXT_DARK)));
        cursor.setMinWidth(2);

        TextField.TextFieldStyle style = new TextField.TextFieldStyle();
        style.font = font;
        style.fontColor = TEXT_DARK;
        style.messageFont = font;
        style.messageFontColor = new Color(0.90f, 0.90f, 0.90f, 1f);
        style.background = background;
        style.cursor = cursor;
        style.selection = new TextureRegionDrawable(new TextureRegion(solidTexture(new Color(0.65f, 0.80f, 1f, 0.7f))));

        return style;
    }
    public Stack passwordWithEye(TextField field) {
        return passwordWithEye(field, 0);
    }

    // minLength > 0: rote Meldung unter dem Feld, solange das Passwort zu kurz ist
    public Stack passwordWithEye(TextField field, int minLength) {
        Color gray = new Color(0.45f, 0.45f, 0.45f, 1f);

        Label toggle = label("Show", gray, 0.8f);

        Image line = new Image(solidTexture(Color.WHITE));
        line.setColor(gray);

        Table toggleLink = new Table();
        toggleLink.pad(8);
        toggleLink.add(toggle).row();
        toggleLink.add(line).height(2).fillX();

        onClick(toggleLink, () -> {
            boolean reveal = field.isPasswordMode();
            field.setPasswordMode(!reveal);
            field.setUserObject(reveal);
            toggle.setText(reveal ? "Hide" : "Show");
        });

        toggleLink.setVisible(false);

       //
        // Label hint = label("", new Color(0.78f, 0.12f, 0.12f, 1f), 0.7f);
        Label hint = whiteLabel("", new Color(0.85f, 0.1f, 0.1f, 1f), 0.7f);
        hint.setVisible(false);

        field.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                int len = field.getText().length();
                boolean hasText = len > 0;

                toggleLink.setVisible(hasText);
                field.getStyle().background.setRightWidth(hasText ? 100 : 12);

                hint.setVisible(minLength > 0 && hasText && len < minLength);
                hint.setText("Min. " + minLength + " characters (" + len + "/" + minLength + ")");
            }
        });

        field.getStyle().background.setRightWidth(12);

        Table toggleLayer = new Table();
        toggleLayer.setTouchable(Touchable.childrenOnly);
        toggleLayer.add(toggleLink).expandX().right().padRight(12);

        Table hintLayer = new Table();
        hintLayer.setTouchable(Touchable.disabled);
        hintLayer.bottom().left();
        hintLayer.add(hint).padLeft(24).padBottom(4);

        Stack stack = new Stack();
        stack.add(field);
        stack.add(toggleLayer);
        stack.add(hintLayer);
        return stack;
    }

    public static void onClick(Actor actor, Runnable action) {
        actor.setTouchable(Touchable.enabled);

        actor.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent event, float x, float y) {
                action.run();
            }
        });
    }

    // Popup: abgedunkelter Hintergrund, Zettel mit Titel und Text, darauf Buttons

    public Popup popup(float screenW, float screenH, String title, String message, Runnable onDismiss) {
        return new Popup(screenW, screenH, title, message, onDismiss);
    }

    public class Popup extends Group {

        public final float noteX;
        public final float noteY;
        public final float noteWidth;
        public final float noteHeight;

        private final float screenW;

        private Popup(float screenW, float screenH, String title, String message, Runnable onDismiss) {
            this.screenW = screenW;

            // Klick neben den Zettel schließt das Popup
            addActor(dimOverlay(screenW, screenH, onDismiss));

            Texture noteTexture = texture(POPUP_NOTE);

            noteWidth = screenW * 0.88f;
            noteHeight = noteWidth * aspect(noteTexture);
            noteX = (screenW - noteWidth) / 2f;
            noteY = (screenH - noteHeight) / 2f;

            Image note = new Image(noteTexture);
            note.setScaling(Scaling.stretch);
            note.setBounds(noteX, noteY, noteWidth, noteHeight);
            addActor(note);

            Label titleLabel = whiteLabel(title, Color.BLACK, 1.5f);
            titleLabel.setBounds(noteX, yOnNote(0.73f), noteWidth, 40);
            addActor(titleLabel);

            Label messageLabel = whiteLabel(message, Color.BLACK, 1.1f);
            messageLabel.setWrap(true);
            messageLabel.setBounds(noteX + noteWidth * 0.10f, yOnNote(0.55f), noteWidth * 0.80f, 50);
            addActor(messageLabel);
        }

        // y-Position auf dem Zettel (0 = unten, 1 = oben)
        public float yOnNote(float frac) {
            return noteY + noteHeight * frac;
        }

        public void addButton(String text, Texture texture, float x, float yFrac, float width, float height,
                              Runnable action) {
            Table button = whiteImageButton(text, texture, Color.BLACK, 1.2f, action);
            button.setBounds(x, yOnNote(yFrac), width, height);
            addActor(button);
        }

        public void addCenteredButton(String text, Texture texture, float width, float height, float yFrac,
                                      Runnable action) {
            addButton(text, texture, (screenW - width) / 2f, yFrac, width, height, action);
        }
    }

    @Override
    public void dispose() {
        for (Texture t : solidTextures.values()) {
            t.dispose();
        }
        solidTextures.clear();

        for (String path : usedPaths) {
            if (assets.isLoaded(path)) {
                assets.unload(path);
            }
        }
        usedPaths.clear();
    }
}
