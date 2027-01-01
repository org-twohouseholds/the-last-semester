package com.extracreditstudios.thelastsemester;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import com.extracreditstudios.thelastsemester.battleScreen.Attack;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
//import com.extracreditstudios.thelastsemester.screens.tournament.TournamentScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.UiAssets;
import com.extracreditstudios.thelastsemester.screens.settings.LoginScreen;

public class TheLastSemesterGame extends Game {

    // Android supplies a monotonic clock that keeps advancing during deep sleep.
    private final LongSupplier elapsedNanos;

    public TheLastSemesterGame() {
        this(System::nanoTime);
    }

    public TheLastSemesterGame(LongSupplier elapsedNanos) {
        this.elapsedNanos = elapsedNanos;
    }

    public long elapsedNanos() {
        return elapsedNanos.getAsLong();
    }

    private Skin skin;
    private Preferences prefs;
    private int cp = 0;
    private final List<Attack> unlockedAttacks = new ArrayList<>();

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
        Session.restore();
        setScreen(Session.isLoggedIn() ? new HomeScreen(this) : new LoginScreen(this));
        // testweise: setScreen(new TournamentScreen(this));

        // feste attacken zum testen ohne shop
        unlockedAttacks.add(new Attack("Basic Attack", 20, 0));
        unlockedAttacks.add(new Attack("Coffee Rush", 60, 55));
        unlockedAttacks.add(new Attack("Copy & Paste", 70, 80));
        unlockedAttacks.add(new Attack("Group Project", 65, 70));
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
    public void addAttack(Attack attack) {
        unlockedAttacks.add(attack);
    }

    public List<Attack> getUnlockedAttacks() {
        return unlockedAttacks;
    }
    public void resetAttacks() {
        unlockedAttacks.clear();
        unlockedAttacks.add(new Attack("Basic Attack", 20, 0));
        unlockedAttacks.add(new Attack("Coffee Rush", 60, 55));
        unlockedAttacks.add(new Attack("Copy & Paste", 70, 80));
        unlockedAttacks.add(new Attack("Group Project", 65, 70));
    }
    //check if you have a certain attack
    public boolean doYouHaveThisAttack(Attack a){
        return unlockedAttacks.contains(a);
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
