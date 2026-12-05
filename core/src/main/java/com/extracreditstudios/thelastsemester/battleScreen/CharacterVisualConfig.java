
package com.extracreditstudios.thelastsemester.battleScreen;

import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

/**
 * Stores the battle-screen size and position adjustments for each character.
 * Offsets are measured in world units.
 */
public final class CharacterVisualConfig {

    private final float heightScale;
    private final float offsetX;
    private final float offsetY;

    private CharacterVisualConfig(float heightScale, float offsetX, float offsetY) {
        this.heightScale = heightScale;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    public static CharacterVisualConfig forCharacter(GameCharacter character) {
        if (character == null) {
            throw new IllegalArgumentException("Character must not be null.");
        }

        // Initial neutral values. Adjust them after checking the characters in-game.
        return switch (character.index) {
            case 0 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Esoteric
            case 1 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Bitter One
            case 2 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Alcoholic
            case 3 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Hacker
            default -> throw new IllegalArgumentException(
                "Unknown character index: " + character.index
            );
        };
    }

    public float getHeightScale() {
        return heightScale;
    }

    public float getOffsetX() {
        return offsetX;
    }

    public float getOffsetY() {
        return offsetY;
    }
}
