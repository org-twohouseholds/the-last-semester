package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi.TournamentResult;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

/** No grade, knockout or countdown while the tournament outcome is unknown. */
public final class ResultUnavailableScreen extends BaseScreen {
    private final DesignKit kit = new DesignKit();
    private final TournamentResult reason;
    private final LobbyApi.TournamentEndListener onResult;
    private final TournamentRetry retry = new TournamentRetry();
    private Label status;
    private Actor retryButton;
    private boolean checking;
    private boolean leaving;

    public ResultUnavailableScreen(TheLastSemesterGame game, TournamentResult reason, LobbyApi.TournamentEndListener onResult) {
        super(game);
        this.reason = reason;
        this.onResult = onResult;
    }

    @Override
    protected void buildUi() {
        float w = stage.getWidth();
        float h = stage.getHeight();
        stage.addActor(new ExamPaper(kit, w, h, ExamPaper.lineFor(w, h)));
        root.toFront();
        boolean expired = reason == TournamentResult.EXPIRED;
        String message = expired ? "The lobby has closed.\nResult unavailable." : "Could not verify the result.";
        status = ExamPaper.onLine(kit, message, 1.1f, Align.center, ExamPaper.INK);
        status.setWrap(true);
        root.add(status).width(w * 0.78f).padBottom(30).row();
        if (!expired) {
            retryButton = kit.imageButton("Retry", kit.texture(DesignKit.BUTTON_YELLOW), DesignKit.TEXT_DARK, 1.3f,
                () -> checkResult(false));
            root.add(retryButton).size(BUTTON_WIDTH, BUTTON_HEIGHT).padBottom(14).row();
            if (reason == TournamentResult.UNREACHABLE) scheduleRetry();
        }
        root.add(kit.imageButton("Main Menu", kit.texture(DesignKit.BUTTON_PLATE), Color.BLACK, 1.3f,
            this::onBack)).size(BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private void scheduleRetry() {
        if (!retry.canRetry(System.nanoTime())) {
            showRetry();
            return;
        }
        status.setText("Checking result...");
        retryButton.setVisible(false);
        stage.addAction(Actions.delay(1f, Actions.run(() -> checkResult(true))));
    }

    private void checkResult(boolean automatic) {
        if (checking || leaving || game.getScreen() != this) return;
        checking = true;
        status.setText("Checking result...");
        LobbyApi.getTournamentResult(snapshot -> {
            if (leaving || game.getScreen() != this) return;
            checking = false;
            switch (snapshot.result()) {
                case UNREACHABLE -> {
                    if (automatic) scheduleRetry();
                    else showRetry();
                }
                case UNVERIFIED -> showRetry();
                default -> {
                    leaving = true;
                    onResult.received(snapshot);
                }
            }
        });
    }

    private void showRetry() {
        retryButton.setVisible(true);
        status.setText("Could not verify the result.");
    }

    @Override
    protected void onBack() {
        if (leaving) return;
        leaving = true;
        if (reason == TournamentResult.EXPIRED) game.goTo(new HomeScreen(game));
        else LobbyApi.quit(() -> {
            if (game.getScreen() == this) game.goTo(new HomeScreen(game));
        });
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
