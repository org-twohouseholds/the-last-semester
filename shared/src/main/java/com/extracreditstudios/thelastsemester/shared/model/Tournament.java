package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.model.effectsystem.EffectSystem;

import java.util.ArrayList;
import java.util.List;

/** The participants, the current round and the status of one tournament. */
public class Tournament {

    private final List<TournamentParticipation> participants;
    private int currentRound;
    private TournamentStatus status = TournamentStatus.CREATED;
    private ArrayList<Match> bracket;


    private final Lobby lobby;

    public Tournament(List<TournamentParticipation> participants, EffectSystem effectSystem, Lobby lobby) {
        this.lobby = lobby;
        this.participants = List.copyOf(participants);
        this.bracket = new ArrayList<Match>();
        fillBracket(this.participants, this.bracket, effectSystem);
    }

    public void start() {
        if (status != TournamentStatus.CREATED) {
            throw new IllegalStateException("The tournament was already started");
        }
        status = TournamentStatus.RUNNING;
        currentRound = 1;
    }

    public void advanceRound(long currentTime) {
        requireRunning();
        currentRound++;

        //TODO: update Bracket (Reihenfolge ist wichtig, da wir ja einen Tunierbaum darstellen wollen) + CP gutschreiben

    }

    public void finishTournament() {
        requireRunning();
        status = TournamentStatus.FINISHED;
    }

    public void fillBracket(List<TournamentParticipation> participants, List<Match> bracket, EffectSystem effectSystem){
        List<TournamentParticipation> copyParticipants = new ArrayList<>(participants);
        int tournamentSize = copyParticipants.size();

        //TODO error handling
        //Fill the Bracket with the participants in a random order
        for(int i = 0; i < (tournamentSize/2); i++){
            int randomIndex = (int) Math.floor(Math.random() * copyParticipants.size());
            TournamentParticipation participantA = copyParticipants.get(randomIndex);
            copyParticipants.remove(randomIndex);
            randomIndex = (int) Math.floor(Math.random() * copyParticipants.size());
            TournamentParticipation participantB = copyParticipants.get(randomIndex);
            copyParticipants.remove(randomIndex);
            this.bracket.add(new Match(participantA, participantB, effectSystem, this));
        }
    }

    public ArrayList<Match> getBracket() {
        return bracket;
    }

    public List<TournamentParticipation> getParticipants() {
        return participants;
    }

    public int getCurrentRound() {
        return currentRound;
    }

    public TournamentStatus getStatus() {
        return status;
    }

    private void requireRunning() {
        if (status != TournamentStatus.RUNNING) {
            throw new IllegalStateException("The tournament is not running");
        }
    }

    public Lobby getLobby() {
        return lobby;
    }
}
