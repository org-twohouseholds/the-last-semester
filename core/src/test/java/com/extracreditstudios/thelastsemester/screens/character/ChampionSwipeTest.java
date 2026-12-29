package com.extracreditstudios.thelastsemester.screens.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.badlogic.gdx.Input.Buttons;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChampionSwipeTest {

    private final List<String> moves = new ArrayList<>();
    private final InputListener swipe = ChampionSelector.swipeListener(
        () -> moves.add("previous"), () -> moves.add("next"));
    private final InputEvent event = new InputEvent();

    private void drag(float dx, float dy) {
        assertTrue(swipe.touchDown(event, 100, 200, 0, Buttons.LEFT));
        swipe.touchDragged(event, 100 + dx, 200 + dy, 0);
        swipe.touchUp(event, 100 + dx, 200 + dy, 0, Buttons.LEFT);
    }

    @Test
    void swipeLeftGoesToNextAndSwipeRightToPreviousOncePerRelease() {
        drag(-160, 20);
        drag(80, -10);
        assertEquals(List.of("next", "previous"), moves);
    }

    @Test
    void tapsShortDragsAndVerticalOrDiagonalGesturesDoNotSelect() {
        drag(0, 0);
        drag(-39, 0);
        drag(50, -100);
        drag(-80, 80);
        assertTrue(moves.isEmpty());
    }

    @Test
    void secondaryTouchesAndMouseButtonsDoNotChangeTheSwipeOrigin() {
        assertTrue(swipe.touchDown(event, 100, 200, 0, Buttons.LEFT));
        assertFalse(swipe.touchDown(event, 0, 200, 1, Buttons.LEFT));
        assertFalse(swipe.touchDown(event, 0, 200, 0, Buttons.RIGHT));
        swipe.touchUp(event, 60, 200, 0, Buttons.LEFT);
        assertEquals(List.of("next"), moves);
    }

    @Test
    void cancelledTouchDoesNotSelect() {
        assertTrue(swipe.touchDown(event, 100, 200, 0, Buttons.LEFT));
        event.setStageX(Integer.MIN_VALUE);
        event.setStageY(Integer.MIN_VALUE);
        swipe.touchUp(event, -200, 200, 0, Buttons.LEFT);
        assertTrue(moves.isEmpty());
    }
}
