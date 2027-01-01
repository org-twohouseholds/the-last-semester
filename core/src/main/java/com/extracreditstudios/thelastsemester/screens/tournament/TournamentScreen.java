package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.Gdx;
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
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyPlayer;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TournamentScreen extends BaseScreen {

    private final String[] players;      // nur noch Fallback, falls der Server keinen Baum liefert
    private final DesignKit kit;
    private final boolean fillWithBots;
    private int[] eliminateFirst;        // null = normal, sonst Ausgrau-Modus (welche, sagt der Server)
    private TournamentBracket bracket;
    private String[] currentNames;       // Spieler im angezeigten Baum, in Server-Reihenfolge
    private Map<String, String> characterMap;
    private boolean disposed = false;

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

    // Erst den echten Baum vom Server holen, dann aufbauen
    @Override
    protected void buildUi() {
        root.pad(25, 10, 20, 10);

        LobbyApi.getBracket(new LobbyApi.BracketListener() {
            @Override
            public void received(LobbyApi.BracketInfo info) {
                buildFromServer(info);
            }

            @Override
            public void failed(String message) {
                Gdx.app.error("TournamentScreen", "Bracket nicht geladen: " + message);
                buildTree(fallbackPlayers(), eliminateFirst);
            }
        });
    }

    // ---------- Daten vom Server ----------

    // Ausgrau-Modus: letzte fertige Runde, Verlierer aus winnerName.
    // Normal: die neueste Runde (die als Nächstes gespielt wird).
    private void buildFromServer(LobbyApi.BracketInfo info) {
        Gdx.app.log("TournamentScreen", "Bracket geladen, Countdown startet jetzt");
        this.characterMap = info.characters();
        List<List<LobbyApi.BracketMatch>> rounds = info.rounds();
        if (rounds.isEmpty()) {
            buildTree(fallbackPlayers(), eliminateFirst);
            return;
        }

        if (eliminateFirst != null) {
            List<LobbyApi.BracketMatch> finished = lastFinishedRound(rounds);
            buildTree(toPlayers(finished, info.characters()), losersOf(finished));
            return;
        }

        List<LobbyApi.BracketMatch> latest = rounds.get(rounds.size() - 1);
        if (allFinished(latest) && latest.size() > 1) {
            // nächste Runde gibt es auf dem Server noch nicht: aus den Gewinnern selbst paaren
            latest = nextRoundFrom(latest);
        }
        buildTree(toPlayers(latest, info.characters()), null);
    }

    // Spieler in Server-Reihenfolge: Match 1 = Platz 0 und 1, Match 2 = Platz 2 und 3, ...
    private LobbyPlayer[] toPlayers(List<LobbyApi.BracketMatch> round, Map<String, String> characters) {
        List<LobbyPlayer> list = new ArrayList<>();
        for (LobbyApi.BracketMatch m : round) {
            list.add(player(m.playerA(), characters));
            list.add(player(m.playerB(), characters));
        }
        currentNames = list.stream().map(p -> p.name).toArray(String[]::new);
        return list.toArray(new LobbyPlayer[0]);
    }

    private LobbyPlayer player(String name, Map<String, String> characters) {
        String me = Session.getUsername();
        boolean isMe = me != null && me.equalsIgnoreCase(name);

        GameCharacter c = null;
        try {
            c = GameCharacter.byName(characters.getOrDefault(name, ""));
        } catch (RuntimeException ignored) {
            // unbekannte Figur -> Standardfigur
        }
        if (c == null) {
            c = GameCharacter.ALL.get(0);
        }
        return new LobbyPlayer(name, isMe, c.index + 1);
    }

    // pro Match verliert der, der nicht winnerName ist
    private int[] losersOf(List<LobbyApi.BracketMatch> round) {
        List<Integer> losers = new ArrayList<>();
        for (int k = 0; k < round.size(); k++) {
            LobbyApi.BracketMatch m = round.get(k);
            if (m.winner() == null) {
                continue;
            }
            losers.add(m.winner().equals(m.playerA()) ? 2 * k + 1 : 2 * k);
        }
        return losers.stream().mapToInt(Integer::intValue).toArray();
    }

    private List<LobbyApi.BracketMatch> lastFinishedRound(List<List<LobbyApi.BracketMatch>> rounds) {
        for (int i = rounds.size() - 1; i >= 0; i--) {
            if (allFinished(rounds.get(i))) {
                return rounds.get(i);
            }
        }
        return rounds.get(0);
    }

    private boolean allFinished(List<LobbyApi.BracketMatch> round) {
        return round.stream().allMatch(m -> "FINISHED".equals(m.status()));
    }

    // Gewinner von Match 1 gegen Gewinner von Match 2, usw.
    private List<LobbyApi.BracketMatch> nextRoundFrom(List<LobbyApi.BracketMatch> round) {
        List<LobbyApi.BracketMatch> next = new ArrayList<>();
        for (int k = 0; k + 1 < round.size(); k += 2) {
            next.add(new LobbyApi.BracketMatch(
                round.get(k).winner(), round.get(k + 1).winner(), "PENDING", null));
        }
        return next;
    }

    // Falls der Server nichts liefert: wie bisher aus den Namen raten
    private LobbyPlayer[] fallbackPlayers() {
        currentNames = players;
        int count = GameCharacter.ALL.size();
        String me = Session.getUsername();
        LobbyPlayer[] list = new LobbyPlayer[players.length];
        for (int i = 0; i < players.length; i++) {
            list[i] = new LobbyPlayer(players[i], me != null && me.equals(players[i]), (i % count) + 1);
        }
        return list;
    }

    private String[] winnersOf(LobbyPlayer[] shown, int[] losers) {
        Set<Integer> lost = new HashSet<>();
        for (int i : losers) {
            lost.add(i);
        }
        List<String> winners = new ArrayList<>();
        for (int i = 0; i < shown.length; i++) {
            if (!lost.contains(i)) {
                winners.add(shown[i].name);
            }
        }
        return winners.toArray(new String[0]);
    }

    // ---------- Baum anzeigen ----------

    private void buildTree(LobbyPlayer[] shown, int[] losers) {
        if (disposed) {
            return;
        }
        System.out.println("Spieler im TournamentScreen:");
        System.out.println(Arrays.toString(currentNames));

        bracket = new TournamentBracket(kit, shown, null);
        stage.addActor(bracket.getScene());
        bracket.getScene().toBack();


        // "Langsamer" Aufbau des Buams in Runde 1
        float entranceDelay = 0f;

        if (shown.length >= 8) {
            Table[] cards = bracket.getCardActors();
            Image[] avatars = bracket.getAvatarActors();
            Image[] glows = bracket.getGlowActors();

            float fadeDelay = 0.3f;
            entranceDelay = cards.length * fadeDelay;

            for (int i = 0; i < cards.length; i++) {
                if (cards[i] != null) {
                    cards[i].getColor().a = 0f;
                    cards[i].addAction(Actions.sequence(
                        Actions.delay(i * fadeDelay),
                        Actions.fadeIn(0.15f)
                    ));
                }
                if (avatars[i] != null) {
                    avatars[i].getColor().a = 0f;
                    avatars[i].addAction(Actions.sequence(
                        Actions.delay(i * fadeDelay),
                        Actions.fadeIn(0.15f)
                    ));
                }
                if (glows != null && i < glows.length && glows[i] != null) {
                    glows[i].getColor().a = 0f;
                    glows[i].addAction(Actions.sequence(
                        Actions.delay(i * fadeDelay),
                        Actions.fadeIn(0.15f)
                    ));
                }
            }
        }


        // Ausgrau-Modus: kein Titel, kein Countdown, direkt ausgrauen
        // (im Finale-Baum mit 2 Spielern gibt es nichts auszugrauen)
        if (losers != null && shown.length > 2) {
            root.add().grow().row();

            Texture greenBtn = kit.texture(DesignKit.BUTTON_GREEN);
            float btnW = stage.getWidth() * 0.55f;
            float btnH = btnW * DesignKit.aspect(greenBtn) * 0.8f;
            Table quitButton = kit.whiteImageButton("Quit", greenBtn, 1.8f, this::quitTournament);
            root.add(quitButton).width(btnW).height(btnH).padTop(16).padBottom(20).row();

            String[] winners = winnersOf(shown, losers);
            bracket.getScene().addAction(Actions.sequence(
                Actions.delay(1.0f),
                Actions.run(() -> bracket.eliminatePlayers(losers, () ->
                    game.goTo(new TournamentScreen(game, winners, false))))
            ));
            return;
        }

        // --- Normaler Modus ---

        Image dim = new Image(kit.solidTexture(new com.badlogic.gdx.graphics.Color(0f, 0f, 0f, 0.55f)));
        dim.setSize(stage.getWidth(), stage.getHeight());
        dim.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        stage.addActor(dim);

        String titleFile = shown.length >= 8 ? "title_round1.png"
            : shown.length >= 4 ? "title_semi.png"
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
            Actions.delay(titleDuration + entranceDelay),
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

        Texture greenBtn = kit.texture(DesignKit.BUTTON_GREEN);
        float btnW = stage.getWidth() * 0.55f;
        float btnH = btnW * DesignKit.aspect(greenBtn) * 0.8f;
        Table quitButton = kit.whiteImageButton("Quit", greenBtn, 1.8f, this::quitTournament);
        root.add(quitButton).width(btnW).height(btnH).padTop(16).padBottom(20).row();
    }

    // A reconnect has already missed the shop. The battle snapshot supplies both
    // characters before play, so don't spend the live turn replaying the bracket.
    public static void resumeFight(TheLastSemesterGame game, List<String> players) {
        GameCharacter own = GameCharacter.ALL.get(Session.getSelectedCharacterId());
        game.goTo(new BattleScreen(game, players.toArray(new String[0]), own, GameCharacter.ALL.get(0)));
    }

    private void nextRound() {
        Gdx.app.log("TournamentScreen", "Countdown fertig, wechsle zu BattleScreen");
        GameCharacter own = GameCharacter.ALL.get(Session.getSelectedCharacterId());
        String me = Session.getUsername();
        String[] names = currentNames != null ? currentNames : players;

        // Gegner aus Paarung finden
        GameCharacter enemy = GameCharacter.ALL.get(0);
        for (int i = 0; i < names.length; i += 2) {
            if (i + 1 < names.length) {
                if (me.equalsIgnoreCase(names[i])) {
                    enemy = characterFor(names[i + 1]);
                    break;
                }
                if (me.equalsIgnoreCase(names[i + 1])) {
                    enemy = characterFor(names[i]);
                    break;
                }
            }
        }

        game.goTo(new BattleScreen(game, names, own, enemy));
    }

    private GameCharacter characterFor(String name) {
        if (characterMap != null) {
            try {
                GameCharacter c = GameCharacter.byName(characterMap.getOrDefault(name, ""));
                if (c != null) return c;
            } catch (RuntimeException ignored) {}
        }
        return GameCharacter.ALL.get(0);
    }

    private void quitTournament() {
        final DesignKit.Popup[] holder = {null};

        DesignKit.Popup popup = kit.popup(
            stage.getWidth(), stage.getHeight(),
            "Quit?",
            "Do you really want to leave the tournament?",
            () -> holder[0].remove()
        );
        holder[0] = popup;

        float btnW = popup.noteWidth * 0.65f;
        float btnH = 50;

        popup.addCenteredButton("Cancel", kit.texture(DesignKit.BUTTON_PLATE), btnW, btnH, 0.32f,
            () -> holder[0].remove()
        );

        popup.addCenteredButton("Quit", kit.texture(DesignKit.BUTTON_GREEN), btnW, btnH, 0.18f,
            () -> LobbyApi.quit(() -> game.goTo(new HomeScreen(game)))
        );
        stage.addActor(popup);
    }

    @Override
    protected void onBack() {
        quitTournament();
    }

    @Override
    public void dispose() {
        disposed = true;
        super.dispose();
        kit.dispose();
    }
}
