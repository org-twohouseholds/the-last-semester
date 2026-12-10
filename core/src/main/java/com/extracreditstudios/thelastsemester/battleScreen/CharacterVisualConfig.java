
package com.extracreditstudios.thelastsemester.battleScreen;
import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

// Einstellungen pro Figur für den Kampfbildschirm: Bildpfad, Größenkorrektur und Verschiebung.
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

        // Pro Figur: heightScale (1.00 = Standardgröße), offsetX (seitlich), offsetY (hoch/runter)
        return switch (character.index) {
            case 0 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Esoteric
            case 1 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Bitter One
            case 2 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Alcoholic
            case 3 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Hacker
            case 4 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Forever Student
            case 5 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Ghost
            case 6 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Sleeping Pill
            case 7 -> new CharacterVisualConfig(1.00f, 0f, 0f); // The Sweet Grandma
            default -> throw new IllegalArgumentException(
                "Unknown character index: " + character.index
            );
        };
    }

    public static String imagePathFor(GameCharacter character) {
        return switch (character.index) {
            case 0 -> "champions_resized/esoteric_girl.png";
            case 1 -> "champions_resized/bitter_one.png";
            case 2 -> "champions_resized/alcoholic.png";
            case 3 -> "champions_resized/hacker.png";
            case 4 -> "champions_resized/forever_student.png";
            case 5 -> "champions_resized/ghost.png";
            case 6 -> "champions_resized/sleeping_pill.png";
            case 7 -> "champions_resized/sweet_grandma.png";
            default -> throw new IllegalArgumentException(
                "Unknown character index: " + character.index);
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
