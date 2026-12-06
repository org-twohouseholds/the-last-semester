package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.net.HttpRequestBuilder;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.Session;

/**
 * Passwort ändern: drei Felder und ein Submit-Button, darunter die Statusanzeige.
 * Unten in der Mitte ein "Back"-Button. Das Layout kommt aus {@link AuthScreen}.
 */
public class ChangePasswordScreen extends AuthScreen {

    private static final String CHANGE_PASSWORD_URL =
        "https://the-last-semester.twohouseholds.com/api/account/password";
    private static final String PROTOCOL_VERSION = "1.0.0";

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
        TextField.TextFieldStyle fieldStyle = kit.passwordFieldStyle();

        oldPass = createPasswordField("Old password", fieldStyle);
        newPass = createPasswordField("New password", fieldStyle);
        confirmPass = createPasswordField("Repeat new password", fieldStyle);

        submitBtn = kit.imageButton(
            "Submit", buttonTexture, DesignKit.TEXT_DARK, 1.3f, this::submitPasswordChange
        );

        float fieldHeight = FORM_WIDTH * 0.18f;

        Table form = newForm();
        form.add(oldPass).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(newPass).height(fieldHeight).padBottom(SPACE_1).row();
        form.add(confirmPass).height(fieldHeight).padBottom(SPACE_2).row();
        form.add(submitBtn).height(heightFor(buttonTexture)).padBottom(SPACE_2).row();
        addStatusRow(form);

        return form;
    }

    /** Sterne gibt es nur, solange das Feld Fokus hat oder Text enthält. */
    private TextField createPasswordField(String placeholder, TextField.TextFieldStyle style) {
        TextField field = new TextField("", style);
        field.setMessageText(placeholder);
        field.setPasswordCharacter('*');

        field.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent event, Actor actor, boolean focused) {
                field.setPasswordMode(focused || !field.getText().isEmpty());
            }
        });

        return field;
    }

    @Override
    protected Table createOverlay() {
        Texture backTexture = kit.texture(DesignKit.BUTTON_PLATE);
        float backWidth = 168f;

        Table backButton = kit.imageButton("Back", backTexture, Color.BLACK, 1.2f, this::onBack);

        Table overlay = newOverlay();
        overlay.bottom();
        overlay.add(backButton)
            .width(backWidth)
            .height(backWidth * DesignKit.aspect(backTexture))
            .padBottom(80);

        return overlay;
    }

    /** Hier nicht aktiv: Dieser Screen sperrt sich selbst über "submitting" (API-Teil). */
    @Override
    protected TextField[] inputFields() {
        return new TextField[]{oldPass, newPass, confirmPass};
    }

    @Override
    protected Table submitButton() {
        return submitBtn;
    }

    // ===============================================================
    // API (unverändert aus der alten Version)
    // ===============================================================

    private void submitPasswordChange() {
        if (submitting) {
            return;
        }

        String oldPassword = oldPass.getText();
        String newPassword = newPass.getText();
        String confirmPassword = confirmPass.getText();

        if (oldPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            statusLabel.setText("Please fill in all fields.");
            return;
        }

        if (newPassword.length() < 15 || newPassword.length() > 128) {
            statusLabel.setText("New password must be 15-128 characters.");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            statusLabel.setText("New passwords do not match.");
            return;
        }

        String token = Session.getToken();
        if (token == null || token.trim().isEmpty()) {
            statusLabel.setText("Not logged in.");
            return;
        }
        token = token.trim();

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
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .content(jsonBody)
            .timeout(10000)
            .build();

        Gdx.net.sendHttpRequest(request, new Net.HttpResponseListener() {
            @Override
            public void handleHttpResponse(Net.HttpResponse response) {
                int code = response.getStatus().getStatusCode();
                // Nur den Status loggen: ein Fehlertext kann die Eingaben enthalten
                Gdx.app.log("ChangePassword", "Status: " + code);

                Gdx.app.postRunnable(() -> {
                    submitting = false;
                    if (code >= 200 && code < 300) {
                        oldPass.setText("");
                        newPass.setText("");
                        confirmPass.setText("");
                        statusLabel.setText("Password changed!");
                    } else if (code == 400) {
                        statusLabel.setText("New password must be 15-128 characters.");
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

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    protected void onBack() {
        game.goTo(new SettingsScreen(game));
    }
}
