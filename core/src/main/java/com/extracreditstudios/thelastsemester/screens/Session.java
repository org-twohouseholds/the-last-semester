package com.extracreditstudios.thelastsemester.screens;


 /** TODO: Soll man eingeloggt bleiben, wenn die App geschlossen wird? */
public final class Session {

    private static String token;
    private static String lobbyId;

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

     /** Lobby-ID der aktuellen Lobby, wird vom Lobby-Polling gesetzt */
     public static String getLobbyId() {
         return lobbyId;
     }

     public static void setLobbyId(String id) {
         lobbyId = id;
     }

    /** Beim Logout wird Token auf null gesetzt */
    public static void end() {
        token = null; lobbyId = null;
    }
}
