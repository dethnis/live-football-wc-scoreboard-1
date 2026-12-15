package com.sportradar.scoreboard;

/**
 * The goals scored by the home and away teams of one match. Immutable and thread-safe.
 *
 * @param homeGoals goals scored by the home team, never negative
 * @param awayGoals goals scored by the away team, never negative
 */
public record Score(int homeGoals, int awayGoals) {

    /** The score of a match that has just started. */
    public static final Score ZERO = new Score(0, 0);

    /**
     * Creates a score.
     *
     * @throws IllegalArgumentException if either side has negative goals
     */
    public Score {
        if (homeGoals < 0 || awayGoals < 0) {
            throw new IllegalArgumentException(
                    "Goals must not be negative, but were " + homeGoals + " - " + awayGoals);
        }
    }

    /**
     * Returns the goals of both teams together, which orders the scoreboard summary.
     *
     * @return home goals plus away goals
     */
    public int total() {
        return homeGoals + awayGoals;
    }

    /**
     * Returns the score as shown on the scoreboard, home goals first.
     *
     * @return the score in the form {@code "0 - 5"}
     */
    @Override
    public String toString() {
        return "%d - %d".formatted(homeGoals, awayGoals);
    }
}
