package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.Session;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.lobby.JoinLobbyScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;


public class FinalWinner extends BaseScreen {

    private static final String FOLDER = "finaldesign_data/";
    private static final String CONFETTI = FOLDER + "konfetti.png";

    // gleiche Reihenfolge wie DesignKit.CHAMPION_IMAGES
    private static final String[] BACKGROUNDS = {
        FOLDER + "final_bitter.png",
        FOLDER + "final_esoteric.png",
        FOLDER + "final_hacker.png",
        FOLDER + "final_alcoholic.png",
        FOLDER + "final_forever_student.png",
        FOLDER + "final_ghost.png",
        FOLDER + "final_pill.png",
        FOLDER + "final_grandma.png"
    };

    // Konfetti
    private static final int CONFETTI_COUNT = 45;
    private static final float CONFETTI_START = 0.5f;    // Pause, bevor das Konfetti kommt
    private static final float CONFETTI_SPREAD = 1.5f;   // in dieser Zeit starten alle Stücke
    private static final float FALL_MIN = 2.2f;          // Fallzeit eines Stücks
    private static final float FALL_MAX = 3.5f;

    // Buttons erst, wenn das Konfetti größtenteils gefallen ist
    private static final float BUTTON_DELAY = CONFETTI_START + CONFETTI_SPREAD + 1.2f;

    private final DesignKit kit = new DesignKit();
    private final GameCharacter character;

    private Table buttons;

    public FinalWinner(TheLastSemesterGame game, GameCharacter character) {
        super(game);
        this.character = character;
    }

    // Nur zum Testen, bis die echten Turnierdaten da sind. Später entfernen.
    public FinalWinner(TheLastSemesterGame game) {
        this(game, GameCharacter.ALL.get(Session.getSelectedCharacterId()));
    }

    @Override
    protected void buildUi() {
        // Bild füllt den Screen, bei anderem Seitenverhältnis werden die Ränder abgeschnitten
        SceneView scene = new SceneView(430f, 932f, kit.texture(background()));
        stage.addActor(scene);

        rainConfetti();
        showTrophyReward(scene);

        buttons = buttons();
        stage.addActor(buttons);
        showButtonsLater();
    }

    // Bild passend zum Charakter, über die Reihenfolge in DesignKit.CHAMPION_IMAGES
    private String background() {
        for (int i = 0; i < DesignKit.CHAMPION_IMAGES.length; i++) {
            if (DesignKit.CHAMPION_IMAGES[i].equals(character.imagePath()) && i < BACKGROUNDS.length) {
                return BACKGROUNDS[i];
            }
        }
        return BACKGROUNDS[0];
    }

    // Konfetti startet über dem Screen, fällt schräg nach unten, dreht sich und verschwindet
    private void rainConfetti() {
        Texture texture = kit.texture(CONFETTI);
        float w = stage.getWidth();
        float h = stage.getHeight();

        for (int i = 0; i < CONFETTI_COUNT; i++) {
            float size = w * MathUtils.random(0.035f, 0.07f);

            Image piece = new Image(texture);
            piece.setSize(size, size * DesignKit.aspect(texture));
            piece.setOrigin(Align.center);
            piece.setRotation(MathUtils.random(360f));
            piece.setPosition(MathUtils.random(-size, w), h + size);
            piece.setTouchable(Touchable.disabled);

            float fall = MathUtils.random(FALL_MIN, FALL_MAX);
            float drift = MathUtils.random(-w * 0.15f, w * 0.15f);

            piece.addAction(Actions.sequence(
                Actions.delay(CONFETTI_START + MathUtils.random(CONFETTI_SPREAD)),
                Actions.parallel(
                    Actions.moveBy(drift, -(h + size * 3), fall),
                    Actions.rotateBy(MathUtils.random(-540f, 540f), fall)
                ),
                Actions.removeActor()
            ));

            stage.addActor(piece);
        }
    }

    // "+1 Trophy" auf dem Rednerpult
    private void showTrophyReward(SceneView scene) {
        Image icon = new Image(kit.texture(DesignKit.TROPHY));
        icon.setScaling(Scaling.fit);
        Label text = kit.whiteLabel("+1 Trophy", DesignKit.TEXT_LIGHT, 1.6f);

        Table reward = new Table();
        reward.add(icon).size(56).padRight(10);
        reward.add(text);
        reward.pack();
        reward.setTouchable(Touchable.disabled);

        // Mitte x = 215, Mitte y = 640 von oben (im 430 x 932-Raster des Bildes)
        scene.placeCentered(reward, 215f, 640f);

        reward.getColor().a = 0f;
        reward.addAction(Actions.sequence(
            Actions.delay(CONFETTI_START + 0.8f),
            Actions.fadeIn(0.5f)
        ));
        scene.add(reward);
    }

    // "Play again" und "Main Menu", gleich groß, unten in der Mitte
    private Table buttons() {
        Texture yellow = kit.texture(DesignKit.BUTTON_YELLOW);
        Texture plate = kit.texture(DesignKit.BUTTON_PLATE);

        float buttonW = stage.getWidth() * 0.56f;
        float buttonH = buttonW * DesignKit.aspect(yellow);

        Table t = new Table();
        t.setFillParent(true);
        t.bottom().padBottom(stage.getHeight() * 0.06f);

        t.add(kit.imageButton("Play again", yellow, DesignKit.TEXT_DARK, 1.3f, this::onPlayAgain))
            .width(buttonW).height(buttonH).row();
        t.add(kit.imageButton("Main Menu", plate, Color.BLACK, 1.3f, this::onMainMenu))
            .width(buttonW).height(buttonH).padTop(buttonH * 0.25f);

        return t;
    }

    private void showButtonsLater() {
        buttons.getColor().a = 0f;
        buttons.setTouchable(Touchable.disabled);

        buttons.addAction(Actions.sequence(
            Actions.delay(BUTTON_DELAY),
            Actions.fadeIn(0.3f),
            Actions.run(() -> buttons.setTouchable(Touchable.childrenOnly))
        ));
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
        onMainMenu();
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
