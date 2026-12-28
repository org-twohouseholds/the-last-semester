package com.extracreditstudios.thelastsemester.shared.model;

import java.util.UUID;

public class Player {
    private Long accountId;
    private final UUID playerId = UUID.randomUUID();
    private String username;
    private int trophyCount;

    private CharacterInstance characterInstance;
    private boolean bot;

    private Lobby lobby = null;


    public Player(Long accountId, String username) {
        this.accountId = accountId;
        this.username = username;
    }

    private Player(String username, boolean bot, Lobby lobby) {
        this.username = username;
        this.bot = bot;
        this.lobby = lobby;
    }

    /** A bot is a normal Player without an account, so getAccountId() is null. */
    public static Player bot(String name, Lobby lobby) {
        return new Player(name, true, lobby);
    }

    /** A bot called "Bot n", for tests that need a known name. */
    public static Player bot(int botNumber, Lobby lobby) {
        return bot("Bot " + botNumber, lobby);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getUsername() {
        return username;
    }

    public Lobby getLobby() {
        return lobby;
    }

    public void setLobby(Lobby lobby) {
        this.lobby = lobby;
    }

    public int getTrophyCount() {
        return trophyCount;
    }

    public void setTrophyCount(int trophyCount) {
        this.trophyCount = trophyCount;
    }

    public void setCharacterInstance(CharacterInstance characterInstance) {
        this.characterInstance = characterInstance;
    }

    public CharacterInstance getCharacterInstance() {
        return characterInstance;
    }

    public boolean isBot() {
        return bot;
    }
}
