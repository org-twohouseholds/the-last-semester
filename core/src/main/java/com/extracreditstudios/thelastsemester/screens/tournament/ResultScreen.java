package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.ShopScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.lobby.JoinLobbyScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

import java.util.Arrays;

public class ResultScreen extends BaseScreen {

    public enum ResultType {
        ROUND_WON,   // Runde gewonnen, Turnier geht weiter
        ELIMINATED   // ausgeschieden
    }

    private static final String FOLDER = "finaldesign_data/";
    private static final String STAMP_A = FOLDER + "stamp_a.png";
    private static final String STAMP_FAILED = FOLDER + "stamp_failed.png";
    private static final String STARS_EMPTY = FOLDER + "stars_lose.png";
    private Label countdownLabel;

    // Reihenfolge: links, Mitte, rechts
    private static final String[] GOLD_STARS = {
        FOLDER + "star_left.png",
        FOLDER + "star_middle.png",
        FOLDER + "star_right.png"
    };

    // gleiche Reihenfolge wie DesignKit.CHAMPION_IMAGES
    /*private static final String[] POLAROIDS = {
        FOLDER + "pol_esoteric.png",
        FOLDER + "pol_bitter.png",
        FOLDER + "pol_alcoholic.png",
        FOLDER + "pol_hacker.png"
    };

     */
    private static final String[] POLAROIDS = {
        FOLDER + "pol_bitter.png",
        FOLDER + "pol_esoteric.png",
        FOLDER + "pol_hacker.png",
        FOLDER + "pol_alcoholic.png",
        FOLDER + "pol_forever_student.png",
        FOLDER + "pol_ghost.png",
        FOLDER + "pol_sleeping_pill.png",
        FOLDER + "pol_grandma.png"
    };


    // Lage der drei Sterne in stars_lose.png: {Mitte x, Mitte y von oben, Breite}, als Anteil des Bildes
    private static final float[][] STAR_SLOTS = {
        {0.16f, 0.64f, 0.29f},
        {0.49f, 0.40f, 0.34f},
        {0.84f, 0.64f, 0.29f}
    };

    // Maße in Papierlinien, claude:
    private static final int TOP_LINES = 6;   // Polaroid, Sterne, Note
    private static final float TEXT_WIDTH = 0.77f;

    private static final float HEADLINE_SCALE = 1.5f;
    private static final float HEADLINE_MIN_SCALE = 0.95f;

    // Animation
    private static final float SLAM_DELAY = 0.3f;
    private static final float SLAM_TIME = 0.28f;
    private static final float STAR_STEP = 0.18f;
    private static final float BUTTON_DELAY = 1.6f;

    // nach so vielen Sekunden geht es bei gewonnener Runde automatisch weiter
    private static final float AUTO_CONTINUE_SECONDS = 3f;

    private final DesignKit kit = new DesignKit();
    private final ResultType type;
    private final String[] players; // Spieler dieser Runde
    private final GameCharacter character;
    private final int[] hpPerRound;   // HP in Prozent je gespielter Runde, die letzte ist die aktuelle
    private final int enemyHpLeft;    // nur bei ELIMINATED, sonst -1

    private float line;               // Linienabstand in Pixeln
    private Image polaroid;
    private Image grade;              // A+ oder FAILED
    private Image stars;
    private final Image[] goldStars = new Image[3];
    private Table buttons;
    private DesignKit.Popup popup;
    private boolean continued = false; // verhindert doppeltes Weitergehen (Timer + Quit)

    public ResultScreen(TheLastSemesterGame game, ResultType type, GameCharacter character,
                        int[] hpPerRound, int enemyHpLeft, String[] players) {
        super(game);
        this.type = type;
        this.players = players;
        this.character = character;
        this.enemyHpLeft = enemyHpLeft;
        this.hpPerRound = placeHpAtRound(hpPerRound, players.length);
    }



    // Nur zum Testen, bis die echten Turnierdaten da sind. Später entfernen.
    public ResultScreen(TheLastSemesterGame game, ResultType type, String[] players) {
        this(game, type, GameCharacter.ALL.get(Session.getSelectedCharacterId()),
            type == ResultType.ROUND_WON ? new int[]{78} : new int[]{78, 0}, 26, players);
    }

    // Nur zum Testen, bis die echten Turnierdaten da sind. Später entfernen.
    public ResultScreen(TheLastSemesterGame game, ResultType type) {
        // MVP: nur 2 Spieler. Für das volle Turnier die 8er-Liste darunter wieder einkommentieren.
        this(game, type, new String[]{"Tom", "Tim"});
        // this(game, type, new String[]{"Tom", "Tim", "Anna", "Ben", "Dennis", "David", "Johann", "Felix"});
    }

    private static int roundIndex(int playerCount) {
        return playerCount >= 8 ? 0 : (playerCount >= 4 ? 1 : 2);
    }

    static int[] placeHpAtRound(int[] hp, int playerCount) {
        int[] result = new int[3]; // Quarter, Semi, Final
        Arrays.fill(result, -1);
        // The newest result belongs to this bracket. Earlier rounds may be
        // missing after a restart, or the tournament may have started smaller.
        int end = roundIndex(playerCount) + 1;
        int count = Math.min(end, hp.length);
        System.arraycopy(hp, hp.length - count, result, end - count, count);
        return result;
    }

    @Override
    protected void buildUi() {
        float w = stage.getWidth();
        line = ExamPaper.lineFor(w, stage.getHeight());

        stage.addActor(new ExamPaper(kit, w, stage.getHeight(), line));

        float textW = w * TEXT_WIDTH;
        float textPadRight = w * 0.03f;

        Table sheet = new Table();
        sheet.setFillParent(true);
        sheet.top().padTop(ExamPaper.HEADER_LINES * line);

        polaroid = polaroid();
        polaroid.setAlign(Align.top);
        sheet.add(polaroid).width(w * 0.44f).height(TOP_LINES * line).top();
        sheet.add(verdict(w)).width(w * 0.46f).height(TOP_LINES * line - line / 2).top().padTop(line / 2).row();

        Label headline = ExamPaper.onLine(kit, message(), HEADLINE_SCALE, Align.bottomLeft, ExamPaper.INK);
        fitToWidth(headline, textW);
        sheet.add(headline).colspan(2).width(textW).height(line).right().padRight(textPadRight).padTop(line).row();

        sheet.add(new RoundsTable(kit, textW, line, hpPerRound, type == ResultType.ROUND_WON)).colspan(2).width(textW).right().padRight(textPadRight).padTop(line).row();

        // Countdown
        if (type == ResultType.ROUND_WON) {
            countdownLabel = ExamPaper.onLine(kit, "", 1f, Align.bottomLeft, Color.RED);
            sheet.add(countdownLabel).colspan(2).width(textW).right().padRight(textPadRight).padTop(line * 1.5f).row();  }

        sheet.add().colspan(2).expandY().row();
        sheet.add(buttons(w)).colspan(2).padBottom(stage.getHeight() * 0.05f);

        stage.addActor(sheet);
        sheet.validate();   // erst jetzt stehen die Positionen fest

        if (type == ResultType.ROUND_WON) {
            placeGoldStars();
        } else {
            placeFailedStamp(w);
        }

        animate();

        // gewonnene Runde: nach AUTO_CONTINUE_SECONDS automatisch weiter zum Shop
        if (type == ResultType.ROUND_WON) {
            int seconds = (int) AUTO_CONTINUE_SECONDS;
            stage.addAction(Actions.sequence(
                Actions.run(() -> countdownLabel.setText("Next round begins in " + seconds + "...")),
                Actions.delay(1f),
                Actions.run(() -> countdownLabel.setText("Next round begins in " + (seconds - 1) + "...")),
                Actions.delay(1f),
                Actions.run(() -> countdownLabel.setText("Next round begins in " + (seconds - 2) + "...")),
                Actions.delay(1f),
                Actions.run(this::onContinue)
            ));
        }
    }

    // ist die Überschrift zu breit, wird die Schrift kleiner (aber nicht unter HEADLINE_MIN_SCALE)
    private void fitToWidth(Label label, float maxWidth) {
        float textWidth = label.getPrefWidth();

        if (textWidth > maxWidth) {
            label.setFontScale(Math.max(HEADLINE_SCALE * maxWidth / textWidth, HEADLINE_MIN_SCALE));
        }
    }

    // Polaroid der gespielten Figur (gleicher Index wie in DesignKit.CHAMPION_IMAGES)
    private Image polaroid() {
        for (int i = 0; i < DesignKit.CHAMPION_IMAGES.length; i++) {
            if (DesignKit.CHAMPION_IMAGES[i].equals(character.imagePath()) && i < POLAROIDS.length) {
                return image(kit.texture(POLAROIDS[i]));
            }
        }
        return new Image();
    }

    // rechts neben dem Polaroid: leere Sterne, bei gewonnener Runde dazu die Note A
    private Table verdict(float w) {
        Texture starsTexture = kit.texture(STARS_EMPTY);
        stars = image(starsTexture);

        float starsW = w * 0.43f;

        Table t = new Table();
        t.top();
        t.add(stars).width(starsW).height(starsW * DesignKit.aspect(starsTexture)).padRight(w * 0.03f).row();

        if (type == ResultType.ROUND_WON) {
            Texture gradeTexture = kit.texture(STAMP_A);
            grade = image(gradeTexture);

            float gradeW = w * 0.32f;
            t.add(grade).width(gradeW).height(gradeW * DesignKit.aspect(gradeTexture)).padTop(w * 0.02f);
        }

        return t;
    }

    // FAILED-Stempel über die untere rechte Ecke des Polaroids
    private void placeFailedStamp(float w) {
        Texture texture = kit.texture(STAMP_FAILED);
        grade = image(texture);

        float stampW = w * 0.55f;
        float stampH = stampW * DesignKit.aspect(texture);

        // untere rechte Ecke des Polaroids
        Vector2 corner = polaroid.localToStageCoordinates(
            new Vector2(polaroid.getImageX() + polaroid.getImageWidth(), polaroid.getImageY()));

        grade.setBounds(corner.x - stampW * 0.10f, corner.y + stampH * 0.38f, stampW, stampH);
        stage.addActor(grade);
    }

    // goldene Sterne genau auf die leeren Sterne legen (Lage siehe STAR_SLOTS)
    private void placeGoldStars() {
        Vector2 origin = stars.localToStageCoordinates(new Vector2(stars.getImageX(), stars.getImageY()));
        float groupW = stars.getImageWidth();
        float groupH = stars.getImageHeight();

        for (int i = 0; i < goldStars.length; i++) {
            Texture texture = kit.texture(GOLD_STARS[i]);
            float[] slot = STAR_SLOTS[i];

            float starW = groupW * slot[2];
            float starH = starW * DesignKit.aspect(texture);
            float cx = origin.x + groupW * slot[0];
            float cy = origin.y + groupH * (1f - slot[1]);

            Image star = image(texture);
            star.setBounds(cx - starW / 2f, cy - starH / 2f, starW, starH);
            star.setOrigin(Align.center);
            stage.addActor(star);
            goldStars[i] = star;
        }
    }

    // Text der Überschrift
    private String message() {
        // Runde aus der Spielerzahl: 8 = Viertelfinale, 4 = Halbfinale, 2 = Finale
        int roundIndex = roundIndex(players.length);
        String round = RoundsTable.ROUND_NAMES[Math.min(roundIndex, RoundsTable.ROUND_NAMES.length - 1)];

        if (type == ResultType.ROUND_WON) {
            return "You passed the " + round + "!";
        }
        if (enemyHpLeft >= 0) {
            return "So close! Enemy had " + enemyHpLeft + "% HP left.";
        }
        return "Eliminated in the " + round;
    }

    // Stempel schlägt ein, Sterne füllen sich, danach erscheinen die Buttons
    private void animate() {
        grade.setOrigin(Align.center);
        grade.setScale(2.5f);
        grade.getColor().a = 0f;
        grade.addAction(Actions.sequence(
            Actions.delay(SLAM_DELAY),
            Actions.parallel(
                Actions.fadeIn(0.12f),
                Actions.scaleTo(1f, 1f, SLAM_TIME, Interpolation.pow3In)
            ),
            Actions.scaleTo(0.95f, 0.95f, 0.04f),
            Actions.scaleTo(1f, 1f, 0.08f)
        ));

        if (type == ResultType.ROUND_WON) {
            float fillDelay = SLAM_DELAY + SLAM_TIME + 0.2f;

            for (int i = 0; i < goldStars.length; i++) {
                goldStars[i].setScale(0f);
                goldStars[i].addAction(Actions.sequence(
                    Actions.delay(fillDelay + i * STAR_STEP),
                    Actions.scaleTo(1f, 1f, 0.25f, Interpolation.swingOut)
                ));
            }

            stars.addAction(Actions.sequence(Actions.delay(fillDelay), Actions.fadeOut(0.6f)));
        }

        buttons.getColor().a = 0f;
        buttons.setTouchable(Touchable.disabled);
        buttons.addAction(Actions.sequence(
            Actions.delay(BUTTON_DELAY),
            Actions.fadeIn(0.2f),
            Actions.run(() -> buttons.setTouchable(Touchable.childrenOnly))
        ));
    }

    // Buttons unten: nur Quit bei gewonnener Runde (weiter geht es automatisch), sonst Play again/Main Menu
    private Table buttons(float w) {
        Texture yellow = kit.texture(DesignKit.BUTTON_YELLOW);
        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);

        float buttonW = w * 0.56f;
        float buttonH = buttonW * DesignKit.aspect(yellow);

        Table t = new Table();

        if (type == ResultType.ROUND_WON) {
            t.add(kit.imageButton("Quit", plate, Color.BLACK, 1.3f, this::showLeavePopup))
                .width(buttonW).height(buttonH);
        } else {
            t.add(kit.imageButton("Play again", yellow, DesignKit.TEXT_DARK, 1.3f, this::onPlayAgain))
                .width(buttonW).height(buttonH).row();
            t.add(kit.imageButton("Main Menu", plate, Color.BLACK, 1.3f, this::onMainMenu))
                .width(buttonW).height(buttonH).padTop(line * 0.4f);
        }

        buttons = t;
        return t;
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
            "Leave tournament?", "You will be out of the tournament.",
            this::hidePopup
        );
        popup.addCenteredButton("Cancel", plate, w, h, 0.28f, this::hidePopup);
        popup.addCenteredButton("Leave", green, w, h, 0.12f, () -> {
            continued = true; // Timer soll jetzt nicht mehr zum Shop wechseln
            hidePopup();
            onMainMenu();
        });

        stage.addActor(popup);
    }

    private void hidePopup() {
        if (popup != null) {
            popup.remove();
            popup = null;
        }
    }

    // Only confirmed advancement starts the countdown.
    private void onContinue() {
        if (continued || type != ResultType.ROUND_WON) {
            return;
        }
        continued = true;

        // Verlierer = ungerade Indizes
        int[] losers = new int[players.length / 2];
        for (int i = 0; i < losers.length; i++) {
            losers[i] = i * 2 + 1;
        }

        // erst der Shop (neue Attacke wählen), danach der Baum mit ausgegrauten Verlierern
        game.goTo(new ShopScreen(game, players, losers));
    }

    // Play again: erst die alte Lobby verlassen, dann in die Lobby (die tritt selbst bei)
    private void onPlayAgain() {
        LobbyApi.quit(() -> game.goTo(new JoinLobbyScreen(game)));
    }

    // erst auf dem Server die Lobby verlassen, dann ins Hauptmenü
    private void onMainMenu() {
        LobbyApi.quit(() -> game.goTo(new HomeScreen(game)));
    }

    @Override
    protected void onBack() {
        if (popup != null) {
            hidePopup();
        } else if (type == ResultType.ROUND_WON) {
            showLeavePopup();
        } else {
            onMainMenu();
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }

    private static Image image(Texture texture) {
        Image image = new Image(texture);
        image.setScaling(Scaling.fit);
        image.setTouchable(Touchable.disabled);
        return image;
    }
}
