package com.extracreditstudios.thelastsemester.screens.character;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.HomeScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.screens.uicore.SceneView;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.model.Ability;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.Effect;

public class AttacksScreen extends BaseScreen {

    private static final float LIST_LEFT = 16f;
    private static final float LIST_TOP = 128f;
    private static final float LIST_WIDTH = 368f;
    private static final float LIST_HEIGHT = 566f;

    private static final float NOTE_WIDTH = 330f;
    private static final Color STATS_COLOR = new Color(0.16f, 0.36f, 0.27f, 1f); // Tafelgrün

    private final DesignKit kit = new DesignKit();

    public AttacksScreen(TheLastSemesterGame game) {
        super(game);
    }

    @Override
    protected void buildUi() {
        SceneView scene = new SceneView(400, 800, kit.texture("finaldesign_data/tafel.png"));

        Label title = kit.whiteLabel("Attacks:", Color.WHITE, 1.6f);
        scene.add(title);
        scene.placeCentered(title, 200, 96, 250, 45);

        ScrollPane pane = new ScrollPane(buildList());
        pane.setScrollingDisabled(true, false);
        pane.setOverscroll(false, true);
        pane.setFadeScrollBars(true);
        scene.add(pane);
        scene.placeTopLeft(pane, LIST_LEFT, LIST_TOP, LIST_WIDTH, LIST_HEIGHT);

        stage.addActor(scene);
        scene.toBack();
        stage.addActor(createOverlay());
        stage.setScrollFocus(pane);
    }

    private Table buildList() {
        Table list = new Table();
        list.top();

        list.add(chalk("Everyone starts with the Basic Attack.\nPick more in the shop between fights.", 0.8f))
            .width(NOTE_WIDTH).padTop(4).padBottom(22).row();

        list.add(note(GameContent.basicAttack())).width(NOTE_WIDTH).padBottom(18).row();

        list.add(chalk("From the shop:", 1.1f)).width(NOTE_WIDTH).padTop(4).padBottom(18).row();

        for (Ability perk : GameContent.perkPool()) {
            list.add(note(perk)).width(NOTE_WIDTH).padBottom(18).row();
        }
        return list;
    }

    private Label chalk(String text, float scale) {
        Label label = kit.whiteLabel(text, Color.WHITE, scale);
        label.setWrap(true);
        label.setAlignment(Align.center);
        return label;
    }

    private Table note(Ability ability) {
        Table note = PinnedNote.create(kit, NOTE_WIDTH);
        PinnedNote.addText(note, kit.label(ability.name(), DesignKit.TEXT_DARK, 1.1f), 0);
        PinnedNote.addText(note, kit.whiteLabel(stats(ability), STATS_COLOR, 0.8f), 2);
        PinnedNote.addText(note, kit.label(ability.description(), DesignKit.TEXT_DARK, 0.8f), 6);

        for (Effect effect : GameContent.effectsOf(ability)) {
            String text = "Effect: " + effect.name() + ", " + EffectText.value(effect);
            PinnedNote.addText(note, kit.whiteLabel(text, STATS_COLOR, 0.75f), 4);
        }
        return note;
    }

    private static String stats(Ability ability) {
        return "Damage " + ability.baseDamage() + "  ·  Energy " + ability.energyCost() + "  ·  Speed " + ability.speed();
    }

    private Table createOverlay() {
        Texture arrowTexture = kit.texture(DesignKit.BACK_ARROW);
        float arrowHeight = 56 * DesignKit.aspect(arrowTexture);

        Table overlay = new Table();
        overlay.setFillParent(true);
        overlay.top().left();
        overlay.add(kit.imageOnly(arrowTexture, this::onBack))
            .width(56)
            .height(arrowHeight)
            .padLeft(20)
            .padTop(Math.max(0f, 96 - arrowHeight / 2f));
        return overlay;
    }

    @Override
    protected void onBack() {
        game.goTo(new HomeScreen(game));
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
