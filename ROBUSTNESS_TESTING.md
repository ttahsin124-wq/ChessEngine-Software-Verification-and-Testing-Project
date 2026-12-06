# Robustness Testing: what happens with wrong or strange input?

**Level:** robustness testing (non-functional), with **fuzz testing** of the FEN reader
**Tool:** JUnit 5 and a seeded input generator written for this project (no extra library)
**Components under test:** `Search.FenTranslator`, `MoveGenerator.MoveGenerator`, `Search.Perft`, `Search.BotV2.BotV2`, `Board.BitBoard`
**Folder:** `src/test/java/robustness_testing/`

The other test levels mostly use **valid** input. Robustness testing checks how the program behaves when the
input is **wrong, damaged or strange**. A robust program doesn't crash and doesn't silently continue with
nonsense. It either works correctly or rejects the input with a clear error.

**Fuzz testing** is the automated version: a generator produces thousands of random and damaged inputs, and an
**oracle** decides for each result whether the program behaved acceptably.

---

## 1. Requirements tested

| # | Requirement |
|---|---|
| RQ1 | For **every** text, the FEN reader either loads a possible position or throws an `IllegalArgumentException` with a clear message. Any other exception is a crash. |
| RQ2 | The FEN reader never **silently** loads an impossible position (no king, two kings, pawn on rank 1/8, impossible en passant square, negative clock, ...). |
| RQ3 | If a FEN is rejected, the board keeps its previous position (no half-loaded board). |
| RQ4 | The engine (move generator, perft, bot) never crashes and never produces a move that is impossible in chess. |
| RQ5 | Unusual but **legal** positions (bare kings, stalemate, checkmate, 8 promotions, high clock) work correctly. |

Where this input comes from in the real program: the **Test Interface** screen loads FEN strings into the board
on screen, and FEN is the usual way to give positions to the engine. Earlier phases found some of the same
problems with a few hand-picked inputs: **D9** (9 malformed FENs in `FenTranslatorTest`) and **SA2** (unknown
piece letter, static analysis). Robustness testing measures how big the problem really is, and what happens
*after* a bad position has been accepted.

---

## 2. How to run

| What | Command (Windows) |
|---|---|
| All robustness tests (about 3 seconds) | `gradlew.bat robustnessTest` |
| Same, and show the fuzzing statistics (`[fuzz]` lines) | `gradlew.bat robustnessTest -i` |
| Only the green tests | `gradlew.bat robustnessTest -PskipKnownDefects` |

In IntelliJ: Gradle panel → `Tasks` → `verification` → `robustnessTest`, or click the green arrow next to a test
class and choose `test`.

---

## 3. The fuzzer (`RobustnessSupport`)

### 3.1 Input generation: 10,000 inputs, fixed seed `20261203`

Because the seed is fixed, every run produces exactly the same 10,000 inputs, so every failure can be reproduced.
The test `fuzzerIsReproducible` checks this.

| Strategy | Share | How the input is made | Example |
|---|---|---|---|
| **Random text** | 20 % | 0–59 random characters, mostly from the FEN alphabet | `KcNnQdfQqg0w5Ke` |
| **Mutated FEN** | 60 % | a real FEN from the project's 128 reference positions, with 1–3 mutations: delete / insert / replace a character, drop a field, swap two fields, replace a rank (`9`, `44`, `pppppppp1`, empty, ...) | `8/3k4/3p4/8//3K4/8/8 w - 0 - 1` |
| **Bad field values** | 20 % | a correct board, then each field picked from valid and invalid values: side `w b x W white ""`, castling `KQkq - X Kx ...`, en passant `- e3 e6 z9 e33 -1 a1`, clock `0 99 -1 abc 99999999999`, ... | `r3k3/8/8/8/8/8/8/4K3 W KQkqKQ a1 -1 x` |

Mutating real inputs (*mutation-based fuzzing*) produces inputs that are *almost* right, which reach deeper into
the parser than pure random text, which usually fails on the first character.

### 3.2 Oracle: is the loaded board possible?

After a FEN is accepted, the board is checked with these rules:
exactly one king per side, no two pieces on one square, no pawn on rank 1 or 8, at most 8 pawns per side,
at most 32 pieces, en passant square empty or on rank 6 (white to move) / rank 3 (black to move), half-move
clock ≥ 0.

The test `referenceFensAreValid` shows the oracle doesn't raise false alarms: all 128 reference FENs pass it.

Each input gets one of four outcomes:

| Outcome | Acceptable? |
|---|---|
| accepted, board possible | ✅ |
| rejected with `IllegalArgumentException` | ✅ (this is the correct reaction to bad input) |
| accepted, board **impossible** | ❌ silent failure |
| any other exception (also `NumberFormatException`, which is only the raw `Integer.parseInt` error) | ❌ crash |

---

## 4. Results

### 4.1 Fuzzing the FEN reader

| Outcome | Random text | Mutated FEN | Bad field values | **Total** |
|---|---|---|---|---|
| ✅ accepted, board possible | 0 | 1,144 | 229 | **1,373** (13.7 %) |
| ✅ rejected cleanly | 0 | 0 | 0 | **0** (0 %) |
| ❌ accepted, board impossible | 0 | 394 | 534 | **928** (9.3 %) |
| ❌ crashed | 2,000 | 4,462 | 1,237 | **7,699** (77.0 %) |

**The FEN reader never rejects anything with a clear error.** Of the 8,627 inputs that are wrong, 89 % crash with a
raw Java exception and 11 % are loaded as an impossible board.

**Update after the SA2 fix** (`STATIC_ANALYSIS.md`): unknown piece letters and castling letters are now rejected with
`IllegalArgumentException`. Same campaign, same seed (`20261203`):

| Outcome | Random text | Mutated FEN | Bad field values | **Total** |
|---|---|---|---|---|
| ✅ accepted, board possible | 0 | 893 | 152 | **1,045** (10.5 %) |
| ✅ rejected cleanly | 1,606 | 1,550 | 861 | **4,017** (40.2 %) |
| ❌ accepted, board impossible | 0 | 343 | 358 | **701** (7.0 %) |
| ❌ crashed | 394 | 3,214 | 629 | **4,237** (42.4 %) |

Crashes fell from 7,699 to 4,237. Fewer inputs are "accepted, board possible" because some of them had an unknown
letter that used to be skipped silently, and these are now correctly rejected. The tables below describe the run
*before* the fix. The remaining crashes (R1) and impossible boards (R2) are still open.

**Crashes (R1)**

| Exception | Count | Cause in `FenTranslator.translate` | Example input |
|---|---|---|---|
| `StringIndexOutOfBoundsException` | 3,546 | a rank describes fewer than 8 squares: `charAt(index)` reads past the end of the rank | `Br/8/8/8/2K5/5k2/8/b6B b - - 0 1` |
| `NumberFormatException` | 2,120 | the half-move clock is not a number, or too large for an `int` (`Integer.parseInt`) | `K7/8/2n5/1n6/8/8/8/k6N w - e 99 -5` |
| `ArrayIndexOutOfBoundsException` | 2,033 | fewer than 8 ranks, or fewer than 5 fields: `boardSplit[i]` / `fenSplit[n]` don't exist | `8R8/8/8/8/8/1k6/R3K3 b Q - 0 1` |

**Silently accepted impossible boards (R2)**: one input can break several rules

| Broken rule | Inputs | Example | Why it is accepted |
|---|---|---|---|
| impossible en passant square | 411 | `... W KQkqKQ a1 -1 x` (a1) | the square is only converted, never checked |
| negative half-move clock | 277 | `... -1 0` | `parseInt` accepts `-1` |
| 0 or 2+ white kings | 214 | `7K/7p/7k/8/8/8/8/K7 b - - 0 1` | no check on the number of kings |
| 0 or 2+ black kings | 148 | `rnbqkbnr/ppppppkppp/8/...` | the 7th rank has 10 squares: the parser stops after 8 squares and **ignores the rest** without an error |
| pawn on rank 1 or 8 | 80 | `4k2r/8/8/8/8/8/8/P7 w k -dP 0 1` | no check |
| more than 8 pawns | 45 | `7k/pppppppp1/1kp6/...` | no check |
| more than 32 pieces | 4 | `r3k2r/p1ppqpb1/Kbn2pnp1/...` | no check |

Other silent behaviour seen in the examples:
* **Side to move:** any value other than exactly `w` means *black* to move. `W`, `white`, `x` and an empty field
  all give black to move.
* **Castling field:** unknown letters (`X`, `x`) are now rejected with `IllegalArgumentException` (SA2, fixed). Duplicates (`KQkqKQ`) are still accepted.
* **Extra characters** at the end of a rank, and all fields after the half-move clock, are ignored.

### 4.2 Half-loaded board (R3)

The pieces are written into the board **before** the other fields are checked. Loading
`4k3/8/8/8/8/8/8/4K3 b - z9 0 1` (wrong en passant square `z9`) into a board with the start position throws an
exception, **but the board already has the new pieces**: the white pawns are gone (`expected 65280 but was 0`).
On the Test Interface screen, a wrong FEN therefore leaves a mixed board behind.

### 4.3 The engine with impossible positions (`ImpossiblePositionTest`)

These positions are all accepted by the FEN reader (R2), so the engine receives them:

| ID | Position | What the engine does |
|---|---|---|
| **R4** | no white king / no black king / empty board | **crash**: `ArrayIndexOutOfBoundsException: Index 64 out of bounds for length 64`. `Long.numberOfTrailingZeros(0)` = 64 is used as the king's square. The same crash happens in move generation, perft and the bot (4 / 4 cases) |
| **R5** | `4k2R/8/8/8/8/8/8/4K3 w`: black is already in check but it is white's turn | generates `h8e8` = **captures the king**; the next search then crashes (R4) |
| **R6** | `4k3/8/8/8/8/8/4K3/7R w K`: castling right `K`, but the king is on e2 | generates castling `e1g1` from an **empty** square, the bot **chooses** it, and afterwards the board has **2 white kings** |
| **R7** | `4k3/8/8/4P3/8/8/8/4K3 w - d6`: en passant square d6, but no black pawn on d5 | generates en passant `e5d6` that captures nothing |

R6 and R7 show that the move generator trusts the castling and en passant fields completely and never checks the
pieces on the board. Positions like this only come from a FEN, but they are easy to type by mistake.

### 4.4 Unusual but legal positions: all pass ✅

| Position | Legal moves | Result |
|---|---|---|
| only the two kings | 5 | ✅ |
| kings in opposite corners | 3 | ✅ |
| stalemate | 0 | ✅ no crash |
| checkmate | 0 | ✅ no crash |
| half-move clock 150 | 5 | ✅ |
| 8 pawns ready to promote | 37 (8 × 4 promotions + 5 king moves) | ✅ |
| bot with exactly one legal move (`7k/R7/...`) | 1 | ✅ bot plays `h8g8` |

Perft to depth 3 runs without errors for each of them, so the engine is robust for **legal** input. The problems
are all caused by input that is accepted when it should be rejected.

### 4.5 Summary

| Test class | Tests | ✅ Passed | ❌ Failed (known defect) |
|---|---|---|---|
| `FenFuzzTest` | 5 | 2 | 3 (R1, R2, R3) |
| `ImpossiblePositionTest` | 14 | 7 | 7 (R4 ×4, R5, R6, R7) |
| **Total** | **19** | **9** | **10** |

All failing tests are tagged `known-defect`, so `gradlew.bat test -PskipKnownDefects` stays green
(1,627 / 1,627).

---

## 5. Defects found

| ID | Severity | Defect | Location | Test |
|---|---|---|---|---|
| **R1** | High | 77 % of fuzzed FENs crash the reader with raw exceptions (`StringIndexOutOfBounds` 3,546, `NumberFormat` 2,120, `ArrayIndexOutOfBounds` 2,033); no input is ever rejected with a clear error | `search/FenTranslator.java` | `FenFuzzTest.noCrashes` |
| **R2** | High | 928 inputs are silently loaded as impossible boards (no / two kings, pawn on rank 1/8, bad en passant square, negative clock, extra squares ignored, any side ≠ `w` means black) | `search/FenTranslator.java` | `FenFuzzTest.noSilentlyAcceptedImpossibleBoards` |
| **R3** | Medium | a rejected FEN leaves a half-loaded board (pieces already replaced) | `search/FenTranslator.java:63-106` | `FenFuzzTest.failedLoadLeavesBoardUnchanged` |
| **R4** | High | a position without a king crashes move generation, perft and the bot (`Index 64 out of bounds`) | `moveGenerator/PrecomputeMasks.java:48` (`calculatePinnedMask`, king index from `numberOfTrailingZeros`) | `ImpossiblePositionTest.MissingKing` (4 cases) |
| **R5** | Medium | when the side not to move is in check, the engine generates a king capture | `moveGenerator/MoveGenerator.java` | `ImpossiblePositionTest.noKingCapture` |
| **R6** | Medium | castling is generated from an empty king square; the bot plays it and creates a second king | `moveGenerator/MoveGenerator.java:659-684` | `ImpossiblePositionTest.noCastlingWithoutKingOnHomeSquare` |
| **R7** | Low | en passant is generated although there is no pawn to capture | `moveGenerator/MoveGenerator.java` (pawn moves) | `ImpossiblePositionTest.noEnPassantWithoutPawn` |

**Suggested fix (R1–R3, and so also R4–R7 for FEN input):** check the whole FEN first (6 fields, 8 ranks of
exactly 8 squares, known letters, `w`/`b`, valid castling letters, en passant square on rank 3/6, numbers in range,
one king per side), throw `IllegalArgumentException("invalid FEN: ...")` on the first problem, and change the
board only after everything has been checked. Castling rights and the en passant square should also be checked
against the pieces on the board.

---

## 6. Files

```
src/test/java/robustness_testing/RobustnessSupport.java       fuzzer (3 strategies, fixed seed) + board oracle + campaign statistics
src/test/java/robustness_testing/FenFuzzTest.java             10,000 fuzzed FENs: R1, R2, R3, oracle and reproducibility checks
src/test/java/robustness_testing/ImpossiblePositionTest.java  engine with legal edge cases (pass) and impossible positions: R4-R7
build.gradle                                                  task 'robustnessTest'
```
