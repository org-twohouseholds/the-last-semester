package com.extracreditstudios.thelastsemester.screens;

/** TODO: Soll man eingeloggt bleiben, wenn die App geschlossen wird? */
public final class Session {

    private static String token;
    private static int selectedCharacterId = 0;
    private static boolean characterSynced = false;

    private Session() {

    }

    public static void start(String newToken) {
        token = newToken;
        characterSynced = false;
    }

    public static String getToken() {
        return token;
    }

    public static boolean isLoggedIn() {
        return token != null;
    }

    public static int getSelectedCharacterId() {
        return selectedCharacterId;
    }

    public static void setSelectedCharacterId(int characterId) {
        selectedCharacterId = characterId;
    }

    public static boolean isCharacterSynced() {
        return characterSynced;
    }

    public static void markCharacterSynced() {
        characterSynced = true;
    }

    /** Beim Logout wird Token auf null gesetzt */
    public static void end() {
        token = null;
        selectedCharacterId = 0;
        characterSynced = false;
    }
}
