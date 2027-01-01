package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.battleScreen.BattleEnding;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentIntroScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.CharacterApi;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class JoinLobbyScreen extends BaseScreen {

    private final DesignKit kit = new DesignKit();
    private final LobbyPoller poller = new LobbyPoller(this::onSnapshot, this::startTournament,
        code -> showError(LobbyApi.errorMessage(code)));

    private LobbyClassroom classroom;
    private LobbyBar bar;
    private DesignKit.Popup popup;

    private List<LobbyPlayer> players = List.of();
    private int maxPlayers = LobbyClassroom.SLOTS;
    private int lastSecond = -1;
    private boolean inLobby = false;
    private boolean showingError = false;
    private boolean left = false;
    private boolean tournamentStarted = false;

    /** Wie der Screen in die Lobby kommt: zufällige Lobby, neue private Lobby oder per Code. */
    public interface Joiner {
        void join(LobbyApi.JoinListener listener);
    }

    private final Joiner joiner;

    /** Normale Lobby (wie bisher über den Join-Button). */
    public JoinLobbyScreen(TheLastSemesterGame game) {
        this(game, LobbyApi::join);
    }

    /** z. B. new JoinLobbyScreen(game, LobbyApi::create) oder listener -> LobbyApi.joinById(code, listener) */
    public JoinLobbyScreen(TheLastSemesterGame game, Joiner joiner) {
        super(game);
        this.joiner = joiner;
    }

    @Override
    protected void buildUi() {
        classroom = new LobbyClassroom(kit);
        bar = new LobbyBar(kit, this::showLeavePopup);

        showPlayers();
        updateTimerDisplay();

        stage.addActor(classroom);
        classroom.toBack();
        stage.addActor(bar);
    }

    @Override
    public void show() {
        super.show();
        if (left || showingError || tournamentStarted) {
            return;
        }
        if (inLobby) {
            poller.start();
            return;
        }
        CharacterApi.beforeJoin(afterSave(() -> !left && game.getScreen() == this,
            this::joinLobby, this::showError));
    }

    static Consumer<CharacterApi.SaveResult> afterSave(BooleanSupplier active, Runnable join,
                                                        Consumer<String> error) {
        return result -> {
            if (!active.getAsBoolean()) return;
            switch (result) {
                case SAVED -> join.run();
                case LOGIN_REQUIRED -> error.accept(Session.isLoggedIn()
                    ? "Please log in again." : "Please log in first.");
                case UPDATE_REQUIRED -> error.accept("Please update the game.");
                case FAILED -> error.accept("Could not save your character. Please try again.");
            }
        };
    }

    private void joinLobby() {
        joiner.join(new LobbyApi.JoinListener() {
            @Override
            public void joined() {
                inLobby = true;
                if (left) {
                    LobbyApi.quit(null); // wÃ¤hrend des Beitritts verlassen
                } else {
                    poller.start();
                }
            }

            @Override
            public void failed(String message) {
                if (!left) {
                    showError(message);
                }
            }
        });
    }

    private void onSnapshot(LobbyPoller.Snapshot snapshot) {
        // Establish the tournament boundary before the battle's optional lobby lookup.
        BattleEnding.setLobby(snapshot.lobbyId());
        players = snapshot.players();
        maxPlayers = snapshot.maxPlayers();
        if (bar != null && snapshot.isPrivate()) {
            bar.setLobbyCode(snapshot.lobbyId()); // Code anzeigen, damit man ihn Freunden geben kann
        }
        updateTimerDisplay();
        if (classroom != null) {
            showPlayers();
        }
    }

    private void showPlayers() {
        for (int slot = 0; slot < LobbyClassroom.SLOTS; slot++) {
            classroom.setPlayer(slot, slot < players.size() ? players.get(slot) : null);
        }
        bar.setJoined(players.size(), maxPlayers);
    }

    @Override
    public void render(float delta) {
        updateTimerDisplay();
        super.render(delta);
    }

    private void updateTimerDisplay() {
        if (tournamentStarted || bar == null) {
            return;
        }

        int second = poller.secondsRemaining();
        if (second == lastSecond) {
            return;
        }
        lastSecond = second;
        if (second < 0) {
            bar.clearSeconds();
        } else {
            bar.setSeconds(second);
        }
    }

    private void startTournament() {
        if (tournamentStarted) {
            return;
        }
        tournamentStarted = true;
        poller.stop();
        hidePopup();

        String[] playerNames = players.stream().map(p -> p.name).toArray(String[]::new);
        //game.goTo(new TournamentScreen(game, playerNames));
        //  game.goTo(new TournamentIntroScreen(game));
        game.goTo(new TournamentIntroScreen(game, playerNames));
    }


    private void showLeavePopup() {
        if (popup != null || left) {
            return;
        }

        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);
        Texture green = kit.texture(DesignKit.BUTTON_GREEN);

        float w = stage.getWidth() * 0.68f;
        float h = w * DesignKit.aspect(green);

        popup = kit.popup(
            stage.getWidth(), stage.getHeight(),
            "Leave lobby?", "Are you sure you want to leave the lobby?",
            this::hidePopup
        );
        popup.addCenteredButton("Cancel", plate, w, h, 0.28f, this::hidePopup);
        popup.addCenteredButton("Quit", green, w, h, 0.12f, this::leaveLobby);

        stage.addActor(popup);
    }

    /** Beitritt oder Polling ist gescheitert: nur noch "Back" zum Home-Screen. */
    private void showError(String message) {
        showingError = true;
        poller.stop();
        hidePopup();

        Texture green = kit.texture(DesignKit.BUTTON_GREEN);
        float w = stage.getWidth() * 0.68f;

        popup = kit.popup(stage.getWidth(), stage.getHeight(), "Lobby unavailable", message, this::leaveLobby);
        popup.addCenteredButton("Back", green, w, w * DesignKit.aspect(green), 0.12f, this::leaveLobby);

        stage.addActor(popup);
    }

    private void hidePopup() {
        if (popup != null) {
            popup.remove();
            popup = null;
        }
    }

    /** Wer beigetreten ist, verlässt die Lobby erst über /api/lobby/quit, auch nach einem Fehler. */
    private void leaveLobby() {
        if (left) {
            return;
        }
        left = true;
        hidePopup();
        poller.stop();
        Gdx.app.log("Lobby", "Leave Lobby");

        Runnable goHome = () -> game.goTo(new HomeScreen(game));
        if (inLobby) {
            LobbyApi.quit(goHome);
        } else {
            goHome.run();
        }
    }

    @Override
    protected void onBack() {
        if (showingError) {
            leaveLobby();
        } else if (popup != null) {
            hidePopup();
        } else {
            showLeavePopup();
        }
    }

    @Override
    public void hide() {
        poller.stop();
        super.hide();
    }

    @Override
    public void dispose() {
        poller.stop();
        super.dispose();
        kit.dispose();
    }
}
