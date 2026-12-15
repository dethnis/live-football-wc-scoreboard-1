# Live Scoreboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A thread-safe, in-memory Java library for a live football World Cup scoreboard, plus a
score-history feature delivered in its own commit and PR.

**Architecture:** Immutable value records (`Score`, `Match`) and one public service class
`Scoreboard` that keeps live matches in a `ConcurrentHashMap<Key, LiveMatch>`, where `Key` is a
private record of the two team names nested in `Scoreboard`. Updates swap in a
new immutable value; the summary sorts a snapshot on every read.

**Tech Stack:** Java 25, Maven, JUnit 6 (Jupiter, BOM 6.1.3), AssertJ 3.27.7.

**Spec:** `docs/superpowers/specs/2026-12-15-live-scoreboard-design.md` (requirements in `CLAUDE.md`).

## Global Constraints

- `maven.compiler.release` 25; compiler args `-Xlint:all -Werror`; no runtime dependencies.
- Test deps only: `org.junit:junit-bom:6.1.3` (import), `junit-jupiter`, `org.assertj:assertj-core:3.27.7`.
  Plugins: `maven-compiler-plugin` 3.16.0, `maven-surefire-plugin` 3.7.0.
- Coordinates (decided by the user): groupId `com.sportradar.scoreboard`, artifactId `live-football-wc-scoreboard`,
  version `1.0.0-SNAPSHOT`, package `com.sportradar.scoreboard`.
- Assertions with AssertJ only. Follow "Quality and Clean Code" in `CLAUDE.md`.
- Exceptions (JDK types only). Team names are validated only by `Match` (so only in `startMatch`):
  `null` → `NullPointerException`; blank name or same team twice → `IllegalArgumentException`.
  Negative goals → `IllegalArgumentException`; match or team already live → `IllegalStateException`.
  Lookups (`updateScore`, `finishMatch`, `getScoreHistory`) do not validate names: any name pair with
  no live match, including blank, → `NoSuchElementException`. Messages name the teams.
- Team names are compared exactly (case- and whitespace-sensitive); no normalisation.
- Every task commits README.md changes (only if a decision was made or changed) with the code.
  AI.md is updated as the session goes but **never staged in task commits**; it is committed once,
  in Task 9. Tasks 1–7 on branch `live-scoreboard`; Task 8 on `score-history`. Never merge PRs.
- Verify command for every task: `mvn -q verify` → exit code 0.

## Review Focus

1. Teams reversed: `updateScore("Canada", "Mexico", …)` for a live Mexico–Canada must throw
   `NoSuchElementException`, not silently update. → Task 4.
2. Score correction: lowering a score (2–1 → 1–1, goal disallowed) must be accepted. → Task 4.
3. Returned summary is a snapshot: unmodifiable, and unchanged by later updates. → Task 6.
4. Re-starting a finished match works and counts as most recently started. → Task 5.
5. Case-different names (`"spain"` vs `"Spain"`) are different teams, as documented. → Task 3.
6. A blank name passed to a lookup fails as "not found", not with a crash. → Task 4.

---

### Task 1: Maven project and `Score`

**Files:**
- Create: `pom.xml`
- Create: `src/main/java/com/sportradar/scoreboard/Score.java`
- Test: `src/test/java/com/sportradar/scoreboard/ScoreTest.java`

**Interfaces:**
- Produces: `public record Score(int homeGoals, int awayGoals)`, `int total()`,
  `public static final Score ZERO`, `toString()` → `"0 - 5"` format `"%d - %d"`.

- [ ] **Step 1: Write `pom.xml`** with the coordinates, versions and compiler args from Global Constraints.
- [ ] **Step 2: Write the failing tests**

```java
@Test void totalIsSumOfBothSides()          { assertThat(new Score(10, 2).total()).isEqualTo(12); }
@Test void zeroHasNoGoals()                 { assertThat(Score.ZERO).isEqualTo(new Score(0, 0)); }
@Test void rejectsNegativeHomeGoals()       { assertThatIllegalArgumentException().isThrownBy(() -> new Score(-1, 0)); }
@Test void rejectsNegativeAwayGoals()       { assertThatIllegalArgumentException().isThrownBy(() -> new Score(0, -1)); }
```

- [ ] **Step 3: Run** `mvn -q verify` → FAIL (`Score` does not exist).
- [ ] **Step 4: Implement `Score`**; validation in the compact constructor.
- [ ] **Step 5: Run** `mvn -q verify` → PASS.
- [ ] **Step 6: Commit** `pom.xml`, `Score.java`, `ScoreTest.java`: "Add Maven build and Score value".

### Task 2: `Match`

**Files:**
- Create: `src/main/java/com/sportradar/scoreboard/Match.java`
- Test: `src/test/java/com/sportradar/scoreboard/MatchTest.java`

**Interfaces:**
- Consumes: `Score`.
- Produces: `public record Match(String homeTeam, String awayTeam, Score score)` with
  `toString()` → `"Uruguay 6 - Italy 6"`. The only place team names are validated.

- [ ] **Step 1: Write the failing tests**

```java
@Test void readsLikeAScoreboardLine() {
    assertThat(new Match("Uruguay", "Italy", new Score(6, 6))).hasToString("Uruguay 6 - Italy 6");
}
@Test void rejectsNullHomeTeam()   { assertThatNullPointerException().isThrownBy(() -> new Match(null, "Italy", Score.ZERO)); }
@Test void rejectsBlankAwayTeam()  { assertThatIllegalArgumentException().isThrownBy(() -> new Match("Uruguay", "  ", Score.ZERO)); }
@Test void rejectsSameTeamTwice()  { assertThatIllegalArgumentException().isThrownBy(() -> new Match("Spain", "Spain", Score.ZERO)); }
@Test void rejectsNullScore()      { assertThatNullPointerException().isThrownBy(() -> new Match("Spain", "Italy", null)); }
```

- [ ] **Step 2: Run** `mvn -q verify` → FAIL.
- [ ] **Step 3: Implement `Match`**; validation in the compact constructor, `Objects.requireNonNull` with a message for nulls.
- [ ] **Step 4: Run** `mvn -q verify` → PASS.
- [ ] **Step 5: Commit**: "Add Match value".

### Task 3: `Scoreboard.startMatch` and basic `getSummary`

**Files:**
- Create: `src/main/java/com/sportradar/scoreboard/Scoreboard.java` (public, final, class Javadoc states thread-safety)
- Create: `src/main/java/com/sportradar/scoreboard/LiveMatch.java` (package-private)
- Test: `src/test/java/com/sportradar/scoreboard/ScoreboardTest.java`

**Interfaces:**
- Consumes: `Match`, `Score`.
- Produces: `public void startMatch(String homeTeam, String awayTeam)`, `public List<Match> getSummary()`;
  `private record Key(String homeTeam, String awayTeam)` nested in `Scoreboard` (no validation);
  `record LiveMatch(Match match, long startOrder)` (Task 4 adds `LiveMatch withScore(Score score)`).

- [ ] **Step 1: Write the failing tests**

```java
@Test void newScoreboardIsEmpty()                     { assertThat(board.getSummary()).isEmpty(); }
@Test void startedMatchAppearsAtZero()                { board.startMatch("Mexico", "Canada");
    assertThat(board.getSummary()).containsExactly(new Match("Mexico", "Canada", Score.ZERO)); }
@Test void rejectsStartingTheSameMatchTwice()         { board.startMatch("Mexico", "Canada");
    assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Mexico", "Canada")); }
@Test void rejectsTeamAlreadyPlayingAtHome()          { board.startMatch("Spain", "Brazil");
    assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Spain", "Italy")).withMessageContaining("Spain"); }
@Test void rejectsTeamAlreadyPlayingAway()            { board.startMatch("Spain", "Brazil");
    assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Italy", "Brazil")); }
@Test void rejectsLiveMatchWithTeamsReversed()        { board.startMatch("Mexico", "Canada");
    assertThatIllegalStateException().isThrownBy(() -> board.startMatch("Canada", "Mexico")); }
@Test void teamNamesAreCaseSensitive()                { board.startMatch("Spain", "Brazil");
    board.startMatch("spain", "Italy"); assertThat(board.getSummary()).hasSize(2); }
```

- [ ] **Step 2: Run** `mvn -q verify` → FAIL.
- [ ] **Step 3: Implement.** `startMatch` is `synchronized`: build the `Match` first (validates names),
  check no live match contains either team, then
  `computeIfAbsent(new Key(homeTeam, awayTeam), key -> new LiveMatch(match, ++startSequence))`.
  `getSummary` maps `LiveMatch::match` to `toList()` (ordering comes in Task 6).
- [ ] **Step 4: Run** `mvn -q verify` → PASS.
- [ ] **Step 5: Commit**: "Start matches on the scoreboard".

### Task 4: `updateScore`

**Files:** Modify `Scoreboard.java`, `LiveMatch.java`; Test `ScoreboardTest.java`.

**Interfaces:** Produces `public void updateScore(String homeTeam, String awayTeam, int homeGoals, int awayGoals)`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void updateSetsAbsoluteScore()        // start Mexico–Canada, update 0,5 → summary shows "Mexico 0 - Canada 5"
@Test void updateCanLowerScore()            // update 2,1 then 1,1 → summary shows 1 - 1
@Test void updateOfUnknownMatchFails()      // assertThatExceptionOfType(NoSuchElementException.class) … withMessageContaining("Mexico")
@Test void updateWithTeamsReversedFails()   // live Mexico–Canada; updateScore("Canada","Mexico",1,0) → NoSuchElementException
@Test void updateRejectsNegativeGoals()     // IllegalArgumentException; score stays 0 - 0
@Test void updateWithBlankTeamIsNotFound()  // updateScore(" ", "Canada", 1, 0) → NoSuchElementException
```

- [ ] **Step 2: Run** `mvn -q verify` → FAIL.
- [ ] **Step 3: Implement** with `computeIfPresent(key, (k, live) -> live.withScore(score))`;
  a `null` result means unknown → `NoSuchElementException`. Build `Score` before touching the map.
- [ ] **Step 4: Run** `mvn -q verify` → PASS.
- [ ] **Step 5: Commit**: "Update match scores".

### Task 5: `finishMatch`

**Files:** Modify `Scoreboard.java`; Test `ScoreboardTest.java`.

**Interfaces:** Produces `public void finishMatch(String homeTeam, String awayTeam)`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void finishedMatchLeavesSummary()           // start, finish → summary empty
@Test void finishOfUnknownMatchFails()            // NoSuchElementException
@Test void finishedTeamsCanPlayAgain()            // start Spain–Brazil, finish, start Spain–Italy → succeeds
@Test void restartedMatchCountsAsMostRecent()     // start A–B, start C–D, finish A–B, start A–B
                                                  // → summary (all 0-0) is [A–B, C–D]
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** with `remove(key)`; `null` → `NoSuchElementException`.
- [ ] **Step 4: Run** → PASS. **Step 5: Commit**: "Finish matches".

### Task 6: Summary ordering and the brief's example

**Files:** Modify `Scoreboard.java`; Test `ScoreboardTest.java`.

- [ ] **Step 1: Write the failing tests**

```java
@Test void summaryMatchesTheBriefsExample() {
    // start in order and update: Mexico 0-5 Canada, Spain 10-2 Brazil, Germany 2-2 France,
    // Uruguay 6-6 Italy, Argentina 3-1 Australia
    assertThat(board.getSummary()).extracting(Match::toString).containsExactly(
        "Uruguay 6 - Italy 6", "Spain 10 - Brazil 2", "Mexico 0 - Canada 5",
        "Argentina 3 - Australia 1", "Germany 2 - France 2");
}
@Test void summaryIsUnmodifiable()        // assertThatThrownBy(() -> summary.add(…)).isInstanceOf(UnsupportedOperationException.class)
@Test void summaryIsASnapshot()           // take summary, then updateScore → earlier list still shows 0 - 0
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** the comparator:
  `comparingInt(total).reversed().thenComparing(startOrder, reverseOrder())`, sort, map, `toList()`.
- [ ] **Step 4: Run** → PASS. **Step 5: Commit**: "Order summary by total score, then most recent start".

### Task 7: Concurrent use

**Files:** Test `src/test/java/com/sportradar/scoreboard/ScoreboardConcurrencyTest.java`; fix `Scoreboard.java` only if a test fails.

- [ ] **Step 1: Write the tests** (virtual-thread executor, `CountDownLatch` to release threads together)

```java
@Test void readerNeverFailsWhileWriterUpdates()
    // writer: 10_000 updates/starts/finishes; reader loops getSummary until writer is done
    // assert no exception from either; final summary equals the writer's expected final state
@RepeatedTest(200) void onlyOneMatchStartsWhenTwoThreadsClaimTheSameTeam()
    // fresh board; threads start Spain–Brazil and Spain–Italy at once
    // assert exactly one succeeded, one threw IllegalStateException, summary has 1 match with Spain
```

- [ ] **Step 2: Run** `mvn -q verify` → PASS (design already handles it; a failure here is a real bug: fix, don't weaken the test).
- [ ] **Step 3: Commit**: "Prove scoreboard is safe for concurrent use". Push; mark PR #1 ready for review.

### Task 8: Score history (extra feature, own branch, own commit)

**Files:** Modify `Match.java`, `Scoreboard.java`, existing tests that construct `Match`, README.md
(add back the text saved in `.superpowers/sdd/2026-12-15-live-scoreboard/score-history-readme.md`,
plus the trade-off below); Test `ScoreHistoryTest.java`, `MatchTest.java`.

**Interfaces** (user decision: history lives on `Match`; `LiveMatch` no longer exists):
- `public record Match(String homeTeam, String awayTeam, Score score, long startOrder, List<Score> history)`.
  Compact constructor stores `List.copyOf(history)`; rejects an empty history or one whose last entry
  is not `score` (`IllegalArgumentException`, naming the teams). `toString()` unchanged.
- `Match.withScore(Score score)` returns `this` when `score` equals the current score; otherwise a copy
  with the new score appended to history.
- `Scoreboard.startMatch` creates matches with `List.of(Score.ZERO)` as history.
- Produces: `public List<Score> getScoreHistory(String homeTeam, String awayTeam)` → the live match's
  history; unknown match → `NoSuchElementException` via the shared `noLiveMatch` helper.
- README trade-off to add: history is part of the public `Match`, so every summary line carries it and
  `Match` equality includes it; accepted to avoid a wrapper type or a second map.

- [ ] **Step 0:** `git checkout score-history && git merge --ff-only live-scoreboard`.
- [ ] **Step 1: Write the failing tests**

```java
@Test void newMatchHistoryIsZero()            // → containsExactly(Score.ZERO)
@Test void historyRecordsEveryChangeInOrder() // updates 1-0, 2-0, 1-0 → [0-0, 1-0, 2-0, 1-0]
@Test void historySkipsARepeatedScore()       // updates 1-0, 1-0 → [0-0, 1-0]
@Test void historyOfUnknownMatchFails()       // NoSuchElementException
@Test void historyIsGoneAfterFinish()         // finish → NoSuchElementException
@Test void historyIsUnmodifiable()            // UnsupportedOperationException on add
// MatchTest
@Test void rejectsEmptyHistory()               // IllegalArgumentException
@Test void rejectsHistoryNotEndingInScore()    // IllegalArgumentException
// (no withScore unit test: package-private; covered by historySkipsARepeatedScore via Scoreboard)
```

- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** (one commit): "Add score history per match". Push; open PR `score-history` → `live-scoreboard`.

### Task 9: Commit AI.md

**Files:** `AI.md` (on branch `live-scoreboard`, so it ships with the core PR, not the feature PR).

- [ ] **Step 1:** `git checkout live-scoreboard`; check AI.md holds every prompt through the end of Task 8.
- [ ] **Step 2: Commit** only that file: `git commit -m "Record AI usage and prompt history" -- AI.md`. Push.
