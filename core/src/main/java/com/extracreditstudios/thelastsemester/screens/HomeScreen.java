package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.character.AttacksScreen;
import com.extracreditstudios.thelastsemester.screens.character.ChampionSelector;
import com.extracreditstudios.thelastsemester.screens.character.CharacterApi;
import com.extracreditstudios.thelastsemester.screens.character.CharacterSelectionScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.JoinLobbyScreen;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.settings.LoginScreen;
import com.extracreditstudios.thelastsemester.screens.settings.SettingsScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;

import java.util.ArrayList;
import java.util.List;


public class HomeScreen extends BaseScreen {

    private final DesignKit kit = new DesignKit();
    private Texture dotTexture;
    private Texture glowTexture;
    private static boolean firstVisit = true;

    public HomeScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected void buildUi() {
        Texture greenTexture = kit.texture(DesignKit.BUTTON_GREEN);
        Texture yellowTexture = kit.texture(DesignKit.BUTTON_YELLOW);
        Texture titleTexture = kit.texture(DesignKit.TITLE);

        float stageW = stage.getWidth();
        float stageH = stage.getHeight();

        float buttonHeight = BUTTON_WIDTH * DesignKit.aspect(greenTexture);
        float titleWidth = stageW * 0.55f;
        float titleHeight = titleWidth * DesignKit.aspect(titleTexture);

        // Auch bei einer Aussparung für die Frontkamera 10 Einheiten Abstand lassen.
        float unitsPerPixel = stageH / Math.max(1, stage.getViewport().getScreenHeight());
        float safeTop = Gdx.graphics.getSafeInsetTop() * unitsPerPixel;
        float iconTop = Math.max(32f, safeTop + 10f);

        // Kopf: Zahnrad und Titel, Fuss: zwei Buttons
        float headerHeight = iconTop + 64 + 4 + titleHeight;
        float footerHeight = 2 * buttonHeight + 18 + 40;

        // Zahnrad rechts oben
        Image gear = kit.imageOnly(kit.texture(DesignKit.GEAR), () -> game.goTo(new SettingsScreen(game)));
        root.add(gear).size(64).expandX().right().padTop(iconTop).padRight(12).row();

        // Trophäen links oben
        Table trophyLayer = new Table();
        trophyLayer.setFillParent(true);
        trophyLayer.top().left().pad(iconTop, 12, 0, 0); // oben, links, unten, rechts
        trophyLayer.add(TrophyApi.createBadge(kit, this::sessionExpired));
        stage.addActor(trophyLayer);

        Image title = new Image(titleTexture);
        title.setScaling(Scaling.fit);
        title.setTouchable(Touchable.disabled);
        root.add(title).width(titleWidth).height(titleHeight).padTop(4).row();

        // Der flexible Platz unter dem Titel liegt über der Charakter-Auswahl.
        if (firstVisit) {
            addNavigationHint();
        } else {
            root.add().expandY().row();
        }

        // Characters und Attacks nebeneinander, zusammen so breit wie Join. Ohne Lücke, weil
        // Name und Punkte der Charakter-Auswahl hinter diesen Buttons liegen und sonst durchschauen.
        float halfWidth = BUTTON_WIDTH / 2f;
        Table infoButtons = new Table();
        infoButtons.add(kit.whiteImageButton("Characters", greenTexture, 1.25f,
                () -> game.goTo(new CharacterSelectionScreen(game))))
            .width(halfWidth).height(buttonHeight);
        infoButtons.add(kit.whiteImageButton("Attacks", greenTexture, 1.25f,
                () -> game.goTo(new AttacksScreen(game))))
            .width(halfWidth).height(buttonHeight);
        root.add(infoButtons).width(BUTTON_WIDTH).height(buttonHeight).padBottom(18).row();

        // Join oeffnet jetzt eine Auswahl: zufaellige Lobby, private Lobby erstellen oder per Code
        root.add(kit.imageButton("Join", yellowTexture, DesignKit.TEXT_DARK, 1.5f, this::showPlayPopup))
            .width(BUTTON_WIDTH).height(buttonHeight).padBottom(40).row();

        // Ebenen: erst die Charakter-Auswahl nach hinten, dann den Hintergrund noch weiter
        addCarousel(stageW, stageH, stageH - headerHeight - footerHeight, footerHeight);
        firstVisit = false;

        Image background = new Image(kit.texture(DesignKit.HOME_BACKGROUND));
        background.setScaling(Scaling.fill);
        background.setFillParent(true);
        stage.addActor(background);
        background.toBack();
    }

    private void addNavigationHint() {
        Texture bubble = kit.texture("finaldesign_data/bubble_bracket.png");
        float width = 144f;
        float height = width * DesignKit.aspect(bubble);

        Table hint = new Table();
        hint.setBackground(new TextureRegionDrawable(bubble));
        hint.setTouchable(Touchable.disabled);
        hint.add(kit.whiteLabel("Use the\narrows to pick\na character!", Color.BLACK, 0.85f))
            .padBottom(height * 0.26f);
        root.add(hint).size(width, height).expandY().top().left().padTop(4).padLeft(20).row();

        hint.getColor().a = 0f;
        hint.addAction(Actions.sequence(
            Actions.delay(1.8f), Actions.fadeIn(0.3f),
            Actions.delay(3.0f), Actions.fadeOut(0.8f), Actions.removeActor()
        ));
    }

    private void addCarousel(float stageW, float stageH, float availableHeight, float footerHeight) {
        List<GameCharacter> shown = new ArrayList<>();
        for (int index : CharacterSelectionScreen.VISIBLE) {
            shown.add(GameCharacter.ALL.get(index));
        }

        int start = 0;
        boolean found = false;
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).index == Session.getSelectedCharacterId()) {
                start = i;
                found = true;
            }
        }
        if (!found) {
            Session.setSelectedCharacterId(shown.get(0).index);
        }

        ChampionSelector selector = new ChampionSelector(kit, shown, kit.texture(DesignKit.ARROW), true);
        selector.select(start);

        if (!Session.isCharacterSynced()) {
            GameCharacter defaultChar = GameCharacter.ALL.get(Session.getSelectedCharacterId());
            Gdx.app.log("HomeScreen", "Champion gewaehlt (Default): " + defaultChar.displayName);
            CharacterApi.select(defaultChar, null);
        }

        float freeHeight = Math.max(150f, availableHeight);
        float championHeight = freeHeight * 1.7f;
        float championWidth = Math.min(stageW - 180, championHeight * 0.38f);

        selector.setChampionSize(championWidth, championHeight);
        selector.setArrowTopPadding(Math.max(0f, 0.30f * championHeight - 22));
        selector.pack();

        float overhang = championHeight - freeHeight;
        selector.setPosition((stageW - selector.getWidth()) / 2f, footerHeight - overhang + 50);

        Group layer = new Group();
        layer.setTouchable(Touchable.childrenOnly);
        layer.setSize(stageW, stageH);
        layer.addActor(selector);

        stage.addActor(layer);
        layer.toBack();

        // --- Glow nur beim allerersten Besuch ---
        if (firstVisit) {
            Actor leftArrow = selector.getCells().get(0).getActor();
            Actor rightArrow = selector.getCells().get(2).getActor();

            glowTexture = circleTexture(64, new Color(1f, 1f, 0.8f, 1f));
            for (Actor arrow : new Actor[]{leftArrow, rightArrow}) {
                Image glow = new Image(glowTexture);
                glow.setTouchable(Touchable.disabled);
                glow.setColor(1f, 1f, 0.8f, 0f);
                float gw = arrow.getWidth() + 30f;
                float gh = arrow.getHeight() + 30f;
                float gx = arrow.getX() + selector.getX() - 15f;
                float gy = arrow.getY() + selector.getY() - 15f;
                glow.setBounds(gx, gy, gw, gh);
                glow.addAction(Actions.sequence(
                    Actions.delay(1.8f),
                    Actions.alpha(0.4f, 0.8f), Actions.alpha(0f, 0.8f),
                    Actions.alpha(0.4f, 0.8f), Actions.alpha(0f, 0.8f),
                    Actions.alpha(0.4f, 0.8f), Actions.alpha(0f, 0.8f),
                    Actions.removeActor()
                ));
                layer.addActor(glow);
            }
        }

        // --- Ausgewaehlter Name ---
        GameCharacter startChar = shown.get(start);
        Label nameLabel = kit.whiteLabel(startChar.displayName, Color.WHITE, 1.1f);
        nameLabel.setAlignment(Align.center);
        float nameY = 155f;
        nameLabel.setBounds(0, nameY, stageW, 30f);
        layer.addActor(nameLabel);

        // --- Dots ---
        float dotSize = 12f;
        float dotGap = 8f;
        float dotsWidth = shown.size() * dotSize + (shown.size() - 1) * dotGap;
        float dotsX = (stageW - dotsWidth) / 2f;
        float dotsY = 135f;
        dotTexture = circleTexture(32, Color.WHITE);
        Image[] dots = new Image[shown.size()];
        for (int i = 0; i < shown.size(); i++) {
            dots[i] = new Image(dotTexture);
            dots[i].setBounds(dotsX + i * (dotSize + dotGap), dotsY, dotSize, dotSize);
            dots[i].setColor(1f, 1f, 1f, i == start ? 1f : 0.3f);
            layer.addActor(dots[i]);
        }

        selector.setSelectionListener(character -> {
            Gdx.app.log("HomeScreen", "Champion gewaehlt: " + character.displayName);
            CharacterApi.select(character, null);
            nameLabel.setText(character.displayName);
            for (int i = 0; i < dots.length; i++) {
                dots[i].setColor(1f, 1f, 1f, shown.get(i) == character ? 1f : 0.3f);
            }
        });
    }

    // ---------- Private Lobbys ----------

    private DesignKit.Popup popup;
    private TextField codeField;
    private Label codeStatus;

    /** Auswahl nach "Join": zufaellige Lobby, eigene private Lobby oder Lobby per Code. */
    private void showPlayPopup() {
        float screenW = stage.getWidth();
        DesignKit.Popup p = kit.popup(screenW, stage.getHeight(), "Play",
            "How do you want to play?", this::hidePopup);

        Texture green = kit.texture(DesignKit.BUTTON_GREEN);
        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);
        float w = screenW * 0.62f;
        float h = w * DesignKit.aspect(green);

        p.addCenteredButton("Quick match", green, w, h, 0.40f,
            () -> game.goTo(new JoinLobbyScreen(game)));
        p.addCenteredButton("Create lobby", plate, w, h, 0.245f,
            () -> game.goTo(new JoinLobbyScreen(game, LobbyApi::create)));
        p.addCenteredButton("Join with code", plate, w, h, 0.09f, this::showCodePopup);

        showPopup(p);
    }

    /** Textfeld fuer den Lobby-Code, den man von einem Freund bekommen hat. */
    private void showCodePopup() {
        float screenW = stage.getWidth();
        DesignKit.Popup p = kit.popup(screenW, stage.getHeight(), "Join with code",
            "Enter the lobby code from your friend.", this::hidePopup);

        codeField = kit.textField(kit.texture(DesignKit.TEXT_FIELD), "Lobby code", false, 64);
        float fieldWidth = screenW * 0.68f;
        float fieldX = (screenW - fieldWidth) / 2f;
        float fieldY = p.yOnNote(0.32f);
        codeField.setBounds(fieldX, fieldY, fieldWidth, 62);
        p.addActor(codeField);

        // Fehlermeldung unter dem Feld
        codeStatus = kit.whiteLabel("", Color.RED, 0.85f);
        codeStatus.setBounds(fieldX + 10, fieldY - 24, fieldWidth - 20, 20);
        codeStatus.setTouchable(Touchable.disabled);
        p.addActor(codeStatus);

        Texture green = kit.texture(DesignKit.BUTTON_GREEN);
        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);
        float gap = screenW * 0.025f;
        float buttonWidth = (fieldWidth - gap) / 2f;
        float buttonHeight = fieldWidth * DesignKit.aspect(green);
        p.addButton("Cancel", plate, fieldX, 0.08f, buttonWidth, buttonHeight, this::hidePopup);
        p.addButton("Join", green, fieldX + buttonWidth + gap, 0.08f, buttonWidth, buttonHeight,
            this::submitCode);

        showPopup(p);
        stage.setKeyboardFocus(codeField);
    }

    private void submitCode() {
        if (codeField == null) {
            return;
        }
        String code = codeField.getText().trim();
        if (code.isEmpty()) {
            codeStatus.setText("Please enter a lobby code.");
            return;
        }
        Gdx.input.setOnscreenKeyboardVisible(false);
        game.goTo(new JoinLobbyScreen(game, listener -> LobbyApi.joinById(code, listener)));
    }

    private void showPopup(DesignKit.Popup newPopup) {
        if (popup != null) {
            popup.remove();
        }
        popup = newPopup;
        stage.addActor(popup);
    }

    private void hidePopup() {
        if (popup != null) {
            popup.remove();
            popup = null;
        }
        codeField = null;
        codeStatus = null;
    }

    /** Server kennt den Token nicht mehr: abmelden und zum Login. */
    private void sessionExpired() {
        if (game.getScreen() != this) {
            return; // Spieler ist schon auf einem anderen Screen
        }
        Session.end();
        game.goTo(new LoginScreen(game));
    }

    @Override
    protected void onBack() {
        hidePopup();
    }

    private static Texture circleTexture(int size, Color color) {
        Pixmap pixmap = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        try {
            pixmap.setColor(color);
            int radius = size / 2 - 1;
            pixmap.fillCircle(radius, radius, radius);
            return new Texture(pixmap);
        } finally {
            pixmap.dispose();
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
        if (dotTexture != null) dotTexture.dispose();
        if (glowTexture != null) glowTexture.dispose();
    }
}
