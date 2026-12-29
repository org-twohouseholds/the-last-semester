package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;

import java.util.List;



public class ChampionSelector extends Table {


    public interface SelectionListener {
        void championSelected(GameCharacter character);
    }

    private static final float START_WIDTH = 280f;
    private static final float START_HEIGHT = 260f;
    private static final float MIN_SWIPE_DISTANCE = 40f; // 10 % der normalen Bühnenbreite
    private static final float ARROW_SIZE = 44f;
    private static final float ARROW_DISTANCE = 12f; // Abstand zwischen Pfeil und Charakter

    /** Pfeil beim Drücken etwas dunkler, damit man den Klick sieht. */
    private static final Color ARROW_PRESSED_TINT = new Color(0.7f, 0.7f, 0.7f, 1f);

    private final List<GameCharacter> characters;
    private final Texture[] textures;

    private final Image championImage = new Image();
    private final ChampionView championView = new ChampionView(championImage);

    private final Cell<Button> leftCell;
    private final Cell<Actor> championCell;
    private final Cell<Button> rightCell;

    private int selectedIndex = 0;
    private SelectionListener listener;

    /**Chat.
     * @param arrowTexture    ein Pfeil-Bild, der zweite Pfeil wird gespiegelt
     * @param arrowPointsLeft true, wenn der Pfeil im Bild nach links zeigt
     */
    public ChampionSelector(
        DesignKit kit,
        List<GameCharacter> characters,
        Texture arrowTexture,
        boolean arrowPointsLeft
    ) {
        this.characters = characters;

        textures = new Texture[characters.size()];
       // for (GameCharacter character : characters) { MVP
         //   textures[character.index] = kit.texture(character.imagePath());
        for (int i = 0; i < characters.size(); i++) {
            textures[i] = kit.texture(characters.get(i).imagePath());

        }

        championImage.setScaling(Scaling.fit); // ohne Verzerrung
        championImage.setTouchable(Touchable.disabled);

        Runnable previous = () -> select(selectedIndex - 1);
        Runnable next = () -> select(selectedIndex + 1);
        championView.setTouchable(Touchable.enabled);
        championView.addListener(swipeListener(previous, next));

        Button left = arrowButton(arrowTexture, !arrowPointsLeft, previous);
        Button right = arrowButton(arrowTexture, arrowPointsLeft, next);

        leftCell = add(left).size(ARROW_SIZE);
        championCell = add((Actor) championView)
            .size(START_WIDTH, START_HEIGHT)
            .padLeft(ARROW_DISTANCE)
            .padRight(ARROW_DISTANCE);
        rightCell = add(right).size(ARROW_SIZE);

        showSelected();
    }

    static InputListener swipeListener(Runnable previous, Runnable next) {
        return new InputListener() {
            private float startX;
            private float startY;

            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                if (pointer != 0 || button != Input.Buttons.LEFT) {
                    return false;
                }
                startX = x;
                startY = y;
                return true;
            }

            @Override
            public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                float dx = x - startX;
                if (event.isTouchFocusCancel() || Math.abs(dx) < MIN_SWIPE_DISTANCE
                    || Math.abs(dx) <= Math.abs(y - startY)) {
                    return;
                }
                if (dx < 0) {
                    next.run();
                } else {
                    previous.run();
                }
            }
        };
    }

    public void setSelectionListener(SelectionListener listener) {
        this.listener = listener;
    }

    public GameCharacter getSelected() {
        return characters.get(selectedIndex);
    }


    public void setChampionSize(float width, float height) {
        championCell.size(width, height);
        invalidateHierarchy();
    }


    public void setArrowTopPadding(float pad) {
        leftCell.top().padTop(pad);
        rightCell.top().padTop(pad);
        invalidateHierarchy();
    }

    public void select(int index) {
        int count = characters.size();

        selectedIndex = ((index % count) + count) % count; // -1 wird zum letzten Charakter
        showSelected();

        if (listener != null) {
            listener.championSelected(getSelected());
        }
    }

    private void showSelected() {
        Texture texture = textures[selectedIndex];

        championImage.setDrawable(new TextureRegionDrawable(texture));
        championView.setCharacter(getSelected(), texture.getWidth() / (float) texture.getHeight());
    }

    private Button arrowButton(Texture texture, boolean flip, Runnable action) {
        TextureRegion region = new TextureRegion(texture);

        if (flip) {
            region.flip(true, false);
        }

        TextureRegionDrawable up = new TextureRegionDrawable(region);
        Button button = new ImageButton(up, up.tint(ARROW_PRESSED_TINT));

        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });

        return button;
    }


    static class ChampionView extends WidgetGroup {

        private final Image image;
        private float aspect = 0.5f; // Breite / Höhe des Bildes
        private float portraitScale = 1f;

        ChampionView(Image image) {
            this.image = image;
            addActor(image);
        }

        void setCharacter(GameCharacter character, float aspect) {
            this.aspect = aspect;
            // Diese beiden Figuren sind auf den gleich großen Bildern breiter gezeichnet.
            portraitScale = switch (character.contentId()) {
                case GameContent.SWEET_GRANDMA -> 0.70f;
                case GameContent.SLEEPING_PILL -> 0.80f;
                default -> 1f;
            };
            invalidate();
        }

        @Override
        public void layout() {
            float h = getHeight() * portraitScale;
            float w = h * aspect;

            image.setBounds((getWidth() - w) / 2f, (getHeight() - h) / 2f, w, h);
        }
    }
}
