package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;


public class TournamentIntroScreen extends BaseScreen {

    private static final float SHOW_SECONDS = 5f;

    private static final String BACKGROUND_FILE = "finaldesign_data/intro_bg.png";
    private static final String DEAN_FILE = "finaldesign_data/dekan.png";
    private static final String BUBBLE_FILE = "finaldesign_data/Sprechblase.png";

    private static final String TEXT =
        "Only one of you\ncan be the Valedictorian.\nMay the games begin!";

    // Maße wie im Figma-Frame (430 x 932), x von links, y von oben
    private static final float FRAME_W = 430f;
    private static final float FRAME_H = 932f;


    private static final float DEAN_X = 111f;
    private static final float DEAN_TOP = 347f;
    private static final float DEAN_W = 330f;

    private static final float BUBBLE_X = 38f;
    private static final float BUBBLE_TOP = 128f;
    private static final float BUBBLE_W = 370f;

    private static final float TEXT_CENTER_X = 219f;
    private static final float TEXT_CENTER_Y = 222f;
    private static final float TEXT_W = 280f;
    private static final float TEXT_H = 130f;
    private static final float TEXT_SCALE = 1.1f;

    private final DesignKit kit = new DesignKit();

    private float timeLeft = SHOW_SECONDS;
    private boolean finished = false;

    public TournamentIntroScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected void buildUi() {
        Texture deanTexture = kit.texture(DEAN_FILE);
        Texture bubbleTexture = kit.texture(BUBBLE_FILE);

        SceneView scene = new SceneView(FRAME_W, FRAME_H, kit.texture(BACKGROUND_FILE));

        Image dean = image(deanTexture);
        scene.add(dean);
        scene.placeTopLeft(dean, DEAN_X, DEAN_TOP,
            DEAN_W, DEAN_W * DesignKit.aspect(deanTexture));

        Image bubble = image(bubbleTexture);
        scene.add(bubble);
        scene.placeTopLeft(bubble, BUBBLE_X, BUBBLE_TOP,
            BUBBLE_W, BUBBLE_W * DesignKit.aspect(bubbleTexture));

        Label text = kit.label(TEXT, DesignKit.TEXT_DARK, TEXT_SCALE);
        text.setAlignment(Align.center);
        text.setWrap(true);
        text.setTouchable(Touchable.disabled);
        scene.add(text);
        scene.placeCentered(text, TEXT_CENTER_X, TEXT_CENTER_Y, TEXT_W, TEXT_H);

        stage.addActor(scene);
        scene.toBack();
    }

    @Override
    public void render(float delta) {
        if (!finished) {
            timeLeft -= delta;
            if (timeLeft <= 0f) {
                finished = true;
                game.goTo(new TournamentScreen(game));
            }
        }
        super.render(delta);
    }

    // TODO: hier später LobbyApi.quit(...) aufrufen, damit man auch auf dem Server die Lobby verlässt
    @Override
    protected void onBack() {
        if (!finished) {
            finished = true;
            game.goTo(new HomeScreen(game));
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }

    private static Image image(Texture texture) {
        Image image = new Image(texture);
        image.setScaling(Scaling.stretch);
        image.setTouchable(Touchable.disabled);
        return image;
    }
}
