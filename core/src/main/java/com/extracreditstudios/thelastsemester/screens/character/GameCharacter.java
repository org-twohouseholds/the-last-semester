package com.extracreditstudios.thelastsemester.screens.character;

import com.extracreditstudios.thelastsemester.screens.uicore.DesignKit;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Die vier Charaktere mit allen Werten, die die Screens zum Zeichnen brauchen.
// Die Reihenfolge entspricht DesignKit.CHAMPION_IMAGES.
public class GameCharacter {

    private static final List<GameCharacter> CHARACTERS = new ArrayList<>();

    public static final List<GameCharacter> ALL = Collections.unmodifiableList(CHARACTERS);

    static {
/*
        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Bitter One",
            "I get Fueled by cynicism and too many group projects gone wrong.",
            0.35f, 1.0f, 0f, -0.01f,
            0f, 0f, 276f, 1.20f, 1.00f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Alcoholic",
            "I survive every lecture through sheer willpower and questionable drinks.",
            0.35f, 1.0f, 0f, -0.01f,
            40f, 80f, 292f, 1.20f, 0.94f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Hacker",
            "I'm always buried in code and terminals. Finds shortcuts nobody else notices.",
            0.35f, 1.0f, 0f, -0.01f,
            -12f, 64f, 276f, 1.25f, 0.85f));
             CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Esoteric",
            "I'm Guided by crystals, horoscopes, and questionable campus wisdom.",
            0.35f, 1.3f, -24f, -0.01f,
            0f, 0f, 272f, 1.25f, 1.30f));

 */

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Bitter One",
            "I'm fueled by cynicism and too many group projects gone wrong.",
            0.35f, 1.0f, 0f, -0.01f,
            0f, 0f, 276f, 1.20f, 1.00f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Esoteric",
            "I'm guided by crystals, horoscopes, and questionable campus wisdom.",
            0.35f, 1.3f, -24f, -0.01f,
            0f, 0f, 272f, 1.25f, 1.30f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Hacker",
            "I'm always buried in code and terminals. I find shortcuts nobody else notices.",
            0.35f, 1.0f, 0f, -0.01f,
            -12f, 64f, 276f, 1.25f, 0.85f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Alcoholic",
            "I survive every lecture through sheer willpower and questionable drinks.",
            0.35f, 1.0f, 0f, -0.01f,
            40f, 80f, 292f, 1.20f, 0.94f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Forever Student",
            "I've been here longer than some professors. Graduation? Maybe next semester.",
            0.33f, 1.4f, -22f, -0.01f,
            -65f, 60f, 302f, 1.20f, 1.3f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Ghost",
            "Nobody has seen me in a lecture all semester, but I'm still enrolled.",
            0.35f, 0.8f, 0f, -0.01f,
            -20f, 30f, 300f, 1.20f, 0.86f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Sleeping Pill",
            "I can fall asleep in any lecture. My lecture notes are mostly drool.",
            0.40f, 1f, -5f, -0.01f,
            -80f, 40f, 305f, 1.20f, 1f));

        CHARACTERS.add(new GameCharacter(CHARACTERS.size(),
            "The Sweet Grandma",
            "I came back to study at 70. I bring cookies, but I never lose an argument.",
            0.50f, 0.9f, -6f, -0.01f,
            -110f, 0f, 310f, 1.20f, 1.06f));
    }

    public final int index; // Position in ALL und in DesignKit.CHAMPION_IMAGES
    public final String displayName;
    public final String description;

    public final float cropFactor;   // Anteil der sichtbaren Figurhöhe, der gezeigt wird (0.35 = oberer Teil)
    public final float cardZoom;     // Größe der Figur auf dem Zettel
    public final float cardOffsetX;  // Verschiebung der Figur auf dem Zettel
    public final float popupLift;    // Höhe der Figur im großen Zettel (Anteil der Zettelhöhe)
    public final float infoOffsetX;  // Verschiebung der Figur im Info-Screen
    public final float infoOffsetY;
    public final float infoNameX;    // Mitte und Schriftgröße des schrägen Namens im Info-Screen
    public final float infoNameScale;
    public final float lobbyScale;   // Größe der Figur in der Lobby (1 = Standard)

    private GameCharacter(int index, String displayName, String description,
                          float cropFactor, float cardZoom, float cardOffsetX, float popupLift,
                          float infoOffsetX, float infoOffsetY, float infoNameX, float infoNameScale,
                          float lobbyScale) {
        this.index = index;
        this.displayName = displayName;
        this.description = description;
        this.cropFactor = cropFactor;
        this.cardZoom = cardZoom;
        this.cardOffsetX = cardOffsetX;
        this.popupLift = popupLift;
        this.infoOffsetX = infoOffsetX;
        this.infoOffsetY = infoOffsetY;
        this.infoNameX = infoNameX;
        this.infoNameScale = infoNameScale;
        this.lobbyScale = lobbyScale;
    }

    public String imagePath() {
        return DesignKit.CHAMPION_IMAGES[index];
    }

    /** Id dieses Charakters in GameContent (Server und Spiellogik zählen anders als index). */
    public int contentId() {
        return switch (displayName) {
            case "The Hacker" -> GameContent.HACKER;
            case "The Bitter One" -> GameContent.BITTER_ONE;
            case "The Esoteric" -> GameContent.ESOTERIC;
            case "The Alcoholic" -> GameContent.ALCOHOLIC;
            case "The Ghost" -> GameContent.GHOST;
            case "The Sleeping Pill" -> GameContent.SLEEPING_PILL;
            case "The Sweet Grandma" -> GameContent.SWEET_GRANDMA;
            case "The Forever Student" -> GameContent.FOREVER_STUDENT;
            default -> throw new IllegalStateException("No GameContent id for " + displayName);
        };
    }

    public static GameCharacter byName(String name) {
        for (GameCharacter c : CHARACTERS) {
            if (c.displayName.equals(name)) return c;
        }
        return ALL.get(0);
    }
}
