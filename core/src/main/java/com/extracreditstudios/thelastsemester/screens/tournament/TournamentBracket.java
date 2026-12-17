package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;

import java.util.ArrayList;

import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyPlayer;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;

public class TournamentBracket {

    private static final String FOLDER = "finaldesign_data/";

    private static final String BG_FILE = FOLDER + "n_bracket_bg.png";
    private static final String PANEL_FILE = FOLDER + "panel_bracket.png";
    private static final String HAT_FILE = FOLDER + "n_hat_bracket.png";
    private static final String CARD_FILE = FOLDER + "plate_bg_bracket.png";
    private static final String CARD_YOU_FILE = FOLDER + "plate_you_bracket.png";
    private static final String CARD_ELIM_FILE = FOLDER + "plate_elim_bracket.png";
    private static final String NOD_FILE = FOLDER + "nod_bracket.png";

    // Round-2-Assets
    private static final String ROUND2_MAN_FILE = FOLDER + "char_bracket.png";
    private static final String ROUND2_BUBBLE_FILE = FOLDER + "bubble_bracket.png";

    // Finale-Assets
    private static final String FINALE_BG_FILE = FOLDER + "n_final_bracket_bg.png";
    private static final String FINALE_PANEL_FILE = FOLDER + "final_bracket_panel.png";
    private static final String FINALE_VS_FILE = FOLDER + "vs_final.png";
    private static final String FINALE_TITLE_FILE = FOLDER + "finale_round_title.png";

    private static final Color LINE_COLOR =
        new Color(90f / 255f, 100f / 255f, 62f / 255f, 1f);

    private static final Color TEXT_COLOR =
        new Color(67f / 255f, 75f / 255f, 46f / 255f, 1f);

    private static final Color GOLD_LINE =
        new Color(0xC8 / 255f, 0xA8 / 255f, 0x50 / 255f, 1f);

    private static final float LINE_W = 4f;

    private static final float FRAME_W = 430f;
    private static final float FRAME_H = 932f;

    private static final float PANEL_W = 420f;

    private static final float HAT_W = 90f;
    private static final float HAT_H = 90f * 152f / 210f;

    private static final float NOD_SIZE = 18f;

    private static final float CARD_W = 240f;
    private static final float CARD_AVATAR_SIZE = 56f;

    // Esoteric
    private static final float ESOTERIC_AVATAR_SIZE = 66f;
    private static final float ESOTERIC_OFFSET_X = 14f;
    private static final float ESOTERIC_OFFSET_Y = 0f;
    private static final float ESOTERIC_CROP_FACTOR = 0.30f;

    private static final float STUB = 32f;
    private static final float PAIR_GAP = 40f;

    private static final float QUIT_W = 180f;

    // Round 2: Mann und Bubble werden dynamisch positioniert
    private static final float ROUND2_MAN_W = 300f;
    private static final float ROUND2_MAN_H = 360f;
    private static final float ROUND2_BUBBLE_W = 230f;
    private static final float ROUND2_BUBBLE_H = 170f;

    private SceneView scene;

    private float finalX;
    private float finalY;

    private int myPairIndex = -1;

    private final ArrayList<Image> goldLines = new ArrayList<>();
    private final ArrayList<float[]> pendingNodes = new ArrayList<>();

    private DesignKit storedKit;
    private Table[] cardActors;
    private Image[] avatarActors;
    private Image[] glowActors;
    private int playerCount;

    public TournamentBracket(
        DesignKit kit,
        LobbyPlayer[] lobbyPlayers,
        Runnable onQuit
    ) {
        this(kit, lobbyPlayers, null, onQuit);
    }

    public TournamentBracket(
        DesignKit kit,
        String[] playerNames
    ) {
        this(kit, null, playerNames, null);
    }

    public TournamentBracket(
        DesignKit kit,
        String[] playerNames,
        Runnable onQuit
    ) {
        this(kit, null, playerNames, onQuit);
    }

    private TournamentBracket(
        DesignKit kit,
        LobbyPlayer[] lobbyPlayers,
        String[] playerNames,
        Runnable onQuit
    ) {

        boolean testMode = (lobbyPlayers == null);

        LobbyPlayer[] players;

        if (!testMode) {
            players = lobbyPlayers;
        } else {
            int charCount = GameCharacter.ALL.size();

            players = new LobbyPlayer[playerNames.length];

            for (int i = 0; i < playerNames.length; i++) {
                int charId = (i % charCount) + 1;

                players[i] = new LobbyPlayer(
                    playerNames[i],
                    (i == 0),
                    charId
                );
            }
        }

        int count = players.length >= 8
            ? 8
            : players.length >= 4 ? 4 : 2;

        count = Math.min(count, players.length);

        // Eigenen Spieler finden
        int myIndex;

        if (testMode) {
            myIndex = 0;
            myPairIndex = 0;
        } else {
            myIndex = -1;

            for (int i = 0; i < count; i++) {
                if (players[i].isMe) {
                    myIndex = i;
                    myPairIndex = i / 2;
                    break;
                }
            }
        }

        storedKit = kit;
        playerCount = count;

        // Finale: komplett anderes Layout
        if (count == 2) {
            buildFinale(kit, players, myIndex, onQuit);
            return;
        }

        Texture bgTex = kit.texture(BG_FILE);
        Texture panelTex = kit.texture(PANEL_FILE);
        Texture hatTex = kit.texture(HAT_FILE);
        Texture cardTex = kit.texture(CARD_FILE);
        Texture cardYouTex = kit.texture(CARD_YOU_FILE);
        Texture nodTex = kit.texture(NOD_FILE);

        Texture greenTex = kit.texture(DesignKit.BUTTON_GREEN);

        Texture lineTex = kit.solidTexture(LINE_COLOR);
        Texture goldLineTex = kit.solidTexture(GOLD_LINE);

        scene = new SceneView(FRAME_W, FRAME_H, bgTex);
        cardActors = new Table[count];
        avatarActors = new Image[count];
        glowActors = new Image[count];

        float cardH =
            CARD_W * cardTex.getHeight() / cardTex.getWidth();

        // 1. Quit-Button
        float quitH = QUIT_W * DesignKit.aspect(greenTex);
        float quitCy = FRAME_H - 50f;

        // 2. Panel
        float panelAspect =
            (float) panelTex.getHeight() / panelTex.getWidth();

        float panelH = PANEL_W * panelAspect;

        float panelEndTarget = quitCy + quitH / 2f + 30f;
        float panelY = 20f;

        float neededH = panelEndTarget - panelY;

        if (neededH > panelH) {
            panelH = neededH;
        }

        float panelX = (FRAME_W - PANEL_W) / 2f;

        Image panel = new Image(panelTex);
        panel.setTouchable(Touchable.disabled);

        scene.add(panel);

        scene.placeTopLeft(
            panel,
            panelX,
            panelY,
            PANEL_W,
            panelH
        );

        // 3. Positionen der Spielerpaare
        boolean round2 = (count == 4);

        // Round 2: Baum weiter nach oben
        float top = round2
            ? panelY + 10f
            : panelY + 30f;

        float bottom = round2
            ? quitCy - quitH / 2f - 400f
            : quitCy - quitH / 2f - 30f;

        int pairs = count / 2;

        // Round 2: Paare enger zusammen
        float pairGap = round2 ? -55f : PAIR_GAP;

        float totalGaps = (pairs - 1) * pairGap;
        float usable = bottom - top - totalGaps;

        float pairH = usable / pairs;
        float offset = cardH / 2f + 1f;

        // Karten links ausrichten
        float cardLeft = panelX + 26f;
        float cardCx = cardLeft + CARD_W / 2f;

        float[] cx = new float[count];
        float[] cy = new float[count];

        for (int k = 0; k < pairs; k++) {

            float pairTop = top + k * (pairH + pairGap);
            float center = pairTop + pairH / 2f;

            cx[2 * k] = cardCx;
            cx[2 * k + 1] = cardCx;

            cy[2 * k] = center - offset;
            cy[2 * k + 1] = center + offset;
        }

        // 4. Linien und Nodes
        drawBracketLines(
            kit,
            lineTex,
            goldLineTex,
            nodTex,
            cx,
            cy
        );

        flushNodes(kit, nodTex);

        // Gold-Linien pulsieren lassen
        for (Image gl : goldLines) {
            gl.addAction(Actions.forever(
                Actions.sequence(
                    Actions.alpha(0.3f, 1.2f),
                    Actions.alpha(1f, 1.2f)
                )
            ));
        }

        // 5. Karten mit Charakterbildern
        for (int i = 0; i < count; i++) {

            boolean isYou = (i == myIndex);

            Texture tex = isYou ? cardYouTex : cardTex;

            // Glow hinter eigener Karte
            if (isYou) {

                Image glow = new Image(cardYouTex);
                glow.setColor(1f, 0.95f, 0.7f, 0.6f);
                glow.setTouchable(Touchable.disabled);

                scene.add(glow);

                scene.placeCentered(
                    glow,
                    cx[i],
                    cy[i],
                    CARD_W + 14f,
                    cardH + 14f
                );

                glow.addAction(Actions.forever(
                    Actions.sequence(
                        Actions.alpha(0.2f, 1.5f),
                        Actions.alpha(0.6f, 1.5f)
                    )
                ));

                glowActors[i] = glow;
            }

            // Spielerkarte
            Table card = new Table();

            card.setBackground(
                new TextureRegionDrawable(new TextureRegion(tex))
            );

            card.setTouchable(Touchable.disabled);

            Label nameLabel = kit.whiteLabel(
                players[i].name,
                TEXT_COLOR,
                1.3f
            );

            nameLabel.setAlignment(Align.left);
            nameLabel.setEllipsis(true);

            float maxTextWidth =
                CARD_W - CARD_AVATAR_SIZE - 30f;

            float textWidth = nameLabel.getPrefWidth();

            if (textWidth > maxTextWidth) {
                nameLabel.setFontScale(
                    Math.max(
                        1.3f * maxTextWidth / textWidth,
                        0.8f
                    )
                );
            }

            card.add(nameLabel)
                .expandX()
                .fillX()
                .padLeft(CARD_AVATAR_SIZE + 8f)
                .padRight(8f);

            scene.add(card);

            scene.placeCentered(
                card,
                cx[i],
                cy[i],
                CARD_W,
                cardH
            );

            cardActors[i] = card;

            // Charakterbild
            GameCharacter character = players[i].character();

            Texture charTex = kit.texture(character.imagePath());

            boolean isEsoteric = character.imagePath()
                .toLowerCase()
                .contains("esoteric");

            float cropFactor = isEsoteric
                ? ESOTERIC_CROP_FACTOR
                : character.cropFactor;

            float avatarSize = isEsoteric
                ? ESOTERIC_AVATAR_SIZE
                : CARD_AVATAR_SIZE;

            TextureRegionDrawable cropped = DesignKit.cropFigure(
                character.imagePath(),
                charTex,
                cropFactor
            );

            Image avatar = new Image(cropped);

            avatar.setScaling(Scaling.fit);
            avatar.setTouchable(Touchable.disabled);

            scene.add(avatar);

            float avatarX = cx[i] - CARD_W / 2f
                + 6f + CARD_AVATAR_SIZE / 2f;

            float avatarY = cy[i];

            if (isEsoteric) {
                avatarX -= ESOTERIC_OFFSET_X;
                avatarY += ESOTERIC_OFFSET_Y;
            }

            scene.placeCentered(
                avatar,
                avatarX,
                avatarY,
                avatarSize,
                avatarSize
            );

            avatarActors[i] = avatar;
        }

        // 6. Round 2: Mann und Sprechblase
        if (round2) {
            float panelBottom = panelY + panelH;
            addRound2Character(kit, panelBottom, quitCy);
        }

        // 7. Hut am Ende des Baums
        Image hat = new Image(hatTex);
        hat.setTouchable(Touchable.disabled);

        scene.add(hat);

        float hatX = finalX - 6f;

        scene.placeCentered(
            hat,
            hatX,
            finalY,
            HAT_W,
            HAT_H
        );

        // 8. Button (Next im 8er, Quit sonst)
        if (onQuit != null) {

            boolean isRound1 = (count == 8);

            String buttonLabel = isRound1 ? "Next" : "Quit";

            Runnable buttonAction;

            if (isRound1) {
                // Test: Zweiter jedes Paares verliert
                int[] losers = new int[count / 2];

                for (int i = 0; i < losers.length; i++) {
                    losers[i] = i * 2 + 1;
                }

                buttonAction = () -> eliminatePlayers(losers, onQuit);
            } else {
                buttonAction = onQuit;
            }

            float btnW = 340f;
            float btnH = btnW * DesignKit.aspect(greenTex) * 1.5f;

            Table btn = kit.whiteImageButton(
                buttonLabel,
                greenTex,
                1.8f,
                buttonAction
            );

            scene.add(btn);

            scene.placeCentered(
                btn,
                FRAME_W / 2f,
                quitCy,
                btnW,
                btnH
            );
        }
    }

    private void buildFinale(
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

        cardActors = new Table[2];
        avatarActors = new Image[2];
        glowActors = new Image[2];

        // Titel "FINALE ROUND"
        float titleW = 300f;
        float titleH = titleW * DesignKit.aspect(titleTex);

        Image title = new Image(titleTex);
        title.setTouchable(Touchable.disabled);
        scene.add(title);

        scene.placeCentered(
            title,
            FRAME_W / 2f,
            110f,
            titleW,
            titleH
        );

        // Großer Hut unter dem Titel
        float bigHatW = 130f;
        float bigHatH = bigHatW * 152f / 210f;

        Image hat = new Image(hatTex);
        hat.setTouchable(Touchable.disabled);
        scene.add(hat);

        scene.placeCentered(
            hat,
            FRAME_W / 2f,
            195f,
            bigHatW,
            bigHatH
        );

        // Zwei Panel-Karten nebeneinander (final_bracket_panel)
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

                scene.placeCentered(
                    glow,
                    cardCxArr[i],
                    panelCy,
                    fpW + 16f,
                    fpH + 16f
                );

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

            scene.placeCentered(
                panelCard,
                cardCxArr[i],
                panelCy,
                fpW,
                fpH
            );

            // Name über dem Panel
            Label nameLabel = kit.whiteLabel(
                players[i].name,
                TEXT_COLOR,
                1.5f
            );

            nameLabel.setAlignment(Align.center);
            nameLabel.setTouchable(Touchable.disabled);
            scene.add(nameLabel);

            scene.placeCentered(
                nameLabel,
                cardCxArr[i],
                panelCy - fpH / 2f + 38f,
                fpW - 12f,
                30f
            );

            // Charakterbild (full body, ganzes Panel füllen)
            GameCharacter character = players[i].character();
            Texture charTex = kit.texture(character.imagePath());

            Image avatar = new Image(charTex);
            avatar.setScaling(Scaling.fit);
            avatar.setTouchable(Touchable.disabled);
            scene.add(avatar);

            float avatarH = fpH + 60f;
            float avatarW = fpW + 60f;

            // Unten bündig: alle Avatare am gleichen Fußpunkt, unter den Namen
            float avatarBottom = panelCy + fpH / 2f + 10f;
            float avatarCy = avatarBottom - avatarH / 2f + 30f;

            scene.placeCentered(
                avatar,
                cardCxArr[i],
                avatarCy,
                avatarW,
                avatarH
            );

            avatarActors[i] = avatar;
        }

        // VS zwischen den Panels
        float vsW = 90f;
        float vsH = vsW * DesignKit.aspect(vsTex);

        Image vs = new Image(vsTex);
        vs.setTouchable(Touchable.disabled);
        scene.add(vs);

        scene.placeCentered(
            vs,
            FRAME_W / 2f,
            panelCy + fpH / 2f - vsH / 2f - 20f,
            vsW,
            vsH
        );

        // Quit-Button
        if (onQuit != null) {

            float finaleQuitW = 260f;
            float finaleQuitH = finaleQuitW * DesignKit.aspect(greenTex) * 1.2f;

            Table quit = kit.whiteImageButton(
                "Quit",
                greenTex,
                1.5f,
                onQuit
            );

            scene.add(quit);

            scene.placeCentered(
                quit,
                FRAME_W / 2f,
                FRAME_H - 65f,
                finaleQuitW,
                finaleQuitH
            );
        }

        finalX = FRAME_W / 2f;
        finalY = 170f;
    }

    private void addRound2Character(
        DesignKit kit,
        float panelBottom,
        float quitCy
    ) {

        Texture manTex = kit.texture(ROUND2_MAN_FILE);
        Texture bubbleTex = kit.texture(ROUND2_BUBBLE_FILE);

        // Mann: fest positioniert
        float manCy = 730f;
        float manCx = 120f;

        Image man = new Image(manTex);
        man.setScaling(Scaling.fit);
        man.setTouchable(Touchable.disabled);

        scene.add(man);

        scene.placeCentered(
            man,
            manCx,
            manCy,
            ROUND2_MAN_W,
            ROUND2_MAN_H
        );

        // Sprechblase: rechts oben vom Mann
        float bubbleCx = manCx + 140f;
        float bubbleCy = 545f;

        Image bubble = new Image(bubbleTex);
        bubble.setScaling(Scaling.stretch);
        bubble.setTouchable(Touchable.disabled);

        scene.add(bubble);

        scene.placeCentered(
            bubble,
            bubbleCx,
            bubbleCy,
            ROUND2_BUBBLE_W,
            ROUND2_BUBBLE_H
        );

        // Text in der Sprechblase
        Label bubbleText = kit.whiteLabel(
            "Semifinals... only the best remain!",
            TEXT_COLOR,
            1.1f
        );

        bubbleText.setAlignment(Align.center);
        bubbleText.setWrap(true);

        scene.add(bubbleText);

        scene.placeCentered(
            bubbleText,
            bubbleCx,
            bubbleCy - 12f,
            240f,
            110f
        );
    }

    private void drawBracketLines(
        DesignKit kit,
        Texture lineTex,
        Texture goldLineTex,
        Texture nodTex,
        float[] cx,
        float[] cy
    ) {

        if (cx.length < 2) return;

        int numPairs = cx.length / 2;

        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];
        boolean[] midIsMyPath = new boolean[numPairs];

        for (int i = 0; i < numPairs; i++) {

            boolean isMyPair = (i == myPairIndex);

            Texture tex = isMyPair ? goldLineTex : lineTex;

            float topCy = cy[i * 2];
            float botCy = cy[i * 2 + 1];

            float topRightX = cx[i * 2] + CARD_W / 2f;
            float botRightX = cx[i * 2 + 1] + CARD_W / 2f;

            float endX = Math.max(topRightX, botRightX) + STUB;
            float mY = (topCy + botCy) / 2f;

            addHLine(
                tex,
                topRightX,
                topCy,
                endX - topRightX,
                isMyPair
            );

            addHLine(
                tex,
                botRightX,
                botCy,
                endX - botRightX,
                isMyPair
            );

            addVLine(
                tex,
                endX,
                topCy,
                botCy,
                isMyPair
            );

            addHLine(tex, endX, mY, STUB, isMyPair);

            addNode(kit, nodTex, endX, mY);

            midX[i] = endX + STUB;
            midY[i] = mY;
            midIsMyPath[i] = isMyPair;
        }

        if (midX.length >= 2) {

            connectPoints(
                kit,
                lineTex,
                goldLineTex,
                nodTex,
                midX,
                midY,
                midIsMyPath
            );

        } else {

            finalX = midX[0];
            finalY = midY[0];
        }
    }

    private void connectPoints(
        DesignKit kit,
        Texture lineTex,
        Texture goldLineTex,
        Texture nodTex,
        float[] px,
        float[] py,
        boolean[] isMyPath
    ) {

        int numPairs = px.length / 2;

        float[] midX = new float[numPairs];
        float[] midY = new float[numPairs];
        boolean[] midIsMyPath = new boolean[numPairs];

        for (int i = 0; i < numPairs; i++) {

            Texture tex = lineTex;

            float topX = px[i * 2];
            float topY = py[i * 2];

            float botX = px[i * 2 + 1];
            float botY = py[i * 2 + 1];

            float endX = Math.max(topX, botX);
            float mY = (topY + botY) / 2f;

            if (topX < endX) {
                addHLine(
                    tex,
                    topX,
                    topY,
                    endX - topX,
                    false
                );
            }

            if (botX < endX) {
                addHLine(
                    tex,
                    botX,
                    botY,
                    endX - botX,
                    false
                );
            }

            addVLine(
                tex,
                endX,
                topY,
                botY,
                false
            );

            if (numPairs >= 2) {

                addNode(kit, nodTex, endX, mY);

                addHLine(
                    tex,
                    endX,
                    mY,
                    STUB,
                    false
                );

                midX[i] = endX + STUB;

            } else {

                midX[i] = endX;
            }

            midY[i] = mY;
            midIsMyPath[i] = false;
        }

        if (midX.length >= 2) {

            connectPoints(
                kit,
                lineTex,
                goldLineTex,
                nodTex,
                midX,
                midY,
                midIsMyPath
            );

        } else {

            finalX = midX[0];
            finalY = midY[0];
        }
    }

    private void addHLine(
        Texture tex,
        float x,
        float cy,
        float length
    ) {
        addHLine(tex, x, cy, length, false);
    }

    private void addHLine(
        Texture tex,
        float x,
        float cy,
        float length,
        boolean isGold
    ) {

        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);

        scene.add(line);

        scene.placeTopLeft(
            line,
            x,
            cy - LINE_W / 2f,
            length,
            LINE_W
        );

        if (isGold) {
            goldLines.add(line);
        }
    }

    private void addVLine(
        Texture tex,
        float cx,
        float topY,
        float botY
    ) {
        addVLine(tex, cx, topY, botY, false);
    }

    private void addVLine(
        Texture tex,
        float cx,
        float topY,
        float botY,
        boolean isGold
    ) {

        Image line = new Image(tex);
        line.setTouchable(Touchable.disabled);

        scene.add(line);

        scene.placeTopLeft(
            line,
            cx - LINE_W / 2f,
            topY,
            LINE_W,
            botY - topY
        );

        if (isGold) {
            goldLines.add(line);
        }
    }

    private void addNode(
        DesignKit kit,
        Texture nodTex,
        float cx,
        float cy
    ) {
        pendingNodes.add(new float[]{cx, cy});
    }

    /** Nodes ganz am Ende hinzufügen, damit sie über den Linien liegen. */
    private void flushNodes(DesignKit kit, Texture nodTex) {

        for (float[] pos : pendingNodes) {

            Image nod = new Image(nodTex);
            nod.setTouchable(Touchable.disabled);

            scene.add(nod);

            scene.placeCentered(
                nod,
                pos[0],
                pos[1],
                NOD_SIZE,
                NOD_SIZE
            );
        }

        pendingNodes.clear();
    }

    /**
     * Graut eliminierte Spieler aus (Karte wird plate_elim, Avatar wird grau).
     * Nach der Animation wird onDone aufgerufen.
     *
     * @param eliminated Indizes der eliminierten Spieler
     * @param onDone     Callback nach Abschluss der Animation
     */
    public void eliminatePlayers(int[] eliminated, Runnable onDone) {

        Texture elimTex = storedKit.texture(CARD_ELIM_FILE);

        float duration = 0.8f;

        for (int idx : eliminated) {

            if (idx < 0 || idx >= playerCount) continue;

            // Glow entfernen
            if (glowActors[idx] != null) {
                glowActors[idx].clearActions();
                glowActors[idx].addAction(
                    Actions.alpha(0f, duration / 2f)
                );
            }

            // Karte zu Elim-Texture wechseln + abdunkeln
            if (cardActors[idx] != null) {

                cardActors[idx].setBackground(
                    new TextureRegionDrawable(
                        new TextureRegion(elimTex)
                    )
                );

                cardActors[idx].addAction(
                    Actions.color(
                        new Color(0.6f, 0.6f, 0.6f, 0.7f),
                        duration
                    )
                );
            }

            // Avatar abdunkeln
            if (avatarActors[idx] != null) {

                avatarActors[idx].addAction(
                    Actions.color(
                        new Color(0.4f, 0.4f, 0.4f, 0.5f),
                        duration
                    )
                );
            }
        }

        // Gold-Linien-Puls stoppen
        for (Image gl : goldLines) {
            gl.clearActions();
            gl.addAction(Actions.alpha(0.3f, duration));
        }

        // Nach Animation + kurzer Pause den Callback auslösen
        if (onDone != null && cardActors.length > 0
            && cardActors[0] != null) {

            // Beliebigen Actor für den Delay nutzen
            cardActors[0].addAction(Actions.sequence(
                Actions.delay(duration + 0.6f),
                Actions.run(onDone)
            ));
        }
    }

    public SceneView getScene() {
        return scene;
    }
}
