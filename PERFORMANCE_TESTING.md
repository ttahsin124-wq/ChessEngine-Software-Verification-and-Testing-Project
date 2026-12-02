# Performance Testing

**Branch:** `svt-testing-tuhura`
**Level:** Performance testing (non-functional; builds on the unit, perft, integration, system and property tests)
**Tool:** JUnit 5 (`assertTimeout` + `System.nanoTime()`), no extra dependency
**Components under test:** `MoveGenerator.MoveGenerator`, `Search.Perft`, `Search.BotV2.BotV2`
**Folder:** `src/test/java/performance_testing/`

---

## 1. What is performance testing?

All other test levels in this project answer **"is the result correct?"**.
Performance testing answers a different question: **"is the result produced fast enough?"**

It measures how long the program takes to do its work (response time) and how much work it gets
done per second (throughput). It then compares those numbers with a **budget**, an upper limit that
the team agrees is acceptable. A test fails when the engine is too slow, even if its answer is correct.

## 2. Why is it used, and why in a chess engine?

| Reason | What it means for this engine |
|--------|-------------------------------|
| **Speed is a requirement here** | A chess engine that searches deeper plays better, and it can only search deeper if move generation is fast. In a real game the bot also has a clock (`BitBoard` stores time for white and black). |
| **The user waits for the bot** | In the Player vs Bot screen the human waits after every move until `BotV2.bestMove` returns. A slow bot makes the application feel frozen. |
| **Catch performance regressions** | A small code change (an extra object allocation per move, a loop over all 64 squares inside a hot path) can make the engine 10× slower without breaking any functional test. These tests catch that the moment it happens. |
| **Correctness and speed together** | A fast but wrong answer is useless, so every performance test also checks the result (exact perft node count, legal bot move). |
| **A measured baseline** | The `[perf]` lines printed by the tests give real numbers (ms, nodes/s) that can be compared before and after an optimisation. |

## 3. How the tests work

1. **JIT warm-up.** Java first interprets code and only compiles hot code later. Each test class runs
   the engine a few times in `@BeforeAll` before measuring, so the numbers show the real compiled speed.
2. **Measure.** The work is timed with `System.nanoTime()` and printed as a `[perf]` line.
3. **Check the budget.** JUnit's `assertTimeout` fails the test if the work takes longer than its budget.
4. **Check the result.** The perft node count must equal the published reference value, and the bot's move
   must be one of the legal moves.

**Budgets are generous on purpose.** Each budget is about 10× the time measured on a normal laptop
(see section 5). Timing depends on the machine, so tight budgets would make the tests flaky. These budgets
still catch a real regression, which is usually several times slower, not a few percent.

## 4. Test cases

### 4.1 Move generation — `PerftPerformanceTest`

| Test | Position | Depth | Expected nodes | Budget |
|------|----------|-------|----------------|--------|
| `perftFinishesWithinBudget` | Start position | 4 | 197,281 | 1,000 ms |
| `perftFinishesWithinBudget` | Start position | 5 | 4,865,609 | 3,000 ms |
| `perftFinishesWithinBudget` | Kiwipete (Position 2) | 3 | 97,862 | 1,000 ms |
| `perftFinishesWithinBudget` | Kiwipete (Position 2) | 4 | 4,085,603 | 3,000 ms |
| `perftFinishesWithinBudget` | Position 4 | 4 | 422,333 | 2,000 ms |
| `nodesPerSecondAboveFloor` | Kiwipete | 4 | 4,085,603 | at least **1,000,000 nodes/s** |
| `singleMoveGenerationIsFast` | Kiwipete (48 legal moves) | 200,000 calls of `generateMoves` | 48 per call | under **20 µs per call** |

Position 3 is left out on purpose. Its depth-5 count is wrong (known defect **D4**, en passant with a
rank-pinned pawn, already covered in `PerftReferenceTest`). A performance test should not fail a second time
for a correctness bug.

### 4.2 Bot response time — `BotResponseTimePerformanceTest`

`BotV2.bestMove` (minimax search) must answer within the budget **and** return a legal move.

| Position | Search depth | Budget |
|----------|--------------|--------|
| Start position | 2 | 500 ms |
| Start position | 3 | 2,000 ms |
| Kiwipete | 2 | 500 ms |
| Kiwipete | 3 | 3,000 ms |
| Position 4 | 3 | 3,000 ms |

## 5. Measured results

Measured on the development laptop (JDK 17, Windows 11, JaCoCo agent attached):

| Measurement | Result | Budget |
|-------------|--------|--------|
| Perft start position depth 5 | ~170–215 ms | 3,000 ms |
| Perft Kiwipete depth 4 | ~235–285 ms | 3,000 ms |
| Perft Position 4 depth 4 | ~27 ms | 2,000 ms |
| Perft speed | ~22–31 million nodes/s | ≥ 1 million nodes/s |
| `generateMoves` on Kiwipete | ~1.3 µs per call | < 20 µs |
| Bot Kiwipete depth 3 | ~12–80 ms | 3,000 ms |

**Result: 12 / 12 performance tests pass.**

Your numbers will be different on another machine. Read them from the `[perf]` lines in the test output.

## 6. How to run

| What | Command |
|------|---------|
| Run **all performance tests** | `gradlew.bat test --tests PerftPerformanceTest --tests BotResponseTimePerformanceTest` |
| Run one class | `gradlew.bat test --tests PerftPerformanceTest` |
| See the `[perf]` timing lines too | add `-i` to either command above |

On macOS / Linux / Git Bash use `./gradlew`, in PowerShell `.\gradlew.bat`.
The performance tests also run as part of `gradlew.bat test` (about 2 seconds extra).

All performance tests carry the JUnit tag `performance`. They can be filtered by tag later if a separate
Gradle task is wanted.

## 7. Limitations

- **Not a micro-benchmark harness.** For exact numbers (statistics, forks, dead-code protection) a tool such as
  JMH would be used. These tests are pass/fail regression guards, not precise benchmarks.
- **Machine-dependent.** A very slow or very busy CI machine could exceed a budget. If that happens, raise
  the budget in the `@CsvSource` table rather than deleting the test.
- **Single thread, CPU only.** Memory use and the JavaFX UI frame rate are not measured.
