package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.lobby.LobbyApi;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;

/** No grade, knockout or countdown while the tournament outcome is unknown. */
public final class ResultUnavailableScreen extends BaseScreen {
    private final DesignKit kit = new DesignKit();
    private final boolean expired;
    private final LobbyApi.TournamentEndListener onResult;
    private boolean checking;
    private boolean leaving;

    public ResultUnavailableScreen(TheLastSemesterGame game, boolean expired, LobbyApi.TournamentEndListener onResult) {
        super(game);
        this.expired = expired;
        this.onResult = onResult;
    }

    @Override
    protected void buildUi() {
        float w = stage.getWidth();
        float h = stage.getHeight();
        stage.addActor(new ExamPaper(kit, w, h, ExamPaper.lineFor(w, h)));
        root.toFront();
        String message = expired ? "The lobby has closed.\nResult unavailable." : "Could not verify the result.";
        Label status = ExamPaper.onLine(kit, message, 1.1f, Align.center, ExamPaper.INK);
        status.setWrap(true);
        root.add(status).width(w * 0.78f).padBottom(30).row();
        if (!expired) {
            root.add(kit.imageButton("Retry", kit.texture(DesignKit.BUTTON_YELLOW), DesignKit.TEXT_DARK, 1.3f,
                () -> {
                    if (checking || leaving) return;
                    checking = true;
                    status.setText("Checking result...");
                    LobbyApi.getTournamentResult(result -> {
                        if (leaving || game.getScreen() != this) return;
                        if (result == LobbyApi.TournamentResult.UNVERIFIED) {
                            checking = false;
                            status.setText(message);
                        } else {
                            leaving = true;
                            onResult.received(result);
                        }
                    });
                })).size(BUTTON_WIDTH, BUTTON_HEIGHT).padBottom(14).row();
        }
        root.add(kit.imageButton("Main Menu", kit.texture(DesignKit.BUTTON_PLATE), Color.BLACK, 1.3f,
            this::onBack)).size(BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    @Override
    protected void onBack() {
        if (leaving) return;
        leaving = true;
        if (expired) game.goTo(new HomeScreen(game));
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
