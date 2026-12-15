package com.sportradar.scoreboard;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A live football World Cup scoreboard: starts matches and shows the summary of those in progress.
 *
 * <p>Safe for concurrent use. Starting a match is serialised by a lock, so a team can never be in
 * two live matches. Reads take no lock at all, since live matches are immutable values. A summary
 * taken during concurrent changes may mix states.
 */
public final class Scoreboard {

    private static final Comparator<Match> SUMMARY_ORDER = Comparator
            .comparingInt((Match match) -> match.score().total()).reversed()
            .thenComparing(Match::startOrder, Comparator.reverseOrder());

    private final Map<Key, Match> liveMatches = new ConcurrentHashMap<>();
    // Guarded by this: only read and written inside the synchronized startMatch.
    private long startSequence;

    /**
     * Starts a match with score 0 - 0.
     *
     * @param homeTeam name of the home team
     * @param awayTeam name of the away team
     * @throws NullPointerException     if a team is {@code null}
     * @throws IllegalArgumentException if a team name is blank or both teams are the same
     * @throws IllegalStateException    if either team is already in a live match
     */
    public synchronized void startMatch(String homeTeam, String awayTeam) {
        Match match = new Match(homeTeam, awayTeam, Score.ZERO, startSequence + 1);
        requireNotPlaying(homeTeam);
        requireNotPlaying(awayTeam);
        startSequence++;
        liveMatches.put(new Key(homeTeam, awayTeam), match);
    }

    /**
     * Returns the matches in progress, ordered by total score, highest first. Matches with the same
     * total score are ordered by start, most recently started first.
     *
     * @return an unmodifiable snapshot of the live matches, unchanged by later updates; never
     *         {@code null}
     */
    public List<Match> getSummary() {
        return liveMatches.values().stream().sorted(SUMMARY_ORDER).toList();
    }

    private void requireNotPlaying(String team) {
        if (liveMatches.keySet().stream().anyMatch(key -> key.involves(team))) {
            throw new IllegalStateException(team + " is already playing in a live match");
        }
    }

    private record Key(String homeTeam, String awayTeam) {

        boolean involves(String team) {
            return homeTeam.equals(team) || awayTeam.equals(team);
        }
    }
}
