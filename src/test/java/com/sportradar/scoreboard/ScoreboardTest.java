package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.List;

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

        assertThat(board.getSummary()).containsExactly(new Match("Mexico", "Canada", Score.ZERO, 1));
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

        assertThat(board.getSummary()).contains(new Match("Mexico", "Canada", Score.ZERO, 2));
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
    void summaryIsUnmodifiable() {
        board.startMatch("Mexico", "Canada");
        List<Match> summary = board.getSummary();

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> summary.add(new Match("Spain", "Brazil", Score.ZERO, 2)));
    }
}
