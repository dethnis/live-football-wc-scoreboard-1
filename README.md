# Live Football World Cup Scoreboard

## Assumptions

- The scoreboard is an in-memory library used inside one process. No persistence, network or UI.
- Consumers run Java 25 or later.
- A match is identified by its home and away team. A team can be in at most one match in progress.
- "Update the score" sets the absolute score (home, away), not an increment. That is how a live
  data feed reports scores, and it lets an operator correct a wrong goal.
- Scores are non-negative integers. Team names are non-blank, and home and away must differ.
- A finished match is removed from the scoreboard and no longer appears in the summary.
- Team names are compared exactly: `"Spain"` and `"spain"` are different teams. Normalising names
  (case, accents, aliases) belongs to the data feed that supplies them, not the scoreboard.
- A match has a direction: Mexico–Canada and Canada–Mexico are different, so updating with the teams
  reversed fails instead of silently swapping the score.

## Reasoning

- Callers refer to a match by its home and away team names, e.g.
  `updateScore("Mexico", "Canada", 0, 5)`, not by a returned id. This matches the brief's wording, and
  the one-live-match-per-team rule already makes the pair unique, so an id would add a type without
  adding safety.
- Extra operation: **score history**. Each match records its sequence of scores, and the scoreboard
  exposes it with `getScoreHistory(home, away)`. Chosen because live scores get corrected (for
  example a goal disallowed by VAR), and the history shows how a score got where it is.
- Score history starts at 0–0 and gains one entry per score change. An update that repeats the
  current score (for example a feed resending 1–0) is not recorded, so the history shows only real
  changes and a resend never looks like a goal. History is available only while the match is in
  progress, which keeps the scoreboard a board of live matches only.
- Summary ordering is total score descending, then most recently started first. Order of start is
  tracked with a sequence number, not a timestamp, so two matches started in the same millisecond
  still sort deterministically.
- Matches are immutable values. An update builds a new `Match` and swaps it into the board, so
  anything returned to a caller is a snapshot the board never changes afterwards.
- Live matches are held in a `ConcurrentHashMap`. At minimum one writer and one reader must work at
  the same time, and readers iterate it without `ConcurrentModificationException`. Score updates use
  `computeIfPresent`, which is atomic per match. Reads take no lock.
- `startMatch` is `synchronized`, so the check that neither team is playing and the insert happen as
  one step. The check already rules out an existing entry, so a plain `put` is enough. The lock is
  what keeps "a team is in at most one live match" true with any number of writers: `Spain–Brazil`
  and `Spain–Italy` started at the same moment by two threads are different map keys, so no per-key
  atomic operation could stop that.
- Public values are two records: `Score` and `Match` (home team, away team, score, start order,
  score history). `Match` carries its start order so the summary can break ties; it is assigned by the
  scoreboard.
- `Match` cannot be the map key: records compare every field, so a match would stop equalling its key
  once its score changes. The key is a private record of the two team names inside `Scoreboard`,
  invisible to callers. A public `Fixture` (team pair) type was considered and dropped: it added a type
  and made callers write `match.fixture().homeTeam()` for no gain.
- Team names are validated in one place, the `Match` constructor, which runs whenever a match
  is created.
- Errors use standard JDK exceptions: `NullPointerException` for a null team name when starting a
  match, `IllegalArgumentException` for invalid input, `IllegalStateException` when a team is already
  playing, `NoSuchElementException` for an unknown match. Callers already know these types, and none
  of them needs extra data a custom type would carry.
- Tests go through the public API only. `Match.withScore` is package-private, so its behaviour is
  covered through `Scoreboard` (updates keep a match's start order, which the brief's example relies on
  to break its tie, and a repeated score leaves the history unchanged).
- The summary sorts a snapshot of the live matches on every call. With a World Cup's handful of live
  matches this is cheap, and simpler than keeping a sorted structure up to date.
- The brief's example is an automated acceptance test that pins the exact expected order.

## Trade-offs

- A negative score fails with a message showing the goals but not the teams, because `Score` does not
  know which match it belongs to. Adding the teams would mean catching and re-throwing in
  `updateScore`; the caller already knows which match it was updating.
- Simplicity over generality: no pluggable storage or event model, since the brief asks for a
  simple library.
- Java 25 (current LTS) with JUnit 6 and AssertJ for tests: modern language features and readable
  assertions, at the cost of excluding consumers on older JDKs. No runtime dependencies, so the
  library adds nothing to a consumer's classpath.
- Build quality gate is the compiler alone (`-Xlint:all -Werror`): warnings fail the build without
  adding a plugin. Coverage thresholds (JaCoCo), formatting (Spotless) and bug-pattern checks
  (Error Prone) were left out to keep the build small; test completeness and style rely on review.
- Lookups (`updateScore`, `finishMatch`, `getScoreHistory`) do not validate team names. A blank or
  misspelt name fails as "match not found" rather than "invalid name": slightly less precise, but no
  second copy of the rules.
- Team names as the key: every call repeats both names, and a misspelt name fails with "match not
  found" instead of being caught at compile time. Accepted for the smaller API.
- The summary is weakly consistent: during concurrent updates it may show one match before its
  latest update and another after. Each match on its own is always consistent. A fully consistent
  snapshot would need a lock that blocks readers.
- Starting matches is serialised by one lock. Updates and finishes do not take it (the map locks only
  the affected entry), and reads take no lock at all. Matches start rarely, so this costs nothing in
  practice. An alternative without that lock (a second map from team to match, claimed with
  `putIfAbsent` and rolled back on conflict) was rejected as more code and two maps to keep in step.
- `startMatch` is a `synchronized` method, so it locks on the `Scoreboard` instance: outside code
  that synchronizes on the same instance would delay match starts. A private lock object would rule
  that out; the plain synchronized method was kept because it is the simplest form to read.
- Start order is visible on the public `Match` and part of its equality, so two matches with the
  same teams and score but started at different times are not equal. Accepted to avoid an internal
  wrapper type.
- Score history is part of the public `Match`, so every summary line carries it and `Match` equality
  includes it. Accepted to avoid a wrapper type or a second map.
- Score history is lost when a match finishes. Keeping it would mean storing finished matches or
  returning them from `finishMatch`; neither was needed for a live board.
- Score history is a list of changes, not a log of every update received: a repeated score leaves no
  trace, so the history cannot show how often the feed resent it.
- Score history has no timestamps, only order. Timestamps would need an injectable clock to keep
  tests deterministic.
- Each update copies the history list, so a match with n score changes costs O(n²) copying in total.
  Fine for football's handful of goals per match.

## Extra feature: score history

Each match keeps the history of its score, stored in the match itself. `getScoreHistory(String homeTeam, String awayTeam)` returns it for a live match.

- History starts at 0–0, and every score change appends one entry, corrections included (0–0, 1–0, 0–0 shows a disallowed goal); repeating the current score adds nothing.
- Entries carry no timestamps. Order alone tells the story, and history stays a plain list of scores.
- Finishing a match removes it together with its history. The scoreboard holds live matches only.

Why: I added it because it fits nicely into the live scoreboard.
