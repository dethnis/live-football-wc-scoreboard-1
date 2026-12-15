package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class MatchTest {

    @Test
    void readsLikeAScoreboardLine() {
        assertThat(new Match("Uruguay", "Italy", new Score(6, 6), 1)).hasToString("Uruguay 6 - Italy 6");
    }

    @Test
    void rejectsNullHomeTeam() {
        assertThatNullPointerException().isThrownBy(() -> new Match(null, "Italy", Score.ZERO, 1));
    }

    @Test
    void rejectsNullAwayTeam() {
        assertThatNullPointerException().isThrownBy(() -> new Match("Uruguay", null, Score.ZERO, 1));
    }

    @Test
    void rejectsBlankHomeTeam() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match(" ", "Italy", Score.ZERO, 1))
                .withMessageContaining("Italy");
    }

    @Test
    void rejectsBlankAwayTeam() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Uruguay", "  ", Score.ZERO, 1))
                .withMessageContaining("Uruguay");
    }

    @Test
    void rejectsSameTeamTwice() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Spain", Score.ZERO, 1))
                .withMessageContaining("Spain");
    }

    @Test
    void rejectsNullScore() {
        assertThatNullPointerException().isThrownBy(() -> new Match("Spain", "Italy", null, 1));
    }

    @Test
    void rejectsNonPositiveStartOrder() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Match("Spain", "Italy", Score.ZERO, 0))
                .withMessageContaining("Spain")
                .withMessageContaining("Italy");
    }
}
