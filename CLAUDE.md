# CLAUDE.md

Guidance for Claude Code in this repository.

## What this is

A Sportradar coding exercise: a **simple Java library** (Maven project, plain Java package) for a
Live Football World Cup Scoreboard. It will be reviewed as if submitted to team-mates, and walked
through in an interview, so every decision must be explainable.

The original brief is `ODDS and Data.pdf` (git-ignored, local only). Its requirements are copied below.

## Requirements (from the brief)

Core operations:
1. Start a new match.
2. Update the score.
3. Finish a match.
4. Get a summary of matches **in progress**, ordered by total score descending; ties go to the
   **most recently started** match first.
5. Exactly **one** extra operation of our choice, introduced in its **own distinct git commit**, and
   explained in README.md (what it is and why it was chosen).

Acceptance example (start in this order, then set these scores):

| Started | Score |
|---|---|
| 1 | Mexico 0 – Canada 5 |
| 2 | Spain 10 – Brazil 2 |
| 3 | Germany 2 – France 2 |
| 4 | Uruguay 6 – Italy 6 |
| 5 | Argentina 3 – Australia 1 |

Expected summary: Uruguay 6–Italy 6, Spain 10–Brazil 2, Mexico 0–Canada 5,
Argentina 3–Australia 1, Germany 2–France 2. This must be an automated test.

The brief says the requirements deliberately leave open questions; deciding them and documenting
the reasoning is part of the task.

## Engineering rules

- Library, not an app: no Spring, no web layer, no persistence, no `main`.
- Java 25 (`maven.compiler.release` 25). Use modern idioms where they help: records, etc.
- Test dependencies only, nothing at runtime: JUnit 6 via `junit-bom` 6.1.3 (Jupiter) and
  AssertJ 3.27.7. Plugins: maven-compiler-plugin 3.16.0, maven-surefire-plugin 3.7.0.
- Use AssertJ for assertions, not JUnit's `Assertions`.
- Compiler runs with `-Xlint:all -Werror`: any warning fails the build. No other quality plugins.
- Local toolchain: JDK 25, Maven 3.10. Build and test with `mvn verify`.
- TDD: write the failing test first. The brief's example is the first acceptance test.
- Keep the public API small. Validate inputs at the API boundary and fail fast with clear exceptions.
- Small, focused commits with clear messages.
- Branches and PRs: core library on `live-scoreboard` (PR into `main`); the extra feature (score
  history) on `score-history`, branched from `live-scoreboard` (PR into `live-scoreboard`).
  **Never merge PRs**; the reviewer merges.

## Quality and Clean Code (top priority)

Quality beats speed and feature count. Every line must survive a team-mate's review.

- **Names** reveal intent: `startMatch`, `homeTeam`, `totalScore`. No abbreviations, no `data`/`info`/`manager`.
- **Small methods**, one job each, one level of abstraction. No boolean flag parameters.
- **Immutability by default**: records for values, `final` classes, `List.copyOf` for anything
  returned. Validate in record compact constructors so an invalid value cannot exist.
- **Fail fast** with specific exceptions and messages that name the teams involved. Never return `null`.
- **Comments** explain *why*, never *what*. Public API gets concise Javadoc (contract, exceptions,
  thread-safety).
- **No dead code**: no unused imports, fields, parameters, `TODO`s or commented-out code.
- **Smallest public surface**: package-private unless a consumer needs it.
- **Tests** are first-class code: one behaviour per test, names that read as a sentence,
  arrange/act/assert, test only through the public API, cover every validation rule, the brief's
  example and concurrent use.
- **Code only after the plan is approved.**

## Documentation rules (strict)

- **README.md** contains only **Assumptions**, **Reasoning** and **Trade-offs**, plus, on the
  score-history branch, an **Extra feature: score history** section written by the author.
  Update it whenever a decision is made or changed.
  No build instructions, badges or other content.
- **AI.md** contains only: a short summary of how AI was used, the **prompt history** (the user's
  prompts, verbatim, in order), other **contextual information** (tools, models, plugins and settings
  that shaped the work), and **artifacts** that guided the implementation. Append each new user
  prompt as the session goes on.
- Commit README.md changes with the change they describe. Keep AI.md current as the session goes,
  but commit it only once, after the last implementation task is finished.
