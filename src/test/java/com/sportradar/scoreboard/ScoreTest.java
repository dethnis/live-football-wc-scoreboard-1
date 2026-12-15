package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ScoreTest {

    @Test
    void totalIsSumOfBothSides() {
        assertThat(new Score(10, 2).total()).isEqualTo(12);
    }

    @Test
    void zeroHasNoGoals() {
        assertThat(Score.ZERO).isEqualTo(new Score(0, 0));
    }

    @Test
    void rejectsNegativeHomeGoals() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Score(-1, 0));
    }

    @Test
    void rejectsNegativeAwayGoals() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Score(0, -1));
    }

    @Test
    void printsHomeGoalsDashAwayGoals() {
        assertThat(new Score(0, 5)).hasToString("0 - 5");
    }
}
