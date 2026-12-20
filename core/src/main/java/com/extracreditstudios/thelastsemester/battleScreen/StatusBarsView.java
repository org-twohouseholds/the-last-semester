package com.extracreditstudios.thelastsemester.battleScreen;

// displays and updates health and energy bars of both fighters

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Vector2;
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

    // the number next to a bar that shows how much was gained (e.g. +12)
    private static final float GAIN_WIDTH = 44f;
    private static final float GAIN_PAD = 6f;
    private static final float GAIN_HOLD = 0.6f;
    private static final float GAIN_FADE = 0.6f;

    // needed to place the enemy numbers from the right edge of the screen
    private final Stage stage;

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

    // numbers next to the bars that show the gained amount (free on the stage, not in the table)
    private final Label playerHpGain;
    private final Label playerEnergyGain;
    private final Label enemyHpGain;
    private final Label enemyEnergyGain;

    // values of the previous update (-1 = no update yet), to find out what changed
    private int lastPlayerHp = -1;
    private int lastPlayerEnergy = -1;
    private int lastEnemyHp = -1;
    private int lastEnemyEnergy = -1;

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
        this.stage = stage;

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

        // creates the gain numbers (invisible until a bar fills up)
        playerHpGain = createGainLabel(labelStyle, Align.left);
        playerEnergyGain = createGainLabel(labelStyle, Align.left);
        enemyHpGain = createGainLabel(labelStyle, Align.right);
        enemyEnergyGain = createGainLabel(labelStyle, Align.right);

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
        playerTable.add(new Stack(playerHpBar, playerHpFlash, playerHpText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_HP).row();
        playerTable.add(new Stack(playerEnergyBar, playerEnergyFlash, playerEnergyText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).left().padTop(GAP_ENERGY);

        // arranges the enemies label and status bars
        Table enemyTable = new Table();
        enemyTable.add(enemyLabel).width(BAR_WIDTH).right().row();
        enemyTable.add(new Stack(enemyHpBar, enemyHpFlash, enemyHpText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).right().padTop(GAP_HP).row();
        enemyTable.add(new Stack(enemyEnergyBar, enemyEnergyFlash, enemyEnergyText))
            .width(BAR_WIDTH).height(BAR_HEIGHT).right().padTop(GAP_ENERGY);

        // positions both status bar groups at the top of the screen
        table = new Table();
        table.setFillParent(true);
        table.top().padTop(PAD_TOP);
        table.add(playerTable).expandX().left().padLeft(PAD_SIDE);
        table.add(enemyTable).expandX().right().padRight(PAD_SIDE);

        stage.addActor(table);

        // the gain numbers lie on top of everything and do not change the table layout
        stage.addActor(playerHpGain);
        stage.addActor(playerEnergyGain);
        stage.addActor(enemyHpGain);
        stage.addActor(enemyEnergyGain);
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

    // creates an invisible label for the gained amount next to a bar
    private Label createGainLabel(Label.LabelStyle style, int alignment) {
        Label gain = new Label("", style);
        gain.setAlignment(alignment);
        gain.setFontScale(BAR_TEXT_SCALE);
        gain.setSize(GAIN_WIDTH, BAR_HEIGHT);
        gain.setColor(1f, 1f, 1f, 0f);
        gain.setTouchable(Touchable.disabled);
        return gain;
    }

    // lets a flash layer light up in the given colour and fade out again
    private void flash(Image flash, Color color) {
        flash.clearActions();
        flash.setColor(color.r, color.g, color.b, FLASH_ALPHA);
        flash.addAction(Actions.fadeOut(FLASH_TIME));
    }

    // shows the gained amount beside the bar (player: right of it, enemy: left of it), then fades it out
    private void showGain(Label gain, ProgressBar bar, boolean playerSide, int amount, Color color) {
        Vector2 barPos = bar.localToStageCoordinates(new Vector2(0f, 0f));
        // player: right of the bar; enemy: left of the bar, calculated from the right screen edge
        float x = playerSide
            ? PAD_SIDE + BAR_WIDTH + GAIN_PAD
            : stage.getWidth() - PAD_SIDE - BAR_WIDTH - GAIN_PAD - GAIN_WIDTH;
        gain.setPosition(x, barPos.y);
        gain.toFront();
        gain.clearActions();
        gain.setText("+" + amount);
        gain.setColor(color.r, color.g, color.b, 1f);
        gain.addAction(Actions.sequence(
            Actions.delay(GAIN_HOLD),
            Actions.fadeOut(GAIN_FADE)
        ));
    }

    // flashes the bar and shows the gained amount if the value went up (not on the first update)
    private void showIfGained(Image flash, Label gain, ProgressBar bar, boolean playerSide,
                              int before, int now, Color upColor) {
        if (before < 0 || now <= before) {
            return;
        }
        flash(flash, upColor);
        showGain(gain, bar, playerSide, now - before, upColor);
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

        // a bar flashes and shows the gained amount when its value went up since the last update
        showIfGained(playerHpFlash, playerHpGain, playerHpBar, true,
            lastPlayerHp, self.currentHP(), FLASH_HP_UP);
        showIfGained(playerEnergyFlash, playerEnergyGain, playerEnergyBar, true,
            lastPlayerEnergy, self.currentEnergy(), FLASH_ENERGY_UP);
        showIfGained(enemyHpFlash, enemyHpGain, enemyHpBar, false,
            lastEnemyHp, opp.currentHP(), FLASH_HP_UP);
        showIfGained(enemyEnergyFlash, enemyEnergyGain, enemyEnergyBar, false,
            lastEnemyEnergy, opp.currentEnergy(), FLASH_ENERGY_UP);
        lastPlayerHp = self.currentHP();
        lastPlayerEnergy = self.currentEnergy();
        lastEnemyHp = opp.currentHP();
        lastEnemyEnergy = opp.currentEnergy();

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
