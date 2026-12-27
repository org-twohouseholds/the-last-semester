package com.extracreditstudios.thelastsemester.shared.model.effectsystem;

import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;
import com.extracreditstudios.thelastsemester.shared.model.Lobby;
import com.extracreditstudios.thelastsemester.shared.model.Match;
import com.extracreditstudios.thelastsemester.shared.model.Player;

public record Effect(String name, String description, EffectType type, EffectTiming timing, int turnDuration,
                     double value) {

    public void apply(CharacterInstance source, CharacterInstance target) {
        if (source.isDefeated() || target.isDefeated()) {
            return;
        }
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

        Lobby lobby =source.getTournamentParticipation().getPlayer().getLobby();
        if(lobby == null || lobby.getTournament() == null){
            return;
        }

        Match match = lobby.getTournament().getCurrentMatchFromTournamentParticipant(source.getTournamentParticipation());
        if(match != null) {
            match.addEffectToLastTurtEvents(source.getTournamentParticipation(), target.getTournamentParticipation());
        }
    }
}
