package com.sportradar.scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A match between two teams, its current score and the scores it went through. Immutable and
 * thread-safe.
 *
 * <p>Team names are compared exactly: case and whitespace matter.
 *
 * @param homeTeam   name of the home team, never blank
 * @param awayTeam   name of the away team, never blank and different from the home team
 * @param score      the current score, never {@code null}
 * @param startOrder the order in which matches were started on the scoreboard, from 1; a higher value
 *                   means started later. Assigned by {@link Scoreboard} and used to break summary ties.
 * @param history    every score the match has had, oldest first, ending with the current score;
 *                   unmodifiable
 */
public record Match(String homeTeam, String awayTeam, Score score, long startOrder, List<Score> history) {

    /**
     * Creates a match.
     *
     * @throws NullPointerException     if a team, the score, the history or a score in it is
     *                                  {@code null}
     * @throws IllegalArgumentException if a team name is blank, both teams are the same, the start
     *                                  order is not positive or the history does not end with the score
     */
    public Match {
        Objects.requireNonNull(homeTeam, "Home team must not be null");
        Objects.requireNonNull(awayTeam, "Away team must not be null");
        Objects.requireNonNull(score, "Score must not be null");
        if (homeTeam.isBlank() || awayTeam.isBlank()) {
            throw new IllegalArgumentException(
                    "Team names must not be blank, but were '" + homeTeam + "' and '" + awayTeam + "'");
        }
        if (homeTeam.equals(awayTeam)) {
            throw new IllegalArgumentException("A team cannot play itself, but both teams were " + homeTeam);
        }
        if (startOrder < 1) {
            throw new IllegalArgumentException(
                    "Start order must be positive, but was " + startOrder + " for " + homeTeam + " - " + awayTeam);
        }
        history = List.copyOf(Objects.requireNonNull(history, "History must not be null"));
        if (history.isEmpty() || !history.getLast().equals(score)) {
            throw new IllegalArgumentException(
                    "History must end with the score " + score + ", but was " + history
                            + " for " + homeTeam + " - " + awayTeam);
        }
    }

    Match withScore(Score newScore) {
        if (newScore.equals(score)) {
            return this;
        }
        List<Score> newHistory = new ArrayList<>(history);
        newHistory.add(newScore);
        return new Match(homeTeam, awayTeam, newScore, startOrder, newHistory);
    }

    /**
     * Returns the match as shown on the scoreboard, home team first.
     *
     * @return the match in the form {@code "Uruguay 6 - Italy 6"}
     */
    @Override
    public String toString() {
        return "%s %d - %s %d".formatted(homeTeam, score.homeGoals(), awayTeam, score.awayGoals());
    }
}
