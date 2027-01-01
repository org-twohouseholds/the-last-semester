package com.extracreditstudios.thelastsemester.shared.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.Collections;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;

/** One participant of one tournament. */
public class TournamentParticipation {

    private Player player; // not final: a player who leaves the running tournament is replaced by a bot
    private final CharacterInstance character;
    private boolean eliminated;

    private List<Ability> shopOffers = List.of();
    private final Set<Ability> previouslyOfferedAbilities = new HashSet<>();
    private Integer selectedOfferIndex;
    private long shopStateVersion;

    public TournamentParticipation(CharacterInstance character, Player player) {
        this.character = character;
        this.player = player;
        this.character.setTournamentParticipation(this);
    }

    // Creates 2 offers that this participant hasnt seen yet
    public void generateShopOffers(List<Ability> abilityPool) {
        // Skip offer if eliminaja ted or when no free slot available.
        if (eliminated || !character.hasFreePerkSlot()) {
            shopOffers = List.of();
            selectedOfferIndex = null;
            shopStateVersion++;
            return;
        }

        List<Ability> available = new ArrayList<>();
        // Exclude owned and already offered abilities
        for (Ability ability : abilityPool) {
            if (!previouslyOfferedAbilities.contains(ability)
                    && !character.getAbilities().contains(ability)
                    && !available.contains(ability)) {
                available.add(ability);

            }

        }
        // Shuffling
        Collections.shuffle(available);
        // Offer less abilities when the pool is nearly empty
        int offerCount = Math.min(2, available.size());
        List<Ability> chosen = new ArrayList<>();
        // First shop: guarantee one damaging ability if one is available
        if (previouslyOfferedAbilities.isEmpty()) {
            for (Ability ability : available) {
                if (ability.baseDamage() > 0) {
                    chosen.add(ability);
                    available.remove(ability);
                    break;
                }
            }
        }
        while (chosen.size() < offerCount) {
            chosen.add(available.remove(0));
        }
        Collections.shuffle(chosen);
        shopOffers = List.copyOf(chosen);
        // Unselected Offers must not appear again
        previouslyOfferedAbilities.addAll(shopOffers);
        selectedOfferIndex = null;
        shopStateVersion++;
    }

    // Accepts one offer from current shop version
    public boolean selectShopAbility(long expectedVersion, int offerIndex) {
        // rejects eliminated and invalid selections
        if (eliminated
                || expectedVersion != shopStateVersion
                || selectedOfferIndex != null
                || offerIndex < 0
                || offerIndex >= shopOffers.size()
                || !character.hasFreePerkSlot()) {
            return false;
        }

        character.addPerk(shopOffers.get(offerIndex));
        selectedOfferIndex = offerIndex;
        shopStateVersion++;
        return true;
    }

    /** Returns the stored offers without generating new ones. */
    public ShopDTO getShopState(String lobbyId, Long deadlineMillis) {
        return new ShopDTO(
                lobbyId,
                shopStateVersion,
                deadlineMillis,
                shopOffers.stream()
                        .map(Ability::toDTO)
                        .toList(),
                selectedOfferIndex);
    }

    public Player getPlayer() {
        return player;
    }

    /** The player left the running tournament: a bot plays on in their place. */
    public void replacePlayer(Player newPlayer) {
        this.player = newPlayer;
    }

    public void eliminate() {
        eliminated = true;
    }

    public boolean isEliminated() {
        return eliminated;
    }

    public CharacterInstance getCharacterInstance() {
        return character;
    }

    public List<Ability> getShopOffers() {
        return List.copyOf(shopOffers);
    }

    public Integer getSelectedOfferIndex() {
        return selectedOfferIndex;
    }

    public long getShopStateVersion() {
        return shopStateVersion;
    }

}
