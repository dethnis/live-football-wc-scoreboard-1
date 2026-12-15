package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;

class ScoreHistoryTest {

    private final Scoreboard board = new Scoreboard();

    @Test
    void newMatchHistoryIsZero() {
        board.startMatch("Mexico", "Canada");

        assertThat(board.getScoreHistory("Mexico", "Canada")).containsExactly(Score.ZERO);
    }

    @Test
    void historyRecordsEveryChangeInOrder() {
        board.startMatch("Mexico", "Canada");

        board.updateScore("Mexico", "Canada", 1, 0);
        board.updateScore("Mexico", "Canada", 2, 0);
        board.updateScore("Mexico", "Canada", 1, 0);

        assertThat(board.getScoreHistory("Mexico", "Canada"))
                .containsExactly(Score.ZERO, new Score(1, 0), new Score(2, 0), new Score(1, 0));
    }

    @Test
    void historySkipsARepeatedScore() {
        board.startMatch("Mexico", "Canada");

        board.updateScore("Mexico", "Canada", 1, 0);
        board.updateScore("Mexico", "Canada", 1, 0);

        assertThat(board.getScoreHistory("Mexico", "Canada")).containsExactly(Score.ZERO, new Score(1, 0));
    }

    @Test
    void returnedHistoryIsASnapshot() {
        board.startMatch("Mexico", "Canada");
        List<Score> history = board.getScoreHistory("Mexico", "Canada");

        board.updateScore("Mexico", "Canada", 1, 0);

        assertThat(history).containsExactly(Score.ZERO);
    }

    @Test
    void historyOfUnknownMatchFails() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.getScoreHistory("Mexico", "Canada"))
                .withMessageContaining("Mexico")
                .withMessageContaining("Canada");
    }

    @Test
    void historyWithNullTeamIsNotFound() {
        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.getScoreHistory(null, "Canada"));
    }

    @Test
    void historyIsGoneAfterFinish() {
        board.startMatch("Mexico", "Canada");
        board.finishMatch("Mexico", "Canada");

        assertThatExceptionOfType(NoSuchElementException.class)
                .isThrownBy(() -> board.getScoreHistory("Mexico", "Canada"));
    }

    @Test
    void historyIsUnmodifiable() {
        board.startMatch("Mexico", "Canada");
        List<Score> history = board.getScoreHistory("Mexico", "Canada");

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> history.add(new Score(1, 0)));
    }
}
