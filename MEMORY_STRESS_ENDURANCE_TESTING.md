# Memory, Stress and Endurance Testing

**Folder:** `src/test/java/memory_stress_endurance_testing/`
**Test classes:** `MemoryTest`, `StressTest`, `EnduranceTest` (helpers in `MseSupport`)
**System under test:** board (`BitBoard`), move generator (`MoveGenerator`, `MoveList`, `Perft`) and bot (`BotV2`).

Performance testing (`PERFORMANCE_TESTING.md`) checks that the engine is fast enough **in normal use**.
These three test types check what happens **under heavy or long use**:

| Type | Question it answers |
|---|---|
| **Memory testing** | Does the engine release the memory it uses, or does memory use keep growing (a memory leak)? |
| **Stress testing** | Does the engine still work correctly **beyond** normal load: the largest possible move lists, deeper searches than the GUI uses, several searches at the same time? |
| **Endurance testing** | Does the engine still work correctly after being used for a **long time** without a restart: thousands of games, long bot-vs-bot sessions? |

---

## 1. Memory testing — `MemoryTest`

Memory is measured as **heap in use after garbage collection** (`Runtime.totalMemory() - freeMemory()`, after
calling `System.gc()` several times). Each test first warms up, measures, does a lot of work, and measures again.
If the engine leaked memory, the second number would be clearly higher.

Java's garbage collector makes single measurements noisy, so the limits are broad (8 MB growth), not exact byte counts.

| Test | What it does | Limit | Result (last run) |
|---|---|---|---|
| `searchesDoNotLeak` | 2,000 BotV2 depth-2 searches over the 126 suite positions | growth < 8 MB | 6.4 MB → 6.4 MB, **no growth** ✅ |
| `gamesDoNotLeak` | 500 complete random games, a new board each game | growth < 8 MB | 6.4 MB → 6.4 MB, **no growth** ✅ |
| `memoryPerBoard` | creates 20,000 `BitBoard`s and measures the cost of one | < 16 KB per board | **about 8.5 KB per board** ✅ |

**Finding:** no memory leak. The engine keeps no caches or global lists, so everything a search or a game
creates can be collected afterwards.

`memoryPerBoard` shows that almost all of a board's memory is its fixed move history: `savedBoardState = new int[2048]`
is 8 KB, while the pieces themselves take only 14 `long`s (112 bytes). This is fine for the application (one board per
game), but it is the same fixed-size array that causes defect **D10** (see section 4).

---

## 2. Stress testing — `StressTest`

| Test | Load | Result (last run) |
|---|---|---|
| `maximumMoves` | The position with the **most legal moves possible in chess (218)**, for white and for black. Checks that all 218 are generated and that the fixed 256-entry `MoveList` does not overflow | 218 / 218 ✅ |
| `maximumMovesSearch` | Perft depth 3 and a BotV2 depth-3 search on that position | no error, legal move ✅ |
| `deepSearch` start, depth 5 | The depth the GUI really uses (`PlayerBotController`, `BotVsBotController`) | 0.4–0.5 s ✅ |
| `deepSearch` Kiwipete, depth 4 | A busy middlegame, about 4 million positions | 0.2–0.4 s ✅ |
| `deepSearch` start, depth 6 | **One ply deeper than the GUI ever searches**, about 119 million positions | 5.5 s ✅ |
| `parallelSearchScores` | **4 BotV2 searches at the same time** on 4 separate boards, 25 rounds each | every score correct ✅ |
| `parallelSearchMoves` **[MSE1]** | The same parallel searches; each caller then reads its move with `BotV2.getBestMove()` | ✅ **passes (fixed)**. Before the fix: ❌ 63 of 100 searches got a wrong move |

Every deep search has a time limit (60 s, or 120 s for depth 6) and must return a legal move.

### New defect MSE1 — parallel bot searches give each other their moves (now fixed)

| ID | Severity | Defect | Location | Found by | Status |
|---|---|---|---|---|---|
| **MSE1** | Medium | BotV2 stored its chosen move in a **static** field (`BotV2.bestMove`), and the caller read it afterwards with `getBestMove()`. When two searches ran at the same time, one overwrote the other's move, so a game received a move from a **different board**, which was often illegal there | `search/BotV2/BotV2.java` (`private static int bestMove`) | `StressTest.parallelSearchMoves` | **Fixed** |

Example from the test output before the fix: the search on the start position returned `g2h3`, a move from another thread's
position, which is not legal in the start position.

`parallelSearchScores` passes, so the **search itself** is safe to run in parallel (the move generator was made
thread-safe by the SA1 fix, see `STATIC_ANALYSIS.md`). Only the way the move is **handed back** is shared.

When it matters: `CONCURRENCY_TESTING.md` (section 7) already notes that two game screens opened from the portal share
`BotV2.bestMove`. This test proves that the sharing really produces wrong moves.

**Fix (applied):** the best move is now stored **per thread** (`ThreadLocal`) instead of in one shared static field.
Every caller (both game screens, all tests) runs the search and then calls `getBestMove()` on the **same thread**,
so the public API did not change and no caller had to be edited. Two searches on different threads now each get
their own move.

One rule follows from the fix: `getBestMove()` must be called on the thread that ran the search. The only code that
broke this rule was `StressTest.deepSearch` itself (JUnit's `assertTimeoutPreemptively` runs the search on a
separate thread); it now reads the move inside the timed block.

Full test suite before and after the fix: the only test that changed is MSE1 (failing → passing).
The test stays in the suite as a regression test (no longer tagged `known-defect`).

---

## 3. Endurance testing — `EnduranceTest`

| Test | What it does | Result (last run) |
|---|---|---|
| `thousandRandomGames` | **1,000 complete games** of random legal moves, ended the same way the Bot-vs-Bot screen ends a game (no legal moves, or the 50-move rule `halfMoveClock >= 100`). After **every move** the board is checked (one king per side, no two pieces on one square). After each game, **all moves are undone** and the board must be exactly the start position again | 410,525 plies, longest game 777 plies, 205 ended with no legal moves and 795 by the 50-move rule ✅ |
| `oneBoardReusedForManyGames` | **One board** used for 200 games in a row (play a full game, undo everything, repeat). After each game the state and the legal moves must equal the start | no drift ✅ |
| `botVsBotSession` | **10 complete BotV2 games** (depth 2 vs depth 1) from different suite positions, using the same loop as `BotVsBotController`. Every bot move must be legal and the board consistent after every move | 1,027 plies, all moves legal ✅ |

The random games use a fixed seed (`SEED = 20261207`), so every run plays exactly the same games and a failure can be repeated.

**What "undone back to the start" compares:** pieces, side to move, castling rights and half-move clock. The
en passant square is left out on purpose, because `undoMove` restores it as 255 instead of -1. That is defect **D1**,
already covered by `BitBoardTest`, and including it would make these tests fail for an already-known reason.

---

## 4. Known defects these tests touch but do not repeat

| ID | Why it is not tested again here |
|---|---|
| **D1** | `undoMove` restores the en passant square as 255. Already covered by `BitBoardTest`; left out of the endurance comparison (section 3). |
| **D10** | A game longer than 2,048 plies crashes (fixed-size history). Already covered by `BitBoardTest.LongGames`. The endurance run shows how far real games are from that limit: the longest of 1,000 random games was **777 plies**, because the 50-move rule ends long games first. So D10 is real but unlikely in normal play. |

---

## 5. Results summary

| Class | Tests | Passed | Failed |
|---|---:|---:|---:|
| MemoryTest | 3 | 3 | 0 |
| StressTest | 7 | 7 | 0 (MSE1 fixed) |
| EnduranceTest | 3 | 3 | 0 |
| **Total** | **13** | **13** | **0** |

All 13 pass (before the MSE1 fix: 12 / 13, the failure being MSE1). The whole suite runs in about 15–20 seconds.

---

## 6. How to run

```
gradlew.bat test --tests "memory_stress_endurance_testing.*"                      all 13 tests
gradlew.bat test --tests "memory_stress_endurance_testing.MemoryTest"             one class only
```

The measurements (heap sizes, game lengths, search times) are printed to the console with the prefixes
`[memory]`, `[stress]` and `[endurance]`; add `-i` to Gradle to see them. Report: `build/reports/tests/test/index.html`.

These tests are also part of the normal `gradlew.bat test` run. No separate Gradle task was added, so that
`build.gradle` stays unchanged.

---

## 7. Limitations

* **Memory numbers depend on the JVM.** Heap after GC is an estimate; the tests use broad limits so they do not fail
  from garbage collector noise. They detect leaks of megabytes, not of a few bytes.
* **Only the engine is tested, not the JavaFX screens.** Memory use of the GUI (images, scenes) is not measured,
  because the GUI needs a desktop and is covered by the system and concurrency tests.
* **Endurance is limited by test time.** 1,000 games and a 10-game bot session take a few seconds. A real endurance
  run (hours of bot-vs-bot play) would need a separate long-running job.
* **Random games are not real games.** Random moves end mostly by the 50-move rule; real games end differently.
  The bot-vs-bot session covers more realistic play.
* **Parallel testing does not try every timing.** Before the fix MSE1 showed up in most runs (63 of 100 searches),
  but the exact number changed from run to run, so a single passing run alone would not prove a fix; the fix is
  also correct by design (no shared field is left).
