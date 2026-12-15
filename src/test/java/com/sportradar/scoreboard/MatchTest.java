package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class MatchTest {

    @Test
    void readsLikeAScoreboardLine() {
        assertThat(new Match("Uruguay", "Italy", new Score(6, 6), 1, List.of(new Score(6, 6))))
                .hasToString("Uruguay 6 - Italy 6");
    }

    @Test
    void rejectsNullHomeTeam() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match(null, "Italy", Score.ZERO, 1, List.of(Score.ZERO)));
    }

    @Test
    void rejectsNullAwayTeam() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match("Uruguay", null, Score.ZERO, 1, List.of(Score.ZERO)));
    }

    @Test
    void rejectsBlankHomeTeam() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match(" ", "Italy", Score.ZERO, 1, List.of(Score.ZERO)))
                .withMessageContaining("Italy");
    }

    @Test
    void rejectsBlankAwayTeam() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Uruguay", "  ", Score.ZERO, 1, List.of(Score.ZERO)))
                .withMessageContaining("Uruguay");
    }

    @Test
    void rejectsSameTeamTwice() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Spain", Score.ZERO, 1, List.of(Score.ZERO)))
                .withMessageContaining("Spain");
    }

    @Test
    void rejectsNullScore() {
        assertThatNullPointerException()
                .isThrownBy(() -> new Match("Spain", "Italy", null, 1, List.of(Score.ZERO)));
    }

    @Test
    void rejectsNullHistory() {
        assertThatNullPointerException().isThrownBy(() -> new Match("Spain", "Italy", Score.ZERO, 1, null));
    }

    @Test
    void rejectsNullScoreInHistory() {
        List<Score> history = Arrays.asList(null, Score.ZERO);

        assertThatNullPointerException().isThrownBy(() -> new Match("Spain", "Italy", Score.ZERO, 1, history));
    }

    @Test
    void rejectsNonPositiveStartOrder() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Italy", Score.ZERO, 0, List.of(Score.ZERO)))
                .withMessageContaining("Spain")
                .withMessageContaining("Italy");
    }

    @Test
    void rejectsEmptyHistory() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Italy", Score.ZERO, 1, List.of()))
                .withMessageContaining("Spain")
                .withMessageContaining("Italy");
    }

    @Test
    void rejectsHistoryNotEndingInScore() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Italy", new Score(1, 0), 1, List.of(Score.ZERO)))
                .withMessageContaining("Spain")
                .withMessageContaining("Italy");
    }
}
