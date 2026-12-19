package com.extracreditstudios.thelastsemester.screens;


import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

public final class Session {

    private static String token;
    private static String lobbyId;
    private static String finishedMatchId; // zuletzt gewonnenes Match, wird im nächsten Battle ignoriert

    public static String getFinishedMatchId() {
        return finishedMatchId;
    }

    public static void setFinishedMatchId(String id) {
        finishedMatchId = id;
    }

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
    private static final String PREFS_NAME = "the-last-semester-session";
    private static final String KEY_TOKEN = "session_token";
    private static final String KEY_USERNAME = "username";

    private static Preferences prefs() {
        return Gdx.app == null ? null : Gdx.app.getPreferences(PREFS_NAME);
    }

    private Session() {

    }

    public static void start(String newToken) {
        start(newToken, null);

    }

    public static void start(String newToken, String newUsername) {
        token = newToken;
        username = (newUsername == null || newUsername.isBlank()) ? null : newUsername.trim();
        characterSynced = false;
        save(); // auf dem Gerät speichern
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
        save(); // Name auch auf dem Gerät aktualisieren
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
        finishedMatchId = null;
        username = null;
        selectedCharacterId = 0;
        characterSynced = false;

        // auch vom Gerät löschen, damit man beim nächsten Start NICHT mehr eingeloggt ist
        Preferences p = prefs();
        if (p == null) {
            return; // in Tests: nichts zu löschen
        }
        p.remove(KEY_TOKEN);
        p.remove(KEY_USERNAME);
        p.flush();
    }

    // Beim App-Start: gespeicherten Token und Namen vom letzten Mal laden (falls vorhanden)
    public static void restore() {
        Preferences p = prefs();
        if (p == null) {
            return; // in Tests: nichts zu laden
        }
        String savedToken = p.getString(KEY_TOKEN, null);
        token = (savedToken == null || savedToken.isEmpty()) ? null : savedToken;
        username = token == null ? null : p.getString(KEY_USERNAME, null);
        characterSynced = false; // Champion nach dem Neustart nochmal an den Server schicken
    }

    private static void save() {
        Preferences p = prefs();
        if (p == null) {
            return; // in Tests: nicht speichern
        }
        if (token != null) {
            p.putString(KEY_TOKEN, token);
        } else {
            p.remove(KEY_TOKEN);
        }
        if (username != null) {
            p.putString(KEY_USERNAME, username);
        } else {
            p.remove(KEY_USERNAME);
        }
        p.flush();
    }
}
