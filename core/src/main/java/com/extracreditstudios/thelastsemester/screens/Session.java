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

    private Session() {

    }

    public static void start(String newToken) {
        token = newToken;
    }

    public static String getToken() {
        return token;
    }

    public static boolean isLoggedIn() {
        return token != null;
    }

     private static String username;

     public static void setUsername(String name) {
         username = name;
     }

     public static String getUsername() {
         return username;
     }

     /** Lobby-ID der aktuellen Lobby, wird vom Lobby-Polling gesetzt */
     public static String getLobbyId() {
         return lobbyId;
     }

     public static void setLobbyId(String id) {
         lobbyId = id;
     }

    /** Beim Logout wird Token auf null gesetzt */
    public static void end() {
        token = null;
        lobbyId = null;
        username = null;
        selectedCharacter = null;
    }
}
