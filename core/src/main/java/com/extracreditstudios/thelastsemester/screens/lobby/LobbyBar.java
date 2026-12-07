package com.extracreditstudios.thelastsemester.screens.lobby;

import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;


public class LobbyBar extends Table {

    private static final float WIDTH = 372f;

    // MVP: Leiste etwas höher, sie klebt sonst am unteren Rand (bei 8 Spielern bleibt es wie vorher)
    private static final float MVP_LIFT = 30f;

    private final Label joinedLabel;
    private final Label timerLabel;

    public LobbyBar(DesignKit kit, Runnable onQuit) {
        Texture barTexture = kit.texture(DesignKit.BANNER_Y);
        Texture buttonTexture = kit.texture(DesignKit.BUTTON_GREEN);

        float barH = WIDTH * DesignKit.aspect(barTexture) * 1.1f;

        Table quitButton = kit.whiteImageButton("Quit", buttonTexture, 1.2f, onQuit);

        joinedLabel = kit.label("", "small");
        joinedLabel.setTouchable(Touchable.disabled);

        timerLabel = kit.label("", "small");
        timerLabel.setTouchable(Touchable.disabled);


        Table bar = new Table();
        bar.setBackground(new TextureRegionDrawable(new TextureRegion(barTexture)));

        bar.add(quitButton).width(112).height(barH * 0.65f).padLeft(11).padBottom(4);
        bar.add(joinedLabel).expandX().padRight(11);
        bar.add(timerLabel).width(89).padRight(15);

        // unten am Bildschirmrand
        setFillParent(true);
        bottom();
        // add(bar).width(WIDTH).height(barH).padBottom(Math.max(24f, 88f - barH));
        float lift = LobbyClassroom.MVP_TWO_PLAYERS ? MVP_LIFT : 0f;
        add(bar).width(WIDTH).height(barH).padBottom(Math.max(24f, 88f - barH) + lift);
    }

    public void setJoined(int joined, int total) {
        joinedLabel.setText(joined + " / " + total + " Joined");
    }

    public void setSeconds(int seconds) {
        timerLabel.setText(seconds + "s");
    }

    public void clearSeconds() {
        timerLabel.setText("");
    }
}
