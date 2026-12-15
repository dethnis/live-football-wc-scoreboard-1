package com.sportradar.scoreboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class ScoreboardConcurrencyTest {

    private static final int WRITER_ROUNDS = 3_000;
    private static final int MIN_SNAPSHOTS_DURING_WRITES = 100;

    private final Scoreboard board = new Scoreboard();

    @Test
    @Timeout(5)
    void readerNeverFailsWhileWriterUpdates() throws Exception {
        board.startMatch("Mexico", "Canada");
        board.startMatch("Spain", "Brazil");
        CountDownLatch readerStarted = new CountDownLatch(1);
        AtomicInteger snapshotsTaken = new AtomicInteger();

        // Platform threads: the busy reader would starve the writer on a single virtual-thread carrier.
        try (var executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> writer = executor.submit(() -> {
                readerStarted.await();
                return writeRounds(snapshotsTaken);
            });
            Future<?> reader = executor.submit(() -> {
                do {
                    List<Match> summary = board.getSummary();
                    readerStarted.countDown();
                    assertIsConsistent(summary);
                    snapshotsTaken.incrementAndGet();
                } while (!writer.isDone() && !Thread.currentThread().isInterrupted());
                return null;
            });

            try {
                reader.get(4, TimeUnit.SECONDS);
            } finally {
                writer.cancel(true); // a failed reader would leave the writer waiting for snapshots
            }
            assertThat(writer.get(4, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(MIN_SNAPSHOTS_DURING_WRITES);
        }
        assertThat(board.getSummary()).extracting(Match::toString).containsExactly(
                "Mexico " + WRITER_ROUNDS + " - Canada " + WRITER_ROUNDS,
                "Spain 0 - Brazil 0");
    }

    @RepeatedTest(200)
    @Timeout(5)
    void onlyOneMatchStartsWhenTwoThreadsClaimTheSameTeam() {
        CountDownLatch go = new CountDownLatch(1);
        List<Future<?>> starts;

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            starts = List.of(
                    executor.submit(() -> startOnSignal(go, "Spain", "Brazil")),
                    executor.submit(() -> startOnSignal(go, "Spain", "Italy")));
            go.countDown();
        }

        assertThat(starts).filteredOn(start -> start.state() == Future.State.SUCCESS).hasSize(1);
        assertThat(starts).filteredOn(start -> start.state() == Future.State.FAILED)
                .singleElement()
                .extracting(Future::exceptionNow)
                .isInstanceOf(IllegalStateException.class);
        assertThat(board.getSummary()).singleElement().extracting(Match::homeTeam).isEqualTo("Spain");
    }

    private static void assertIsConsistent(List<Match> summary) {
        assertThat(summary).extracting(Match::toString).contains("Spain 0 - Brazil 0");
        // The writer always sets equal goals, so unequal ones would show a torn update.
        assertThat(summary).filteredOn(match -> match.homeTeam().equals("Mexico"))
                .singleElement()
                .satisfies(match -> assertThat(match.score().homeGoals()).isEqualTo(match.score().awayGoals()));
    }

    /**
     * Writes until it has done {@link #WRITER_ROUNDS} rounds and the reader has checked enough snapshots,
     * so the reader is guaranteed to overlap the writes. Ends at Mexico–Canada {@link #WRITER_ROUNDS}
     * all. Returns the number of snapshots the reader checked while it ran.
     */
    private int writeRounds(AtomicInteger snapshotsTaken) {
        int snapshotsBefore = snapshotsTaken.get();
        int goals = 0;
        while ((goals < WRITER_ROUNDS || snapshotsTaken.get() - snapshotsBefore < MIN_SNAPSHOTS_DURING_WRITES)
                && !Thread.currentThread().isInterrupted()) {
            goals++;
            board.updateScore("Mexico", "Canada", goals, goals);
            board.startMatch("Germany", "France");
            board.finishMatch("Germany", "France");
        }
        board.updateScore("Mexico", "Canada", WRITER_ROUNDS, WRITER_ROUNDS);
        return snapshotsTaken.get() - snapshotsBefore;
    }

    private Void startOnSignal(CountDownLatch go, String homeTeam, String awayTeam) throws InterruptedException {
        go.await();
        board.startMatch(homeTeam, awayTeam);
        return null;
    }
}
