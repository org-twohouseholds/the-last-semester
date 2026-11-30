package com.extracreditstudios.thelastsemester.screens.uicore;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.TextureData;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Disposable;

// Alles, was die ganze App einmal braucht: AssetManager, Skin und Schrift.
// Wird beim Start in TheLastSemesterGame.create() erzeugt und beim Beenden freigegeben.
// Die einzelnen Bilder lädt jeder Screen über sein DesignKit.
public class UiAssets implements Disposable {

    private static final String SKIN_PATH = "ui/lobby/design_sammlung.json";
    private static final String FONT_ATLAS_PATH = "font_data/font_1.atlas";
    private static final String FONT_FNT_PATH = "font_data/PatrickHand-Regular.fnt";

    public final AssetManager assets = new AssetManager();

    public final Skin skin;
    public final BitmapFont font;
    public final Label.LabelStyle labelStyle;

    // weiße Kopie der Schrift, nur sie lässt sich per fontColor beliebig einfärben
    public final BitmapFont whiteFont;
    public final Label.LabelStyle whiteLabelStyle;

    private final Texture whiteFontTexture;

    public UiAssets() {
        assets.load(SKIN_PATH, Skin.class);
        assets.load(FONT_ATLAS_PATH, TextureAtlas.class);
        assets.finishLoading();

        skin = assets.get(SKIN_PATH, Skin.class);

        TextureAtlas atlas = assets.get(FONT_ATLAS_PATH, TextureAtlas.class);
        TextureRegion region = atlas.findRegion("PatrickHand-Regular");

        if (region == null) {
            throw new IllegalStateException("PatrickHand-Regular wurde im Font-Atlas nicht gefunden.");
        }

        font = new BitmapFont(Gdx.files.internal(FONT_FNT_PATH), region, false);
        font.setUseIntegerPositions(false);

        labelStyle = new Label.LabelStyle(skin.get("default", Label.LabelStyle.class));
        labelStyle.font = font;

        // gleiche Schrift, aber mit weißer Textur
        whiteFontTexture = createWhiteTexture(region.getTexture());

        TextureRegion whiteRegion = new TextureRegion(whiteFontTexture,
            region.getRegionX(), region.getRegionY(), region.getRegionWidth(), region.getRegionHeight());

        whiteFont = new BitmapFont(Gdx.files.internal(FONT_FNT_PATH), whiteRegion, false);
        whiteFont.setUseIntegerPositions(false);

        whiteLabelStyle = new Label.LabelStyle(labelStyle);
        whiteLabelStyle.font = whiteFont;
    }

    // alle Pixel weiß machen, nur der Alpha-Kanal bleibt
    private static Texture createWhiteTexture(Texture source) {
        TextureData data = source.getTextureData();

        if (!data.isPrepared()) {
            data.prepare();
        }

        Pixmap original = data.consumePixmap();

        Pixmap white = new Pixmap(original.getWidth(), original.getHeight(), Pixmap.Format.RGBA8888);
        white.setBlending(Pixmap.Blending.None);
        white.drawPixmap(original, 0, 0);

        for (int y = 0; y < white.getHeight(); y++) {
            for (int x = 0; x < white.getWidth(); x++) {
                int alpha = white.getPixel(x, y) & 0xff;
                white.drawPixel(x, y, 0xffffff00 | alpha);
            }
        }

        if (data.disposePixmap()) {
            original.dispose();
        }

        Texture texture = new Texture(white);
        white.dispose();
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);

        return texture;
    }

    @Override
    public void dispose() {
        font.dispose();
        whiteFont.dispose();
        whiteFontTexture.dispose();

        // gibt auch Skin, Font-Atlas und alle noch geladenen Bilder frei
        assets.dispose();
    }
}
