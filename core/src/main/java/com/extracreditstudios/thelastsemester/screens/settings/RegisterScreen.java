package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.badlogic.gdx.utils.JsonWriter;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

import java.util.regex.Pattern;


public class RegisterScreen extends AuthScreen {

    private static final String REGISTER_URL =
        "https://the-last-semester.twohouseholds.com/api/auth/register";

    private static final String FIELD_USERNAME = "username";
    private static final String FIELD_PASSWORD = "password";

    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,20}");
    private static final int USERNAME_MAX = 20;
    private static final int PASSWORD_MIN = 15;
    private static final int PASSWORD_MAX = 128;

    private TextField usernameField;
    private TextField passwordField;
    private TextField confirmPasswordField;
    private Table registerButton;

    private Label usernameError;
    private Label confirmError;

    public RegisterScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected Table createForm() {
        Texture fieldTexture = kit.texture(DesignKit.TEXT_FIELD);
        Texture buttonTexture = kit.texture(DesignKit.BUTTON_YELLOW);

        usernameField = kit.textField(fieldTexture, "Create username", false, USERNAME_MAX);
        passwordField = kit.textField(fieldTexture, "Create Password", true, PASSWORD_MAX);
        confirmPasswordField = kit.textField(fieldTexture, "Confirm Password", true, PASSWORD_MAX);



        confirmPasswordField.setTextFieldListener((field, c) -> {
            if (c == '\n' || c == '\r') {
                onRegisterPressed();
            }
        });

        registerButton = kit.imageButton(
            "Create Account", buttonTexture, DesignKit.TEXT_DARK, 1.3f, this::onRegisterPressed
        );

        float fieldHeight = heightFor(fieldTexture);

        Table form = newForm();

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
        form.add(kit.passwordWithEye(passwordField, PASSWORD_MIN)).height(fieldHeight).padBottom(SPACE_1).row();
        confirmError = kit.whiteLabel("", ERROR_COLOR, 0.7f);
        confirmError.setVisible(false);

        Table confirmErrorLayer = new Table();
        confirmErrorLayer.setTouchable(Touchable.disabled);
        confirmErrorLayer.bottom().left();
        confirmErrorLayer.add(confirmError).padLeft(24).padBottom(4);

        Stack confirmStack = kit.passwordWithEye(confirmPasswordField);
        confirmStack.add(confirmErrorLayer);
        form.add(confirmStack).height(fieldHeight).padBottom(SPACE_2).row();

        form.add(registerButton).height(heightFor(buttonTexture)).padBottom(SPACE_2).row();
        addStatusRow(form);

        return form;
    }

    @Override
    protected Table createOverlay() {
        Texture arrowTexture = kit.texture(DesignKit.BACK_ARROW);
        Image backButton = kit.imageOnly(arrowTexture, this::onBack);

        // Back-Pfeil oben links
        Table overlay = newOverlay();
        overlay.top().left();
        overlay.add(backButton)
            .width(68)
            .height(68 * DesignKit.aspect(arrowTexture))
            .padLeft(26)
            .padTop(108);

        return overlay;
    }

    @Override
    protected TextField[] inputFields() {
        return new TextField[]{usernameField, passwordField, confirmPasswordField};
    }

    @Override
    protected Table submitButton() {
        return registerButton;
    }

    private void onRegisterPressed() {
        if (busy) {
            return;
        }

        String username = usernameField.getText().trim();
        String password = passwordField.getText(); // bewusst nicht getrimmt
        String confirmPassword = confirmPasswordField.getText();

        String error = validate(username, password, confirmPassword);

        if (error != null) {
            usernameError.setVisible(false);
            confirmError.setVisible(false);

            if ("username".equals(error)) {
                usernameError.setText("3-20 characters, only letters, numbers and _");
                usernameError.setVisible(true);
            } else if ("password".equals(error)) {
                confirmError.setText("Min. 15 characters");
                confirmError.setVisible(true);
            } else {
                confirmError.setText("Passwords don't match");
                confirmError.setVisible(true);
            }
            return;
        }
        usernameError.setVisible(false);
        confirmError.setVisible(false);

        setBusy(true);
        sendRegisterRequest(username, password);
    }

    // null, wenn alles passt, sonst die Fehlermeldung
        private static String validate(String username, String password, String confirmPassword) {
            if (!USERNAME_PATTERN.matcher(username).matches()) {
                return "username";
            }
            if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
                return "password";
            }
            if (!password.equals(confirmPassword)) {
                return "confirm";
            }
            return null;
        }

    // API (vom Kollegen, unverändert)

    private void sendRegisterRequest(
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
            new HttpRequestBuilder()
                .newRequest()
                .method(Net.HttpMethods.POST)
                .url(REGISTER_URL)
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

                    // Nur den Code loggen: die Antwort enthält den Session-Token
                    Gdx.app.log(
                        "Register",
                        "Antwort-Code: " + code
                    );

                    if (code == 200 || code == 201) {

                        String token = readSessionToken(response.getResultAsString());
                        if (token == null) {
                            onRegisterError("Account created. Please log in.");
                            return;
                        }
                        Gdx.app.postRunnable(() -> {
                            if (game.getScreen() != RegisterScreen.this) return;
                            Session.start(token, username);
                            setBusy(false);
                            Gdx.input.setOnscreenKeyboardVisible(false);
                            game.goTo(new HomeScreen(game));
                        });

                    } else if (code == 409) {

                        onRegisterError("Name schon vergeben");

                    } else if (code == 400) {

                        onRegisterError("Ungültige Eingabe");

                    } else if (code == 426) {

                        onRegisterError(
                            "Bitte Spiel aktualisieren (Protokoll-Version)"
                        );

                    } else {

                        onRegisterError(
                            "Serverfehler (" + code + ")"
                        );
                    }
                }

                @Override
                public void failed(Throwable t) {

                    Gdx.app.error(
                        "Register",
                        "Keine Verbindung",
                        t
                    );

                    onRegisterError(
                        "Keine Verbindung zum Server"
                    );
                }

                @Override
                public void cancelled() {

                    onRegisterError(
                        "Anfrage abgebrochen"
                    );
                }
            }
        );
    }

    static String readSessionToken(String body) {
        try {
            String token = new JsonReader().parse(body).getString("session_token", null);
            return token != null && token.matches("[A-Za-z0-9+/]{42}[AEIMQUYcgkosw048]=") ? token : null;
        } catch (RuntimeException invalidResponse) {
            // The body may contain credentials. Never include it in diagnostics.
            return null;
        }
    }

    private void onRegisterError(String message) {
        Gdx.app.postRunnable(() -> {
            if (game.getScreen() != RegisterScreen.this) return;
            setBusy(false);
            if (message.contains("vergeben")) {
                usernameError.setText("Username already taken");
                usernameError.setVisible(true);
                confirmError.setVisible(false);
            } else {
                statusLabel.setText(message);
            }
        });
    }

    @Override
    protected void onBack() {
        game.goTo(new LoginScreen(game));
    }
}
