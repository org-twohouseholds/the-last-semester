package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.battleScreen.BattleScreen;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

public class TournamentScreen extends BaseScreen {

    private final String[] players;
    private final DesignKit kit;
    private final boolean fillWithBots;
    private int[] eliminateFirst; // null = normal, sonst erst ausgrauen
    private TournamentBracket bracket;

    public TournamentScreen(TheLastSemesterGame game) {
        this(game, new String[]{
            "You", "Tim", "Anna", "Ben",
            "Dennis", "David", "Johann", "Felix"
        }, true);
    }

    public TournamentScreen(TheLastSemesterGame game, String[] players) {
        this(game, players, true);
    }

    public TournamentScreen(TheLastSemesterGame game, String[] players, boolean fillWithBots) {
        super(game);
        this.fillWithBots = fillWithBots;
        if (fillWithBots && players.length < 8) {
            String[] full = new String[8];
            System.arraycopy(players, 0, full, 0, players.length);
            for (int i = players.length; i < 8; i++) {
                full[i] = "Bot " + (i + 1);
            }
            this.players = full;
        } else {
            this.players = players;
        }
        this.kit = new DesignKit();
    }

    /** Nach Battle: zeigt alten Bracket, graut Verlierer aus, dann weiter zum neuen Bracket */
    public TournamentScreen(TheLastSemesterGame game, String[] players, int[] eliminateFirst) {
        this(game, players, false);
        this.eliminateFirst = eliminateFirst;
    }

    @Override
    protected void buildUi() {
        System.out.println("Spieler im TournamentScreen:");
        System.out.println(java.util.Arrays.toString(players));
        root.pad(25, 10, 20, 10);

        bracket = new TournamentBracket(kit, players);
        stage.addActor(bracket.getScene());
        bracket.getScene().toBack();

        // Ausgrau-Modus: kein Titel, kein Countdown, direkt ausgrauen
        if (eliminateFirst != null) {
            root.add().grow().row();

            // Quit-Button
            Texture greenBtn = kit.texture(DesignKit.BUTTON_GREEN);
            float btnW = stage.getWidth() * 0.55f;
            float btnH = btnW * DesignKit.aspect(greenBtn) * 0.8f;
            Table quitButton = kit.whiteImageButton("Quit", greenBtn, 1.8f, this::quitTournament);
            root.add(quitButton).width(btnW).height(btnH).padTop(16).padBottom(20).row();

            // Kurz warten, dann ausgrauen, dann weiter
            bracket.getScene().addAction(Actions.sequence(
                Actions.delay(1.0f),
                Actions.run(() -> bracket.eliminatePlayers(eliminateFirst, () -> {
                    String[] winners = new String[players.length / 2];
                    for (int i = 0; i < winners.length; i++) {
                        winners[i] = players[i * 2];
                    }
                    // Weiter zum neuen Bracket (normal)
                    game.goTo(new TournamentScreen(game, winners, false));
                }))
            ));
            return;
        }

        // --- Normaler Modus ---

        // Dim-Overlay
        Image dim = new Image(kit.solidTexture(new com.badlogic.gdx.graphics.Color(0f, 0f, 0f, 0.55f)));
        dim.setSize(stage.getWidth(), stage.getHeight());
        dim.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        stage.addActor(dim);

        // Round-Titel
        String titleFile = players.length >= 8 ? "title_round1.png"
            : players.length >= 4 ? "title_semi.png"
            : "title_finale.png";
        Texture titleTex = kit.texture("finaldesign_data/" + titleFile);
        Image titleImg = new Image(titleTex);
        titleImg.setScaling(Scaling.fit);
        float titleW = stage.getWidth() * 0.6f;
        float titleH = titleW * DesignKit.aspect(titleTex);
        titleImg.setSize(titleW, titleH);
        titleImg.setPosition(
            (stage.getWidth() - titleW) / 2f,
            (stage.getHeight() - titleH) / 2f
        );
        titleImg.getColor().a = 0f;
        titleImg.addAction(Actions.sequence(
            Actions.delay(0.5f),
            Actions.fadeIn(0.3f),
            Actions.delay(1.5f),
            Actions.fadeOut(0.5f),
            Actions.run(() -> dim.addAction(Actions.sequence(
                Actions.fadeOut(0.4f),
                Actions.removeActor()
            ))),
            Actions.removeActor()
        ));
        stage.addActor(titleImg);

        root.add().grow().row();

        // Countdown — nicht im Finale
       // if (players.length > 2) {
            Label countdownLabel = kit.whiteLabel(
                "4",
                new com.badlogic.gdx.graphics.Color(50f / 255f, 56f / 255f, 34f / 255f, 1f),
                2.0f
            );
            countdownLabel.setPosition(
                stage.getWidth() - 50f,
                stage.getHeight() * 0.88f
            );
            countdownLabel.getColor().a = 0f;
            stage.addActor(countdownLabel);

            float titleDuration = 2.8f;

            countdownLabel.addAction(Actions.sequence(
                Actions.delay(titleDuration),
                Actions.alpha(0.7f, 0.3f),
                Actions.run(() -> countdownLabel.setText("4")),
                Actions.delay(1f),
                Actions.run(() -> countdownLabel.setText("3")),
                Actions.delay(1f),
                Actions.run(() -> countdownLabel.setText("2")),
                Actions.delay(1f),
                Actions.run(() -> countdownLabel.setText("1")),
                Actions.delay(1f),
                Actions.run(this::nextRound)
            ));
        //}

        // Quit-Button
        Texture greenBtn = kit.texture(DesignKit.BUTTON_GREEN);
        float btnW = stage.getWidth() * 0.55f;
        float btnH = btnW * DesignKit.aspect(greenBtn) * 0.8f;
        Table quitButton = kit.whiteImageButton("Quit", greenBtn, 1.8f, this::quitTournament);
        root.add(quitButton).width(btnW).height(btnH).padTop(16).padBottom(20).row();
    }

    private void nextRound() {
        GameCharacter own = GameCharacter.ALL.get(Session.getSelectedCharacterId());
        GameCharacter enemy = GameCharacter.ALL.get(
            (own.index + 1) % GameCharacter.ALL.size());
        game.goTo(new BattleScreen(game, players, own, enemy));
    }

    private void quitTournament() {
        LobbyApi.quit(() -> game.goTo(new HomeScreen(game)));
    }

    @Override
    protected void onBack() {
        quitTournament();
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
