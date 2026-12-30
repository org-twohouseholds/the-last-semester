package com.extracreditstudios.thelastsemester.screens.character;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.badlogic.gdx.scenes.scene2d.ui.Image;
import org.junit.jupiter.api.Test;

class ChampionSelectorTest {

    private final Image image = new Image();
    private final ChampionSelector.ChampionView view = new ChampionSelector.ChampionView(image);

    @Test
    void changingCharactersKeepsPortraitsCenteredAndRestoresDefaultSize() {
        view.setSize(220f, 680f);
        assertPortrait("The Sweet Grandma", 0.70f);
        assertPortrait("The Sleeping Pill", 0.80f);
        assertPortrait("The Hacker", 1f);
    }

    private void assertPortrait(String name, float scale) {
        float aspect = 1500f / 2500f;
        view.setCharacter(GameCharacter.byName(name), aspect);
        view.validate();

        assertEquals(view.getHeight() * scale, image.getHeight(), 0.001f);
        assertEquals(image.getHeight() * aspect, image.getWidth(), 0.001f);
        assertEquals(view.getWidth() / 2f, image.getX() + image.getWidth() / 2f, 0.001f);
        assertEquals(view.getHeight() / 2f, image.getY() + image.getHeight() / 2f, 0.001f);
    }
}
