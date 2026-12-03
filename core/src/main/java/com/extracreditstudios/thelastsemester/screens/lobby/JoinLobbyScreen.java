package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.CharacterSelectionScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.tournament.TournamentIntroScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

public class JoinLobbyScreen extends BaseScreen {

    private static final float LOBBY_TIME_SECONDS = 10f;

    // Testdaten: so oft kommt ein neuer Test-Spieler dazu, bis alle Tische besetzt sind
    private static final float TEST_JOIN_SECONDS = 2f;

    private final DesignKit kit = new DesignKit();
    private final String lobbyId;

    private LobbyClassroom classroom;
    private LobbyBar bar;
    private DesignKit.Popup popup;

    private float timeRemaining = LOBBY_TIME_SECONDS;
    private int lastSecond = -1;
    private boolean tournamentStarted = false;

    private int myCharacterId;
    private float testJoinTimer = TEST_JOIN_SECONDS;
    private int nextTestSlot = 1;

    public JoinLobbyScreen(TheLastSemesterGame game, String lobbyId) {
        super(game);
        this.lobbyId = lobbyId;
    }

    @Override
    protected void buildUi() {
        classroom = new LobbyClassroom(kit);
        bar = new LobbyBar(kit, this::showLeavePopup);

        // ich selbst sitze an Tisch 0 mit dem gewählten Charakter (Auswahl zählt ab 0, characterId ab 1)
        myCharacterId = Session.getSelectedCharacterId() + 1;

        // MVP: echter Benutzername aus dem Login, ohne Name bleibt "You"
        String myName = Session.getUsername() != null ? Session.getUsername() : "You";
        // classroom.setPlayer(0, new LobbyPlayer("You", true, myCharacterId));
        classroom.setPlayer(0, new LobbyPlayer(myName, true, myCharacterId));

        // alle anderen Tische bleiben leer (Platzhalter), bis jemand dazukommt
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

        addTestPlayers(delta);

        timeRemaining = Math.max(0f, timeRemaining - delta);

        int second = (int) Math.ceil(timeRemaining);
        if (second != lastSecond) {
            lastSecond = second;
            bar.setSeconds(second);
        }

        if (timeRemaining <= 0f) {
            tournamentStarted = true;
            // game.goTo(new TournamentScreen(game));
            game.goTo(new TournamentIntroScreen(game));
        }
    }

    // Testdaten, bis die Spielerliste vom Server kommt: Nach und nach setzt sich ein Spieler
    // mit zufälligem Charakter (nicht meinem) an den nächsten freien Tisch.
    private void addTestPlayers(float delta) {
        if (nextTestSlot >= LobbyClassroom.SLOTS) {
            return;
        }

        testJoinTimer -= delta;
        if (testJoinTimer > 0f) {
            return;
        }
        testJoinTimer = TEST_JOIN_SECONDS;

        /*int characterId;
        do {
            characterId = MathUtils.random(1, GameCharacter.ALL.size());
        } while (characterId == myCharacterId);
         */

        int characterId;
        do {
            int[] shown = CharacterSelectionScreen.VISIBLE;
            characterId = shown[MathUtils.random(shown.length - 1)] + 1;   // characterId zählt ab 1
        } while (characterId == myCharacterId);

        setPlayer(nextTestSlot, new LobbyPlayer("Player " + (nextTestSlot + 1), false, characterId));
        nextTestSlot++;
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
