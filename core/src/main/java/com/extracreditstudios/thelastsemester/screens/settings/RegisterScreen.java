package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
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

import java.util.regex.Pattern;


public class RegisterScreen extends AuthScreen {

    private static final String REGISTER_URL =
        "https://the-last-semester.twohouseholds.com/api/auth/register";

    private static final String PROTOCOL_VERSION = "1.0.0";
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
        form.add(usernameField).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(passwordField).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(confirmPasswordField).height(fieldHeight).padBottom(SPACE_2).row();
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
            showMessage(error, ERROR_COLOR);
            return;
        }

        showMessage("Bitte warten...", INFO_COLOR);
        setBusy(true);

        sendRegisterRequest(username, password);
    }

    private static String validate(String username, String password, String confirmPassword) {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            return "Name: 3-20 Zeichen, nur Buchstaben, Zahlen und _";
        }

        if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            return "Passwort: mindestens 15 Zeichen";
        }

        if (!password.equals(confirmPassword)) {
            return "Die Passwörter stimmen nicht überein";
        }

        return null;
    }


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
                .header("protocol-version", PROTOCOL_VERSION)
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

                    // Antwort nur einmal lesen und nur den Code loggen (Antwort enthält den Token)
                    String answer = response.getResultAsString();
                    Gdx.app.log("Register", "Antwort-Code: " + code);

                    if (code == 200 || code == 201) {

                        // Server schickt einen Token mit -> direkt einloggen
                        String token = readToken(answer);
                        if (token != null) {
                            onRegisterSuccess(token);
                        } else {
                            onRegisterResult(true, "Konto erstellt!");
                        }

                    } else if (code == 409) {

                        onRegisterResult(false, "Name schon vergeben");

                    } else if (code == 400) {

                        onRegisterResult(false, "Ungültige Eingabe");

                    } else if (code == 426) {

                        onRegisterResult(
                            false,
                            "Bitte Spiel aktualisieren (Protokoll-Version)"
                        );

                    } else {

                        onRegisterResult(
                            false,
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

                    onRegisterResult(
                        false,
                        "Keine Verbindung zum Server"
                    );
                }

                @Override
                public void cancelled() {

                    onRegisterResult(
                        false,
                        "Anfrage abgebrochen"
                    );
                }
            }
        );
    }

    // Holt session_token aus der Server-Antwort (null, wenn keiner drin ist)
    private String readToken(String answer) {
        try {
            JsonValue json = new JsonReader().parse(answer);
            return json == null ? null : json.getString("session_token", null);
        } catch (SerializationException e) {
            return null;
        }
    }

    // Registrierung geklappt: Token in die Session und direkt zum Homescreen
    private void onRegisterSuccess(String token) {
        Gdx.app.postRunnable(() -> {
            setBusy(false);
            Session.start(token);
            game.goTo(new HomeScreen(game));
        });
    }

    // einzige Abweichung vom Kollegen: bei Erfolg geht es weiter zum Login-Screen
    // (statt "Konto erstellt!" anzuzeigen)
    public void onRegisterResult(
        boolean success,
        String message
    ) {

        Gdx.app.postRunnable(() -> {

            setBusy(false);

            if (success) {
                game.goTo(new LoginScreen(game));
            } else {
                statusLabel.setText(message);
            }
        });
    }

    @Override
    protected void onBack() {
        game.goTo(new HomeScreen(game));
    }
}
