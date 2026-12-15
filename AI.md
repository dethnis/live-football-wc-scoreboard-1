# AI usage

## Summary

Claude Code (model Claude Opus 5.5) was used throughout: repository setup, reading and analysing the
brief, writing CLAUDE.md, README.md and AI.md, and designing, implementing and testing the library.
The author made every design decision (the AI proposed options and a recommendation; the author
chose). Implementation was delegated to Opus subagents, one task at a time; each change was checked
by a separate Opus reviewer subagent, and the AI re-ran the build itself before anything was pushed.
Whole-branch AI reviews found real defects (a test that could hang, a test that never ran during
writes, an inaccurate "lock-free" claim, a README claim git history could not support), all fixed.
The author directed the git history to be rebuilt into clean, buildable commits before review.

## Prompt history

Prompts are listed verbatim, in order.

1. `git init`
2. `push to remote`
   - Clarifications the AI asked for: create a new **public** GitHub repo; keep `ODDS and Data.pdf`
     out of git (`*.pdf` in `.gitignore`).
3. `create new branch live-scoreboard`
4. `push branch to remote`
5. `Read ODDS and Data.pdf, analyze it and create a CLAUDE.md file. Also create README.md, update it regularly based on assumptions, reasoning and trade-offs and nothing else. Create AI.md. Track Include your prompt history and other contextual information and artifact that guided the implementation and nothing else.`
6. `list used skills`
7. `/superpowers:brainstorming` (design discussion for the library)
   - AI asked: refer to a match by team names (A) or by a returned handle/id (B)? AI recommended A.
8. `A, by team names`
   - AI proposed extra operations: `recordGoal(team)` (recommended), finished-match history,
     `getMatch(team)`.
9. `score history in match. Add also operation to scoreboard`
   - AI asked what happens to history on finish: live only (A), returned by `finishMatch` (B,
     recommended), or kept by the scoreboard (C).
10. `A`
   - AI laid out approaches: (1) immutable matches, sort on read (recommended, with per-method
     locking); (2) mutable matches with defensive copies; (3) always-sorted structure.
11. `1. Use concurrentHashmap we have minimum one write and one reader supportd. No need to watch for ConcurrentModificationException. Open for more ...`
   - AI wrote the short design doc and proposed `synchronized startMatch` for the cross-team check.
12. `use computeIfAbsent to startMatch`
   - AI explained `computeIfAbsent` is atomic per key only, so it cannot enforce one live match per
     team, and offered: (A) inside `synchronized startMatch` (recommended), (B) single-writer only,
     (C) team-index map with `putIfAbsent` and rollback.
13. `A`
14. `for feature create extra branch. dont merge. open PRs`
   - AI opened draft PR #1 (`live-scoreboard` → `main`) and created branch `score-history`.
15. `use java 25 JUnit6 + AssertJ`
   - AI looked up the latest stable versions on Maven Central: JUnit BOM 6.1.3, AssertJ 3.27.7,
     maven-compiler-plugin 3.16.0, maven-surefire-plugin 3.7.0.
16. `Focus on Quality. Pay attention to Clean Code. Dont code yet.`
   - AI added a "Quality and Clean Code" section to `CLAUDE.md` and asked which build checks to
     enforce: (A) compiler warnings as errors, (B) A + JaCoCo coverage (recommended), (C) B +
     Spotless and Error Prone.
17. `A`
   - AI invoked **superpowers:writing-plans** and wrote the implementation plan.
18. `use package and groupid com.sportradar.scoreboard`
19. `commit AI.md after last task is finished`
20. `what is src/main/java/com/sportradar/scoreboard/Fixture.java`
21. `why are you creating Fixture? You have a Match`
   - AI explained `Match` cannot be the map key (its equality includes the score) and proposed a
     private `Key` record inside `Scoreboard` instead of a public `Fixture`.
22. `yes, drop Fixture and update the plan`
23. `and how is score history tracked?`
24. `what is List.of(Score.NIL_NIL) is 0, 0?`
   - AI proposed renaming `NIL_NIL` to `ZERO` for readers unfamiliar with British football terms, and
     asked whether a repeated identical score is recorded (A) or skipped (B, recommended).
25. `rename to ZERO, and B`
26. `startMatch inserts with computeIfAbsent inside a synchronized method. we dont need synchronized or ?`
   - AI showed the race without the lock (Spain–Brazil and Spain–Italy are different keys) and offered:
     keep `synchronized` (A), drop the one-match-per-team rule (B), or a lock-free team map (C).
27. `A, keep synchronized`
28. `subagent task from 1-7 with opus model`
   - AI ran superpowers:subagent-driven-development: one Opus implementer and one Opus reviewer per
     task. The Task 3 implementer noted that inside the synchronized `startMatch`, after the busy-team
     check, `computeIfAbsent` always inserts, so a plain `put` is equivalent.
29. `liveMatches.computeIfAbsent use noraml put`
30. `ok`
   - Outcome of Tasks 1-7: each task built by an Opus implementer and checked by an Opus reviewer.
     Review caught a real defect in Task 7 (the reader/writer test hung forever when virtual threads
     had one carrier thread; fixed by running it on platform threads). A final Opus whole-branch review
     found that README described score history before it existed and claimed the brief's example test
     was written first (it was written in Task 6); both were corrected, with test and Javadoc tidy-ups.
     PR #1 marked ready for review.
31. `why did you create record LiveMatch? remove it`
   - AI explained `LiveMatch` kept start order (and later history) off the public `Match`, and offered:
     (A) nest it privately in `Scoreboard` (recommended), (B) move start order onto `Match`, (C) a
     second map for start order (rejected: breaks atomic updates).
32. `B`
   - Done by an Opus implementer and reviewed by Opus. The review asked for a test proving a rejected
     start uses no start order; it was added and shown to fail when the counter moves before the checks.
   - AI asked where score history lives without `LiveMatch`: on `Match` (A, recommended) or a second
     map (B, rejected: breaks atomic updates).
33. `A. but dont start`
34. `/superpowers:verification-before-completion`
   - AI re-ran the full build, the single-carrier concurrency run and the race test's red-green
     cycle itself, and checked branch, docs and PR state.
35. `/superpowers:requesting-code-review`
   - AI dispatched an Opus whole-branch code review of `live-scoreboard` against `main`. It found
     "lock-free" was inaccurate (ConcurrentHashMap's `computeIfPresent`/`remove` lock the affected
     bin; AI confirmed this in the JDK source). Fixing a meaningless reader check revealed the
     concurrency test's reader never ran during writes; the test now guarantees at least 100 checked
     summaries while the writer runs, and was shown to fail with a deliberately broken writer.
36. `delete withScore tests, leave negative goals message`
   - AI deleted the package-private `withScore` unit test, dropped the planned one from Task 8, and
     recorded the negative-goals message as a README trade-off. Its commit (5374cbf) was pushed with a
     broken build: a stray `x` had appeared in `MatchTest.java` from outside the session, and the AI's
     command hid Maven's failure behind a pipe. Fixed in e430c9f after checking Maven's real exit code.
37. `commit plan and design`
38. `start task 8`
   - Opus implementer built score history in one commit; an Opus reviewer approved it. Three extra
     tests it suggested (history snapshot, repeated score leaves the match unchanged, null history)
     were folded into the same unpushed commit to keep the feature a single commit. PR #2 opened
     (`score-history` → `live-scoreboard`).
39. `start task 8` (sent again; Task 8 was already in progress)
40. `/superpowers:verification-before-completion task 8`
   - AI checked Task 8 against the plan item by item, re-ran the full build, and ran a red-green cycle
     itself: disabling the repeated-score rule made `historySkipsARepeatedScore` and
     `repeatedScoreLeavesMatchUnchanged` fail; restoring it made them pass. (Its first attempt edited
     the wrong line and proved nothing; that was caught and redone.)
41. `/superpowers:requesting-code-review`
   - AI dispatched an Opus review of the complete deliverable (`main`..`score-history`: core library
     plus the score-history feature). Verdict "with fixes": no critical issues; important ones were
     the pushed history (a commit that does not compile, plus rework commits) and no test proving
     concurrent updates to one match never lose history entries.
   - AI asked three questions; user chose: squash the fix-up commits and force-push both PRs; add the
     multi-writer history test; keep `startMatch` as a `synchronized` method (not a private lock).
   - Content changes were made and reviewed: a README note on keeping the synchronized method, and a
     test where 8 threads update one match (it failed 3/3 runs with a non-atomic get+put). The history
     rebuild subagent then stopped on the account's API spend limit before making any commit.
42. `/superpowers:requesting-code-review` (after the rebuild stopped)
   - Opus review of the final content: "with fixes". Important: an uncommitted README edit made
     outside the session added a fourth section that says every update appends to history
     (contradicting the repeat-skip rule). AI backed it up and asked the user instead of discarding it.
     The reviewer's doubt that the start-race test can fail was answered with the earlier evidence
     (84/200 and 73–98/200 failures without `synchronized`).
43. `1`
   - AI asked what "1" meant; user chose to discard the README edit. AI discarded it (copy kept) and
     dispatched the review's small fixes.
44. `ok`
   - The fixes were reviewed and approved. An Opus subagent then rebuilt the git history in a separate
     worktree: 8 commits for the core and 1 for score history, ending byte-identical to the reviewed
     branches. AI checked that the trees match, that `AI.md` is in no commit, and built every commit
     itself (all pass; test counts 5 → 249). Both branches were force-pushed (with lease) and both PR
     descriptions updated.
45. `commit AI.md to live-scoreboard`
   - AI corrected this file's summary and skills list, then committed it once on `live-scoreboard`.

## Contextual information

- Tool: Claude Code CLI, model `claude-opus-5-5`, in auto mode.
- Skills loaded automatically at session start (not invoked by hand): **ponytail** (keep changes as
  small as possible) and **superpowers:using-superpowers** (an index of the other skills).
- Skills invoked explicitly: **superpowers:brainstorming** (prompt 7), **superpowers:writing-plans**
  (after prompt 17), **superpowers:subagent-driven-development** (prompt 28),
  **superpowers:verification-before-completion** (prompts 34, 40),
  **superpowers:requesting-code-review** (prompts 35, 41, 42).
- Subagents: Opus implementers (one per task or fix pass) and Opus reviewers (one per change, plus
  whole-branch reviews). The implementer and reviewer instructions given to them are summarised by
  the prompts above.
- Environment: macOS, OpenJDK 25.0.5, Apache Maven 3.10.0, GitHub CLI.
- Repository: `github.com/dethnis/live-football-wc-scoreboard-1`. Core on branch `live-scoreboard`
  (PR #1 → `main`); score history on `score-history` (PR #2 → `live-scoreboard`).

## Artifacts

- `ODDS and Data.pdf`: the Sportradar coding-exercise brief. Kept local and git-ignored; its
  requirements are copied into `CLAUDE.md`.
- `CLAUDE.md`: project instructions for Claude Code, derived from the brief.
- `docs/superpowers/specs/2026-12-15-live-scoreboard-design.md`: the design agreed in the
  brainstorming session.
- `docs/superpowers/plans/2026-12-15-live-scoreboard.md`: the task-by-task, test-first implementation plan.
