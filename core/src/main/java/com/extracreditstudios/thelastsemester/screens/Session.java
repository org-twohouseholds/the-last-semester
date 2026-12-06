package com.extracreditstudios.thelastsemester.screens;


/** TODO: Soll man eingeloggt bleiben, wenn die App geschlossen wird? */
public final class Session {

    private static String token;
    private static String username;

    private Session() {

    }

    public static void start(String newToken) {
        start(newToken, null);
    }

    public static void start(String newToken, String newUsername) {
        token = newToken;
        username = (newUsername == null || newUsername.isBlank()) ? null : newUsername.trim();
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

    /** Beim Logout wird Token auf null gesetzt */
    public static void end() {
        token = null;
        username = null;
    }
}
