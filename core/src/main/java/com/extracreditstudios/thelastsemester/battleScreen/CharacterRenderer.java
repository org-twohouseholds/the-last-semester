
package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.Scaling;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

import java.util.HashMap;
import java.util.Map;

//Lädt die Bilder der Figuren und liefert sie dem Kampfbildschirm als Image zum Anzeigen
public final class CharacterRenderer implements Disposable {

    private final Map<Integer, Texture> textures = new HashMap<>();

    public Image createImage(GameCharacter character, boolean flipX) {
        if (character == null) {
            throw new IllegalArgumentException("Character must not be null.");
        }

        Texture texture = getTexture(character);

        // Each character gets its own region so flipping one image
        // does not affect another image using the same texture.
        TextureRegion region = new TextureRegion(texture);

        if (flipX) {
            region.flip(true, false);
        }

        Image image = new Image(region);
        image.setScaling(Scaling.fit);

        return image;
    }

    // Gibt das Verhältnis Breite zu Höhe des Figurenbildes zurück
    public float getAspectRatio(GameCharacter character) {
        Texture texture = getTexture(character);
        return (float) texture.getWidth() / texture.getHeight();
    }

    // Gibt zurück, wie groß eine Figur im Vergleich zur größten Figur ist (höchste = 1.0)
    public float getRelativeHeight(GameCharacter character) {
        float max = 0f;
        for (GameCharacter c : GameCharacter.ALL) {
            max = Math.max(max, getTexture(c).getHeight());
        }
        return getTexture(character).getHeight() / max;
    }

    // Lädt das Bild einer Figur einmal und verwendet es danach wieder
    private Texture getTexture(GameCharacter character) {
        Texture texture = textures.get(character.index);

        if (texture == null) {
            texture = new Texture(Gdx.files.internal(CharacterVisualConfig.imagePathFor(character)), true);

            texture.setFilter(
                Texture.TextureFilter.MipMapLinearLinear,
                Texture.TextureFilter.Linear
            );

            textures.put(character.index, texture);
        }

        return texture;
    }

    @Override
    public void dispose() {
        for (Texture texture : textures.values()) {
            texture.dispose();
        }

        textures.clear();
    }
}
