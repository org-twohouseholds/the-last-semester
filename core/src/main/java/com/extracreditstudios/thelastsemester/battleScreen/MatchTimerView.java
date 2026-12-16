package com.extracreditstudios.thelastsemester.battleScreen;

// Shows the remaining time of the whole match as a progress bar at the top.

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Table;

public class MatchTimerView {

    private static final float HEIGHT = 25f;
    private static final float PAD_TOP = 25f;
    private static final float PAD_SIDE = 5f;

    private static final Color BG_COLOR = new Color(0.20f, 0.20f, 0.20f, 0.85f);
    private static final String FILL_COLOR = "F5A623";

    private final ProgressBar bar;

    public MatchTimerView(Stage stage, UiDrawableFactory drawables, float duration) {

        ProgressBar.ProgressBarStyle style = new ProgressBar.ProgressBarStyle();
        style.background = drawables.solid(BG_COLOR, HEIGHT);
        style.knob = null;
        style.knobBefore = drawables.solid(Color.valueOf(FILL_COLOR), HEIGHT);

        bar = new ProgressBar(0, duration, 0.01f, false, style);
        bar.setValue(duration);
        bar.setAnimateDuration(0f);

        Table table = new Table();
        table.setFillParent(true);
        table.top().padTop(PAD_TOP);
        table.add(bar)
            .growX()
            .height(HEIGHT)
            .padLeft(PAD_SIDE)
            .padRight(PAD_SIDE);

        stage.addActor(table);
    }

    // Sets the bar to the remaining time in seconds
    public void update(float timeLeft) {
        bar.setValue(timeLeft);
    }
}

