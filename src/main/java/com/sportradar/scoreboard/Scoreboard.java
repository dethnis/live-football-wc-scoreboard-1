package com.sportradar.scoreboard;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A live football World Cup scoreboard: starts matches, updates their scores, finishes them and
 * shows the summary of those in progress.
 *
 * <p>Safe for concurrent use. Starting a match is serialised by a lock, so a team can never be in
 * two live matches. Updates and finishes do not take that lock: the {@link ConcurrentHashMap} holding
 * the live matches locks only the affected entry. Reads take no lock at all, since live matches are
 * immutable values. A summary taken during concurrent changes may mix states, for example showing a
 * just-finished match next to a just-started one.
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
        Match match = new Match(homeTeam, awayTeam, Score.ZERO, startSequence + 1, List.of(Score.ZERO));
        requireNotPlaying(homeTeam);
        requireNotPlaying(awayTeam);
        startSequence++;
        liveMatches.put(new Key(homeTeam, awayTeam), match);
    }

    /**
     * Sets the score of a live match. The score is absolute, not added to the current one, so it
     * may also be lowered to correct a mistake such as a disallowed goal.
     *
     * @param homeTeam  name of the home team, exactly as the match was started
     * @param awayTeam  name of the away team, exactly as the match was started
     * @param homeGoals the new goals of the home team
     * @param awayGoals the new goals of the away team
     * @throws IllegalArgumentException if either side has negative goals
     * @throws NoSuchElementException   if no live match has this home and away team, including when
     *                                  a name is {@code null} or blank
     */
    public void updateScore(String homeTeam, String awayTeam, int homeGoals, int awayGoals) {
        Score score = new Score(homeGoals, awayGoals);
        Match updated = liveMatches.computeIfPresent(
                new Key(homeTeam, awayTeam), (key, match) -> match.withScore(score));
        if (updated == null) {
            throw noLiveMatch(homeTeam, awayTeam);
        }
    }

    /**
     * Finishes a live match, removing it from the scoreboard. Its teams may then start new matches.
     *
     * @param homeTeam name of the home team, exactly as the match was started
     * @param awayTeam name of the away team, exactly as the match was started
     * @throws NoSuchElementException if no live match has this home and away team, including when a
     *                                name is {@code null} or blank
     */
    public void finishMatch(String homeTeam, String awayTeam) {
        if (liveMatches.remove(new Key(homeTeam, awayTeam)) == null) {
            throw noLiveMatch(homeTeam, awayTeam);
        }
    }

    /**
     * Returns every score a live match has had, oldest first: 0 - 0, then one entry per score
     * change. An update that repeats the current score is not recorded.
     *
     * @param homeTeam name of the home team, exactly as the match was started
     * @param awayTeam name of the away team, exactly as the match was started
     * @return an unmodifiable list of the match's scores, ending with the current one
     * @throws NoSuchElementException if no live match has this home and away team, including when a
     *                                name is {@code null} or blank
     */
    public List<Score> getScoreHistory(String homeTeam, String awayTeam) {
        Match match = liveMatches.get(new Key(homeTeam, awayTeam));
        if (match == null) {
            throw noLiveMatch(homeTeam, awayTeam);
        }
        return match.history();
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

    private static NoSuchElementException noLiveMatch(String homeTeam, String awayTeam) {
        return new NoSuchElementException("No live match " + homeTeam + " - " + awayTeam);
    }

    private record Key(String homeTeam, String awayTeam) {

        boolean involves(String team) {
            return homeTeam.equals(team) || awayTeam.equals(team);
        }
    }
}
