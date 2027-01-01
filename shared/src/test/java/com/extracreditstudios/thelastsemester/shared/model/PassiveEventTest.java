package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.*;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import java.util.List;
import org.junit.jupiter.api.Test;

class PassiveEventTest {

    private Match match(int characterId) {
        Lobby lobby = new Lobby("events", 1000L, false, 2);
        var a = new TournamentParticipation(GameContent.newCharacterInstance(characterId), new Player(1L, "A"));
        var b = new TournamentParticipation(GameContent.newCharacterInstance(GameContent.HACKER), new Player(2L, "B"));
        return new Match(a, b, new Tournament(List.of(a, b), lobby));
    }

    private List<TurnEventDTO> resolve(Match match, String perkName, boolean bothUsePerk) {
        Ability perk = GameContent.perkPool().stream()
            .filter(p -> p.name().equals(perkName)).findFirst().orElseThrow();
        var a = match.getParticipantA();
        var b = match.getParticipantB();
        a.getCharacterInstance().addPerk(perk);
        b.getCharacterInstance().addPerk(perk);
        assertTrue(match.submitAbility(a, perk));
        assertTrue(match.submitAbility(b, bothUsePerk ? perk : GameContent.basicAttack()));
        match.resolveTurn(System.currentTimeMillis());
        return match.getState(a).lastTurnEvents();
    }

    @Test
    void bothDeferredHealsActivateOnceWithoutInventingHp() {
        Match match = match(GameContent.HACKER);
        var events = resolve(match, "Locking in", true);
        assertEquals(2, events.size());
        for (var event : events) {
            assertEquals("Locking in", event.abilityName());
            assertEquals(event.actorId(), event.targetId());
            assertEquals(0, event.amount());
        }
    }

    @Test
    void delayedHealFollowsTheHitAndReconcilesHp() {
        Match match = match(GameContent.HACKER);
        var events = resolve(match, "Locking in", false);
        assertEquals(List.of(EventType.HEAL, EventType.DAMAGE, EventType.HEAL),
            events.stream().map(TurnEventDTO::type).toList());
        var self = match.getState(match.getParticipantA()).self();
        assertEquals(self.maxHP() - events.get(1).amount() + events.get(2).amount(), self.currentHP());
        assertEquals(self.currentHP(), events.get(2).targetHpAfter());
    }

    @Test
    void lethalPassivesHaveOneFinalDamageEntryCappedByRemainingHp() {
        for (int id : List.of(GameContent.GHOST, GameContent.ESOTERIC)) {
            Match match = match(id);
            var victim = match.getParticipantB().getCharacterInstance();
            victim.takeDamage(victim.getCurrentHP() - 3, null);
            var events = resolve(match, "Devour Energy Drinks", id == GameContent.GHOST);
            var snapshot = match.getState(match.getParticipantA());
            var hits = events.stream().filter(e -> e.type() == EventType.DAMAGE
                && e.targetId().equals(snapshot.opponent().combatantId())).toList();
            assertEquals(1, hits.size());
            var hit = hits.get(0);
            assertEquals(snapshot.self().combatantId(), hit.actorId());
            assertEquals(3, hit.amount());
            assertEquals(0, hit.targetHpAfter());
            assertEquals(0, snapshot.opponent().currentHP());
            assertEquals(events.size() - 1, hit.sequence());
        }
    }
}
