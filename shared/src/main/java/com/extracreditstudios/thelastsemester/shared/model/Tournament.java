package com.extracreditstudios.thelastsemester.shared.model;

import com.extracreditstudios.thelastsemester.shared.messages.game.BracketDTO;

import java.util.ArrayList;
import java.util.List;

/** The participants, the current round and the status of one tournament. */
public class Tournament {

    private final List<TournamentParticipation> participants;
    private int currentRound;
    private TournamentStatus status = TournamentStatus.CREATED;
    private Player tournamentWinner;
    private final ArrayList<ArrayList<Match>> bracket;


    private final Lobby lobby;

    public Tournament(List<TournamentParticipation> participants, Lobby lobby) {
        this.lobby = lobby;
        this.participants = List.copyOf(participants);
        this.bracket = new ArrayList<>();
        fillBracket(this.participants, this.bracket);
    }

    public synchronized void start() {
        if (status != TournamentStatus.CREATED) {
            throw new IllegalStateException("The tournament was already started");
        }
        status = TournamentStatus.RUNNING;
        currentRound = 1;
    }

    public synchronized void advanceRound(long currentTime) {
        requireRunning();

        int tournamentSize = bracket.get(currentRound-1).size();

        //Check if tournament size is acceptable (=power of 2)
        if (tournamentSize == 0 || !((tournamentSize & (tournamentSize -1)) == 0)){
            throw new IllegalStateException("Number of Matches must be a power of 2");
        }

        ArrayList<Match> newBracket = new ArrayList<>();

        for(int i=0; i<(tournamentSize/2); i++){
            TournamentParticipation p1 = bracket.get(currentRound-1).get(2*i).determineWinner();
            p1.getCharacterInstance().resetStats();
            TournamentParticipation p2 = bracket.get(currentRound-1).get((2*i)+1).determineWinner();
            p2.getCharacterInstance().resetStats();
            Match match = new Match(p1, p2, this);
            newBracket.add(match);
        }

        bracket.add(currentRound, newBracket);
        currentRound++;
    }

    public void fillBracket(List<TournamentParticipation> participants, ArrayList<ArrayList<Match>> bracket){
        List<TournamentParticipation> copyParticipants = new ArrayList<>(participants);
        int tournamentSize = copyParticipants.size();
        ArrayList<Match> firstRoundBracket = new ArrayList<>();

        //Check if tournament size is acceptable (=power of 2)
        if (tournamentSize == 0 || !((tournamentSize & (tournamentSize -1)) == 0)){
            throw new IllegalStateException("Number of Participants must be a power of 2");
        }

        for(int i = 0; i < (tournamentSize/2); i++){
            int randomIndex = (int) Math.floor(Math.random() * copyParticipants.size());
            TournamentParticipation participantA = copyParticipants.get(randomIndex);
            copyParticipants.remove(randomIndex);
            randomIndex = (int) Math.floor(Math.random() * copyParticipants.size());
            TournamentParticipation participantB = copyParticipants.get(randomIndex);
            copyParticipants.remove(randomIndex);
            firstRoundBracket.add(new Match(participantA, participantB, this));
        }
        bracket.add(firstRoundBracket);
    }

    public Match getCurrentMatchFromTournamentParticipant(TournamentParticipation tournamentParticipation){
        if (tournamentParticipation.isEliminated() == true){
            return null;
        }
        return getCurrentBracket().stream().filter(match -> {
            if(match.getParticipantA() == tournamentParticipation || match.getParticipantB() == tournamentParticipation){
                return true;
            }else return false;
        }).findFirst().orElse(null);
    }

    public synchronized BracketDTO getBracketDTO() {
        return new BracketDTO(currentRound, bracket.stream()
            .map(round -> round.stream()
                .map(Match::toBracketMatchDTO)
                .toList())
            .toList());
    }

    public synchronized void finishTournament() {
        requireRunning();
        tournamentWinner = getCurrentBracket().get(0).determineWinner().getPlayer();
        status = TournamentStatus.FINISHED;
    }

    public synchronized Player getTournamentWinner() {
        return tournamentWinner;
    }

    public ArrayList<Match> getCurrentBracket() {
        return bracket.get(currentRound-1);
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
