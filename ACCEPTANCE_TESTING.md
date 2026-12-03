# Acceptance Testing

**Branch:** `svt-testing-tuhura`
**Level:** Acceptance testing (the last test level, after unit, integration and system testing)
**Tool:** JUnit 5 (`@Nested` user stories, `@DisplayName` Given / When / Then criteria), no extra dependency
**Components under test:** the engine as a player experiences it: `BitBoard`, `MoveGenerator`, `FenTranslator`, `BotV2`
**Folder:** `src/test/java/acceptance_testing/`

---

## 1. What is acceptance testing?

Acceptance testing checks **whether the software does what its users need**. The question is not
"is this function correct?" (unit testing) or "do the parts work together?" (integration testing).
It is **"would a user accept this product?"**

It starts from the **requirements**, written as **user stories**:

> *As a &lt;user&gt; I can &lt;do something&gt; so that &lt;benefit&gt;.*

Each story gets **acceptance criteria**: concrete, checkable conditions in **Given / When / Then** form:

> **Given** a new game, **when** white plays e2e4, **then** the pawn is on e4 and it is black's turn.

When every criterion of a story passes, the story is **accepted** (done).

## 2. Why is it used?

| Reason | What it means for this project |
|--------|--------------------------------|
| **Tests the requirements, not the code** | The tests follow the rules of chess and what a player expects, not how `BitBoard` stores its bits. A refactor of the engine should not break them. |
| **A clear "done" definition** | A feature (for example castling) counts as finished only when all its acceptance criteria pass. |
| **Readable by non-programmers** | Each test name is a Given / When / Then sentence, so a teacher, client or chess player can read the test report and check that the requirements are right. |
| **Last line of defence** | Lower test levels can all pass and the product can still be unusable (for example a correct move generator but a bot that never answers). Acceptance tests check the result from the user's side. |
| **Traceability** | Every requirement (US1–US6) maps to named tests, so it is easy to see which requirements are covered and which are not. |

## 3. How the tests work

- One test class: `ChessAcceptanceTest`. Each **user story** is a JUnit `@Nested` class, and each
  **acceptance criterion** is one test method whose `@DisplayName` is the Given / When / Then sentence.
- The tests act like a player: they **play moves by name** (`"e2e4 e7e5 f1c4"`), and they only check what a
  player can see: where the pieces stand, whose turn it is, which moves are allowed, check, checkmate,
  stalemate, and the bot's reply.
- Moves are played through `findMove`, so a move the engine does not offer as legal fails the test. A user
  cannot make that move either.
- **Headless:** the stories are checked on the engine behind the screens, so they run in any Gradle build
  without a desktop. The JavaFX screens themselves are covered by the system tests (`SYSTEM_TESTING.md`).
- **Bot depth:** the Player VS Bot screen searches 5 plies. The tests use depth 3. It runs the same
  `BotV2.bestMove` code and keeps the suite at a few seconds.

## 4. User stories and acceptance criteria

### US1: As a player I can start a new game

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 1.1 | Given a new game, then white moves first, has the 20 standard opening moves, all castling rights, and is not in check | ✅ |
| 1.2 | Given a new game, when white plays e2e4, then the pawn is on e4 and it is black's turn | ✅ |

### US2: As a player I can only make legal moves

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 2.1 | A pawn cannot move three squares (e2e5) | ✅ |
| 2.2 | A bishop cannot jump over a pawn (f1c4 at the start) | ✅ |
| 2.3 | Black cannot move on white's turn | ✅ |
| 2.4 | The king cannot step into check | ✅ |
| 2.5 | A pinned piece cannot leave the pin | ✅ |
| 2.6 | Given my king is in check, then every move I am offered gets out of check | ✅ |

### US3: As a player I can use the special chess rules

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 3.1 | King-side castling puts the king on g1 and the rook on f1, and removes white's castling rights | ✅ |
| 3.2 | Queen-side castling puts the king on c1 and the rook on d1 | ✅ |
| 3.3 | Castling through an attacked square is not offered | ✅ |
| 3.4 | En passant captures the pawn that just moved two squares | ✅ |
| 3.5 | A pawn on the last rank can promote to a queen, rook, bishop or knight (4 cases) | ✅ |

### US4: As a player I see when the game is over

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 4.1 | Fool's mate (f3 e5 g4 Qh4#) ends in checkmate | ✅ |
| 4.2 | Scholar's mate (e4 e5 Bc4 Nc6 Qh5 Nf6 Qxf7#) ends in checkmate | ✅ |
| 4.3 | No legal moves and not in check is stalemate, not checkmate | ✅ |
| 4.4 | A check that can be blocked does not end the game | ✅ |

### US5: As a player I can play against the bot

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 5.1 | After my move, the bot answers with a **legal** move **within 5 seconds** (4 openings) | ✅ |
| 5.2 | If I leave my queen unprotected, the bot takes it | ✅ |
| 5.3 | If the bot has mate in one, it plays the mating move | ✅ |

### US6: As a developer I can load any position from FEN

| # | Acceptance criterion | Result |
|---|----------------------|--------|
| 6.1 | A FEN with black to move, castling rights `Kq` and an en passant square is loaded exactly: side to move, castling rights and pieces | ✅ |

## 5. Results

**27 / 27 acceptance tests pass. All 6 user stories are accepted.**

```
acceptance_testing: 27 tests, 27 passed, 0 failed, 0 skipped -> SUCCESS
```

Passing acceptance tests do **not** mean the engine has no bugs. They cover the main scenarios a user meets.
The edge-case defects found at lower levels are still open and tracked in `CHECKMATE_THE_BUGS.md`, for example
**D2–D4** (rare en passant pins), **D5** (the bot stalemates in a won position) and **D7** (the GUI misses checkmate
after a click). A real customer acceptance would list these as **known issues**, accepted or to be fixed before release.

## 6. How to run

| What | Command |
|------|---------|
| Run **only the acceptance tests** | `gradlew.bat acceptanceTest` |
| Same, by class name | `gradlew.bat test --tests ChessAcceptanceTest` |

On macOS / Linux / Git Bash use `./gradlew`, in PowerShell `.\gradlew.bat`.
The acceptance tests also run as part of `gradlew.bat test`. They carry the JUnit tag `acceptance`.

## 7. Limitations

- **No real users.** This is automated acceptance testing against written user stories. User acceptance testing
  (UAT) with real players using the GUI, and their feedback, is not included.
- **Engine level, not screen level.** The stories are checked behind the JavaFX screens. Clicking and pop-ups are
  covered by the system tests.
- **Bot strength is only checked for simple cases** (takes a free queen, mates in one). "Plays good chess" is not
  an acceptance criterion that can be checked automatically.
