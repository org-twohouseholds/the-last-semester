package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.badlogic.gdx.utils.SerializationException;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;


public class LoginScreen extends AuthScreen {

    private static final String LOGIN_URL =
        "https://the-last-semester.twohouseholds.com/api/auth/login";

    private static final String FIELD_USERNAME = "username";
    private static final String FIELD_PASSWORD = "password";
    private static final String FIELD_TOKEN = "session_token";


    private static final int STATUS_OK = 200;
    private static final int STATUS_WRONG_LOGIN = 401;
    private static final int STATUS_NOT_FOUND = 404;

    private static final int USERNAME_MAX = 20;
    private static final int PASSWORD_MAX = 128;

    private TextField usernameField;
    private TextField passwordField;
    private Table loginButton;
    private Table registerLink;

    // Fehlermeldungen im Eingaebefeld anzeigen
    private Label usernameError;
    private Label passwordError;


    public LoginScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected Table createForm() {
        Texture fieldTexture = kit.texture(DesignKit.TEXT_FIELD);
        Texture loginTexture = kit.texture(DesignKit.BUTTON_YELLOW);

        usernameField = kit.textField(fieldTexture, "enter name..", false, USERNAME_MAX);
        passwordField = kit.textField(fieldTexture, "enter password", true, PASSWORD_MAX);

        passwordField.setTextFieldListener((field, c) -> {
            if (c == '\n' || c == '\r') {
                onLoginPressed();
            }
        });

        loginButton = kit.imageButton(
            "Login", loginTexture, DesignKit.TEXT_DARK, 0.9f, this::onLoginPressed
        );

        registerLink = kit.underlinedLink(
            "No account yet? Register",
            new Color(1f, 0.85f, 0.3f, 1f),
            1.2f,
            () -> game.goTo(new RegisterScreen(game))
        );
        float fieldHeight = heightFor(fieldTexture);


        Table form = newForm();
       // form.add(passwordField).height(fieldHeight).padBottom(SPACE_2).row();
       // form.add(kit.passwordWithEye(passwordField)).height(fieldHeight).padBottom(SPACE_2).row();
        usernameError = kit.whiteLabel("", ERROR_COLOR, 0.7f);
        usernameError.setVisible(false);

        Table usernameErrorLayer = new Table();
        usernameErrorLayer.setTouchable(Touchable.disabled);
        usernameErrorLayer.bottom().left();
        usernameErrorLayer.add(usernameError).padLeft(24).padBottom(4);

        Stack usernameStack = new Stack();
        usernameStack.add(usernameField);
        usernameStack.add(usernameErrorLayer);

        form.add(usernameStack).height(fieldHeight).padBottom(SPACE_1).row();
        passwordError = kit.whiteLabel("", ERROR_COLOR, 0.7f);
        passwordError.setVisible(false);

        Table passwordErrorLayer = new Table();
        passwordErrorLayer.setTouchable(Touchable.disabled);
        passwordErrorLayer.bottom().left();
        passwordErrorLayer.add(passwordError).padLeft(24).padBottom(4);

        Stack pwStack = kit.passwordWithEye(passwordField);
        pwStack.add(passwordErrorLayer);
        form.add(pwStack).height(fieldHeight).padBottom(SPACE_2 * 1.5f).row();

        form.add(loginButton).height(heightFor(loginTexture)).padBottom(SPACE_1).row();


        form.add(registerLink).fill(false, false).padBottom(SPACE_1).row();
        addStatusRow(form);

        return form;
    }

    @Override
    protected Table createOverlay() {
       /*MVP
        Texture backTexture = kit.texture(DesignKit.BUTTON_PLATE);

        float backWidth = 180f;

        Table backButton = kit.imageButton("home (test)", backTexture, Color.BLACK, 1.0f, this::onBack);

        Table overlay = newOverlay();
        overlay.bottom();
        overlay.add(backButton)
            .width(backWidth)
            .height(backWidth * DesignKit.aspect(backTexture))
            .padBottom(24);


        */
        return newOverlay();
    }

    @Override
    protected TextField[] inputFields() {
        return new TextField[]{usernameField, passwordField};
    }

    @Override
    protected Table submitButton() {
        return loginButton;
    }

    private void onLoginPressed() {
        if (busy) {
            return;
        }

        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty()) {
            usernameError.setText("Please enter your name");
            usernameError.setVisible(true);
            passwordError.setVisible(false);
            return;
        }
        if (password.isEmpty()) {
            passwordError.setText("Please enter your password");
            passwordError.setVisible(true);
            usernameError.setVisible(false);
            return;
        }
        usernameError.setVisible(false);
        passwordError.setVisible(false);
        Session.setUsername(username);
       // showMessage("Please wait...", INFO_COLOR);
        setBusy(true);

        sendLoginRequest(username, password);
    }


    private void sendLoginRequest(
        String username,
        String password
    ) {

        JsonValue body =
            new JsonValue(JsonValue.ValueType.object);

        body.addChild(
            FIELD_USERNAME,
            new JsonValue(username)
        );

        body.addChild(
            FIELD_PASSWORD,
            new JsonValue(password)
        );

        Net.HttpRequest request =
            new com.badlogic.gdx.net.HttpRequestBuilder()
                .newRequest()
                .method(Net.HttpMethods.POST)
                .url(LOGIN_URL)
                .header("Content-Type", "application/json")
                .header("protocol-version", Protocol.VERSION)
                .content(body.toJson(JsonWriter.OutputType.json))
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

                    String answer =
                        response.getResultAsString();

                    Gdx.app.log(
                        "Login",
                        "Antwort-Code: " + code
                    );

                    if (code == STATUS_OK) {

                        String token = readToken(answer);

                        if (token != null) {
                            onLoginSuccess(token, username);
                        } else {
                            onLoginFailed(
                                "Unerwartete Antwort vom Server"
                            );
                        }

                    } else if (code == STATUS_WRONG_LOGIN
                        || code == STATUS_NOT_FOUND) {

                        onLoginFailed(
                            "Name oder Passwort falsch"
                        );

                    } else if (code == 400) {

                        onLoginFailed("Ungültige Eingabe");

                    } else if (code == 426) {

                        onLoginFailed(
                            "Bitte Spiel aktualisieren (Protokoll-Version)"
                        );

                    } else {

                        onLoginFailed(
                            "Serverfehler (" + code + ")"
                        );
                    }
                }

                @Override
                public void failed(Throwable t) {

                    Gdx.app.error(
                        "Login",
                        "Keine Verbindung",
                        t
                    );

                    onLoginFailed(
                        "Keine Verbindung zum Server"
                    );
                }

                @Override
                public void cancelled() {
                    onLoginFailed(
                        "Anfrage abgebrochen"
                    );
                }
            }
        );
    }

    private String readToken(String answer) {

        try {
            JsonValue json =
                new JsonReader().parse(answer);

            return json == null
                ? null
                : json.getString(FIELD_TOKEN, null);

        } catch (SerializationException e) {
            return null;
        }
    }

    private void onLoginSuccess(String token, String username) {

        Gdx.app.postRunnable(() -> {

            Session.start(token);
            Session.setUsername(username);
            Session.start(token, username);

// Tastatur:
            Gdx.input.setOnscreenKeyboardVisible(false);

            game.goTo(
                new HomeScreen(game)
            );
        });
    }

    private void onLoginFailed(String message) {
        Gdx.app.postRunnable(() -> {
            if (message.contains("Verbindung") || message.contains("Serverfehler") || message.contains("abgebrochen")) {
                statusLabel.setText(message);
                passwordError.setVisible(false);
            } else {
                passwordError.setText("Wrong username or password");
                passwordError.setVisible(true);
            }
            usernameError.setVisible(false);
            setBusy(false);
        });
    }

    @Override
    protected void onBack() {
        // MVP
        // game.goTo(new HomeScreen(game));
    }
}
