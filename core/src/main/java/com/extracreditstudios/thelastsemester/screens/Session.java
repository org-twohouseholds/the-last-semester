package com.extracreditstudios.thelastsemester.screens;


/** TODO: Soll man eingeloggt bleiben, wenn die App geschlossen wird? */
public final class Session {

    private static String token;
    private static String lobbyId;

     private static String selectedCharacter;

     public static void setSelectedCharacter(String name) {
         selectedCharacter = name;
     }

     public static String getSelectedCharacter() {
         return selectedCharacter;
     }

    private static String username;
    private static int selectedCharacterId = 0;
    private static boolean characterSynced = false;

    private Session() {

    }

    public static void start(String newToken) {
        start(newToken, null);

    }

    public static void start(String newToken, String newUsername) {
        token = newToken;
        username = (newUsername == null || newUsername.isBlank()) ? null : newUsername.trim();
        characterSynced = false;
    }

    public static String getToken() {
        return token;
    }

    public static String getUsername() {
        return username;
    }

    public static boolean isLoggedIn() {
        return token != null;
    }

    // Name aus dem Login, wird in der Lobby angezeigt
    public static void setUsername(String name) {
        username = name;
    }

    public static String getUsername() {
        return username;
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

    /** Lobby-ID der aktuellen Lobby, wird vom Lobby-Polling gesetzt */
    public static String getLobbyId() {
        return lobbyId;
    }

    public static void setLobbyId(String id) {
        lobbyId = id;
    }

    // Beim Logout werden Token, Name und Auswahl zurückgesetzt
    public static void end() {
        token = null;
        lobbyId = null;
        username = null;
        selectedCharacterId = 0;
        characterSynced = false;
    }
}
