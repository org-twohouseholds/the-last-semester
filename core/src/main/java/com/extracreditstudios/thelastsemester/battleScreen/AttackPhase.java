package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// The attack phase of a turn: plays the attacks of the last resolved turn one after the other
// (label, animation, bars). It knows nothing about the server or the end of the match.
public class AttackPhase {

    // seconds between the start of two attacks, so the animations do not overlap
    private static final float GAP = 2.0f;


    private final Stage stage;
    private final SceneView sceneView;
    private final StatusBarsView statusBarsView;
    private final PerkAnimation perkAnimation;
    private final TurnLabel turnLabel;

    // turn number + status of the events that were already played (so nothing is animated twice)
    private String playedKey = "";
    // time (ms) when the attack animations of the last turn are over
    private long playbackEnd = 0L;

    public AttackPhase(Stage stage, SceneView sceneView, StatusBarsView statusBarsView,
                       PerkAnimation perkAnimation, TurnLabel turnLabel) {
        this.stage = stage;
        this.sceneView = sceneView;
        this.statusBarsView = statusBarsView;
        this.perkAnimation = perkAnimation;
        this.turnLabel = turnLabel;
    }

    // plays the events of a snapshot, but only once per turn
    // (the server keeps sending them until the next turn)
    public void playIfNew(MatchDTO m) {
        String key = m.turnNumber() + "|" + m.status();
        if (m.lastTurnEvents() == null || m.lastTurnEvents().isEmpty()
            || key.equals(playedKey)) {
            return;
        }
        playedKey = key;
        play(m);
    }

    // seconds until the attack animations of the last turn are over (0 = nothing is playing)
    public float secondsLeft() {
        return Math.max(0f, (playbackEnd - System.currentTimeMillis()) / 1000f);
    }

    // A passive or delayed heal stays with the action that triggered it, even if its
    // actor is the defender. Only a new ability starts another animation.
    static List<List<TurnEventDTO>> groupEvents(List<TurnEventDTO> events) {
        List<List<TurnEventDTO>> groups = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        for (TurnEventDTO event : events) {
            String key = event.actorId() + "|" + event.abilityName();
            if (!event.abilityName().startsWith(TurnEventDTO.PASSIVE_PREFIX) && !keys.contains(key)) {
                keys.add(key);
                groups.add(new ArrayList<>());
            }
            if (!groups.isEmpty()) {
                groups.get(groups.size() - 1).add(event);
            }
        }
        return groups;
    }

    static Action feedback(List<TurnEventDTO> events, Consumer<TurnEventDTO> show) {
        var sequence = Actions.sequence();
        for (int i = 0; i < events.size(); i++) {
            TurnEventDTO event = events.get(i);
            Action update = Actions.run(() -> show.accept(event));
            sequence.addAction(i == 0 ? update : Actions.delay(0.1f, update));
        }
        return sequence;
    }

    private void play(MatchDTO m) {
        List<List<TurnEventDTO>> groups = groupEvents(m.lastTurnEvents());

        // the bars stay where they are until the hit of the attack lands
        statusBarsView.hold(true);

        // remember when the last attack is over (the K.O. waits for this)
        playbackEnd = System.currentTimeMillis() + (long) (groups.size() * GAP * 1000f);

        // one attack after the other
        for (int i = 0; i < groups.size(); i++) {
            List<TurnEventDTO> events = groups.get(i);
            TurnEventDTO e = events.get(0);
            boolean byPlayer = String.valueOf(e.actorId()).equals(m.self().combatantId());
            Image attacker = byPlayer ? sceneView.getPlayer() : sceneView.getEnemy();
            Image target = byPlayer ? sceneView.getEnemy() : sceneView.getPlayer();
            String name = e.abilityName();
            int damage = events.stream()
                .filter(event -> event.type() == EventType.DAMAGE
                    && !event.abilityName().startsWith(TurnEventDTO.PASSIVE_PREFIX))
                .mapToInt(TurnEventDTO::amount).sum();

            // text of the label: who did what
            String enemyName = m.opponent().name();
            String text;
            if (e.type() == EventType.DAMAGE) {
                text = byPlayer
                    ? "You attacked " + enemyName + " with " + name
                    : enemyName + " attacked you with " + name;
            } else {
                text = byPlayer
                    ? "You used " + name
                    : enemyName + " used " + name;
            }

            stage.addAction(Actions.sequence(
                Actions.delay(i * GAP),
                Actions.run(() -> {
                    if (turnLabel != null) {
                        turnLabel.show(text, GAP - 0.1f);
                    }
                    perkAnimation.play(attacker, target, name, damage,
                        feedback(events, event -> showEvent(m, event)));
                })
            ));
        }

        // after the last attack the bars follow the server again
        stage.addAction(Actions.sequence(
            Actions.delay(groups.size() * GAP),
            Actions.run(() -> statusBarsView.hold(false))
        ));
    }

    private void showEvent(MatchDTO match, TurnEventDTO event) {
        boolean player = event.targetId().equals(match.self().combatantId());
        CombatantDTO fighter = player ? match.self() : match.opponent();
        statusBarsView.showValues(player, event.targetHpAfter(), fighter.maxHP(),
            event.targetEnergyAfter(), fighter.maxEnergy());
        if (event.abilityName().startsWith(TurnEventDTO.PASSIVE_PREFIX)) {
            Image affected = player ? sceneView.getPlayer() : sceneView.getEnemy();
            String effect = event.abilityName().substring(TurnEventDTO.PASSIVE_PREFIX.length());
            int change = event.type() == EventType.DAMAGE ? -event.amount() : event.amount();
            perkAnimation.playPassive(affected, effect, change);
        }
    }
}
