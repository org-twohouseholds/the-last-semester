package com.extracreditstudios.thelastsemester.battleScreen;

// creates and manages attack buttons on battle screen
// updates appearance based on battle state

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.model.MatchStatus;

import java.util.List;

public class AttackButtonsView {

    private static final float BUTTON_W = 165f;
    private static final float BUTTON_H = 85f;
    private static final float BUTTON_PAD = 6f;
    private static final float PAD_BOTTOM = 0f;
    // height of the area at the bottom that the buttons can use (up to two rows).
    // SceneView keeps the characters above it, so the buttons never cover their feet.
    static final float AREA_HEIGHT = PAD_BOTTOM + 2 * (BUTTON_H + 2 * BUTTON_PAD);
    //stores all attack buttons
    private final TextButton[] buttons;
    private final Table table;

    // shadow for the selected button and for unaffordable attacks
    private static final Color COLOR_NORMAL = Color.WHITE;
    private static final Color COLOR_SELECTED = new Color(0.75f, 0.75f, 0.75f, 1f);
    private static final Color COLOR_DISABLED = new Color(0.5f, 0.5f, 0.5f, 1f);

    // Creates the attack buttons using the available abilities.
    // The callback informs the BattleScreen when an attack is selected.
    public AttackButtonsView(
        Stage stage,
        Texture buttonTexture,
        BitmapFont font,
        List<AbilityDTO> abilities,
        OnAttackSelected callback
    ) {

        TextureRegionDrawable drawable =
            new TextureRegionDrawable(new TextureRegion(buttonTexture));

        TextButton.TextButtonStyle style = new TextButton.TextButtonStyle();
        style.up = drawable;
        style.down = drawable;
        style.checked = drawable;
        style.disabled = drawable;
        style.font = font;
        style.fontColor = Color.BLACK;
        style.disabledFontColor = Color.BLACK;

        Table table = new Table();
        table.setFillParent(true);
        // oben verankert: Platz für 2 Reihen bis zum unteren Rand, die erste Reihe bleibt immer stehen
        // anchored at the bottom: one row sits directly at the bottom, two rows on top of each other.
        // This also keeps the buttons in place when the screen size changes.
        table.bottom().padBottom(PAD_BOTTOM);

        buttons = new TextButton[abilities.size()];

        // creates a button for an attack using its name as label
        for (int i = 0; i < buttons.length; i++) {
            final int attackIndex = i;
            TextButton button = new TextButton(abilities.get(i).name(), style);

            // notifies the callback, but ignores clicks on disabled buttons
            button.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    if (buttons[attackIndex].isDisabled()) {
                        return;
                    }
                    callback.selected(attackIndex);
                }
            });

            buttons[i] = button;
            table.add(button).width(BUTTON_W).height(BUTTON_H).pad(BUTTON_PAD);

            //buttons are arranged in rows of two
            if (i % 2 == 1) {
                table.row();
            }
        }
        stage.addActor(table);
        this.table = table;
    }

    // updates attack button based on current battle state
    public void update(MatchDTO m, boolean turnExpired) {

        boolean finished = m.status() == MatchStatus.FINISHED;

        for (int i = 0; i < buttons.length && i < m.myAbilities().size(); i++) {
            AbilityDTO a = m.myAbilities().get(i);

            boolean selected = a.equals(m.mySubmittedAbility());
            boolean disabled = finished
                || turnExpired
                || m.mySubmittedAbility() != null
                || m.self().currentEnergy() < a.energyCost();

            buttons[i].setText(
                a.name() +
                    "\nDamage: " + a.baseDamage() +
                    " | Energy: " + a.energyCost() +
                    "\nSpeed: " + a.speed()
            );
            buttons[i].setDisabled(disabled);

            if (selected) {
                buttons[i].setColor(COLOR_SELECTED);
            } else if (disabled) {
                buttons[i].setColor(COLOR_DISABLED);
            } else {
                buttons[i].setColor(COLOR_NORMAL);
            }
        }
    }

    // number of buttons, one per ability
    public int size() {
        return buttons.length;
    }

    // takes the buttons off the screen, e.g. to build them again with a new perk
    public void remove() {
        table.remove();
    }
}
