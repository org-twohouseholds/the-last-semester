package com.extracreditstudios.thelastsemester.battleScreen;

import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectType;

import java.util.ArrayList;
import java.util.List;

// The attack phase of a turn: plays the attacks of the last resolved turn one after the other
// (label, animation, bars). It knows nothing about the server or the end of the match.
public class AttackPhase {

    // seconds between the start of two attacks, so the animations do not overlap
    private static final float GAP = 2.0f;
    // seconds after the start of an attack animation until the hit lands
    private static final float HIT_TIME = 1.1f;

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

    // plays the animations of the last resolved turn one after the other (one animation per attack)
    private void play(MatchDTO m) {
        List<TurnEventDTO> events = m.lastTurnEvents();

        // several events of the same attack (e.g. damage + heal) belong to one animation
        List<String> keys = new ArrayList<>();
        List<TurnEventDTO> firstEvents = new ArrayList<>();
        List<Integer> damages = new ArrayList<>();
        List<Boolean> hitsOpponent = new ArrayList<>();
        for (TurnEventDTO e : events) {
            String key = e.actorId() + "|" + e.abilityName();
            int i = keys.indexOf(key);
            if (i < 0) {
                keys.add(key);
                firstEvents.add(e);
                damages.add(0);
                hitsOpponent.add(false);
                i = keys.size() - 1;
            }
            //effektType == null => is Ability => amount = dmg (Alles was kein damage macht wie Heals, Energy_Gains etc. werden über effects abgebildet)
            //Zusätzlich gibt es Effects die damage machen können
            if ( (e.type() == null && e.amount() > 0) || e.type() == EffectType.DMG ) {
                damages.set(i, damages.get(i) + ((int) e.amount()));
                hitsOpponent.set(i, true);
            }
        }

        // the bars stay where they are until the hit of the attack lands
        statusBarsView.hold(true);

        // remember when the last attack is over (the K.O. waits for this)
        playbackEnd = System.currentTimeMillis() + (long) (firstEvents.size() * GAP * 1000f);

        // one attack after the other
        for (int i = 0; i < firstEvents.size(); i++) {
            TurnEventDTO e = firstEvents.get(i);
            boolean byPlayer = String.valueOf(e.actorId()).equals(m.self().combatantId());
            Image attacker = byPlayer ? sceneView.getPlayer() : sceneView.getEnemy();
            Image target = byPlayer ? sceneView.getEnemy() : sceneView.getPlayer();
            String name = e.abilityName();
            int damage = damages.get(i);

            // text of the label: who did what
            String enemyName = m.opponent().name();
            String text;
            if (hitsOpponent.get(i)) {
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
                    perkAnimation.play(attacker, target, name, damage);
                })
            ));
        }

        // when the hit lands, the bar of the fighter who was hit gets the value from the event
        for (TurnEventDTO e : events) {
            int attackIndex = keys.indexOf(e.actorId() + "|" + e.abilityName());
            boolean targetIsPlayer = String.valueOf(e.targetId()).equals(m.self().combatantId());
            CombatantDTO fighter = targetIsPlayer ? m.self() : m.opponent();
            int hp = e.targetHpAfter();
            int energy = e.targetEnergyAfter();
            int maxHp = fighter.maxHP();
            int maxEnergy = fighter.maxEnergy();
            stage.addAction(Actions.sequence(
                Actions.delay(attackIndex * GAP + HIT_TIME),
                Actions.run(() -> statusBarsView.showValues(targetIsPlayer, hp, maxHp, energy, maxEnergy))
            ));
        }

        // after the last attack the bars follow the server again
        stage.addAction(Actions.sequence(
            Actions.delay(firstEvents.size() * GAP),
            Actions.run(() -> statusBarsView.hold(false))
        ));
    }
}
