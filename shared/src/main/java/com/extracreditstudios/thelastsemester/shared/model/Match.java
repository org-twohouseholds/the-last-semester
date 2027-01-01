package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.data.BalanceConfig;
import com.extracreditstudios.thelastsemester.shared.model.effectsystem.*;

import com.extracreditstudios.thelastsemester.shared.messages.game.AbilityDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.CombatantDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.MatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.BracketMatchDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.TurnEventDTO;
import com.extracreditstudios.thelastsemester.shared.messages.game.EventType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** One 1v1 fight. Both sides choose in secret, then the turn is resolved. */
public class Match {

    private final String matchId = UUID.randomUUID().toString();
    private long stateVersion;
    private final TournamentParticipation participantA;
    private final TournamentParticipation participantB;
    private final Map<TournamentParticipation, Ability> pendingActions = new HashMap<>();
    private final List<TurnEventDTO> lastTurnEvents = new ArrayList<>();
    private int turnNumber = 1;
    private volatile MatchStatus status = MatchStatus.IN_PROGRESS;


    private TournamentParticipation winner;
    private final Tournament tournament;
    private volatile Long turnDeadlineMillis;
    public static final long TURN_DURATION_MILLIS = 12000L;

    // thinking time of a bot against a human, chosen again every turn
    private int botThinkTurn = 0;
    private long botThinkMillis;


    public Match(TournamentParticipation combatantA, TournamentParticipation combatantB, Tournament tournament) {
        if (combatantA == null || combatantB == null || combatantA == combatantB) {
            throw new IllegalArgumentException("A match requires two distinct participants");
        }
        this.participantA = combatantA;
        this.participantB = combatantB;
        this.tournament = tournament;
        this.turnDeadlineMillis = System.currentTimeMillis() + TURN_DURATION_MILLIS;
    }

    /** Called by the server game loop through Lobby.tick(). Bots need no extra server call. */
    public synchronized void tick(long currentTime) {
        if (this.status == MatchStatus.IN_PROGRESS && bothAreBots()) {
            fightBotsAtOnce(currentTime);
            return;
        }
        if(this.status == MatchStatus.IN_PROGRESS){
            submitBotAction(participantA, currentTime);
            submitBotAction(participantB, currentTime);
            if(bothSubmitted() || deadlineReached(currentTime)){
                resolveTurn(currentTime);
            }
        }
    }

    // The matches of the next round already exist while the shop is open. No action counts before the fight starts.
    private boolean shopIsOpen() {
        return tournament != null && tournament.getLobby() != null
            && tournament.getLobby().getPhase() == GamePhase.SHOP;
    }

    // Nobody watches two bots, so their whole fight is computed in one tick and the round never waits for it.
    // After BOT_MATCH_MAX_TURNS turns the bot with more HP wins, so a fight nobody can win still ends.
    private void fightBotsAtOnce(long currentTime) {
        while (status == MatchStatus.IN_PROGRESS && turnNumber <= BalanceConfig.BOT_MATCH_MAX_TURNS) {
            submitBotAction(participantA, currentTime);
            submitBotAction(participantB, currentTime);
            resolveTurn(currentTime);
        }
        if (status == MatchStatus.IN_PROGRESS) {
            finishByTimeout();
        }
    }

    private boolean bothAreBots() {
        return participantA.getPlayer().isBot() && participantB.getPlayer().isBot();
    }

    // Against a human, a bot chooses after a random thinking time, like a real player.
    // Against another bot it chooses right away. On later ticks of the same turn
    // submitAbility() rejects the new choice.
    private void submitBotAction(TournamentParticipation participant, long currentTime) {
        if (!participant.getPlayer().isBot()) {
            return;
        }
        TournamentParticipation opponent = participant == participantA ? participantB : participantA;
        if (!opponent.getPlayer().isBot() && currentTime < botChoiceTime()) {
            return;
        }
        submitAbilityAt(participant, BotChoice.pick(participant.getCharacterInstance(), opponent.getCharacterInstance()),
            currentTime);
    }

    // a new thinking time every turn; the turn started TURN_DURATION_MILLIS before its deadline
    private long botChoiceTime() {
        if (botThinkTurn != turnNumber) {
            botThinkTurn = turnNumber;
            botThinkMillis = ThreadLocalRandom.current()
                .nextLong(BalanceConfig.BOT_THINK_MIN_MILLIS, BalanceConfig.BOT_THINK_MAX_MILLIS + 1);
        }
        return turnDeadlineMillis - TURN_DURATION_MILLIS + botThinkMillis;
    }

    /** Stores the secret choice of a combatant. Returns false if the action is not allowed. */
    public synchronized boolean submitAbility(TournamentParticipation participant, Ability ability) {
        return submitAbilityAt(participant, ability, System.currentTimeMillis());
    }

    private boolean deadlineReached(long now) {
        return turnDeadlineMillis != null && now >= turnDeadlineMillis;
    }

    // Only the server clock may supply this time. The public entry point reads it under the match lock.
    synchronized boolean submitAbilityAt(TournamentParticipation participant, Ability ability, long now) {
        boolean allowed = status == MatchStatus.IN_PROGRESS
            && !deadlineReached(now)
            && !shopIsOpen()
            && isParticipant(participant)
            && !pendingActions.containsKey(participant)
            && participant.getCharacterInstance().canUse(ability);
        if (allowed) {
            pendingActions.put(participant, ability);
            stateVersion++;
        }
        return allowed;
    }

    public synchronized boolean bothSubmitted() {
        return pendingActions.size() == 2;
    }

    /** Executes both chosen actions, the faster one first. */
    public synchronized void resolveTurn(long currentTime) {
        if (status != MatchStatus.IN_PROGRESS) {
            throw new IllegalStateException("The match has already finished");
        }
        if (!bothSubmitted()) {
            if(pendingActions.get(participantA) == null) {
               pendingActions.put(participantA, getValidRandomAbility(participantA.getCharacterInstance()));
            }
            if(pendingActions.get(participantB) == null) {
               pendingActions.put(participantB, getValidRandomAbility(participantB.getCharacterInstance()));
            }
        }

        lastTurnEvents.clear();
        TournamentParticipation first = findFasterCombatant();
        TournamentParticipation second = first == participantA ? participantB : participantA;

        //For every point in the Match for which a EventTiming exists, there has to be a call to apply the Effect through the effectSystem
        Lobby.effectSystem.applyEffects(first.getCharacterInstance(), second.getCharacterInstance(), EffectTiming.BEFORE_ABILITY);
        executeAction(first, second);
        applyAfterAbilityEffects(first, second);

        if (!second.getCharacterInstance().isDefeated()) {
            Lobby.effectSystem.applyEffects(second.getCharacterInstance(), first.getCharacterInstance(), EffectTiming.BEFORE_ABILITY);
            executeAction(second, first);
            applyAfterAbilityEffects(second, first);
        }
        pendingActions.clear();

        Lobby.effectSystem.applyEffects(first.getCharacterInstance(), second.getCharacterInstance(), EffectTiming.AFTER_TURN, this::recordPassive);
        Lobby.effectSystem.applyEffects(second.getCharacterInstance(), first.getCharacterInstance(), EffectTiming.AFTER_TURN, this::recordPassive);

        //Es wird nur davon ausgegangen, das man am ende der Runde sterben kann, es wird nicht berücksichtigkt, wer zuerst stirbt
        if (first.getCharacterInstance().isDefeated() || second.getCharacterInstance().isDefeated()) {
            status = MatchStatus.FINISHED;
            if(participantA.getCharacterInstance().isDefeated()) {
                winner = participantB;
                participantA.eliminate();
            }else{
                winner = participantA;
                participantB.eliminate();
            }
        } else {
            turnNumber++;
            turnDeadlineMillis = currentTime + TURN_DURATION_MILLIS;
        }

        stateVersion++;
    }

    // The fight time is up: the fighter with more HP wins, with equal HP it is random.
    public synchronized void finishByTimeout() {
        int hpA = participantA.getCharacterInstance().getCurrentHP();
        int hpB = participantB.getCharacterInstance().getCurrentHP();
        boolean winsA = hpA > hpB || (hpA == hpB && Math.random() < 0.5);
        determineAutoWinner(winsA ? participantA : participantB);
    }


    public synchronized TournamentParticipation determineWinner() {
        if (status != MatchStatus.FINISHED) {
            throw new IllegalStateException("The match is not finished yet");
        }
        if (winner != null) {
            return winner;
        }
        // Supports the existing setStatus(FINISHED) call for an already defeated fighter.
        if (participantA.getCharacterInstance().isDefeated() != participantB.getCharacterInstance().isDefeated()) {
            return participantA.getCharacterInstance().isDefeated() ? participantB : participantA;
        }
        throw new IllegalStateException("No winner has been determined; use determineAutoWinner for a forfeit");
    }

    /**
     * Awards the match to the remaining participant after the opponent leaves.
     * The server checks lobby membership and passes the canonical participant from this match.
     * Repeated calls keep an already finished result and do not change its version.
     */
    public synchronized TournamentParticipation determineAutoWinner(TournamentParticipation remainingParticipant) {
        if (remainingParticipant == null || !isParticipant(remainingParticipant)) {
            throw new IllegalArgumentException("Winner is not a match participant");
        }
        if (status == MatchStatus.FINISHED) {
            return determineWinner();
        }
        winner = remainingParticipant;
        TournamentParticipation loser = winner == participantA ? participantB : participantA;
        loser.eliminate();
        pendingActions.clear();
        // No turn was resolved by this timeout or forfeit.
        lastTurnEvents.clear();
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
        if(actor.getCharacterInstance().isDefeated() ||  target.getCharacterInstance().isDefeated()) {
            return;
        }
        Ability ability = pendingActions.get(actor);
        actor.getCharacterInstance().useAbility(ability, Lobby.effectSystem.getRegistry());
        if(ability.baseDamage() != 0) {
            CharacterInstance defender = target.getCharacterInstance();
            int damage = calculateDamage(actor.getCharacterInstance(), defender, ability.baseDamage());
            int hpLost = Math.min(damage, defender.getCurrentHP());

            // Capture the direct hit before takeDamage applies reflection or healing.

            lastTurnEvents.add(new TurnEventDTO(
                lastTurnEvents.size(),
                EventType.DAMAGE,
                actor.getPlayer().getPlayerId().toString(),
                target.getPlayer().getPlayerId().toString(),
                ability.name(),
                hpLost,
                defender.getCurrentHP() - hpLost,
                defender.getCurrentEnergy()
            ));
            defender.takeDamage(damage, actor.getCharacterInstance(), this::recordPassive);
            Lobby.effectSystem.applyEffects(actor.getCharacterInstance(), target.getCharacterInstance(), EffectTiming.AFTER_ATTACK_USED, this::recordPassive);
            Lobby.effectSystem.applyEffects(target.getCharacterInstance(), actor.getCharacterInstance(), EffectTiming.AFTER_ATTACK_RECEIVED, this::recordPassive);
        }
    }

    private void recordPassive(CharacterInstance source, Effect effect, int delta) {
        TournamentParticipation actor = source == participantA.getCharacterInstance() ? participantA : participantB;
        TournamentParticipation target = delta > 0 ? actor : (actor == participantA ? participantB : participantA);
        CharacterInstance affected = target.getCharacterInstance();
        lastTurnEvents.add(new TurnEventDTO(lastTurnEvents.size(), delta > 0 ? EventType.HEAL : EventType.DAMAGE,
            actor.getPlayer().getPlayerId().toString(), target.getPlayer().getPlayerId().toString(),
            TurnEventDTO.PASSIVE_PREFIX + effect.name(), Math.abs(delta),
            affected.getCurrentHP(), affected.getCurrentEnergy()));
    }

    /// Wendet Effekte nach der Fähigkeit an und erfasst Heilung und Energiegewinn als Zugereignisse
    private void applyAfterAbilityEffects(TournamentParticipation actor,
                                            TournamentParticipation opponent) {
        CharacterInstance source = actor.getCharacterInstance();
        CharacterInstance target = opponent.getCharacterInstance();
        if (source.isDefeated() || target.isDefeated()) {
            return;
        }

        Ability ability = pendingActions.get(actor);
        int hpBefore = source.getCurrentHP();
        int energyBefore = source.getCurrentEnergy();

        Lobby.effectSystem.applyEffects(source, target, EffectTiming.AFTER_ABILITY);

        String actorId = actor.getPlayer().getPlayerId().toString();
        for (String effectName : ability.effects()) {
            Effect effect = Lobby.effectSystem.getRegistry().getEffect(effectName);
            if (effect.timing() != EffectTiming.AFTER_ABILITY) {
                // Locking in costs energy now but heals only on later hits.
                if (ability.baseDamage() == 0 && effect.type() == EffectType.HEAL
                        && effect.timing() == EffectTiming.AFTER_DMG_TAKEN) {
                    lastTurnEvents.add(new TurnEventDTO(lastTurnEvents.size(), EventType.HEAL,
                        actorId, actorId, ability.name(), 0, source.getCurrentHP(), source.getCurrentEnergy()));
                }
                continue;
            }

            EventType type;
            int amount;
            if (effect.type() == EffectType.HEAL) {
                type = EventType.HEAL;
                amount = source.getCurrentHP() - hpBefore;
            } else if (effect.type() == EffectType.ENERGY_GAIN) {
                type = EventType.ENERGY_GAIN;
                amount = source.getCurrentEnergy() - energyBefore;
            } else {
                continue;
            }

            lastTurnEvents.add(new TurnEventDTO(
                lastTurnEvents.size(), type, actorId, actorId, ability.name(),
                amount, source.getCurrentHP(), source.getCurrentEnergy()
            ));
        }
}

    public static int calculateDamage(CharacterInstance actor, CharacterInstance target, double value) {
        return (int) (actor.getDmgAmplification() * target.getDmgReduction() * value);
    }


    public String getMatchId() {
        return matchId;
    }

    public synchronized long getStateVersion() {
        return stateVersion;
    }

    /**lastTurn Events, winnerId
     * Snapshot for one participant. The server must synchronize this read with combat changes.
     * Timers and turn-event generation are not implemented yet.
     */
    public synchronized MatchDTO getState(TournamentParticipation viewer) {
        if (viewer == null || !isParticipant(viewer)) {
            throw new IllegalArgumentException("Viewer is not a match participant");
        }
        TournamentParticipation opponent = viewer == participantA ? participantB : participantA;
        List<AbilityDTO> myAbilities = new ArrayList<>();
        for (Ability ability : viewer.getCharacterInstance().getAbilities()) {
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
            lastTurnEvents, winnerId);
    }

    private CombatantDTO toCombatantDTO(TournamentParticipation participant) {
        CharacterInstance character = participant.getCharacterInstance();
        return new CombatantDTO(participant.getPlayer().getPlayerId().toString(), participant.getCharacterInstance().getCharacter().name(),
            participant.getPlayer().getUsername(),
            character.getMaxHP(), character.getCurrentHP(), character.getMaxEnergy(), character.getCurrentEnergy());
    }
    public synchronized BracketMatchDTO toBracketMatchDTO() {
        String winner = this.winner != null ? this.winner.getPlayer().getUsername() : null;
        return new BracketMatchDTO(participantA.getPlayer().getUsername(),
            participantB.getPlayer().getUsername(), status, winner,
            participantA.getCharacterInstance().getCharacter().name(),
            participantB.getCharacterInstance().getCharacter().name());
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

    public synchronized Map<TournamentParticipation, Ability> getPendingActions() {
        return Map.copyOf(pendingActions);
    }

    private boolean isParticipant(TournamentParticipation participant) {
        return participant == participantA || participant == participantB;
    }

    public TournamentParticipation getWinner() {
        return winner;
    }

    public Long getTurnDeadlineMillis() {
        return turnDeadlineMillis;
    }

    public synchronized void setTurnDeadlineMillis(Long turnDeadlineMillis) {
        this.turnDeadlineMillis = turnDeadlineMillis;
        stateVersion++;
    }
}
