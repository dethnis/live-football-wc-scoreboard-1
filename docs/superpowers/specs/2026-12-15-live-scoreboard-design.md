# Live Scoreboard: design

## Intent

A small Java library (Maven, no runtime dependencies) for a live football World Cup scoreboard,
submitted as a Sportradar coding exercise. It is reviewed like a team-mate's pull request and
defended in an interview, so every decision must be explainable. Full brief: `CLAUDE.md`.

## Goals

- Start a match, update its score, finish it, and get a summary of live matches ordered by total
  score descending, ties going to the most recently started.
- Extra operation: `getScoreHistory(home, away)`, in its own commit.
- Safe with at least one writer thread and one reader thread at the same time; open to more writers.

## Non-goals

- Persistence, UI, network, finished-match storage, timestamps, `main` method.

## Decisions (made with the user)

- Matches are identified by home and away team names; no ids.
- Score history: starts at 0–0, one entry per score change (a repeated identical score is skipped),
  available only while the match is live.
- Score history is stored on `Match` (`List<Score> history`), like the start order.
- Approach 1: immutable `Match` values; the summary sorts on read.
- Live matches are held in a `ConcurrentHashMap`, so readers never see
  `ConcurrentModificationException`.

## Toolchain (decided by the user)

- Java 25, Maven. Tests: JUnit 6 (Jupiter) + AssertJ. No runtime dependencies.

## Rules

- Team names are non-blank; home and away differ; a team is in at most one live match.
- Scores are non-negative; `updateScore` sets the absolute score.
- Unknown match on update, finish or history: exception. Invalid input: `IllegalArgumentException`;
  a `null` team name on start: `NullPointerException`.

## API sketch

```java
public final class Scoreboard {
    public void startMatch(String home, String away);
    public void updateScore(String home, String away, int homeGoals, int awayGoals);
    public void finishMatch(String home, String away);
    public List<Match> getSummary();
    public List<Score> getScoreHistory(String home, String away); // extra feature, own commit
}
```

`Score` and `Match` (home team, away team, score, start order, score history) are the only public
records. `Match` carries its start order so the summary can break ties; it is assigned by the
scoreboard. The map key is a private record of the two team names inside `Scoreboard`.

## Concurrency (agreed with the user)

- `updateScore` uses `computeIfPresent`, which is atomic per match.
- `finishMatch` uses `remove`.
- `startMatch` is `synchronized`: the check that neither team is already playing and the insert
  happen as one step. The check already rules out an existing entry (including a duplicate or
  reversed pair), so the insert is a plain `put`. The lock also assigns the start sequence number.
- Readers take no lock. The summary is weakly consistent across matches, and each match is always
  consistent on its own.

## Branches and PRs

- Core library: branch `live-scoreboard`, PR into `main`.
- Score history feature: branch `score-history` from `live-scoreboard`, PR into `live-scoreboard`.
- PRs are opened, never merged by the AI.

## Left to the builder

- Exception types and messages, map key type, test layout, `toString` format.
