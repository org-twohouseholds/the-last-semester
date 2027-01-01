package com.extracreditstudios.thelastsemester.screens.settings;

import java.util.function.Supplier;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.utils.JsonReader;
//import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;

/**
 * Passwort ändern: drei Felder und ein Submit-Button, darunter die Statusanzeige.
 * Unten in der Mitte ein "Back"-Button. Das Layout kommt aus {@link AuthScreen}.
 */
public class ChangePasswordScreen extends AuthScreen {

    private static final String CHANGE_PASSWORD_URL =
        "https://the-last-semester.twohouseholds.com/api/account/password";
    private static final String PROTOCOL_VERSION = Protocol.VERSION;

    private TextField oldPass;
    private TextField newPass;
    private TextField confirmPass;
    private Table submitBtn;

    private boolean submitting = false;

    public ChangePasswordScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected Table createForm() {
        Texture buttonTexture = kit.texture(DesignKit.BUTTON_YELLOW);
        //TextField.TextFieldStyle fieldStyle = kit.passwordFieldStyle();

        oldPass = createPasswordField("Old password");
        newPass = createPasswordField("New password");
        confirmPass = createPasswordField("Repeat new password");

        submitBtn = kit.imageButton(
            "Submit", buttonTexture, DesignKit.TEXT_DARK, 1.3f, this::submitPasswordChange
        );

        float fieldHeight = FORM_WIDTH * 0.18f;

        Table form = newForm();
        form.add(kit.passwordWithEye(oldPass)).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(kit.passwordWithEye(newPass, 15)).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(kit.passwordWithEye(confirmPass)).height(fieldHeight).padBottom(SPACE_2).row();
        form.add(submitBtn).height(heightFor(buttonTexture)).padBottom(SPACE_2).row();
        addStatusRow(form);

        return form;
    }

    /** Sterne gibt es nur, solange das Feld Fokus hat oder Text enthält. */
    private TextField createPasswordField(String placeholder) {
        TextField field = new TextField("", kit.passwordFieldStyle());
        field.setMessageText(placeholder);
        field.setPasswordCharacter('*');

        field.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent event, Actor actor, boolean focused) {
                // Wurde das Passwort mit "Show" sichtbar gemacht, bleibt es sichtbar
                if (Boolean.TRUE.equals(field.getUserObject())) {
                    return;
                }
                field.setPasswordMode(focused || !field.getText().isEmpty());
            }
        });

        return field;
    }
    @Override
    protected Table createOverlay() {
        Texture arrowTexture = kit.texture(DesignKit.BACK_ARROW);
        Image backButton = kit.imageOnly(arrowTexture, this::onBack);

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
        return new TextField[]{oldPass, newPass, confirmPass};
    }

    @Override
    protected Table submitButton() {
        return submitBtn;
    }



    static String validatePasswords(String oldPassword, String newPassword, String confirmation) {
        if (oldPassword.length() < 15 || oldPassword.length() > 128) {
            return "Old password must be 15-128 characters.";
        }
        if (newPassword.length() < 15 || newPassword.length() > 128) {
            return "New password must be 15-128 characters.";
        }
        if (!newPassword.equals(confirmation)) {
            return "New passwords do not match.";
        }
        return null;
    }

    private void submitPasswordChange() {
        if (submitting) {
            return;
        }

        String oldPassword = oldPass.getText();
        String newPassword = newPass.getText();
        String confirmPassword = confirmPass.getText();

        String error = validatePasswords(oldPassword, newPassword, confirmPassword);
        if (error != null) {
            statusLabel.setText(error);
            return;
        }

        String token = Session.getToken();
        if (token == null || token.trim().isEmpty()) {
            statusLabel.setText("Not logged in.");
            return;
        }
        final String submittedToken = token;

        submitting = true;
        statusLabel.setText("Updating password...");

        String jsonBody = "{"
            + "\"old_password\":\"" + escapeJson(oldPassword) + "\","
            + "\"new_password\":\"" + escapeJson(newPassword) + "\""
            + "}";

        Net.HttpRequest request = new HttpRequestBuilder().newRequest()
            .method(Net.HttpMethods.PUT)
            .url(CHANGE_PASSWORD_URL)
            .header("protocol-version", PROTOCOL_VERSION)
            .header("Authorization", "Bearer " + token.trim())
            .header("Content-Type", "application/json")
            .content(jsonBody)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                String replacement = readReplacement(code, response::getResultAsString);
                // Nur den Status loggen: ein Fehlertext kann die Eingaben enthalten
                Gdx.app.log("ChangePassword", "Status: " + code);

                Gdx.app.postRunnable(() -> {
                    submitting = false;
                    if (code >= 200 && code < 300) {
                        applySuccess(submittedToken, replacement, ChangePasswordScreen.this::clearPasswords,
                            () -> statusLabel.setText("Password changed!"),
                            () -> {
                                LoginScreen login = new LoginScreen(game);
                                login.showMessage("Password changed. Please sign in again.", INFO_COLOR);
                                game.goTo(login);
                            });
                    } else if (code == 400) {
                        statusLabel.setText("Invalid request. Check both passwords.");
                    } else if (code == 401 || code == 403) {
                        statusLabel.setText("Wrong password or session expired.");
                    } else if (code == 426) {
                        statusLabel.setText("Please update your game.");
                    } else {
                        statusLabel.setText("Could not update password. Try again later.");
                    }
                });
            }

            @Override
            public void failed(Throwable t) {
                Gdx.app.error("ChangePassword", "Request failed", t);
                Gdx.app.postRunnable(() -> {
                    submitting = false;
                    statusLabel.setText("Server unreachable.");
                });
            }

            @Override
            public void cancelled() {
                Gdx.app.postRunnable(() -> {
                    submitting = false;
                    statusLabel.setText("Request cancelled.");
                });
            }
        });
    }

    private void clearPasswords() {
        for (TextField field : inputFields()) {
            field.setText("");
        }
    }

    static void applySuccess(String submittedToken, String replacement, Runnable clearPasswords,
                             Runnable showSuccess, Runnable showLogin) {
        // The request may have finished after logout or a switch to another account.
        if (!submittedToken.equals(Session.getToken())) {
            return;
        }
        clearPasswords.run();
        if (replacement == null) {
            Session.end();
            showLogin.run();
        } else {
            Session.start(replacement, Session.getUsername());
            showSuccess.run();
        }
    }

    static String readReplacement(int code, Supplier<String> body) {
        if (code != 200) {
            return null;
        }
        try {
            String token = new JsonReader().parse(body.get()).getString("session_token", null);
            return token != null && token.matches("[A-Za-z0-9+/]{42}[AEIMQUYcgkosw048]=") ? token : null;
        } catch (RuntimeException invalidResponse) {
            // Do not log a response that might contain a session token.
            return null;
        }
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    protected void onBack() {
        game.goTo(new SettingsScreen(game));
    }
}
