package com.extracreditstudios.thelastsemester;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.extracreditstudios.thelastsemester.screens.uicore.UiAssets;
import com.extracreditstudios.thelastsemester.screens.settings.LoginScreen;

public class TheLastSemesterGame extends Game {

    private Skin skin;
    private Preferences prefs;

    /** Skin, Schrift und AssetManager, einmal für die ganze App (siehe DesignKit). */
    private UiAssets ui;

    @Override
    public void create() {
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        skin = new Skin(Gdx.files.internal("ui/uiskin.json"));
        prefs = Gdx.app.getPreferences("the-last-semester");

        // Muss vor dem ersten Screen existieren: Jeder Screen baut ein DesignKit
        ui = new UiAssets();

        //setScreen(new HomeScreen(this));
        setScreen(new LoginScreen(this));
    }

    public void goTo(Screen next) {
        Gdx.app.postRunnable(() -> {
            Screen old = getScreen();
            setScreen(next);
            if (old != null && old != next) {
                old.dispose();
            }
        });
    }

    public Skin getSkin() {
        return skin;
    }

    public Preferences getPrefs() {
        return prefs;
    }

    public UiAssets ui() {
        return ui;
    }

    @Override
    public void dispose() {
        Screen current = getScreen();
        super.dispose();
        if (current != null) {
            current.dispose();
        }
        skin.dispose();

        // zuletzt: Die Screens oben geben ihre Bilder noch beim AssetManager zurück
        ui.dispose();
    }
}
