package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.model.effectsystem.*;

import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;

/** One 1v1 fight. Both sides choose in secret, then the turn is resolved. */
public class Match {

    private final String matchId = UUID.randomUUID().toString();
    private long stateVersion;
    private final TournamentParticipation participantA;
    private final TournamentParticipation participantB;
    private final Map<TournamentParticipation, Ability> pendingActions = new HashMap<TournamentParticipation, Ability>();
    private int turnNumber = 1;
    private volatile MatchStatus status = MatchStatus.IN_PROGRESS;
    private TournamentParticipation winner;
    private final EffectSystem effectSystem;
    private final Tournament tournament;
    private volatile Long turnDeadlineMillis;
    public static final long TURN_DURATION_MILLIS = 12000L;


    public Match(TournamentParticipation combatantA, TournamentParticipation combatantB, EffectSystem effectSystem,  Tournament tournament) {
        this.participantA = combatantA;
        this.participantB = combatantB;
        this.effectSystem = effectSystem;
        this.tournament = tournament;
        this.turnDeadlineMillis = System.currentTimeMillis() + TURN_DURATION_MILLIS;
    }

    /** Called by the server game loop through Lobby.tick(). Bots need no extra server call. */
    public synchronized void tick(long currentTime) {
        if(this.status == MatchStatus.IN_PROGRESS){
            submitBotAction(participantA);
            submitBotAction(participantB);
            if(bothSubmitted() || this.turnDeadlineMillis < currentTime){
                resolveTurn(currentTime);
            }
        }
    }

    // A bot chooses right away, so the player does not have to wait for the turn timer.
    // On later ticks of the same turn submitAbility() rejects the new choice.
    private void submitBotAction(TournamentParticipation participant) {
        if (participant.getPlayer().isBot()) {
            submitAbility(participant, getValidRandomAbility(participant.getCharacter()));
        }
    }

    /** Stores the secret choice of a combatant. Returns false if the action is not allowed. */
    public synchronized boolean submitAbility(TournamentParticipation participant, Ability ability) {
        boolean allowed = status == MatchStatus.IN_PROGRESS
            && isParticipant(participant)
            && !pendingActions.containsKey(participant)
            && participant.getCharacter().canUse(ability);
        if (allowed) {
            pendingActions.put(participant, ability);
            stateVersion++;
        }
        return allowed;
    }

    public boolean bothSubmitted() {
        return pendingActions.size() == 2;
    }

    /** Executes both chosen actions, the faster one first. */
    public synchronized void resolveTurn(long currentTime) {
        if (status != MatchStatus.IN_PROGRESS) {
            throw new IllegalStateException("The match has already finished");
        }
        if (!bothSubmitted()) {
            if(pendingActions.get(participantA) == null) {
               pendingActions.put(participantA, getValidRandomAbility(participantA.getCharacter()));
            }
            if(pendingActions.get(participantB) == null) {
               pendingActions.put(participantB, getValidRandomAbility(participantB.getCharacter()));
            }
        }

        TournamentParticipation first = findFasterCombatant();
        TournamentParticipation second = first == participantA ? participantB : participantA;

        //For every point in the Match for which a EventTiming exists, there has to be a call to apply the Effect through the effectSystem
        effectSystem.applyEffects(first.getCharacter(), second.getCharacter(), EffectTiming.BEFORE_ATTACK);
        executeAction(first, second);
        effectSystem.applyEffects(first.getCharacter(), second.getCharacter(), EffectTiming.AFTER_ATTACK);

        if (!second.getCharacter().isDefeated()) {
            effectSystem.applyEffects(second.getCharacter(), first.getCharacter(), EffectTiming.BEFORE_ATTACK);
            executeAction(second, first);
            effectSystem.applyEffects(second.getCharacter(), first.getCharacter(), EffectTiming.AFTER_ATTACK);
        }
        pendingActions.clear();

        effectSystem.applyEffects(first.getCharacter(), second.getCharacter(), EffectTiming.AFTER_TURN);
        effectSystem.applyEffects(second.getCharacter(), first.getCharacter(), EffectTiming.AFTER_TURN);

        //Es wird nur davon ausgegangen, das man am ende der Runde sterben kann, es wird nicht berücksichtigkt, wer zuerst stirbt
        if (first.getCharacter().isDefeated() || second.getCharacter().isDefeated()) {
            status = MatchStatus.FINISHED;
            winner = participantA.getCharacter().isDefeated() ? participantB : participantA;
        } else {
            turnNumber++;
            turnDeadlineMillis = currentTime + TURN_DURATION_MILLIS;
        }

        stateVersion++;
    }

    public void finishByTimeout() {
        //TODO: wenn der Timer abgelaufen ist wird diese methode aufgerufen. Hier muss also ein Gewinner bzw. Verlierer festgelegt werden
    }


    public TournamentParticipation determineWinner() {
        if (status != MatchStatus.FINISHED) {
            throw new IllegalStateException("The match is not finished yet");
        }
        if (winner != null) {
            return winner;
        }
        // Supports the existing setStatus(FINISHED) call for an already defeated fighter.
        if (participantA.getCharacter().isDefeated() != participantB.getCharacter().isDefeated()) {
            return participantA.getCharacter().isDefeated() ? participantB : participantA;
        }
        throw new IllegalStateException("No winner has been determined; use determineAutoWinner for a forfeit");
    }

    /**
     * Awards the match to the remaining participant after the opponent leaves.
     * The server checks lobby membership and passes the canonical participant from this match.
     * Repeated calls keep an already finished result and do not change its version.
     */
    public TournamentParticipation determineAutoWinner(TournamentParticipation remainingParticipant) {
        if (remainingParticipant == null || !isParticipant(remainingParticipant)) {
            throw new IllegalArgumentException("Winner is not a match participant");
        }
        if (status == MatchStatus.FINISHED) {
            return determineWinner();
        }
        winner = remainingParticipant;
        pendingActions.clear();
        status = MatchStatus.FINISHED;
        stateVersion++;
        return winner;
    }


    // Used for bots and for players who did not choose in time.
    private Ability getValidRandomAbility(CharacterInstance characterInstance) {
        List<Ability> usable = characterInstance.getAbilities().stream()
            .filter(characterInstance::canUse)
            .toList();

        return usable.get((int) (Math.random() * usable.size()));
    }

    private TournamentParticipation findFasterCombatant() {

        //If both have the same speed its random who comes first
        if (pendingActions.get(participantB).speed() > pendingActions.get(participantA).speed()) {
            return participantB;
        }else if(pendingActions.get(participantB).speed() == pendingActions.get(participantA).speed()){
            return Math.random() < 0.5 ? participantA : participantB;
        }
        return participantA;
    }

    private void executeAction(TournamentParticipation actor, TournamentParticipation target) {
        if(actor.getCharacter().isDefeated() ||  target.getCharacter().isDefeated()) {
            return;
        }
        Ability ability = pendingActions.get(actor);
        actor.getCharacter().useAbility(ability, effectSystem.getRegistry());
        target.getCharacter().takeDamage((int) (ability.baseDamage() * actor.getCharacter().getDmgAmplification() * target.getCharacter().getDmgReduction()));
    }


    public String getMatchId() {
        return matchId;
    }

    public synchronized long getStateVersion() {
        return stateVersion;
    }

    /**
     * Snapshot for one participant. The server must synchronize this read with combat changes.
     * Timers and turn-event generation are not implemented yet.
     */
    public synchronized MatchDTO getState(TournamentParticipation viewer) {
        if (viewer == null || !isParticipant(viewer)) {
            throw new IllegalArgumentException("Viewer is not a match participant");
        }
        TournamentParticipation opponent = viewer == participantA ? participantB : participantA;
        List<AbilityDTO> myAbilities = new ArrayList<>();
        for (Ability ability : viewer.getCharacter().getAbilities()) {
            myAbilities.add(ability.toDTO());
        }
        Ability mySelection = pendingActions.get(viewer);
        String winnerId = null;
        if (status == MatchStatus.FINISHED) {
            winnerId = determineWinner().getPlayer().getPlayerId().toString();
        }
        return new MatchDTO(matchId, stateVersion, status, turnNumber, System.currentTimeMillis(),
            turnDeadlineMillis, tournament.getLobby().getDeadlineMillis(), toCombatantDTO(viewer), toCombatantDTO(opponent), myAbilities,
            mySelection == null ? null : mySelection.toDTO(), pendingActions.containsKey(opponent),
            List.of(), winnerId);
    }

    private CombatantDTO toCombatantDTO(TournamentParticipation participant) {
        CharacterInstance character = participant.getCharacter();
        return new CombatantDTO(participant.getPlayer().getPlayerId().toString(), participant.getPlayer().getUsername(),
            character.getMaxHP(), character.getCurrentHP(), character.getMaxEnergy(), character.getCurrentEnergy());
    }

    public int getTurnNumber() {
        return turnNumber;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public TournamentParticipation getParticipantA() {
        return participantA;
    }

    public TournamentParticipation getParticipantB() {
        return participantB;
    }

    public synchronized void setStatus(MatchStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Match status must not be null");
        }
        if (this.status == MatchStatus.FINISHED && status != MatchStatus.FINISHED) {
            throw new IllegalStateException("A finished match cannot be reopened");
        }
        if (this.status != status) {
            this.status = status;
            stateVersion++;
        }
    }

    public Map<TournamentParticipation, Ability> getPendingActions() {
        return Map.copyOf(pendingActions);
    }

    private boolean isParticipant(TournamentParticipation participant) {
        return participant == participantA || participant == participantB;
    }

    public Long getTurnDeadlineMillis() {
        return turnDeadlineMillis;
    }

    public void setTurnDeadlineMillis(Long turnDeadlineMillis) {
        this.turnDeadlineMillis = turnDeadlineMillis;
    }
}
