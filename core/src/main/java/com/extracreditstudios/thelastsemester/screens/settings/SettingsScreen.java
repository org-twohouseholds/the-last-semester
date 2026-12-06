package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;

// Settings-Screen: Menü mit vier Einträgen (Privacy, Passwort ändern, Log Out, Konto löschen)
// und Bestätigungs-Popups. Oben links der Back-Pfeil.
public class SettingsScreen extends BaseScreen {

    private static final String TAG = "Settings";

    private static final String DELETE_ACCOUNT_URL =
        "https://the-last-semester.twohouseholds.com/api/account/delete";

    private static final String PROTOCOL_VERSION = "1.0.0";

    private static final String PRIVACY_POLICY_URL = "https://the-last-semester.twohouseholds.com/privacy/index.html";

    private static final float MENU_WIDTH = 312f;
    private static final Color DELETE_COLOR = new Color(240f / 255f, 91f / 255f, 98f / 255f, 1f);

    private final DesignKit kit = new DesignKit();

    // werden in Menü und Popups gebraucht
    private Texture plateTexture;
    private Texture greenTexture;
    private Texture redTexture;
    private Texture fieldTexture;

    private DesignKit.Popup popup;
    private TextField passwordField;
    private Label deleteStatusLabel;
    private boolean deleting = false; // Löschen läuft gerade, kein zweites Absenden

    public SettingsScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected void buildUi() {
        plateTexture = kit.texture(DesignKit.BUTTON_PLATE);
        greenTexture = kit.texture(DesignKit.BUTTON_GREEN);
        redTexture = kit.texture(DesignKit.BUTTON_RED);
        fieldTexture = kit.texture(DesignKit.TEXT_FIELD);

        Texture background = kit.texture(DesignKit.SETTINGS_BACKGROUND);
        Texture arrowTexture = kit.texture(DesignKit.BACK_ARROW);

        root.setBackground(new TextureRegionDrawable(new TextureRegion(background)));

        // Menü beginnt unterhalb des Titels im Hintergrundbild
        root.top();
        root.add(createMenu())
            .width(MENU_WIDTH)
            .padTop(Value.percentHeight(0.40f, root));

        // Back-Pfeil oben links
        Image backButton = kit.imageOnly(arrowTexture, this::onBack);

        Table overlay = new Table();
        overlay.setFillParent(true);
        overlay.top().left();
        overlay.add(backButton)
            .width(68)
            .height(68 * DesignKit.aspect(arrowTexture))
            .padLeft(26)
            .padTop(76);

        stage.addActor(overlay);
    }

    private Table createMenu() {
        Table menu = new Table();
        menu.defaults().growX();

        addMenuButton(menu, "Privacy Policy", plateTexture, () -> Gdx.net.openURI(PRIVACY_POLICY_URL));
        addMenuButton(menu, "Change Password", plateTexture, () -> game.goTo(new ChangePasswordScreen(game)));
        addMenuButton(menu, "Log Out", kit.texture(DesignKit.BUTTON_YELLOW), this::showLogoutPopup);

        // der Link behält seine natürliche Größe
        menu.add(kit.underlinedLink("Delete Account", DELETE_COLOR, 1.1f, this::showDeleteConfirmPopup))
            .fill(false, false)
            .row();

        // Impressum auch nach dem Login in zwei Klicks erreichbar (§ 18 Abs. 1 MStV)
        menu.add(kit.underlinedLink("Impressum", DesignKit.HINT_COLOR, 0.95f,
                () -> Gdx.net.openURI(AuthScreen.IMPRINT_URL)))
            .fill(false, false)
            .padTop(24);

        return menu;
    }

    private void addMenuButton(Table menu, String text, Texture texture, Runnable action) {
        Table button = kit.imageButton(text, texture, DesignKit.TEXT_DARK, 1.3f, action);

        menu.add(button)
            .height(MENU_WIDTH * DesignKit.aspect(texture))
            .padBottom(16)
            .row();
    }

    private void showLogoutPopup() {
        showConfirmPopup("Log out?", "Are you sure you want to log out?", "Log out", greenTexture, 0.68f, 0.28f, () -> {
            hidePopup();
            Logout.run(() -> game.goTo(new LoginScreen(game)));
        });
    }

    private void showDeleteConfirmPopup() {
        showConfirmPopup("Delete Account", "Are you sure you want to delete your account?",
            "Delete", redTexture, 0.60f, 0.32f, this::showDeletePasswordPopup);
    }

    // Popup mit "Cancel" und einem Aktions-Button untereinander
    private void showConfirmPopup(String title, String message, String actionText, Texture actionTexture,
                                  float buttonWidthFrac, float cancelY, Runnable action) {
        if (popup != null) {
            return;
        }

        float buttonWidth = stage.getWidth() * buttonWidthFrac;
        float buttonHeight = buttonWidth * DesignKit.aspect(actionTexture);

        DesignKit.Popup p = kit.popup(stage.getWidth(), stage.getHeight(), title, message, this::hidePopup);
        p.addCenteredButton("Cancel", plateTexture, buttonWidth, buttonHeight, cancelY, this::hidePopup);
        p.addCenteredButton(actionText, actionTexture, buttonWidth, buttonHeight, 0.12f, action);

        showPopup(p);
    }

    private void showDeletePasswordPopup() {
        float screenW = stage.getWidth();

        DesignKit.Popup p = kit.popup(screenW, stage.getHeight(), "Delete Account",
            "Please enter your password to continue.", this::hidePopup);

        passwordField = kit.textField(fieldTexture, "Enter password", true, 128);
        float fieldWidth = screenW * 0.68f;
        passwordField.setBounds((screenW - fieldWidth) / 2f, p.yOnNote(0.38f), fieldWidth, 48);
        p.addActor(passwordField);

        deleteStatusLabel = kit.whiteLabel("", Color.BLACK, 0.85f);
        deleteStatusLabel.setBounds(p.noteX + p.noteWidth * 0.10f, p.yOnNote(0.39f), p.noteWidth * 0.80f, 30);
        // Das Label liegt über dem Passwortfeld und darf dessen Taps nicht abfangen
        deleteStatusLabel.setTouchable(Touchable.disabled);
        p.addActor(deleteStatusLabel);

        // Cancel und Delete nebeneinander
        float groupWidth = screenW * 0.68f;
        float gap = screenW * 0.025f;
        float buttonWidth = (groupWidth - gap) / 2f;
        float buttonHeight = groupWidth * DesignKit.aspect(redTexture);
        float startX = (screenW - groupWidth) / 2f;

        p.addButton("Cancel", plateTexture, startX, 0.16f, buttonWidth, buttonHeight, this::hidePopup);
        p.addButton("Delete", redTexture, startX + buttonWidth + gap, 0.16f,
            buttonWidth, buttonHeight, this::submitDeleteAccount);

        showPopup(p);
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

        passwordField = null;
        deleteStatusLabel = null;
    }



    private void submitDeleteAccount() {

        if (passwordField == null || deleting) {
            return;
        }

        // Nicht trimmen: Passwörter werden unverändert gespeichert
        String password = passwordField.getText();

        if (password.isEmpty()) {
            deleteStatusLabel.setText("Password is required.");
            return;
        }

        String token = Session.getToken();

        if (token == null || token.isEmpty()) {
            deleteStatusLabel.setText("Not logged in.");
            return;
        }

        deleteStatusLabel.setText("Deleting account...");
        deleting = true;

        String jsonBody =
            "{\"password\":\"" + escapeJson(password) + "\"}";

        Net.HttpRequest request =
            new HttpRequestBuilder().newRequest()
                .method(Net.HttpMethods.POST)
                .url(DELETE_ACCOUNT_URL)
                .header("protocol-version", PROTOCOL_VERSION)
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .content(jsonBody)
                .timeout(10000)
                .build();

        Gdx.net.sendHttpRequest(
            request,
            new Net.HttpResponseListener() {

                @Override
                public void handleHttpResponse(
                    Net.HttpResponse response
                ) {

                    int code =
                        response.getStatus().getStatusCode();

                    String body =
                        response.getResultAsString();

                    Gdx.app.log(
                        TAG,
                        "Delete account status: " + code
                    );

                    Gdx.app.postRunnable(() -> {

                        deleting = false;

                        if (code >= 200 && code < 300) {

                            hidePopup();
                            Session.end();

                            game.goTo(new LoginScreen(game));

                        } else if (deleteStatusLabel != null) {

                            deleteStatusLabel.setText(
                                "Failed (" + code + ")"
                                    + (body != null && !body.isEmpty()
                                    ? ": " + body
                                    : "")
                            );
                        }
                    });
                }

                @Override
                public void failed(Throwable t) {

                    Gdx.app.error(
                        TAG,
                        "Delete account failed",
                        t
                    );

                    Gdx.app.postRunnable(() -> {
                        deleting = false;
                        if (deleteStatusLabel != null) {
                            deleteStatusLabel.setText(
                                "Server unreachable."
                            );
                        }
                    });
                }

                @Override
                public void cancelled() {

                    Gdx.app.postRunnable(() -> {
                        deleting = false;
                        if (deleteStatusLabel != null) {
                            deleteStatusLabel.setText(
                                "Request cancelled."
                            );
                        }
                    });
                }
            }
        );
    }

    private static String escapeJson(String value) {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"");
    }

    @Override
    protected void onBack() {
        if (popup != null) {
            hidePopup();
        } else {
            game.goTo(new HomeScreen(game));
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
