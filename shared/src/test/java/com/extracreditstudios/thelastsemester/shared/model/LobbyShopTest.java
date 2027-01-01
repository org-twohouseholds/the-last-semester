package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.ShopDTO;
import java.util.List;
import org.junit.jupiter.api.Test;

class LobbyShopTest {
    // 2 places: the tests need one 1v1 match between alice and bob
    private final Lobby lobby = new Lobby("SHOP_TEST", 60000L, false, 2);
    private final Player alice = player("Alice");
    private final Player bob = player("Bob");

    @Test
    void aFullLobbyEntersShopAndPollingKeepsEachPlayersOffersStable() {
        long now = System.currentTimeMillis();
        long shopStart = startShop(now);


        assertEquals(GamePhase.SHOP, lobby.getPhase());
        ShopDTO initial = lobby.getShopState(alice);
        assertEquals("SHOP_TEST", initial.lobbyId());
        assertEquals(shopStart + BalanceConfig.SHOP_MILLIS, initial.deadlineMillis().longValue());
        assertEquals(2, initial.offers().size());
        assertNull(initial.selectedOfferIndex());
        assertEquals(initial, lobby.getShopState(alice));
        lobby.tick(shopStart + 1);
        assertEquals(initial, lobby.getShopState(alice));
        assertThrows(UnsupportedOperationException.class, () -> initial.offers().clear());

        ShopDTO bobBefore = lobby.getShopState(bob);
        assertTrue(lobby.selectShopAbility(alice, initial.stateVersion(), 0, shopStart + 1));
        assertEquals(bobBefore, lobby.getShopState(bob));
        assertNull(initial.selectedOfferIndex());
        assertEquals(Integer.valueOf(0), lobby.getShopState(alice).selectedOfferIndex());
    }

    @Test
    void selectionsRequireMembershipAnOpenShopAndAnUnexpiredDeadline() {
        long now = System.currentTimeMillis();
        assertFalse(lobby.selectShopAbility(alice, 0, 0, now));
        assertThrows(IllegalStateException.class, () -> lobby.getShopState(alice));
        long shopStart = startShop(now);

        ShopDTO initial = lobby.getShopState(alice);
        Player outsider = player("Outsider");
        assertThrows(IllegalArgumentException.class, () -> lobby.getShopState(outsider));
        assertThrows(IllegalArgumentException.class,
            () -> lobby.selectShopAbility(outsider, initial.stateVersion(), 0, shopStart));
        assertThrows(IllegalArgumentException.class, () -> lobby.getShopState(null));

        long lobbyVersion = lobby.getStateVersion();
        assertFalse(lobby.selectShopAbility(alice, initial.stateVersion() - 1, 0, shopStart));
        assertFalse(lobby.selectShopAbility(alice, initial.stateVersion(), -1, shopStart));
        assertFalse(lobby.selectShopAbility(alice, initial.stateVersion(), 0, initial.deadlineMillis()));
        assertEquals(initial, lobby.getShopState(alice));
        assertEquals(lobbyVersion, lobby.getStateVersion());

        assertTrue(lobby.selectShopAbility(alice, initial.stateVersion(), 0, initial.deadlineMillis() - 1));
        assertTrue(lobby.getStateVersion() > lobbyVersion);
        ShopDTO selected = lobby.getShopState(alice);
        assertFalse(lobby.selectShopAbility(alice, selected.stateVersion(), 1, shopStart));
        assertEquals(selected, lobby.getShopState(alice));
    }

    @Test
    void replacementBotChoosesImmediatelyAndLetsTheShopEndEarly() {
        long shopStart = startShop(System.currentTimeMillis());
        ShopDTO bobShop = lobby.getShopState(bob);
        assertTrue(lobby.selectShopAbility(alice, lobby.getShopState(alice).stateVersion(), 0, shopStart));

        lobby.removePlayer(bob);

        Player bot = lobby.getPlayerList().stream().filter(Player::isBot).findFirst().orElseThrow();
        Integer choice = lobby.getShopState(bot).selectedOfferIndex();
        assertNotNull(choice);
        assertEquals(2, bot.getCharacterInstance().getAbilities().size());
        assertEquals(bobShop.offers().get(choice), bot.getCharacterInstance().getAbilities().get(1).toDTO());

        assertTrue(shopStart + 1 < bobShop.deadlineMillis());
        lobby.tick(shopStart + 1);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());
        lobby.tick(shopStart + 1 + BalanceConfig.ANIMATION_TO_FIGHT_MILLIS);
        assertEquals(GamePhase.FIGHT, lobby.getPhase());
        assertEquals(2, bot.getCharacterInstance().getAbilities().size());
    }

    @Test
    void replacementBotKeepsTheDepartingPlayersConfirmedChoice() {
        long shopStart = startShop(System.currentTimeMillis());
        assertTrue(lobby.selectShopAbility(bob, lobby.getShopState(bob).stateVersion(), 1, shopStart));
        ShopDTO confirmed = lobby.getShopState(bob);

        lobby.removePlayer(bob);

        Player bot = lobby.getPlayerList().stream().filter(Player::isBot).findFirst().orElseThrow();
        assertEquals(confirmed, lobby.getShopState(bot));
        assertEquals(2, bot.getCharacterInstance().getAbilities().size());
        assertEquals(confirmed.offers().get(1), bot.getCharacterInstance().getAbilities().get(1).toDTO());
    }

    @Test
    void timeoutKeepsConfirmedChoicesAndAssignsOneOfferToTheOtherPlayer() {
        long now = System.currentTimeMillis();
        long shopStart = startShop(now);
        ShopDTO aliceShop = lobby.getShopState(alice);
        ShopDTO bobShop = lobby.getShopState(bob);
        assertTrue(lobby.selectShopAbility(alice, aliceShop.stateVersion(), 0, shopStart));

        long deadline = aliceShop.deadlineMillis();
        lobby.tick(deadline);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());
        long fightStart = deadline + BalanceConfig.ANIMATION_TO_FIGHT_MILLIS;
        lobby.tick(fightStart);

        assertEquals(GamePhase.FIGHT, lobby.getPhase());
        assertEquals(fightStart + BalanceConfig.FIGHT_MILLIS, lobby.getDeadlineMillis().longValue());
        assertEquals(2, alice.getCharacterInstance().getAbilities().size());
        assertEquals(aliceShop.offers().get(0), alice.getCharacterInstance().getAbilities().get(1).toDTO());
        assertEquals(2, bob.getCharacterInstance().getAbilities().size());
        assertTrue(bobShop.offers().contains(bob.getCharacterInstance().getAbilities().get(1).toDTO()));

        TournamentParticipation bobParticipant = lobby.getTournament().getParticipants().stream()
            .filter(participant -> participant.getPlayer() == bob).findFirst().orElseThrow();
        assertNotNull(bobParticipant.getSelectedOfferIndex());
        assertEquals(bobShop.offers().get(bobParticipant.getSelectedOfferIndex()),
            bob.getCharacterInstance().getAbilities().get(1).toDTO());
        Match match = lobby.getTournament().getCurrentBracket().get(0);
        assertEquals(fightStart + Match.TURN_DURATION_MILLIS, match.getTurnDeadlineMillis().longValue());
        assertEquals(1, match.getTurnNumber());

        assertFalse(lobby.selectShopAbility(bob, bobShop.stateVersion(), 0, deadline));
        assertThrows(IllegalStateException.class, () -> lobby.getShopState(bob));
        lobby.tick(fightStart + 1);
        assertEquals(2, bob.getCharacterInstance().getAbilities().size());
        assertEquals(1, match.getTurnNumber());
    }

    @Test
    void fightStartsEarlyOnlyAfterBothPlayersHaveSelected() {
        long now = System.currentTimeMillis();
        long shopStart = startShop(now);
        ShopDTO aliceShop = lobby.getShopState(alice);
        ShopDTO bobShop = lobby.getShopState(bob);

        assertTrue(lobby.selectShopAbility(alice, aliceShop.stateVersion(), 0, shopStart + 1));
        lobby.tick(shopStart + 2);
        assertEquals(GamePhase.SHOP, lobby.getPhase());
        assertEquals(bobShop, lobby.getShopState(bob));
        assertEquals(1, bob.getCharacterInstance().getAbilities().size());

        assertTrue(lobby.selectShopAbility(bob, bobShop.stateVersion(), 1, shopStart + 3));
        long shopEnd = shopStart + 4;
        assertTrue(shopEnd < aliceShop.deadlineMillis());
        lobby.tick(shopEnd);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());

        long fightStart = shopEnd + BalanceConfig.ANIMATION_TO_FIGHT_MILLIS;
        lobby.tick(fightStart);

        assertEquals(GamePhase.FIGHT, lobby.getPhase());
        assertEquals(fightStart + BalanceConfig.FIGHT_MILLIS, lobby.getDeadlineMillis().longValue());
        Match match = lobby.getTournament().getCurrentBracket().get(0);
        assertEquals(fightStart + Match.TURN_DURATION_MILLIS, match.getTurnDeadlineMillis().longValue());
        assertEquals(2, alice.getCharacterInstance().getAbilities().size());
        assertEquals(2, bob.getCharacterInstance().getAbilities().size());
        assertEquals(aliceShop.offers().get(0), alice.getCharacterInstance().getAbilities().get(1).toDTO());
        assertEquals(bobShop.offers().get(1), bob.getCharacterInstance().getAbilities().get(1).toDTO());
    }

    @Test
    void noFreeSlotsDoNotDelayTheFightUntilTimeout() {
        List<Ability> pool = GameContent.perkPool();
        for (int i = 0; i < 3; i++) {
            alice.getCharacterInstance().addPerk(pool.get(i));
            bob.getCharacterInstance().addPerk(pool.get(i));
        }
        long now = System.currentTimeMillis();
        long shopStart = startShop(now);
        assertTrue(lobby.getShopState(alice).offers().isEmpty());
        assertTrue(lobby.getShopState(bob).offers().isEmpty());

        long shopEnd = shopStart + 1;
        lobby.tick(shopEnd);                      // everyone is ready, the shop ends at once
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());

        long fightStart = shopEnd + BalanceConfig.ANIMATION_TO_FIGHT_MILLIS;
        lobby.tick(fightStart);

        assertEquals(GamePhase.FIGHT, lobby.getPhase());
        assertEquals(fightStart + BalanceConfig.FIGHT_MILLIS, lobby.getDeadlineMillis().longValue());
        assertEquals(4, alice.getCharacterInstance().getAbilities().size());
        assertEquals(4, bob.getCharacterInstance().getAbilities().size());
    }

    private long startShop(long now) {
        lobby.addPlayer(alice);
        lobby.addPlayer(bob);
        lobby.tick(now);
        assertEquals(GamePhase.ANIMATION, lobby.getPhase());
        long shopStart = now + BalanceConfig.ANIMATION_TO_SHOP_MILLIS;
        lobby.tick(shopStart);
        assertEquals(GamePhase.SHOP, lobby.getPhase());
        return shopStart;
    }

    private Player player(String name) {
        Player player = new Player(null, name);
        player.setLobby(lobby);
        player.setCharacterInstance(GameContent.newCharacterInstance(GameContent.HACKER));
        return player;
    }
}
