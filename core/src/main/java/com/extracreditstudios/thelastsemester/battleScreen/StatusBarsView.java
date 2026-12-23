package com.extracreditstudios.thelastsemester.battleScreen;

// displays and updates health and energy bars of both fighters

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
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

    // colors of the short flash when a bar fills up
    private static final Color FLASH_HP_UP = new Color(0.3f, 1f, 0.3f, 1f);
    private static final Color FLASH_ENERGY_UP = new Color(0.4f, 0.8f, 1f, 1f);
    private static final float FLASH_ALPHA = 0.7f;
    private static final float FLASH_TIME = 0.5f;

    // the number inside the end of a bar that shows how much was gained (e.g. +12)
    private static final Color GAIN_BG = new Color(0f, 0f, 0f, 0.7f);
    private static final float GAIN_WIDTH = 38f;
    private static final float GAIN_HEIGHT = 19f;
    private static final float GAIN_PAD = 3f;
    private static final float GAIN_HOLD = 0.6f;
    private static final float GAIN_FADE = 0.6f;

    // stores the status bars of both fighters
    private final ProgressBar playerHpBar;
    private final ProgressBar playerEnergyBar;
    private final ProgressBar enemyHpBar;
    private final ProgressBar enemyEnergyBar;

    // transparent layers on top of the bars that flash when a bar fills up
    private final Image playerHpFlash;
    private final Image playerEnergyFlash;
    private final Image enemyHpFlash;
    private final Image enemyEnergyFlash;

    // numbers inside the bars that show the gained amount
    private final Label playerHpGain;
    private final Label playerEnergyGain;
    private final Label enemyHpGain;
    private final Label enemyEnergyGain;

    // values of the previous update (-1 = no update yet), to find out what changed
    private int lastPlayerHp = -1;
    private int lastPlayerEnergy = -1;
    private int lastEnemyHp = -1;
    private int lastEnemyEnergy = -1;

    // while true, the bars ignore the snapshot values and only change through showValues
    private boolean held = false;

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

        // creates the flash layers (invisible until a bar fills up)
        playerHpFlash = createFlash(drawables);
        playerEnergyFlash = createFlash(drawables);
        enemyHpFlash = createFlash(drawables);
        enemyEnergyFlash = createFlash(drawables);

        // creates labels for both fighters
        Label.LabelStyle labelStyle = new Label.LabelStyle(font, Color.WHITE);

        // creates the gain numbers (invisible until a bar fills up), with a dark background
        Label.LabelStyle gainStyle = new Label.LabelStyle(font, Color.WHITE);
        gainStyle.background = drawables.solid(GAIN_BG, GAIN_HEIGHT);
        playerHpGain = createGainLabel(gainStyle);
        playerEnergyGain = createGainLabel(gainStyle);
        enemyHpGain = createGainLabel(gainStyle);
        enemyEnergyGain = createGainLabel(gainStyle);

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

        // arranges the players label and status bars (gain number at the right end of the bar)
        Table playerTable = new Table();
        playerTable.add(playerLabel).width(BAR_WIDTH).left().row();
        playerTable.add(new Stack(playerHpBar, playerHpFlash, playerHpText,
                gainBox(playerHpGain, true)))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_HP).row();
        playerTable.add(new Stack(playerEnergyBar, playerEnergyFlash, playerEnergyText,
                gainBox(playerEnergyGain, true)))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_ENERGY);

        // arranges the enemies label and status bars (gain number at the left end of the bar)
        Table enemyTable = new Table();
        enemyTable.add(enemyLabel).width(BAR_WIDTH).right().row();
        enemyTable.add(new Stack(enemyHpBar, enemyHpFlash, enemyHpText,
                gainBox(enemyHpGain, false)))
            .width(BAR_WIDTH).height(BAR_HEIGHT).right().padTop(GAP_HP).row();
        enemyTable.add(new Stack(enemyEnergyBar, enemyEnergyFlash, enemyEnergyText,
                gainBox(enemyEnergyGain, false)))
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

    // creates a transparent white layer that lies on top of a bar
    private Image createFlash(UiDrawableFactory drawables) {
        Image flash = new Image(drawables.solid(Color.WHITE, BAR_HEIGHT));
        flash.setColor(1f, 1f, 1f, 0f);
        flash.setTouchable(Touchable.disabled);
        return flash;
    }

    // creates an invisible label for the gained amount
    private Label createGainLabel(Label.LabelStyle style) {
        Label gain = new Label("", style);
        gain.setAlignment(Align.center);
        gain.setFontScale(BAR_TEXT_SCALE);
        gain.setColor(1f, 1f, 1f, 0f);
        gain.setTouchable(Touchable.disabled);
        return gain;
    }

    // puts the gain number at one end of the bar: player = right end, enemy = left end
    private Table gainBox(Label gain, boolean playerSide) {
        Table box = new Table();
        box.setTouchable(Touchable.disabled);
        box.add(gain).width(GAIN_WIDTH).height(GAIN_HEIGHT);
        if (playerSide) {
            box.right().padRight(GAIN_PAD);
        } else {
            box.left().padLeft(GAIN_PAD);
        }
        return box;
    }

    // lets a flash layer light up in the given colour and fade out again
    private void flash(Image flash, Color color) {
        flash.clearActions();
        flash.setColor(color.r, color.g, color.b, FLASH_ALPHA);
        flash.addAction(Actions.fadeOut(FLASH_TIME));
    }

    // shows the gained amount inside the bar in the given colour, then fades it out
    private void showGain(Label gain, int amount, Color color) {
        gain.clearActions();
        gain.setText("+" + amount);
        gain.setColor(color.r, color.g, color.b, 1f);
        gain.addAction(Actions.sequence(
            Actions.delay(GAIN_HOLD),
            Actions.fadeOut(GAIN_FADE)
        ));
    }

    // flashes the bar and shows the gained amount if the value went up (not on the first update)
    private void showIfGained(Image flash, Label gain, int before, int now, Color upColor) {
        if (before < 0 || now <= before) {
            return;
        }
        flash(flash, upColor);
        showGain(gain, now - before, upColor);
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

    // true = the bars keep their values, the snapshot is ignored (e.g. while attacks are animated)
    public void hold(boolean held) {
        this.held = held;
    }

    // sets the health and energy of one fighter (used for the values after an attack)
    public void showValues(boolean playerSide, int hp, int maxHp, int energy, int maxEnergy) {
        if (playerSide) {
            showIfGained(playerHpFlash, playerHpGain, lastPlayerHp, hp, FLASH_HP_UP);
            showIfGained(playerEnergyFlash, playerEnergyGain, lastPlayerEnergy, energy, FLASH_ENERGY_UP);
            lastPlayerHp = hp;
            lastPlayerEnergy = energy;

            playerHpBar.setValue(percent(hp, maxHp));
            playerEnergyBar.setValue(percent(energy, maxEnergy));
            setText(playerHpText, hp + " / " + maxHp);
            setText(playerEnergyText, energy + " / " + maxEnergy);
        } else {
            showIfGained(enemyHpFlash, enemyHpGain, lastEnemyHp, hp, FLASH_HP_UP);
            showIfGained(enemyEnergyFlash, enemyEnergyGain, lastEnemyEnergy, energy, FLASH_ENERGY_UP);
            lastEnemyHp = hp;
            lastEnemyEnergy = energy;

            // The enemy bars fill from the right, so the value is inverted
            enemyHpBar.setValue(BAR_MAX - percent(hp, maxHp));
            enemyEnergyBar.setValue(BAR_MAX - percent(energy, maxEnergy));
            setText(enemyHpText, hp + " / " + maxHp);
            setText(enemyEnergyText, energy + " / " + maxEnergy);
        }
    }

    // changes the text of a label only if it is different
    private void setText(Label label, String text) {
        if (!text.contentEquals(label.getText())) {
            label.setText(text);
        }
    }

    // updates health and energy bars using the current battle data
    public void update(MatchDTO m) {
        CombatantDTO self = m.self();
        CombatantDTO opp = m.opponent();

        // while the bars are held, only the events change them
        if (!held) {
            showValues(true, self.currentHP(), self.maxHP(), self.currentEnergy(), self.maxEnergy());
            showValues(false, opp.currentHP(), opp.maxHP(), opp.currentEnergy(), opp.maxEnergy());
        }

        if (!self.name().contentEquals(playerLabel.getText())) playerLabel.setText(self.name());
        if (!opp.name().contentEquals(enemyLabel.getText())) enemyLabel.setText(opp.name());
    }

    private float percent(int current, int max) {
        return max <= 0 ? 0f : BAR_MAX * current / max;
    }
}
