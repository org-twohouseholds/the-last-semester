package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.graphics.Texture;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.character.CharacterInfoScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentIntroScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentScreen;

public class JoinLobbyScreen extends BaseScreen {

    private static final float LOBBY_TIME_SECONDS = 10f;

    private final DesignKit kit = new DesignKit();
    private final String lobbyId;

    private LobbyClassroom classroom;
    private LobbyBar bar;
    private DesignKit.Popup popup;

    private float timeRemaining = LOBBY_TIME_SECONDS;
    private int lastSecond = -1;
    private boolean tournamentStarted = false;

    public JoinLobbyScreen(TheLastSemesterGame game, String lobbyId) {
        super(game);
        this.lobbyId = lobbyId;
    }

    @Override
    protected void buildUi() {
        classroom = new LobbyClassroom(kit);
        bar = new LobbyBar(kit, this::showLeavePopup);

        // Testdaten: Tisch 0 bleibt leer. Später durch die Daten vom Server ersetzen.
        for (int slot = 1; slot < LobbyClassroom.SLOTS; slot++) {
            int characterId = (slot % GameCharacter.ALL.size()) + 1;
            classroom.setPlayer(slot, new LobbyPlayer("Player " + (slot + 1), false, characterId));
        }

        bar.setSeconds((int) Math.ceil(LOBBY_TIME_SECONDS));
        bar.setJoined(classroom.joinedCount(), LobbyClassroom.SLOTS);

        stage.addActor(classroom);
        classroom.toBack();
        stage.addActor(bar);
    }


    public void setPlayer(int slot, LobbyPlayer player) {
        classroom.setPlayer(slot, player);
        bar.setJoined(classroom.joinedCount(), LobbyClassroom.SLOTS);
    }

    @Override
    public void render(float delta) {
        updateTimer(delta);
        super.render(delta);
    }

    private void updateTimer(float delta) {
        // solange das Popup offen ist, läuft die Zeit nicht
        if (tournamentStarted || popup != null) {
            return;
        }

        timeRemaining = Math.max(0f, timeRemaining - delta);

        int second = (int) Math.ceil(timeRemaining);
        if (second != lastSecond) {
            lastSecond = second;
            bar.setSeconds(second);
        }

        if (timeRemaining <= 0f) {
            tournamentStarted = true;
//game.goTo(new TournamentScreen(game));
            game.goTo(new TournamentIntroScreen(game));
        }
    }

    private void showLeavePopup() {
        if (popup != null) {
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
        popup.addCenteredButton("Quit", green, w, h, 0.12f, () -> {
            hidePopup();
            LobbyApi.quit(() -> game.goTo(new HomeScreen(game)));
        });

        stage.addActor(popup);
    }

    private void hidePopup() {
        if (popup != null) {
            popup.remove();
            popup = null;
        }
    }

    @Override
    protected void onBack() {
        if (popup != null) {
            hidePopup();
        } else {
            showLeavePopup();
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
