# Differential Testing

**Branch:** `svt-testing-tuhura`
**Level:** Differential testing (a test oracle technique; builds on the unit, perft and property tests)
**Tool:** JUnit 5 + [chesslib](https://github.com/bhlangonijr/chesslib) 1.3.4 as the reference engine (test dependency only)
**Components under test:** `MoveGenerator.MoveGenerator`, `MoveGenerator.PrecomputeMasks`, `Board.BitBoard` (`makeMove` / `undoMove`)
**Folder:** `src/test/java/differential_testing/`

---

## 1. What is differential testing?

Differential testing gives **the same input to two independent programs that should behave the same**
and compares their outputs. If the outputs differ, at least one of the programs has a bug.

The hard part of testing is usually the **oracle**: knowing the correct answer. A unit test needs a person to
work out the expected result by hand, which is slow and only possible for a few cases. In differential testing
the **second program is the oracle**. The expected answer comes from it, so the computer can check hundreds of
thousands of inputs that nobody has worked out by hand.

```
               ┌──────────────────────┐
  position ───►│ our engine           │──► legal moves A ─┐
     │         └──────────────────────┘                   ├──► A == B ?   different → bug
     │         ┌──────────────────────┐                   │
     └────────►│ chesslib (reference) │──► legal moves B ─┘
               └──────────────────────┘
```

## 2. Why is it used, and why in a chess engine?

| Reason | What it means for this engine |
|--------|-------------------------------|
| **Oracle for free** | Nobody can write down the legal moves of 900,000 positions by hand. A mature engine can. |
| **Finds bugs nobody thought of** | Unit tests only check the cases their author thought of. Random positions reach odd combinations (pins, en passant, pawns near the h-file) that no one would think to write. This is how **D12** was found. |
| **Shows the exact faulty position** | Perft (`PerftReferenceTest`) only says *"the total count is wrong somewhere"*. The differential test prints the FEN, the **missing** legal moves and the **extra** illegal moves, which leads straight to the bug. |
| **Catches bugs that cancel out** | A missing move and an extra illegal move elsewhere can give the right perft total. Comparing the move **lists** at every position cannot be fooled this way. |
| **Chess has well-tested reference engines** | chesslib is open source, widely used and itself validated against perft results, so a difference almost always means *our* engine is wrong. |

## 3. How the tests work

1. **Same position, two engines.** The position is loaded from FEN into our `BitBoard` and into chesslib's `Board`.
2. **Compare the legal move sets.** Both are written as coordinate strings (`e2e4`, `a7a8q`) and compared as sets.
   On a difference the test records the FEN, the moves only we produce (**extra = illegal**) and the moves only the
   reference produces (**missing = legal**).
3. **Play the same move on both** and continue, so both engines stay in the same position. Only moves both engines
   agree on are played, so one bug does not end the whole run.
4. **Two ways of choosing positions:**
   - **Whole search tree:** every position reachable from a known test position up to a fixed depth (the same
     positions perft visits). Our `makeMove` / `undoMove` and chesslib's `doMove` / `undoMove` run side by side.
   - **Random games:** 2,000 games from the start position, up to 200 plies each, with random moves. The random
     generator has a **fixed seed**, so every failure can be reproduced exactly.
5. Up to 10 different failing positions are printed in the failure message.

## 4. Test cases — `MoveGenDifferentialTest`

### 4.1 Agreement tests (must pass)

| Start position | Depth | Positions compared | Result |
|----------------|-------|--------------------|--------|
| Start position | 4 | 206,604 | ✅ |
| Kiwipete (Position 2) | 3 | 99,950 | ✅ |
| Position 3 | 3 | 3,018 | ✅ |
| Position 4 | 3 | 9,738 | ✅ |
| Position 5 | 3 | 63,910 | ✅ |
| Position 6 | 3 | 92,016 | ✅ |

### 4.2 Disagreements found (tagged `known-defect`, expected to fail until fixed)

| Test | Positions compared | What the reference shows | Defect |
|------|--------------------|--------------------------|--------|
| Position 3 to depth 4 | 46,256 | `b5c6` en passant is missing: it would capture the c5 pawn that is checking the king on b4 | **D2** (already known) |
| Minimal case `7k/7p/8/8/7P/8/8/7Q b` | 1 | `h7h5` is missing | **D12 (new)** |
| Minimal case `6rk/8/8/6pp/6P1/8/8/6K1 w` | 1 | `g4h5` is missing | **D12 (new)** |
| 2,000 random games | 379,146 | `h6h5`, `h4h5`, `g4h5`, … missing (D12) and en passant out of check missing (D2) | **D12**, **D2** |

In every disagreement our engine was **missing** a legal move. It never produced an extra illegal move in these runs.

## 5. New defect found: D12

| | |
|---|---|
| **Where** | `src/main/java/moveGenerator/PrecomputeMasks.java:73`, `calculatePinnedMask` |
| **Severity** | Medium. Legal moves are missing, so the player cannot make them and the bot never considers them. |
| **When** | One of our pawns stands on a line (rank or file) between our king and an enemy rook or queen, with **one enemy pawn** also on that line. This is the special case meant to stop an illegal en passant. |
| **Symptom** | That pawn can **never move to h5**, even when the move is legal (`h7h5`, `h6h5`, `h4h5`, `g4h5`). |
| **Cause** | The mask of allowed squares starts as `0xFFFFFFFEFFFFFFFFL` instead of `-1L` (all squares). Bit 32 is cleared, and in this engine's square numbering bit 32 is **h5**. |
| **Fix** | `long mask = -1L;` |

**Root cause confirmed:** with the constant changed to `-1L` for one run (and then put back), both D12 tests pass,
and all remaining random-game differences are D2 (en passant capture of a checking pawn). The engine source was
**not** changed, in line with the rest of the project: defects are recorded with failing tests, not silently fixed.

**Why no other test found it:** perft only counts moves, and this exact setup (pawn moving to h5 along a line with
king, enemy pawn and enemy rook/queen) does not occur in the standard perft positions. Only comparing the move
lists of many random positions against an independent engine caught it.

## 6. How to run

| What | Command |
|------|---------|
| Run **all differential tests** | `gradlew.bat differentialTest` |
| Only the tests that must pass | `gradlew.bat differentialTest -PskipKnownDefects` |
| Same, by class name | `gradlew.bat test --tests MoveGenDifferentialTest` |
| See how many positions were compared | add `-i` and look for the `[differential]` lines |

On macOS / Linux / Git Bash use `./gradlew`, in PowerShell `.\gradlew.bat`.
The whole class runs in about 15 seconds. All tests carry the JUnit tag `differential`.

**Result:** 6 / 6 agreement tests pass. 4 known-defect tests fail as expected (D2 and the new D12).

chesslib is downloaded from JitPack the first time, and only for tests. `build.gradle` limits the JitPack repository
to the `com.github.bhlangonijr` group, so no other dependency can come from there.

## 7. Limitations

- **The reference can be wrong too.** A difference only says the two engines disagree. Each difference was checked
  by hand against the rules of chess (sections 4 and 5), and chesslib was right every time.
- **Shared blind spots.** If both engines had the same bug, the test would not see it. The perft tests against
  published numbers cover that risk.
- **Move generation only.** The bot's choice of move and the evaluation are not compared, because two engines
  can rightly choose different moves. Check, checkmate and stalemate are covered indirectly: the move lists must match.
- **Random games come from the start position.** Rare positions (for example underpromotion races) are reached
  less often. More seeds or other start positions would widen the search.
