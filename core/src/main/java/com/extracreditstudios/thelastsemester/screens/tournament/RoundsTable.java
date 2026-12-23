package com.extracreditstudios.thelastsemester.screens.tournament;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;


public class RoundsTable extends Table {

    // 8 Spieler im K.-o.-System = 3 Runden
    public static final String[] ROUND_NAMES = {"Quarterfinal", "Semifinal", "Final"};

    private static final String FOLDER = "finaldesign_data/";
    private static final String TABLE_H = FOLDER + "table_h.png";
    private static final String TABLE_V = FOLDER + "table_v.png";

    private static final float VALUE_COLUMN = 0.42f;   // Anteil der rechten Spalte

    private final DesignKit kit;
    private final float line;
    private final Image divider;
    private final float dividerAspect;


    public RoundsTable(DesignKit kit, float width, float line, int[] hpPerRound, boolean showNext) {
        this.kit = kit;
        this.line = line;

        float valueW = width * VALUE_COLUMN;

        addRow("Round", "HP left", ExamPaper.INK, valueW);

        // Strich liegt auf der Papierlinie, die Zeile ist dadurch 0 hoch
        Texture h = kit.texture(TABLE_H);
        float thickness = width * DesignKit.aspect(h);
        add(stroke(h)).colspan(2).fillX().height(thickness)
            .padTop(-thickness / 2).padBottom(-thickness / 2).row();

        for (int i = 0; i < ROUND_NAMES.length; i++) {
            boolean played = i < hpPerRound.length && hpPerRound[i] >= 0;
            boolean next = showNext && !played && (i == 0 || (i > 0 && hpPerRound[i - 1] >= 0));

            String value = played ? hpPerRound[i] + "%" : (next ? "next" : "");
            addRow(ROUND_NAMES[i], value, played ? ExamPaper.INK : ExamPaper.GREY_INK, valueW);
        }

        // senkrechter Strich als ein Stück, damit sich das Krakel nicht wiederholt. Position in layout().
        Texture v = kit.texture(TABLE_V);
        dividerAspect = DesignKit.aspect(v);
        divider = stroke(v);
        addActor(divider);
    }

    private void addRow(String name, String value, Color color, float valueW) {
        add(ExamPaper.onLine(kit, name, 1f, Align.bottomLeft, color)).expandX().fillX().height(line);
        add(ExamPaper.onLine(kit, value, 1f, Align.bottom, color)).width(valueW).height(line).row();
    }

    @Override
    public void layout() {
        super.layout();

        float thickness = getHeight() / dividerAspect;
        float x = getWidth() * (1f - VALUE_COLUMN);
        divider.setBounds(x - thickness / 2f, 0, thickness, getHeight());
    }

    private static Image stroke(Texture texture) {
        Image image = new Image(texture);
        image.setScaling(Scaling.stretch);
        image.setTouchable(Touchable.disabled);
        return image;
    }
}
