package com.extracreditstudios.thelastsemester.screens.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.extracreditstudios.thelastsemester.TheLastSemesterGame;
import com.extracreditstudios.thelastsemester.screens.BaseScreen;
import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;



public abstract class AuthScreen extends BaseScreen {

    protected static final float FORM_WIDTH = 312f;

    // Wo im Hintergrundbild der Titel aufhört (Anteil der Höhe von oben), darunter beginnt das Formular
    private static final float TITLE_BOTTOM_FRAC = 0.40f;

    protected static final float SPACE_1 = 16f;   // klein: zwischen den Feldern
    protected static final float SPACE_2 = 32f;   // groß: vor und nach dem Haupt-Button

    protected static final Color INFO_COLOR = DesignKit.HINT_COLOR;
    protected static final Color ERROR_COLOR = new Color(1f, 0.45f, 0.4f, 1f);

    static final String PRIVACY_POLICY_URL = "https://the-last-semester.twohouseholds.com/datenschutz/index.html";
    static final String IMPRINT_URL = "https://the-last-semester.twohouseholds.com/impressum/index.html";

    protected final DesignKit kit = new DesignKit();
    protected final Label statusLabel = createStatusLabel();

    protected boolean busy = false;

    protected AuthScreen(TheLastSemesterGame game) {
        super(game);
    }


    protected abstract Table createForm();


    protected abstract Table createOverlay();


    protected abstract TextField[] inputFields();

    protected abstract Table submitButton();


    protected void onUiBuilt() {
    }

    @Override
    protected final void buildUi() {
       // Texture background = kit.texture(DesignKit.SETTINGS_BACKGROUND);#
         Texture background = kit.texture(DesignKit. LOG_BACKGROUND);
        root.setBackground(new TextureRegionDrawable(new TextureRegion(background)));

       /* root.top();
        root.add(createForm())
            .width(FORM_WIDTH)
            .padTop(Value.percentHeight(TITLE_BOTTOM_FRAC, root));
        */

        // Auth Screens scrollbar machen (?) damit eingabefedler nicht mehr von Tastatur verdeckt werden
        Table formWrapper = new Table();
        formWrapper.top();
        formWrapper.add(createForm()).width(FORM_WIDTH);

        ScrollPane scroll = new ScrollPane(formWrapper);
        scroll.setScrollingDisabled(true, false);
        scroll.setOverscroll(false, false);

        root.top();
        root.add(scroll)
            .grow()
            .padTop(Value.percentHeight(TITLE_BOTTOM_FRAC, root));

        stage.addActor(createOverlay());
        stage.addActor(createFooter());

        onUiBuilt();
    }

    // Links direkt unter dem Formular, vor der Statuszeile (siehe addStatusRow)
   /* private Table createLegalLinks() {
        Table links = new Table();
        //links.add(kit.underlinedLink("Datenschutz", INFO_COLOR, 0.9f,
        links.add(kit.underlinedLink("Privacy Policy", INFO_COLOR, 0.9f,
                () -> Gdx.net.openURI(PRIVACY_POLICY_URL)))
            .padRight(SPACE_2);
        links.add(kit.underlinedLink("Impressum", INFO_COLOR, 0.9f,
                () -> Gdx.net.openURI(IMPRINT_URL)));
        return links;
    }

    */

    // Privacy Policy und Impressum, auch von SettingsScreen genutzt
    static Table createLegalLinks(DesignKit kit) {
        Table links = new Table();
        links.add(kit.underlinedLink("Privacy Policy", INFO_COLOR, 0.9f,
                () -> Gdx.net.openURI(PRIVACY_POLICY_URL)))
            .padRight(SPACE_2);
        links.add(kit.underlinedLink("Impressum", INFO_COLOR, 0.9f,
            () -> Gdx.net.openURI(IMPRINT_URL)));
        return links;
    }
    private Table createFooter() {
        Table footer = newOverlay();
        footer.bottom();
        footer.add(createLegalLinks(kit)).width(FORM_WIDTH).left().padBottom(24);
        return footer;
    }

    protected final Table newForm() {
        Table form = new Table();
        form.defaults().growX();
        return form;
    }


    /*protected final void addStatusRow(Table form) {
        form.add(createLegalLinks()).fill(false, false).center().padBottom(SPACE_1).row();
        form.add(statusLabel).minHeight(60).top();
    }

     */

    protected final void addStatusRow(Table form) {
        form.add(statusLabel).minHeight(60).top();
    }

    protected final Table newOverlay() {
        Table overlay = new Table();
        overlay.setFillParent(true);
        return overlay;
    }


    protected static float heightFor(Texture texture) {
        return FORM_WIDTH * DesignKit.aspect(texture);
    }

    private Label createStatusLabel() {

        Label label = kit.whiteLabel("", INFO_COLOR, 1.1f);
        label.setWrap(true);
        return label;
    }

    protected final void showMessage(String message, Color color) {
        statusLabel.getStyle().fontColor = color;
        statusLabel.setText(message);
    }


    protected final void setBusy(boolean value) {
        busy = value;

        Table button = submitButton();
        button.setTouchable(value ? Touchable.disabled : Touchable.enabled);
        button.setColor(value ? new Color(0.65f, 0.65f, 0.65f, 1f) : Color.WHITE);

        for (TextField field : inputFields()) {
            field.setDisabled(value);
        }

        if (!value) {
            statusLabel.getStyle().fontColor = ERROR_COLOR;
        }
    }

    @Override
    public void dispose() {
        super.dispose();
        kit.dispose();
    }
}
