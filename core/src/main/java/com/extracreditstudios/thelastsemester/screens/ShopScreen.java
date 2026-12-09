package com.extracreditstudios.thelastsemester.screens;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;

import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.battleScreen.Attack;
import com.extracreditstudios.thelastsemester.battleScreen.BattleScreen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ShopScreen extends BaseScreen {

    private Texture backgroundTexture;
    private Texture buttonTexture;

    private final String[] players;
    private Attack selectedPerk = null;
    private TextButton selectedButton = null;

    private Label timerLabel;
    private Label title;
    private Table cpTable;
    private Table buttonTable;

    private float timeLeft = 15f;
    private boolean selectionMade = false;

    // UI positions as a share of the screen height (0 = bottom, 1 = top).
    // They match the shop background: chalkboard, small CP sign, pinboard.
    private static final float TITLE_Y = 0.91f;
    private static final float TIMER_Y = 0.845f;
    private static final float CP_Y = 0.72f;
    private static final float BUTTONS_Y = 0.47f;

    // Available perks
    private static final Attack[] ALL_PERKS = {
        new Attack("Coffee Rush", 60, 30),
        new Attack("All-Nighter", 75, 70),
        new Attack("Copy & Paste", 50, 15),
        new Attack("Group Project", 45, 10),
        new Attack("Deadline Panic", 60, 40),
        new Attack("Office Hours", 80, 80),
        new Attack("Mensa Special", 70, 50),
        new Attack("Plagiarism", 65, 50)
    };

    private final List<Attack> offers = new ArrayList<>();

    public ShopScreen(TheLastSemesterGame game, String[] players) {
        super(game);
        this.players = players;

        // randomly selects two perks
        offers.addAll(Arrays.asList(ALL_PERKS));
        Collections.shuffle(offers);


        //removes any you already have
        for(int i=0; i<2&&i<offers.size();){
            if (game.doYouHaveThisAttack(offers.get(i))){
                offers.remove(i);
            } else {
                i++;
            }
        }

        while (offers.size() > 2) {
            offers.remove(offers.size() - 1);
        }
    }

    @Override
    protected void buildUi() {

        // background is drawn in code, see ShopBackground
        backgroundTexture = ShopBackground.create();

        Image background = new Image(backgroundTexture);
        background.setFillParent(true);
        stage.addActor(background);
        background.toBack();

        buttonTexture = new Texture(
            Gdx.files.internal("finaldesign_data/button_yellow.png")
        );

        // title
        Label.LabelStyle titleStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        // white "chalk" text on the chalkboard
        titleStyle.fontColor = Color.WHITE;

        title = new Label("Choose Your Attack", titleStyle);
        title.setFontScale(1.9f); // fits on the chalkboard
        title.pack();
        stage.addActor(title);

        // countdown timer
        Label.LabelStyle timerStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        // light red, so it is readable on the dark chalkboard
        timerStyle.fontColor = new Color(1f, 0.45f, 0.45f, 1f);

        timerLabel = new Label("15", timerStyle);
        timerLabel.setFontScale(2.6f);
        timerLabel.pack();
        // keeps the number centred when it goes from "10" to "9"
        timerLabel.setAlignment(Align.center);
        stage.addActor(timerLabel);

        // CP display
        Label.LabelStyle cpStyle =
            new Label.LabelStyle(skin.get(Label.LabelStyle.class));

        cpStyle.fontColor = Color.WHITE;

        Label cpLabel = new Label("CP: " + game.getCP(), cpStyle);
        cpLabel.setFontScale(1.8f);

        // the CP sign is part of the background image now, no extra box needed
        cpTable = new Table();
        cpTable.add(cpLabel).expand().center();
        cpTable.setSize(160, 50);
        stage.addActor(cpTable);

        // Button style
        TextButton.TextButtonStyle buttonStyle =
            new TextButton.TextButtonStyle(skin.get(TextButton.TextButtonStyle.class));

        TextureRegionDrawable yellowButton =
            new TextureRegionDrawable(new TextureRegion(buttonTexture));

        buttonStyle.up = yellowButton;
        buttonStyle.down = yellowButton;
        buttonStyle.over = yellowButton;

        buttonStyle.fontColor = Color.BLACK;
        buttonStyle.downFontColor = Color.BLACK;
        buttonStyle.overFontColor = Color.BLACK;

        // Create perk buttons
        buttonTable = new Table();

        for (Attack perk : offers) {

            String text =
                perk.name
                    + "\nDamage: " + perk.damage
                    + "     Energy: " + perk.energyCost;

            TextButton perkButton = new TextButton(text, buttonStyle);

            perkButton.getLabel().setFontScale(1.1f);

            perkButton.addListener(new ChangeListener() {

                @Override
                public void changed(ChangeEvent event, Actor actor) {

                    if (selectionMade) {
                        return;
                    }

                    // reset previous selection
                    if (selectedButton != null) {
                        selectedButton.setColor(
                            1f, 1f, 1f, 1f
                        );
                    }
                    // save new selection
                    selectedPerk = perk;
                    selectedButton = perkButton;

                    // highlight selected button
                    selectedButton.setColor(
                        0.55f, 0.55f, 0.55f, 1f
                    );
                }
            });

            buttonTable.add(perkButton)
                .width(230)
                .height(85)
                .padBottom(30)
                .row();
        }

        buttonTable.pack();
        stage.addActor(buttonTable);

        layoutUi();
    }

    // the screen height is only known after resize, so positions are set here
    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        layoutUi();
    }

    // places title, timer, CP and the offers on the matching parts of the background
    private void layoutUi() {
        if (title == null) {
            return;
        }

        float w = stage.getViewport().getWorldWidth();
        float h = stage.getViewport().getWorldHeight();

        title.setPosition((w - title.getWidth()) / 2, h * TITLE_Y - title.getHeight() / 2);
        timerLabel.setPosition((w - timerLabel.getWidth()) / 2, h * TIMER_Y - timerLabel.getHeight() / 2);
        cpTable.setPosition((w - cpTable.getWidth()) / 2, h * CP_Y - cpTable.getHeight() / 2);
        buttonTable.setPosition((w - buttonTable.getWidth()) / 2, h * BUTTONS_Y - buttonTable.getHeight() / 2);
    }

    // countdown and screen transition
    @Override
    public void render(float delta) {

        super.render(delta);

        if (selectionMade) {
            return;
        }

        timeLeft -= delta;

        if (timeLeft <= 0) {
            timeLeft = 0;

            // Select first perk if none was chosen
            if (selectedPerk == null) {
                selectedPerk = offers.get(0);
            }

            selectionMade = true;
            game.addAttack(selectedPerk);

            game.goTo(
                new BattleScreen(game, players));
        }

        if (timerLabel != null) {
            timerLabel.setText((int) Math.ceil(timeLeft));
        }
    }

    @Override
    public void dispose() {

        super.dispose();

        if (backgroundTexture != null) {
            backgroundTexture.dispose();
        }

        if (buttonTexture != null) {
            buttonTexture.dispose();
        }
    }
}
