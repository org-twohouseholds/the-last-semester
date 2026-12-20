package com.extracreditstudios.thelastsemester.battleScreen;

// displays and updates health and energy bars of both fighters

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;

public class StatusBarsView {

    // dimensions and maximum value of the status bars
    private static final float BAR_WIDTH = 160f;
    private static final float BAR_HEIGHT = 25;
    private static final float BAR_MAX = 100f;

    // positioning and spacing of the status bars
    private static final float PAD_TOP = 200f;    // bigger = closer to character
    private static final float PAD_SIDE = 20f;
    private static final float GAP_HP = 10f;
    private static final float GAP_ENERGY = 10f;

    // colors used for backgrounds and status bars
    private static final Color BG_COLOR = new Color(0.20f, 0.20f, 0.20f, 0.85f);
    private static final String HP_COLOR = "55C878";
    private static final String ENERGY_COLOR = "489BEE";

    // stores the status bars of both fighters
    private final ProgressBar playerHpBar;
    private final ProgressBar playerEnergyBar;
    private final ProgressBar enemyHpBar;
    private final ProgressBar enemyEnergyBar;

    private final Label playerLabel;
    private final Label enemyLabel;

    private final Label playerHpText;
    private final Label enemyHpText;
    private final Label playerEnergyText;
    private final Label enemyEnergyText;
    private static final float BAR_TEXT_SCALE = 0.9f;

    private final Table table;

    private static final float LABEL_FONT_SCALE = 1.2f;

    // creates and positions status bars for both fighters
    public StatusBarsView(Stage stage, UiDrawableFactory drawables, BitmapFont font) {

        // creates the background, health and energy bar textures
        TextureRegionDrawable bg = drawables.solid(BG_COLOR, BAR_HEIGHT);
        TextureRegionDrawable hp = drawables.solid(Color.valueOf(HP_COLOR), BAR_HEIGHT);
        TextureRegionDrawable energy = drawables.solid(Color.valueOf(ENERGY_COLOR), BAR_HEIGHT);

        // creates the players bars, filled from left to right
        playerHpBar = createBar(bg, hp, false);
        playerEnergyBar = createBar(bg, energy, false);

        // creates the enemies bars, filled from right to left
        enemyHpBar = createBar(bg, hp, true);
        enemyEnergyBar = createBar(bg, energy, true);

        // creates labels for both fighters
        Label.LabelStyle labelStyle = new Label.LabelStyle(font, Color.WHITE);

        playerLabel = new Label("PLAYER", labelStyle);
        playerLabel.setAlignment(Align.left);
        playerLabel.setFontScale(LABEL_FONT_SCALE);

        enemyLabel = new Label("ENEMY", labelStyle);
        enemyLabel.setAlignment(Align.right);
        enemyLabel.setFontScale(LABEL_FONT_SCALE);

        playerHpText = new Label("100 / 100", labelStyle);
        playerHpText.setAlignment(Align.center);
        playerHpText.setFontScale(BAR_TEXT_SCALE);

        enemyHpText = new Label("100 / 100", labelStyle);
        enemyHpText.setAlignment(Align.center);
        enemyHpText.setFontScale(BAR_TEXT_SCALE);

        playerEnergyText = new Label("10 / 10", labelStyle);
        playerEnergyText.setAlignment(Align.center);
        playerEnergyText.setFontScale(BAR_TEXT_SCALE);

        enemyEnergyText = new Label("10 / 10", labelStyle);
        enemyEnergyText.setAlignment(Align.center);
        enemyEnergyText.setFontScale(BAR_TEXT_SCALE);

        // arranges the players label and status bars
        Table playerTable = new Table();
        playerTable.add(playerLabel).width(BAR_WIDTH).left().row();
        playerTable.add(new Stack(playerHpBar, playerHpText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_HP).row();
        playerTable.add(new Stack(playerEnergyBar, playerEnergyText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_ENERGY);

        // arranges the enemies label and status bars
        Table enemyTable = new Table();
        enemyTable.add(enemyLabel).width(BAR_WIDTH).right().row();
        enemyTable.add(new Stack(enemyHpBar, enemyHpText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).right().padTop(GAP_HP).row();
        enemyTable.add(new Stack(enemyEnergyBar, enemyEnergyText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).right().padTop(GAP_ENERGY);

        // positions both status bar groups at the top of the screen
        table = new Table();
        table.setFillParent(true);
        table.top().padTop(PAD_TOP);
        table.add(playerTable).expandX().left().padLeft(PAD_SIDE);
        table.add(enemyTable).expandX().right().padRight(PAD_SIDE);

        stage.addActor(table);
    }

    // creates a progress bar with the specified fill direction
    private ProgressBar createBar(
        TextureRegionDrawable background,
        TextureRegionDrawable fill,
        boolean reverse
    ) {

        ProgressBar.ProgressBarStyle style = new ProgressBar.ProgressBarStyle();
        style.background = background;
        style.knob = null;

        if (reverse) {
            // fills the bar from right to left
            style.knobBefore = null;
            style.knobAfter = fill;
        } else {
            // fills the bar from left to right
            style.knobBefore = fill;
            style.knobAfter = null;
        }

        ProgressBar bar = new ProgressBar(0, BAR_MAX, 1, false, style);
        bar.setValue(BAR_MAX);
        bar.setAnimateDuration(0.15f);
        return bar;
    }

    // Puts the bars at a common height, just above the head of the taller character
    public void layout(float worldHeight, float figuresTop) {
        float gap = worldHeight * 0.05f;
        table.pack();
        float blockHeight = table.getPrefHeight() - table.getPadTop();
        float padTop = worldHeight - figuresTop - gap - blockHeight;
        table.padTop(Math.max(padTop, worldHeight * 0.08f));
        table.invalidate();
    }

    // updates health and energy bars using the current battle data
    public void update(MatchDTO m) {
        CombatantDTO self = m.self();
        CombatantDTO opp = m.opponent();

        playerHpBar.setValue(percent(self.currentHP(), self.maxHP()));
        playerEnergyBar.setValue(percent(self.currentEnergy(), self.maxEnergy()));

        // The enemy bars fill from the right, so the value is inverted
        enemyHpBar.setValue(BAR_MAX - percent(opp.currentHP(), opp.maxHP()));
        enemyEnergyBar.setValue(BAR_MAX - percent(opp.currentEnergy(), opp.maxEnergy()));

        String playerHp = self.currentHP() + " / " + self.maxHP();
        if (!playerHp.contentEquals(playerHpText.getText())) playerHpText.setText(playerHp);
        String enemyHp = opp.currentHP() + " / " + opp.maxHP();
        if (!enemyHp.contentEquals(enemyHpText.getText())) enemyHpText.setText(enemyHp);

        String playerEnergy = self.currentEnergy() + " / " + self.maxEnergy();
        if (!playerEnergy.contentEquals(playerEnergyText.getText())) playerEnergyText.setText(playerEnergy);

        String enemyEnergy = opp.currentEnergy() + " / " + opp.maxEnergy();
        if (!enemyEnergy.contentEquals(enemyEnergyText.getText())) enemyEnergyText.setText(enemyEnergy);

        if (!self.name().contentEquals(playerLabel.getText())) playerLabel.setText(self.name());
        if (!opp.name().contentEquals(enemyLabel.getText())) enemyLabel.setText(opp.name());
    }

    private float percent(int current, int max) {
        return max <= 0 ? 0f : BAR_MAX * current / max;
    }
}

