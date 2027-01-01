package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;

import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyPlayer;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;

/**
 * Finale-Ansicht: zwei Spieler nebeneinander mit VS-Symbol.
 */
public class FinaleBracket {

    private static final String FOLDER = "finaldesign_data/";

    private static final String FINALE_BG_FILE = FOLDER + "n_final_bracket_bg.png";
    private static final String FINALE_PANEL_FILE = FOLDER + "final_bracket_panel.png";
    private static final String FINALE_VS_FILE = FOLDER + "vs_final.png";
    private static final String FINALE_TITLE_FILE = FOLDER + "finale_round_title.png";
    private static final String HAT_FILE = FOLDER + "n_hat_bracket.png";
    private static final String CARD_YOU_FILE = FOLDER + "plate_you_bracket.png";

    private static final Color TEXT_COLOR =
        new Color(67f / 255f, 75f / 255f, 46f / 255f, 1f);

    private static final float FRAME_W = 430f;
    private static final float FRAME_H = 932f;

    private SceneView scene;
    private Image[] avatarActors = new Image[2];
    private Image[] glowActors = new Image[2];

    public FinaleBracket(
        DesignKit kit,
        LobbyPlayer[] players,
        int myIndex,
        Runnable onQuit
    ) {
        Texture bgTex = kit.texture(FINALE_BG_FILE);
        Texture panelTex = kit.texture(FINALE_PANEL_FILE);
        Texture titleTex = kit.texture(FINALE_TITLE_FILE);
        Texture hatTex = kit.texture(HAT_FILE);
        Texture vsTex = kit.texture(FINALE_VS_FILE);
        Texture cardYouTex = kit.texture(CARD_YOU_FILE);
        Texture greenTex = kit.texture(DesignKit.BUTTON_GREEN);

        scene = new SceneView(FRAME_W, FRAME_H, bgTex);

        // Titel "FINALE ROUND"
        float titleW = 300f;
        float titleH = titleW * DesignKit.aspect(titleTex);

        Image title = new Image(titleTex);
        title.setTouchable(Touchable.disabled);
        scene.add(title);
        scene.placeCentered(title, FRAME_W / 2f, 110f, titleW, titleH);

        // Grosser Hut unter dem Titel
        float bigHatW = 130f;
        float bigHatH = bigHatW * 152f / 210f;

        Image hat = new Image(hatTex);
        hat.setTouchable(Touchable.disabled);
        scene.add(hat);
        scene.placeCentered(hat, FRAME_W / 2f, 195f, bigHatW, bigHatH);

        // Zwei Panel-Karten nebeneinander
        float fpW = 205f;
        float fpH = fpW * DesignKit.aspect(panelTex);
        float gap = 6f;
        float panelCy = 490f;

        float leftCx = FRAME_W / 2f - gap / 2f - fpW / 2f;
        float rightCx = FRAME_W / 2f + gap / 2f + fpW / 2f;

        float[] cardCxArr = {leftCx, rightCx};

        for (int i = 0; i < 2; i++) {

            boolean isYou = (i == myIndex);

            // Glow hinter eigenem Panel
            if (isYou) {
                Image glow = new Image(cardYouTex);
                glow.setColor(1f, 0.95f, 0.7f, 0.6f);
                glow.setTouchable(Touchable.disabled);
                scene.add(glow);
                scene.placeCentered(glow, cardCxArr[i], panelCy, fpW + 16f, fpH + 16f);

                glow.addAction(Actions.forever(
                    Actions.sequence(
                        Actions.alpha(0.2f, 1.5f),
                        Actions.alpha(0.6f, 1.5f)
                    )
                ));

                glowActors[i] = glow;
            }

            // Panel als Karte
            Image panelCard = new Image(panelTex);
            panelCard.setTouchable(Touchable.disabled);
            scene.add(panelCard);
            scene.placeCentered(panelCard, cardCxArr[i], panelCy, fpW, fpH);

            // Name ueber dem Panel
            Label nameLabel = kit.whiteLabel(players[i].name, TEXT_COLOR, 1.5f);
            nameLabel.setAlignment(Align.center);
            float nameWidth = fpW - 12f;
            float textWidth = nameLabel.getPrefWidth();
            if (textWidth > nameWidth) {
                nameLabel.setFontScale(Math.max(0.8f, 1.5f * nameWidth / textWidth));
            }
            nameLabel.setEllipsis(true);
            nameLabel.setTouchable(Touchable.disabled);
            scene.add(nameLabel);
            scene.placeCentered(nameLabel, cardCxArr[i], panelCy - fpH / 2f + 38f, nameWidth, 30f);

            // Charakterbild (full body)
            GameCharacter character = players[i].character();
            Texture charTex = kit.texture(character.imagePath());

            float extraLift = 20f;
            float sizeReduce = 0f;
            String path = character.imagePath().toLowerCase();
            if (path.contains("alcoholic") || path.contains("hacker") || path.contains("esoteric")) {
                extraLift = 10f;
                sizeReduce = 20f;
            }

            Image avatar = new Image(charTex);
            avatar.setScaling(Scaling.fit);
            avatar.setTouchable(Touchable.disabled);
            scene.add(avatar);

            float avatarH = fpH + 60f - sizeReduce;
            float avatarW = fpW + 60f - sizeReduce;

            float avatarBottom = panelCy + fpH / 2f + 10f;
            float avatarCy = avatarBottom - avatarH / 2f + 30f - extraLift;

            scene.placeCentered(avatar, cardCxArr[i], avatarCy, avatarW, avatarH);

            avatarActors[i] = avatar;
        }

        // VS zwischen den Panels
        float vsW = 90f;
        float vsH = vsW * DesignKit.aspect(vsTex);

        Image vs = new Image(vsTex);
        vs.setTouchable(Touchable.disabled);
        scene.add(vs);
        scene.placeCentered(vs, FRAME_W / 2f, panelCy + fpH / 2f - vsH / 2f - 20f, vsW, vsH);

        // Quit-Button
        if (onQuit != null) {
            float finaleQuitW = 260f;
            float finaleQuitH = finaleQuitW * DesignKit.aspect(greenTex) * 1.2f;

            Table quit = kit.whiteImageButton("Quit", greenTex, 1.5f, onQuit);
            scene.add(quit);
            scene.placeCentered(quit, FRAME_W / 2f, FRAME_H - 65f, finaleQuitW, finaleQuitH);
        }
    }

    public SceneView getScene() {
        return scene;
    }

    public Image[] getAvatarActors() {
        return avatarActors;
    }

    public Image[] getGlowActors() {
        return glowActors;
    }
}
