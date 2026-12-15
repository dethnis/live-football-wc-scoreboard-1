package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;

class ScoreboardTest {

    private final Scoreboard board = new Scoreboard();

    @Test
    void newScoreboardIsEmpty() {
        assertThat(board.getSummary()).isEmpty();
    }

    @Test
    void startedMatchAppearsAtZero() {
        board.startMatch("Mexico", "Canada");

        assertThat(board.getSummary())
                .containsExactly(new Match("Mexico", "Canada", Score.ZERO, 1, List.of(Score.ZERO)));
    }

    @Test
    void rejectsStartingTheSameMatchTwice() {
        board.startMatch("Mexico", "Canada");

        assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Mexico", "Canada"));
    }

    @Test
    void rejectsTeamAlreadyPlayingAtHome() {
        board.startMatch("Spain", "Brazil");

        assertThatIllegalStateException()
                .isThrownBy(() -> board.startMatch("Spain", "Italy"))
                .withMessageContaining("Spain");
        assertThat(board.getSummary()).extracting(Match::toString).containsExactly("Spain 0 - Brazil 0");
    }

    @Test
    void rejectedStartDoesNotUseAStartOrder() {
        board.startMatch("Spain", "Brazil");
        assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Spain", "Italy"));

        board.startMatch("Mexico", "Canada");

        assertThat(board.getSummary())
                .contains(new Match("Mexico", "Canada", Score.ZERO, 2, List.of(Score.ZERO)));
    }

    @Test
    void rejectsTeamAlreadyPlayingAway() {
        board.startMatch("Spain", "Brazil");

        assertThatIllegalStateException()
                .isThrownBy(() -> board.startMatch("Italy", "Brazil"))
                .withMessageContaining("Brazil");
    }

    @Test
    void rejectsLiveMatchWithTeamsReversed() {
        board.startMatch("Mexico", "Canada");

        assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Canada", "Mexico"));
    }

    @Test
    void teamNamesAreCaseSensitive() {
        board.startMatch("Spain", "Brazil");

        board.startMatch("spain", "Italy");

        assertThat(board.getSummary()).hasSize(2);
    }

    @Test
    void updateSetsAbsoluteScore() {
        board.startMatch("Mexico", "Canada");

        board.updateScore("Mexico", "Canada", 0, 5);

        assertThat(board.getSummary()).extracting(Match::toString).containsExactly("Mexico 0 - Canada 5");
    }

    @Test
    void updateCanLowerScore() {
        board.startMatch("Mexico", "Canada");
        board.updateScore("Mexico", "Canada", 2, 1);

        board.updateScore("Mexico", "Canada", 1, 1);

        assertThat(board.getSummary()).extracting(Match::toString).containsExactly("Mexico 1 - Canada 1");
    }

    @Test
    void updateOfUnknownMatchFails() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.updateScore("Mexico", "Canada", 1, 0))
                .withMessageContaining("Mexico")
                .withMessageContaining("Canada");
    }

    @Test
    void updateWithTeamsReversedFails() {
        board.startMatch("Mexico", "Canada");

        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.updateScore("Canada", "Mexico", 1, 0));
        assertThat(board.getSummary()).extracting(Match::toString).containsExactly("Mexico 0 - Canada 0");
    }

    @Test
    void updateRejectsNegativeGoals() {
        board.startMatch("Mexico", "Canada");

        assertThatIllegalArgumentException().isThrownBy(() -> board.updateScore("Mexico", "Canada", -1, 0));
        assertThat(board.getSummary()).extracting(Match::toString).containsExactly("Mexico 0 - Canada 0");
    }

    @Test
    void updateWithBlankTeamIsNotFound() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.updateScore(" ", "Canada", 1, 0));
    }

    @Test
    void finishedMatchLeavesSummary() {
        board.startMatch("Mexico", "Canada");

        board.finishMatch("Mexico", "Canada");

        assertThat(board.getSummary()).isEmpty();
    }

    @Test
    void finishOfUnknownMatchFails() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.finishMatch("Mexico", "Canada"))
                .withMessageContaining("Mexico")
                .withMessageContaining("Canada");
    }

    @Test
    void finishWithNullTeamIsNotFound() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.finishMatch(null, "Canada"));
    }

    @Test
    void finishedTeamsCanPlayAgain() {
        board.startMatch("Spain", "Brazil");
        board.finishMatch("Spain", "Brazil");

        board.startMatch("Spain", "Italy");

        assertThat(board.getSummary())
                .containsExactly(new Match("Spain", "Italy", Score.ZERO, 2, List.of(Score.ZERO)));
    }

    @Test
    void restartedMatchSortsAsMostRecent() {
        board.startMatch("Mexico", "Canada");
        board.startMatch("Spain", "Brazil");
        board.finishMatch("Mexico", "Canada");

        board.startMatch("Mexico", "Canada");

        assertThat(board.getSummary()).containsExactly(
                new Match("Mexico", "Canada", Score.ZERO, 3, List.of(Score.ZERO)),
                new Match("Spain", "Brazil", Score.ZERO, 2, List.of(Score.ZERO)));
    }

    @Test
    void summaryMatchesTheBriefsExample() {
        startWithScore("Mexico", "Canada", 0, 5);
        startWithScore("Spain", "Brazil", 10, 2);
        startWithScore("Germany", "France", 2, 2);
        startWithScore("Uruguay", "Italy", 6, 6);
        startWithScore("Argentina", "Australia", 3, 1);

        assertThat(board.getSummary()).extracting(Match::toString).containsExactly(
                "Uruguay 6 - Italy 6",
                "Spain 10 - Brazil 2",
                "Mexico 0 - Canada 5",
                "Argentina 3 - Australia 1",
                "Germany 2 - France 2");
    }

    @Test
    void summaryIsUnmodifiable() {
        board.startMatch("Mexico", "Canada");
        List<Match> summary = board.getSummary();

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> summary.add(
                        new Match("Spain", "Brazil", Score.ZERO, 2, List.of(Score.ZERO))));
    }

    @Test
    void summaryIsASnapshot() {
        board.startMatch("Mexico", "Canada");
        List<Match> summary = board.getSummary();

        board.updateScore("Mexico", "Canada", 1, 0);

        assertThat(summary).extracting(Match::toString).containsExactly("Mexico 0 - Canada 0");
    }

    private void startWithScore(String homeTeam, String awayTeam, int homeGoals, int awayGoals) {
        board.startMatch(homeTeam, awayTeam);
        board.updateScore(homeTeam, awayTeam, homeGoals, awayGoals);
    }
}
