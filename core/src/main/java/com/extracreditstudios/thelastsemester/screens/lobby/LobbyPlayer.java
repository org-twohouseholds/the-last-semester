package com.extracreditstudios.thelastsemester.screens.lobby;

import com.extracreditstudios.thelastsemester.screens.character.GameCharacter;

public class LobbyPlayer {

    public final String name;
    public final boolean isMe;


    public final int characterId;

    public LobbyPlayer(String name, boolean isMe, int characterId) {
        if (characterId < 1 || characterId > GameCharacter.ALL.size()) {
            throw new IllegalArgumentException("Ungültige characterId: " + characterId);
        }

        this.name = name;
        this.isMe = isMe;
        this.characterId = characterId;
    }

    public GameCharacter character() {
        return GameCharacter.ALL.get(characterId - 1);
    }
}
