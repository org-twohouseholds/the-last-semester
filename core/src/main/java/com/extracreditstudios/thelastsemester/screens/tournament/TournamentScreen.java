package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.Gdx;
import com.extracreditstudios.thelastsemester.battleScreen.BattleScreen;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.tournament.ResultScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
//import com.extracreditstudios.thelastsemester.screens.ShopScreen;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

public class TournamentScreen extends BaseScreen {

    private final String[] players;
    private final DesignKit kit;
    private final boolean fillWithBots;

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

    @Override
    protected void buildUi() {
        System.out.println("Spieler im TournamentScreen:");
        System.out.println(java.util.Arrays.toString(players));
        root.pad(25, 10, 20, 10);

        TournamentBracket bracket = new TournamentBracket(kit, players);
        stage.addActor(bracket.getScene());
        bracket.getScene().toBack();

        // Dim-Overlay: graut den Bracket aus bis Titel weg ist
        Image dim = new Image(kit.solidTexture(new com.badlogic.gdx.graphics.Color(0f, 0f, 0f, 0.55f)));
        dim.setSize(stage.getWidth(), stage.getHeight());
        dim.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        stage.addActor(dim);

        // Round-Titel als Einblendung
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

        // Next-Round oben rechts
        if (players.length >= 2) {
            TextButton btnNext = kit.button("->", "default");
            btnNext.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    LobbyApi.getLobbyInfo(new LobbyApi.LobbyInfoListener() {
                        @Override
                        public void received(String lobbyId, java.util.List<String[]> list) {
                            String me = Session.getUsername();   // siehe Frage unten
                            GameCharacter own = null;
                            GameCharacter enemy = null;

                            for (String[] p : list) {
                                GameCharacter c = GameCharacter.byName(p[1]);
                                if (p[0].equalsIgnoreCase(me)) {
                                    own = c;
                                } else {
                                    enemy = c;
                                }
                            }
                            if (own == null) {
                                own = GameCharacter.ALL.get(Session.getSelectedCharacterId());}
                            if (enemy == null) {
                                enemy = GameCharacter.ALL.get((own.index + 1) % GameCharacter.ALL.size());
                            }
                            game.goTo(new BattleScreen(game, players, own, enemy));
                        }

                        @Override
                        public void failed(String message) {
                            Gdx.app.error("TournamentScreen", message);
                        }
                    });
                }
            });
                    root.add(btnNext).width(30).height(22).padBottom(12).row();
                }
            }

        root.add().grow().row();

        // Grüner Quit-Button unten (wie in der Lobby)
        Texture greenBtn = kit.texture(DesignKit.BUTTON_GREEN);
        float btnW = stage.getWidth() * 0.38f;
        float btnH = btnW * DesignKit.aspect(greenBtn);
        Table quitButton = kit.whiteImageButton("Quit", greenBtn, 1.2f, this::quitTournament);
        root.add(quitButton).width(btnW).height(btnH).padTop(16).padBottom(20).row();
    }

    private void nextRound() {
        if (players.length <= 2) {
            game.goTo(new ResultScreen(game, ResultScreen.ResultType.ROUND_WON));
        } else {
            String[] winners = new String[players.length / 2];
            for (int i = 0; i < winners.length; i++) {
                winners[i] = players[i * 2];
            }
            game.goTo(new TournamentScreen(game, winners, false));
        }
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
