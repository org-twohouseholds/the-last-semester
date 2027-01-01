package com.extracreditstudios.thelastsemester.battleScreen;

import static org.junit.jupiter.api.Assertions.*;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class AttackPhaseTest {

    @Test
    void allNighterFlashesWithDirectDamageBeforeReflectionAndHealing() {
        var hit = new TurnEventDTO(0, EventType.DAMAGE, "A", "B", "All-Nighter", 30, 70, 5);
        var reflect = new TurnEventDTO(1, EventType.DAMAGE, "B", "A", "Passive: Reflect", 5, 95, 2);
        var heal = new TurnEventDTO(2, EventType.HEAL, "A", "A", "Passive: Heal", 4, 99, 2);
        var events = List.of(hit, reflect, heal);
        assertEquals(List.of(events), AttackPhase.groupEvents(events));

        for (int fps : List.of(30, 60, 144)) {
            Actor target = new Actor();
            List<TurnEventDTO> shown = new ArrayList<>();
            target.addAction(PerkAnimation.hit(PerkAnimation.impactDelay(hit.abilityName()),
                AttackPhase.feedback(events, shown::add)));
            float frame = 1f / fps;
            for (int i = 1; i <= 2 * fps; i++) {
                target.act(frame);
                float elapsed = i * frame;
                if (elapsed < 1.35f) {
                    assertTrue(shown.isEmpty());
                }
                if (target.getColor().g < 1f) {
                    assertFalse(shown.isEmpty());
                } else if (elapsed < 1.5f) {
                    assertTrue(shown.isEmpty());
                }
                for (int j = 0; j < events.size(); j++) {
                    float due = 1.35f + j * 0.1f;
                    if (elapsed < due - 0.0001f) {
                        assertTrue(shown.size() <= j);
                    } else if (elapsed > due + (2 + j) * frame) {
                        assertTrue(shown.size() > j);
                    }
                }
            }
            assertEquals(events, shown);
        }
    }

    @Test
    void delayedHealStaysAfterTheSecondAttackWithoutReplayingTheFirst() {
        var activation = new TurnEventDTO(0, EventType.HEAL, "A", "A", "Locking in", 0, 100, 2);
        var hit = new TurnEventDTO(1, EventType.DAMAGE, "B", "A", "All-Nighter", 30, 70, 2);
        var heal = new TurnEventDTO(2, EventType.HEAL, "A", "A", "Locking in", 10, 80, 2);
        assertEquals(List.of(List.of(activation), List.of(hit, heal)),
            AttackPhase.groupEvents(List.of(activation, hit, heal)));
    }
}
