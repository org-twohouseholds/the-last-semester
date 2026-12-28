package com.extracreditstudios.thelastsemester.shared.model.effectsystem;

import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Lobby;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.TournamentParticipation;

public record Effect(String name, String description, EffectType type, EffectTiming timing, int turnDuration,
                     double value) {

    public void apply(CharacterInstance source, CharacterInstance target) {
        if (source.isDefeated() || target.isDefeated()) {
            return;
        }
        CharacterInstance affected = type == EffectType.DMG ? target : source;
        int hpBefore = affected.getCurrentHP();
        int energyBefore = affected.getCurrentEnergy();
        switch (type) {
            case HEAL:
                source.flatHeal((int) this.value);
                break;
            case ENERGY_GAIN:
                source.flatEnergyGain((int) this.value);
                break;
            case DMG:
                // no attacker: damage from an effect does not start other effects (no endless back and forth)
                target.takeDamage(Match.calculateDamage(source, target, this.value), null);
                break;
            case MAX_HEALTH_INCREASE: {
                source.setMaxHP(source.getMaxHP() + (int) this.value);
                source.flatHeal((int) this.value);
            }
            break;

            case MAX_ENERGY_INCREASE: {
                source.setMaxEnergy(source.getMaxEnergy() + (int) this.value);
                source.flatEnergyGain((int) this.value);
            }
            break;

            //BOTH DMG AMPLIFICATION AS WELL AS DMG REDUCTION ARE MULTIPLIED --> PROBABLY NEEDS SOME SORT OF BALANCING
            case DMG_AMPLIFICATION:
                source.setDmgAmplification((source.getDmgAmplification() * this.value));
                break;
            case DMG_REDUCTION:
                source.setDmgReduction((source.getDmgReduction() * this.value));
                break;
        }

        TournamentParticipation actor = source.getTournamentParticipation();
        TournamentParticipation recipient = affected.getTournamentParticipation();
        if (actor == null || recipient == null) {
            return;
        }
        Lobby lobby = actor.getPlayer().getLobby();
        if (lobby == null || lobby.getTournament() == null) {
            return;
        }
        Match match = lobby.getTournament().getCurrentMatchFromTournamentParticipant(actor);
        if (match != null) {
            // Report the actual change even when HP or energy is already full.
            double amount = switch (type) {
                case HEAL -> affected.getCurrentHP() - hpBefore;
                case ENERGY_GAIN -> affected.getCurrentEnergy() - energyBefore;
                case DMG -> hpBefore - affected.getCurrentHP();
                default -> value;
            };
            match.recordEffect(actor, recipient, type, amount);
        }
    }
}
