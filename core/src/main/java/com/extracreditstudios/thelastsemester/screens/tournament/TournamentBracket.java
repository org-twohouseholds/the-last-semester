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

import com.extracreditstudios.thelastsemester.screens.Session;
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

    private static final String ROUND2_MAN_FILE = FOLDER + "char_bracket.png";
    private static final String ROUND2_BUBBLE_FILE = FOLDER + "bubble_bracket.png";

    // Für Runde 1: Fade in der Matches
    public Table[] getCardActors() { return cardActors; }
    public Image[] getAvatarActors() { return avatarActors; }
    public Image[] getGlowActors() { return glowActors; }

    private static final Color LINE_COLOR =
        new Color(90f / 255f, 100f / 255f, 62f / 255f, 1f);

    private static final Color TEXT_COLOR =
        new Color(67f / 255f, 75f / 255f, 46f / 255f, 1f);

    private static final Color HIGHLIGHT_COLOR = Color.valueOf("1244D4");

    private static final float FRAME_W = 430f;
    private static final float FRAME_H = 932f;

    private static final float PANEL_W = 420f;
    private static final float HAT_W = 90f;
    private static final float HAT_H = 90f * 152f / 210f;
    private static final float CARD_W = 240f;
    private static final float CARD_AVATAR_SIZE = 56f;
    private static final float PAIR_GAP = 40f;
    private static final float QUIT_W = 180f;

    private static final float ESOTERIC_AVATAR_SIZE = 66f;
    private static final float ESOTERIC_OFFSET_X = 14f;
    private static final float ESOTERIC_OFFSET_Y = 0f;
    private static final float ESOTERIC_CROP_FACTOR = 0.30f;

    private static final float ROUND2_MAN_W = 300f;
    private static final float ROUND2_MAN_H = 360f;
    private static final float ROUND2_BUBBLE_W = 230f;
    private static final float ROUND2_BUBBLE_H = 170f;

    private SceneView scene;
    private int myPairIndex = -1;

    private ArrayList<Image> highlightedLines = new ArrayList<>();

    private DesignKit storedKit;
    private Table[] cardActors;
    private Image[] avatarActors;
    private Image[] glowActors;
    private int playerCount;

    // --- Konstruktoren ---

    public TournamentBracket(DesignKit kit, LobbyPlayer[] lobbyPlayers, Runnable onQuit) {
        this(kit, lobbyPlayers, null, onQuit);
    }

    public TournamentBracket(DesignKit kit, String[] playerNames) {
        this(kit, null, playerNames, null);
    }

    public TournamentBracket(DesignKit kit, String[] playerNames, Runnable onQuit) {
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
                String me = Session.getUsername();
                boolean isMe = (me != null && me.equals(playerNames[i]));
                players[i] = new LobbyPlayer(playerNames[i], isMe, charId);
            }
        }

        int count = players.length >= 8
            ? 8
            : players.length >= 4 ? 4 : 2;
        count = Math.min(count, players.length);

        // Eigenen Spieler finden
        int myIndex = -1;
        for (int i = 0; i < count; i++) {
            if (players[i].isMe) {
                myIndex = i;
                myPairIndex = i / 2;
                break;
            }
        }

        storedKit = kit;
        playerCount = count;

        // Finale: eigene Klasse
        if (count == 2) {
            FinaleBracket finale = new FinaleBracket(kit, players, myIndex, onQuit);
            scene = finale.getScene();
            avatarActors = finale.getAvatarActors();
            glowActors = finale.getGlowActors();
            cardActors = new Table[0];
            return;
        }

        buildBracket(kit, players, count, myIndex, onQuit);
    }

    // --- 8er / 4er Bracket ---

    private void buildBracket(
        DesignKit kit,
        LobbyPlayer[] players,
        int count,
        int myIndex,
        Runnable onQuit
    ) {
        Texture bgTex = kit.texture(BG_FILE);
        Texture panelTex = kit.texture(PANEL_FILE);
        Texture hatTex = kit.texture(HAT_FILE);
        Texture cardTex = kit.texture(CARD_FILE);
        Texture cardYouTex = kit.texture(CARD_YOU_FILE);
        Texture nodTex = kit.texture(NOD_FILE);
        Texture greenTex = kit.texture(DesignKit.BUTTON_GREEN);
        Texture lineTex = kit.solidTexture(LINE_COLOR);
        Texture highlightTex = kit.solidTexture(HIGHLIGHT_COLOR);

        scene = new SceneView(FRAME_W, FRAME_H, bgTex);
        cardActors = new Table[count];
        avatarActors = new Image[count];
        glowActors = new Image[count];

        float cardH = CARD_W * cardTex.getHeight() / cardTex.getWidth();

        // Quit-Button Position
        float quitH = QUIT_W * DesignKit.aspect(greenTex);
        float quitCy = FRAME_H - 50f;

        // Panel
        float panelAspect = (float) panelTex.getHeight() / panelTex.getWidth();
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
        scene.placeTopLeft(panel, panelX, panelY, PANEL_W, panelH);

        // Positionen der Spielerpaare
        boolean round2 = (count == 4);
        float top = round2 ? panelY + 10f : panelY + 30f;
        float bottom = round2 ? quitCy - quitH / 2f - 400f : quitCy - quitH / 2f - 30f;
        int pairs = count / 2;
        float pairGap = round2 ? -55f : PAIR_GAP;
        float totalGaps = (pairs - 1) * pairGap;
        float usable = bottom - top - totalGaps;
        float pairH = usable / pairs;
        float offset = cardH / 2f + 1f;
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

        // Linien und Nodes (delegiert)
        BracketLineDrawer lineDrawer = new BracketLineDrawer(scene);
        lineDrawer.draw(kit, lineTex, highlightTex, nodTex, cx, cy, myPairIndex);
        highlightedLines = lineDrawer.getHighlightedLines();
        float finalX = lineDrawer.getFinalX();
        float finalY = lineDrawer.getFinalY();

        // Eigene Paarung auch während des Pulsierens deutlich hervorheben
        for (Image line : highlightedLines) {
            line.addAction(Actions.forever(
                Actions.sequence(
                    Actions.alpha(0.85f, 1.2f),
                    Actions.alpha(1f, 1.2f)
                )
            ));
        }

        // Karten mit Charakterbildern
        for (int i = 0; i < count; i++) {
            boolean isYou = (i == myIndex);
            Texture tex = isYou ? cardYouTex : cardTex;

            // Glow hinter eigener Karte
            if (isYou) {
                Image glow = new Image(cardYouTex);
                glow.setColor(1f, 0.95f, 0.7f, 0.6f);
                glow.setTouchable(Touchable.disabled);
                scene.add(glow);
                scene.placeCentered(glow, cx[i], cy[i], CARD_W + 14f, cardH + 14f);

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
            card.setBackground(new TextureRegionDrawable(new TextureRegion(tex)));
            card.setTouchable(Touchable.disabled);

            Label nameLabel = kit.whiteLabel(players[i].name, TEXT_COLOR, 1.3f);
            nameLabel.setAlignment(Align.left);
            nameLabel.setEllipsis(true);

            float maxTextWidth = CARD_W - CARD_AVATAR_SIZE - 30f;
            float textWidth = nameLabel.getPrefWidth();
            if (textWidth > maxTextWidth) {
                nameLabel.setFontScale(Math.max(1.3f * maxTextWidth / textWidth, 0.8f));
            }

            card.add(nameLabel).expandX().fillX().padLeft(CARD_AVATAR_SIZE + 8f).padRight(8f);
            scene.add(card);
            scene.placeCentered(card, cx[i], cy[i], CARD_W, cardH);
            cardActors[i] = card;

            // Charakterbild
            GameCharacter character = players[i].character();
            Texture charTex = kit.texture(character.imagePath());

            boolean isEsoteric = character.imagePath().toLowerCase().contains("esoteric")
                || character.imagePath().toLowerCase().contains("forever");
            float avatarSize = isEsoteric ? ESOTERIC_AVATAR_SIZE : CARD_AVATAR_SIZE;

            TextureRegionDrawable cropped = DesignKit.cropFigure(
                character.imagePath(),
                charTex,
                isEsoteric ? ESOTERIC_CROP_FACTOR : character.cropFactor
            );

            Image avatar = new Image(cropped);
            avatar.setScaling(Scaling.fit);
            avatar.setTouchable(Touchable.disabled);
            scene.add(avatar);

            float avatarX = cx[i] - CARD_W / 2f + 6f + CARD_AVATAR_SIZE / 2f;
            float avatarY = cy[i];
            if (isEsoteric) {
                avatarX -= ESOTERIC_OFFSET_X;
                avatarY += ESOTERIC_OFFSET_Y;
            }

            scene.placeCentered(avatar, avatarX, avatarY, avatarSize, avatarSize);
            avatarActors[i] = avatar;
        }

        // Round 2: Mann und Sprechblase
        if (round2) {
            addRound2Character(kit);
        }

        // Hut am Ende des Baums
        Image hat = new Image(hatTex);
        hat.setTouchable(Touchable.disabled);
        scene.add(hat);
        scene.placeCentered(hat, finalX - 6f, finalY, HAT_W, HAT_H);

        // Button
        if (onQuit != null) {
            boolean isRound1 = (count == 8);
            String buttonLabel = isRound1 ? "Next" : "Quit";

            Runnable buttonAction;
            if (isRound1) {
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
            Table btn = kit.whiteImageButton(buttonLabel, greenTex, 1.8f, buttonAction);
            scene.add(btn);
            scene.placeCentered(btn, FRAME_W / 2f, quitCy, btnW, btnH);
        }
    }

    // --- Round 2: Mann und Sprechblase ---

    private void addRound2Character(DesignKit kit) {
        Texture manTex = kit.texture(ROUND2_MAN_FILE);
        Texture bubbleTex = kit.texture(ROUND2_BUBBLE_FILE);

        float manCy = 730f;
        float manCx = 120f;

        Image man = new Image(manTex);
        man.setScaling(Scaling.fit);
        man.setTouchable(Touchable.disabled);
        scene.add(man);
        scene.placeCentered(man, manCx, manCy, ROUND2_MAN_W, ROUND2_MAN_H);

        float bubbleCx = manCx + 140f;
        float bubbleCy = 545f;

        Image bubble = new Image(bubbleTex);
        bubble.setScaling(Scaling.stretch);
        bubble.setTouchable(Touchable.disabled);
        scene.add(bubble);
        scene.placeCentered(bubble, bubbleCx, bubbleCy, ROUND2_BUBBLE_W, ROUND2_BUBBLE_H);

        Label bubbleText = kit.whiteLabel(
            "Semifinals... only the best remain!", TEXT_COLOR, 1.1f
        );
        bubbleText.setAlignment(Align.center);
        bubbleText.setWrap(true);
        scene.add(bubbleText);
        scene.placeCentered(bubbleText, bubbleCx, bubbleCy - 12f, 240f, 110f);
    }

    // --- Eliminate ---

    public void eliminatePlayers(int[] eliminated, Runnable onDone) {
        Texture elimTex = storedKit.texture(CARD_ELIM_FILE);
        float duration = 0.8f;

        for (int idx : eliminated) {
            if (idx < 0 || idx >= playerCount) continue;

            if (glowActors != null && idx < glowActors.length && glowActors[idx] != null) {
                glowActors[idx].clearActions();
                glowActors[idx].addAction(Actions.alpha(0f, duration / 2f));
            }

            if (cardActors != null && idx < cardActors.length && cardActors[idx] != null) {
                cardActors[idx].setBackground(
                    new TextureRegionDrawable(new TextureRegion(elimTex))
                );
                cardActors[idx].addAction(
                    Actions.color(new Color(0.6f, 0.6f, 0.6f, 0.7f), duration)
                );
            }

            if (avatarActors != null && idx < avatarActors.length && avatarActors[idx] != null) {
                avatarActors[idx].addAction(
                    Actions.color(new Color(0.4f, 0.4f, 0.4f, 0.5f), duration)
                );
            }
        }

        for (Image line : highlightedLines) {
            line.clearActions();
            line.addAction(Actions.alpha(0.3f, duration));
        }

        if (onDone != null && cardActors != null && cardActors.length > 0 && cardActors[0] != null) {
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
