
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

/**
 * Loads character textures and creates Scene2D images for the battle screen.
 */
public final class CharacterRenderer implements Disposable {

    private final Map<Integer, Texture> textures = new HashMap<>();

    /**
     * Creates an image for the selected character.
     *
     * @param character the character to display
     * @param flipX     whether the image should be flipped horizontally
     */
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

    /**
     * Returns the original width-to-height ratio of a character texture.
     */
    public float getAspectRatio(GameCharacter character) {
        Texture texture = getTexture(character);
        return (float) texture.getWidth() / texture.getHeight();
    }

    /**
     * Loads a character texture once and reuses it afterwards.
     */
    private Texture getTexture(GameCharacter character) {
        Texture texture = textures.get(character.index);

        if (texture == null) {
            texture = new Texture(Gdx.files.internal(character.imagePath()), true);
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
