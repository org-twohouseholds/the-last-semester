package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.character.ChampionSelector;
import com.extracreditstudios.thelastsemester.screens.character.CharacterApi;
import com.extracreditstudios.thelastsemester.screens.character.CharacterSelectionScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.JoinLobbyScreen;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.settings.SettingsScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;

import java.util.ArrayList;
import java.util.List;


public class HomeScreen extends BaseScreen {

    private final DesignKit kit = new DesignKit();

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

        // Kopf: Zahnrad und Titel, Fuß: zwei Buttons
        float headerHeight = 10 + 64 + 4 + titleHeight;
        float footerHeight = 2 * buttonHeight + 18 + 40;

        // Zahnrad rechts oben
        Image gear = kit.imageOnly(kit.texture(DesignKit.GEAR), () -> game.goTo(new SettingsScreen(game)));
        root.add(gear).size(64).expandX().right().padTop(10).padRight(12).row();

        Image title = new Image(titleTexture);
        title.setScaling(Scaling.fit);
        root.add(title).width(titleWidth).height(titleHeight).padTop(4).row();

        // flexibler Platz schiebt die Buttons nach unten
        root.add().expandY().row();

        root.add(kit.whiteImageButton("Character", greenTexture, 1.5f,
                () -> game.goTo(new CharacterSelectionScreen(game))))
            .width(BUTTON_WIDTH).height(buttonHeight).padBottom(18).row();

        // Join öffnet jetzt eine Auswahl: zufällige Lobby, private Lobby erstellen oder per Code
        root.add(kit.imageButton("Join", yellowTexture, DesignKit.TEXT_DARK, 1.5f, this::showPlayPopup))
            .width(BUTTON_WIDTH).height(buttonHeight).padBottom(40).row();

       /* root.add(kit.imageButton("Join", yellowTexture, DesignKit.TEXT_DARK, 1.5f,
                () -> game.goTo(new JoinLobbyScreen(game, "Lobby-123"))))
            .width(BUTTON_WIDTH).height(buttonHeight).padBottom(40).row();    */

        // Ebenen: erst die Charakter-Auswahl nach hinten, dann den Hintergrund noch weiter
        addCarousel(stageW, stageH, stageH - headerHeight - footerHeight, footerHeight);

        Image background = new Image(kit.texture(DesignKit.HOME_BACKGROUND));
        background.setScaling(Scaling.fill);
        background.setFillParent(true);
        stage.addActor(background);
        background.toBack();
    }


    /* private void addCarousel(float stageW, float stageH, float availableHeight, float footerHeight) {

        ChampionSelector selector = new ChampionSelector(kit, GameCharacter.ALL, kit.texture(DesignKit.ARROW), true);

        float freeHeight = Math.max(150f, availableHeight);
        float championHeight = freeHeight * 1.7f;
        float championWidth = Math.min(stageW - 100, championHeight * 0.38f); // 100 = Platz für die Pfeile

        selector.setChampionSize(championWidth, championHeight);
        selector.setArrowTopPadding(Math.max(0f, 0.30f * championHeight - 22)); // Pfeile auf 30 % der Höhe
        selector.pack();


        float overhang = championHeight - freeHeight;
        selector.setPosition((stageW - selector.getWidth()) / 2f, footerHeight - overhang + 50);

        Group layer = new Group();
        layer.setTouchable(Touchable.childrenOnly);
        layer.setSize(stageW, stageH);
        layer.addActor(selector);

        stage.addActor(layer);
        layer.toBack();
    }

     */

    private void addCarousel(float stageW, float stageH, float availableHeight, float footerHeight) {
        // MVP: nur die sichtbaren Charaktere im Karussell
        List<GameCharacter> shown = new ArrayList<>();
        for (int index : CharacterSelectionScreen.VISIBLE) {
            shown.add(GameCharacter.ALL.get(index));
        }

        // ist mein Charakter nicht dabei, nehme ich den ersten sichtbaren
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
            Gdx.app.log("HomeScreen", "Champion gewählt (Default): " + defaultChar.displayName);
            CharacterApi.select(defaultChar, null);
        }

        selector.setSelectionListener(character -> {
            Gdx.app.log("HomeScreen", "Champion gewählt: " + character.displayName);
            CharacterApi.select(character, null);
        });

        float freeHeight = Math.max(150f, availableHeight);
        float championHeight = freeHeight * 1.7f;
        float championWidth = Math.min(stageW - 100, championHeight * 0.38f); // 100 = Platz für die Pfeile

        selector.setChampionSize(championWidth, championHeight);
        selector.setArrowTopPadding(Math.max(0f, 0.30f * championHeight - 22)); // Pfeile auf 30 % der Höhe
        selector.pack();

        float overhang = championHeight - freeHeight;
        selector.setPosition((stageW - selector.getWidth()) / 2f, footerHeight - overhang + 50);

        Group layer = new Group();
        layer.setTouchable(Touchable.childrenOnly);
        layer.setSize(stageW, stageH);
        layer.addActor(selector);

        stage.addActor(layer);
        layer.toBack();
    }

    // ---------- Private Lobbys ----------

    private DesignKit.Popup popup;
    private TextField codeField;
    private Label codeStatus;

    /** Auswahl nach "Join": zufällige Lobby, eigene private Lobby oder Lobby per Code. */
    private void showPlayPopup() {
        float screenW = stage.getWidth();
        DesignKit.Popup p = kit.popup(screenW, stage.getHeight(), "Play",
            "How do you want to play?", this::hidePopup);

        Texture green = kit.texture(DesignKit.BUTTON_GREEN);
        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);
        float w = screenW * 0.62f;
        float h = w * DesignKit.aspect(green);

        // Der JoinLobbyScreen tritt selbst bei, je nachdem welchen "Joiner" er bekommt
        p.addCenteredButton("Quick match", green, w, h, 0.40f,
            () -> game.goTo(new JoinLobbyScreen(game)));
        p.addCenteredButton("Create lobby", plate, w, h, 0.245f,
            () -> game.goTo(new JoinLobbyScreen(game, LobbyApi::create)));
        p.addCenteredButton("Join with code", plate, w, h, 0.09f, this::showCodePopup);

        showPopup(p);
    }

    /** Textfeld für den Lobby-Code, den man von einem Freund bekommen hat. */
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

    @Override
    protected void onBack() {
        hidePopup(); // Zurück-Taste schließt ein offenes Popup
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
