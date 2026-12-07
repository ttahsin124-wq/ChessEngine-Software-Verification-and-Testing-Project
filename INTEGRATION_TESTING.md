# Integration Testing — Bot + Move Generator + Board

**Branch:** `svt-testing-tuhura`
**Level:** Integration testing (builds on the unit / perft suite from `Nisa's-Testing`, see `UNIT_AND_PERFT_TESTING.md`)
**Components integrated:** `Search.BotV2.BotV2` (minimax) and `Search.BotV1.Bot` (random) → `MoveGenerator.MoveGenerator` → `Board.BitBoard`

The unit tests check each component on its own. These tests check that the components work **together**.
The bot searches by calling `makeMove` / `undoMove` on the real game board, it asks the move generator
for moves at every node, and its answer is played back on the board.

---

## 1. Purpose of the tests

| # | Purpose | Test class | Defect |
|---|---------|-----------|--------|
| 1 | The bot only plays **legal moves** | `BotLegalMoveIntegrationTest` | D1 (found again here) |
| 2 | The bot **finds mate in 1** | `BotMateInOneIntegrationTest` | – |
| 3 | The bot **avoids stalemate** in a won position | `BotStalemateIntegrationTest` | **D5** |
| 4 | The bot **handles no legal moves** (checkmate / stalemate on the board) | `BotNoMovesIntegrationTest` | **D6** |
| 5 | A **full bot vs bot game** runs without error | `BotVsBotGameIntegrationTest` | – |

All files are in `src/test/java/integration_testing/` (plus the shared helper `IntegrationSupport.java`).

---

## 2. How to run and check whether the tests pass

> **Requirement: JDK 17.** Lombok 1.18.32 (used by the engine) does not compile on JDK 25
> (`ExceptionInInitializerError` in `compileJava`). In PowerShell, set it for the session first:
> ```powershell
> $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.15.6-hotspot"
> ```

| What you want | Command (Windows) |
|---|---|
| Run **all integration tests** (known defects included → expected FAILURES) | `gradlew.bat test --tests "*IntegrationTest"` |
| Run only the tests that **should pass** (excludes `known-defect`) | `gradlew.bat test --tests "*IntegrationTest" -PskipKnownDefects` |
| Run **one purpose** only | `gradlew.bat test --tests BotMateInOneIntegrationTest` |
| Run the **whole project** (unit + integration) | `gradlew.bat test` |

### How to see PASS / FAIL

1. **In the terminal:** every test prints `PASSED` / `FAILED` / `SKIPPED`, and at the end a summary table
   with one row per purpose:
   ```
   | Test class                   |   Total |  Passed |  Failed | Skipped |
   | BotMateInOneIntegrationTest  |       4 |       4 |       0 |       0 |
   ...
   Result: SUCCESS   (100.0% passed)
   ```
   `BUILD SUCCESSFUL` = all passed, `BUILD FAILED ... There were failing tests` = at least one failed.
2. **HTML report** (click through every test and see the failure message):
   `build/reports/tests/test/index.html`
3. **XML results** (for CI / tools): `build/test-results/test/TEST-Integration.*.xml`.
   The bot vs bot game results (who won, how many plies) are in the `system-out` section of
   `TEST-Integration.BotVsBotGameIntegrationTest.xml`.

> If Gradle says `Unable to delete directory ...\build\classes\java\main`, another program
> (IntelliJ, OneDrive sync, a running game window) is holding the `build` folder. Close it and run again.

---

## 3. Test design

**Oracle:** a move is "legal" if `MoveGenerator.generateMoves(board, side)` produces it. A position's game state
is computed from the board: no legal moves + king attacked = **checkmate**, no legal moves + king safe = **stalemate**.

**Bot settings:** BotV2 is called exactly like the GUI does (`BotV2.bestMove(board, d, d)` then `BotV2.getBestMove()`),
at depth 2 (bot move + opponent reply), the smallest depth at which BotV2 can see a mate.

### 3.1 Legal moves — `BotLegalMoveIntegrationTest` (574 cases)
Inputs: all 126 positions of the engine's FEN suite (`FenTranslator.FENS`): start position, perft positions,
castling, en passant, promotion, pins.

| Test | Checks | Tag |
|---|---|---|
| BotV2 move is one of the generated legal moves | bot result ∈ generator list | – |
| BotV2 search leaves the board as it found it | pieces, side to move, castling rights identical after search | – |
| Playing the BotV2 move keeps the position valid | turn passes, exactly one king each, no overlapping pieces, own king not left in check | – |
| **[D1]** BotV2 search restores the en passant square | en passant square identical after search | `known-defect` |
| BotV1 (random) move is legal, 50× start pos + 20× middlegame | bot result ∈ generator list | – |

### 3.2 Mate in 1 — `BotMateInOneIntegrationTest` (4 cases)
Each position has exactly **one** mating move and **no** stalemating move, so the right answer is unique.
The test checks the move string **and** plays it to confirm the result is really checkmate.

| Position (FEN) | Side | Expected |
|---|---|---|
| `6k1/5ppp/8/8/8/8/8/R5K1 w` | White | `a1a8#` back rank |
| `r5k1/8/8/8/8/8/5PPP/6K1 b` | Black | `a8a1#` back rank |
| `6rk/6pp/8/6N1/8/8/8/6K1 w` | White | `g5f7#` smothered mate |
| `6k1/5ppp/8/8/8/8/5PPP/3R2K1 w` | White | `d1d8#` back rank, both sides have pawns |

### 3.3 Avoid stalemate — `BotStalemateIntegrationTest` (D5, 4 cases — D5 now fixed, all pass)
Positions where the bot is a queen up, there is **no** mate in 1, but there **is** a move that stalemates.
A precondition test proves the trap exists (`Qc5-b6` stalemates in the first position).

| Position (FEN) | Side | Expected |
|---|---|---|
| `k7/8/8/2Q5/8/8/8/K7 w` | White | any move that is not stalemate |
| `k7/8/8/8/2q5/8/8/K7 b` | Black | any move that is not stalemate |
| `7k/8/8/6Q1/8/8/8/K7 w` | White | any move that is not stalemate |

### 3.4 No legal moves — `BotNoMovesIntegrationTest` (D6, 16 cases)
Four finished games: white mated, black mated, white stalemated, black stalemated.

| Test | Checks | Tag |
|---|---|---|
| precondition: generator + board agree the game is over | outcome = CHECKMATE / STALEMATE | – |
| BotV2 search on a finished game is safe | no exception, board unchanged | – |
| **[D6]** BotV2 returns "no move" | after a normal search (start position), searching a finished game must give `0` or `-1`, not the old move | `known-defect` |
| BotV1 returns `-1` | `Bot.bestMove` = -1 | – |

### 3.5 Full bot vs bot game — `BotVsBotGameIntegrationTest` (12 games)
Copies the loop of `BotVsBotController.start()` without the GUI. Before each move it checks for checkmate,
stalemate and the 50-move rule (`halfMoveClock >= 100`), then asks the bot, checks the move is legal, plays it and
checks the board is consistent (one king each, no overlapping pieces, turn switched).
Each game is capped at **300 plies**, because the board has a fixed 2,048-move history (D10). Each game also has a timeout.

| Game | Result of last run |
|---|---|
| BotV2 depth 2 vs BotV2 depth 3 | finished, **stalemate** after 80 plies |
| BotV2 depth 2 vs BotV1 random | finished, **stalemate** after 71 plies |
| BotV1 vs BotV1 ×10 | finished: 2 checkmates, 8 reached the 300-ply cap |

The test passes when the game runs to the end with only legal moves and no exception. In both BotV2 games
the stronger bot ended the game in **stalemate** (run before the D5 fix), which showed the D5 bug happening in a real game.

---

## 4. Results (last run, 2026-12-01, JDK 17)

| Test class | Total | Passed | Failed | Failures are |
|---|---:|---:|---:|---|
| BotLegalMoveIntegrationTest | 574 | 448 | 126 | all `[D1]` |
| BotMateInOneIntegrationTest | 4 | 4 | 0 | – |
| BotNoMovesIntegrationTest | 16 | 12 | 4 | all `[D6]` |
| BotStalemateIntegrationTest | 4 | 4 | 0 | – (D5 fixed, 2026-12-06) |
| BotVsBotGameIntegrationTest | 12 | 12 | 0 | – |
| **TOTAL** | **610** | **480** | **130** | only `known-defect` tests |

With `-PskipKnownDefects`: **480 / 480 passed (100 %)**.

**Every failure comes from a known defect.** No new failures appeared in the tests that are expected to pass.

---

## 5. Defects confirmed by integration testing

| ID | Severity | What the integration test shows | Where |
|---|---|---|---|
| **D5** (fixed) | High | BotV2 picked a **stalemating** move while a queen up (3/3 positions). There is no mate/stalemate scoring: both get `Integer.MAX_VALUE`/`MIN_VALUE`. The full games also end in stalemate. | `search/BotV2/BotV2.java:19` |
| **D6** | Medium | On a position with no legal moves BotV2 returns the **stale move** from the previous search (static `bestMove` field is never reset). | `search/BotV2/BotV2.java:10` |
| **D1** | High | Already found by unit tests; the integration tests show its **real impact**: a single BotV2 search changes the live game board's en passant square from `-1` to `255` (126/126 positions). | `Board/BitBoard.java:234`, `:434` |

D5 and D6 were "exploratory run only" in `UNIT_AND_PERFT_TESTING.md`. They now have automated tests.

---

## 6. Files added on this branch

```
src/test/java/integration_testing/
├── IntegrationSupport.java            shared helpers: legal move list, in-check, game outcome, run BotV2
├── BotLegalMoveIntegrationTest.java   purpose 1
├── BotMateInOneIntegrationTest.java   purpose 2
├── BotStalemateIntegrationTest.java   purpose 3 (D5)
├── BotNoMovesIntegrationTest.java     purpose 4 (D6)
└── BotVsBotGameIntegrationTest.java   purpose 5
INTEGRATION_TESTING.md                 this file
```
No engine code and no build file was changed. The tests reuse `testsupport/ChessTestSupport.java` and the
existing Gradle setup (summary table, `known-defect` tag, JaCoCo).
