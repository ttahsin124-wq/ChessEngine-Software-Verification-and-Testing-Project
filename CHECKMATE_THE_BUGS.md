# ♟️ Checkmate the Bugs: Software Verification & Testing Report

> **1,118 automated test cases. 10 bugs found. 99% coverage of the move generator.**
> A Java bitboard chess engine, put under test with unit, regression, oracle-based and metamorphic testing.

![tests](https://img.shields.io/badge/test%20cases-1118-blue)
![passed](https://img.shields.io/badge/passed-1101-brightgreen)
![failed](https://img.shields.io/badge/failed%20(known%20bugs)-17-red)
![pass rate](https://img.shields.io/badge/pass%20rate-98.5%25-yellowgreen)
![coverage](https://img.shields.io/badge/MoveGenerator%20coverage-99%25-brightgreen)
![JUnit](https://img.shields.io/badge/JUnit-5-25A162)
![JaCoCo](https://img.shields.io/badge/coverage-JaCoCo-orange)

---

## 📌 At a glance

| | |
|---|---|
| **Project under test** | Java 17 chess engine (bitboards, legal move generator, minimax bot, JavaFX GUI) |
| **Test framework** | JUnit 5 (Jupiter) + parameterized tests |
| **Coverage tool** | JaCoCo |
| **Build tool** | Gradle 9.6 |
| **Test methods written** | **94** |
| **Test cases executed** | **1,118** |
| ✅ **Passed** | **1,101** |
| ❌ **Failed** | **17**: every one reproduces a real, confirmed bug |
| **Pass rate** | **98.5%** |
| **Bugs found** | **11** (D1–D7, D9–D12) |

> **Why do some tests fail?** The 17 failing tests are tagged `known-defect`. Each one checks the
> *correct* behaviour of chess or of good software practice, and fails because the engine has a bug.
> They are the evidence for the defect report. When a bug is fixed, its test turns green and stays
> as a regression test.

---

## 🚀 How to run the tests

From the project root (the folder that contains `gradlew.bat`):

```bash
gradlew.bat test                              # all 1,118 test cases + summary table
gradlew.bat test -PskipKnownDefects           # only the 1,101 passing tests -> BUILD SUCCESSFUL
gradlew.bat test --tests MoveGeneratorTest    # a single test class (use the class name only)
gradlew.bat unitTest                          # only src/test/java/unit_testing/
gradlew.bat perftTest                         # only src/test/java/perft_testing/
gradlew.bat integrationTest                   # only src/test/java/integration_testing/
gradlew.bat systemTest                        # only src/test/java/system_testing/ (needs a desktop)
gradlew.bat performanceTest                   # only src/test/java/performance_testing/
gradlew.bat mutationTest                      # PIT mutation testing -> build/reports/pitest/index.html
gradlew.bat staticAnalysis                    # PMD + SpotBugs -> build/reports/pmd/main.html, build/reports/spotbugs/spotbugs.html
gradlew.bat staticAnalysisTest                # only src/test/java/static_analysis/
gradlew.bat robustnessTest                    # only src/test/java/robustness_testing/ (10,000 fuzzed FENs)
```

The per-folder tasks accept `-PskipKnownDefects` too. The 1,118 / 1,101 counts above cover unit + perft;
`gradlew.bat test` now also runs the 610 integration tests and 25 system tests (1,753 in total).

> On macOS / Linux / Git Bash use `./gradlew` instead of `gradlew.bat`.
> In PowerShell use `.\gradlew.bat`.

Every test prints `PASSED` / `FAILED` in the terminal, followed by this summary:

```
                         TEST SUMMARY
+------------------------------+---------+---------+---------+---------+
| Test class                   |   Total |  Passed |  Failed | Skipped |
+------------------------------+---------+---------+---------+---------+
| BitBoardTest                 |      45 |      42 |       3 |       0 |
| EvaluationTest               |     135 |     135 |       0 |       0 |
| FenTranslatorTest            |      31 |      22 |       9 |       0 |
| MoveGeneratorTest            |     298 |     297 |       1 |       0 |
| MoveListTest                 |       6 |       6 |       0 |       0 |
| MoveTest                     |      14 |      14 |       0 |       0 |
| PerftReferenceTest           |      24 |      20 |       4 |       0 |
| PerftRegressionTest          |     504 |     504 |       0 |       0 |
| PrecomputeMasksTest          |      29 |      29 |       0 |       0 |
| PrecomputeMovesTest          |      32 |      32 |       0 |       0 |
+------------------------------+---------+---------+---------+---------+
| TOTAL                        |    1118 |    1101 |      17 |       0 |
+------------------------------+---------+---------+---------+---------+
Result: FAILURE   (98.5% passed)
```

**HTML reports** (generated after every run):

| Report | Location |
|---|---|
| Test results (click any test to see expected vs. actual) | `build/reports/tests/test/index.html` |
| Code coverage (line-by-line, green / red / yellow) | `build/reports/jacoco/test/html/index.html` |

---

## 🧪 Testing techniques used

| # | Technique | Where it is used |
|---|---|---|
| 1 | **Unit testing** | Every engine class is tested in isolation |
| 2 | **Boundary value analysis** | Squares 0 / 63, a- and h-files, ranks 3 / 6, clock 99 / 100, bit-field limits, 256 / 257 list capacity, 218 maximum moves, 2,048 move history |
| 3 | **Equivalence partitioning** | Valid vs. invalid FEN classes; one test per move type (quiet, capture, en passant, castling, promotion) |
| 4 | **Decision table testing** | Castling: rights × empty squares × in check × path attacked × landing square attacked |
| 5 | **State transition testing** | Castling rights, en passant square, side to move, half-move clock |
| 6 | **Negative / robustness testing** | Malformed FEN strings, undo with no history, very long games |
| 7 | **Oracle-based testing (perft)** | Move counts compared with published reference values and hand-counted positions |
| 8 | **Reference-implementation oracle** | Every lookup table is compared on all 64 squares with an independent, simple implementation |
| 9 | **Regression testing** | 504 perft results that must never change |
| 10 | **Metamorphic testing** | Swapping colours must keep the move count and negate the evaluation score |
| 11 | **Property checking** | "No generated move leaves your own king in check", checked 2 plies deep on 126 positions |
| 12 | **Code coverage (white-box)** | JaCoCo line and branch coverage |

---

## 📋 Results per test class

### A. Unit tests: 590 test cases (577 ✅ / 13 ❌)

#### 1. `MoveTest`: move encoding (14 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Encode -> decode returns every field unchanged | 8 | ✅ |
| 2 | Each flag is isolated (capture, promotion, castling, en passant) | 1 | ✅ |
| 3 | Out-of-range values are masked and do not leak into other fields | 1 | ✅ |
| 4 | Square indices map to correct notation (h1 = 0, a8 = 63) | 4 | ✅ |

#### 2. `MoveListTest`: move container (6 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | A new list is empty | 1 | ✅ |
| 2 | `addMove` increases size and keeps order | 1 | ✅ |
| 3 | `clear` resets the list and it can be reused | 1 | ✅ |
| 4 | Holds exactly 256 moves (boundary) | 1 | ✅ |
| 5 | The 257th move exceeds capacity (boundary) | 1 | ✅ |
| 6 | `getMoves().length` is the capacity, not the size (root cause of D7) | 1 | ✅ |

#### 3. `BitBoardTest`: board state, make / undo (42 ✅ / 3 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Start position has the correct piece counts | 1 | ✅ |
| 2 | Start position has pieces on the correct squares | 1 | ✅ |
| 3 | White and black pieces never overlap | 1 | ✅ |
| 4 | Start state: white to move, all castling rights, no en passant | 1 | ✅ |
| 5 | Double pawn push sets the en passant square | 1 | ✅ |
| 6 | Any other move clears the en passant square | 1 | ✅ |
| 7 | Castling rights follow the state-transition rules | 6 | ✅ |
| 8 | Castling moves both king and rook | 4 | ✅ |
| 9 | Half-move clock: +1 quiet move, reset on pawn move / capture | 1 | ✅ |
| 10 | En passant removes the captured pawn | 1 | ✅ |
| 11 | Promotion replaces the pawn | 1 | ✅ |
| 12 | Clock: minutes converted to seconds | 4 | ✅ |
| 13 | Each player's clock is independent | 1 | ✅ |
| 14 | 1,000 moves made and undone return to the start position | 1 | ✅ |
| 15 | **[D10]** A game longer than 2,048 moves does not crash | 1 | ❌ |
| 16 | Make + undo restores the board (15 move types) | 15 | ✅ |
| 17 | Undo restores an existing en passant square | 1 | ✅ |
| 18 | **[D1]** Undo restores "no en passant square" (-1) | 1 | ❌ |
| 19 | 4 moves undone in reverse order return to the start | 1 | ✅ |
| 20 | **[D9]** Undo with no history gives a clear error | 1 | ❌ |

#### 4. `FenTranslatorTest`: FEN parsing (22 ✅ / 9 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Start FEN equals the constructor's board | 1 | ✅ |
| 2 | Corner squares (a1, h1, a8, h8) placed correctly | 1 | ✅ |
| 3 | Side to move field | 2 | ✅ |
| 4 | Castling field (7 combinations) | 7 | ✅ |
| 5 | En passant field (boundary files / ranks) | 6 | ✅ |
| 6 | En passant `-` means none | 1 | ✅ |
| 7 | Half-move clock (0, 1, 99, 100) | 4 | ✅ |
| 8 | **[D9]** Invalid FEN rejected with `IllegalArgumentException` | 9 | ❌ |

#### 5. `PrecomputeMovesTest`: lookup tables (32 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1–5 | Knight, king, rook, bishop, queen tables correct on all 64 squares | 5 | ✅ |
| 6 | 8 direction tables correct | 1 | ✅ |
| 7–10 | Pawn pushes and captures (white and black), no a/h-file wrap | 4 | ✅ |
| 11 | Knight move counts on edges / corners | 7 | ✅ |
| 12 | King move counts on edges / corners | 7 | ✅ |
| 13 | Rook / bishop / queen move counts | 5 | ✅ |
| 14 | A piece never attacks its own square | 1 | ✅ |
| 15 | Attack symmetry: if A attacks B then B attacks A | 1 | ✅ |
| 16 | Ray table = exactly the squares in between | 1 | ✅ |

#### 6. `PrecomputeMasksTest`: check, pin and attack detection (29 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Not in check: all squares allowed | 1 | ✅ |
| 2 | Single check by knight / pawn / rook / bishop / queen / black side | 6 | ✅ |
| 3 | Blocked slider is not a check | 1 | ✅ |
| 4 | Double check: only the king may move | 1 | ✅ |
| 5 | Orthogonal pin | 1 | ✅ |
| 6 | Diagonal pin | 1 | ✅ |
| 7 | Black pieces can be pinned | 1 | ✅ |
| 8 | No-pin situations | 5 | ✅ |
| 9 | `isSquareAttacked` (pawn, knight, king, rook, bishop, queen, blocked, x-ray) | 12 | ✅ |

#### 7. `MoveGeneratorTest`: legal move generation (297 ✅ / 1 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Piece mobility in the centre of an empty board | 4 | ✅ |
| 2 | King mobility: corner, edge, centre | 3 | ✅ |
| 3 | Start position: 20 moves for each side | 1 | ✅ |
| 4 | Maximum-move position: 218 legal moves (boundary) | 1 | ✅ |
| 5 | Rook stops at own piece, captures enemy piece | 1 | ✅ |
| 6 | Captures record the correct captured piece | 1 | ✅ |
| 7 | **[D11]** Quiet moves store capture field 0 | 1 | ❌ |
| 8 | Pawn rules (blocked, double push, captures, no wrap, black pawns) | 9 | ✅ |
| 9 | Promotion: 4 moves per promotion square | 3 | ✅ |
| 10 | Pinned pieces (knight, rook, bishop, pawn, queen) | 6 | ✅ |
| 11 | Single check: block, capture or king move | 1 | ✅ |
| 12 | Double check: king moves only | 1 | ✅ |
| 13 | King cannot retreat along the checking line | 1 | ✅ |
| 14 | Kings may not stand next to each other | 1 | ✅ |
| 15 | Checkmate (fool's mate): 0 moves | 1 | ✅ |
| 16 | Stalemate: 0 moves, not in check | 1 | ✅ |
| 17 | Castling decision table | 10 | ✅ |
| 18 | Property: no move leaves own king in check (126 positions) | 126 | ✅ |
| 19 | Metamorphic: colour-mirrored position has the same move count (126 positions) | 126 | ✅ |

#### 8. `EvaluationTest`: material evaluation (135 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Start position scores 0 | 1 | ✅ |
| 2 | Kings only scores 0 | 1 | ✅ |
| 3 | Each piece has its documented value | 5 | ✅ |
| 4 | Missing black queen = +900 | 1 | ✅ |
| 5 | Score is independent of the side to move | 1 | ✅ |
| 6 | Metamorphic: swapping colours negates the score (126 positions) | 126 | ✅ |

### B. Perft (component / regression) tests: 528 test cases (524 ✅ / 4 ❌)

*Perft counts every position reachable to a given depth. It is the standard way to verify a chess move generator.*

#### 9. `PerftRegressionTest` (504 ✅ / 0 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | 126 built-in positions × depths 1–4 match expected counts | 504 | ✅ |

#### 10. `PerftReferenceTest` (20 ✅ / 4 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Published reference positions (chessprogramming.org, TalkChess) | 19 | ✅ |
| 2 | **[D4]** En passant with a pawn pinned along a rank | 2 | ❌ |
| 3 | **[D2]** En passant may capture the pawn that is giving check | 1 | ❌ |
| 4 | **[D3]** En passant must not expose own king on a diagonal | 1 | ❌ |
| 5 | Ordinary en passant is generated | 1 | ✅ |

---

## 🐞 Defect report

| ID | Severity | Defect | Location | Found by |
|---|---|---|---|---|
| **D1** | High | `undoMove` restores the en passant square as **255** instead of **-1** (`& 0xFF` mask) | `Board/BitBoard.java:234`, `:434` | `BitBoardTest` |
| **D2** | High | Legal en passant capture of the **checking pawn** is not generated (9 moves expected, 8 generated) | `moveGenerator/MoveGenerator.java:92` | `PerftReferenceTest` |
| **D3** | High | **Illegal** en passant that exposes own king on a diagonal is generated (5 expected, 6 generated) | `moveGenerator/PrecomputeMasks.java` | `PerftReferenceTest` |
| **D4** | Medium | Wrong perft counts with a rank-pinned pawn in en passant positions (Position 3 depth 5: 674,543 vs 674,624) | `moveGenerator/PrecomputeMasks.java:73` | `PerftReferenceTest` |
| **D5** | High | Bot chooses **stalemate** in a won position (scores stalemate like checkmate). **Fixed:** no legal moves now scores 0 for stalemate and ±mate for checkmate | `search/BotV2/BotV2.java:19` | exploratory run*, `BotStalemateIntegrationTest`, `MetamorphicTest` |
| **D6** | Medium | Bot returns a **stale move** from an earlier search when it has no legal moves | `search/BotV2/BotV2.java:10` | exploratory run* |
| **D7** | High | Checkmate never detected on click: `Moves.length == 0` checks capacity (256), not size | `controller/PlayerBotController.java:116` | code review* |
| **D9** | Medium | Malformed FEN / undo without history crash with raw exceptions instead of clear errors | `search/FenTranslator.java`, `Board/BitBoard.java` | `FenTranslatorTest`, `BitBoardTest` |
| **D10** | Medium | Crash (`ArrayIndexOutOfBoundsException`) after **2,048 moves**: fixed-size history, no draw rule | `Board/BitBoard.java:12` | `BitBoardTest` |
| **D11** | Low | Knight quiet moves store **15** in the capture field; all other pieces store 0 | `moveGenerator/MoveGenerator.java` | `MoveGeneratorTest` |
| **D12** | Medium | A pawn on a line with its king, an enemy pawn and an enemy rook/queen can **never move to h5**: the mask starts as `0xFFFFFFFEFFFFFFFFL` (bit 32 = h5 cleared) instead of `-1L`. Found by differential testing | `moveGenerator/PrecomputeMasks.java:73` | `MoveGenDifferentialTest` |
| **C1** | High | Player's move queued with `Platform.runLater` reads `selectedRow/Col` after the worker reset them to -1: `ArrayIndexOutOfBoundsException` on the UI thread, move not counted. **Fixed** | `controller/PlayerBotController.java` (`playerMoves`) | `PlayerVsBotConcurrencyTest` |
| **C2** | Medium | Two quick clicks lose the move: `selectedSquare` was only set later on the UI thread. **Fixed** | `controller/PlayerBotController.java` (`selectSquare`) | `PlayerVsBotConcurrencyTest` |
| **C3** | Medium | Click worker and Bot-vs-Bot game thread are non-daemon: the program keeps running after the window closes. **Fixed** | `controller/PlayerBotController.java`, `controller/BotVsBotController.java` | `PlayerVsBotConcurrencyTest`, `BotVsBotConcurrencyTest` |
| **C4** | Medium | A late redraw shows a position from **inside the bot's search** (search runs on the board being drawn). **Fixed** | `controller/BotVsBotController.java` (`makeMove`), `controller/PlayerBotController.java` | `BotVsBotConcurrencyTest` |

\* D5, D6 and D7 are confirmed but will get automated tests in the integration and GUI testing phases.
(D8, a wrong win message caused by operator precedence, was found by code review and will be covered by GUI testing.)

---

## 📊 Code coverage (JaCoCo)

| Package | Line coverage | Branch coverage |
|---|---|---|
| `MoveGenerator` | **99.2%** | **98.8%** |
| `Board` | **99.0%** | **96.0%** |
| `Search` (FEN, perft) | 74.8% | 70.6% |
| `Move` | 67.9% | 100% |
| `Search/BotV2` | 38.2% | 0% |
| GUI, bots, debug classes | 0% | 0% |
| **Total** | **62.7%** | **79.2%** |

> 💡 **Lesson learned:** `MoveGenerator` has **99% branch coverage yet still contains 3 confirmed bugs**
> (D2, D3, D4). High coverage shows that code was *executed*, not that it is *correct*. That is why this
> project also uses oracles, metamorphic relations and, next, mutation testing.

---

## 📁 Test suite structure

```
src/test/java/
├── unit_testing/                                # UNIT TESTS (one class under test each)
│   ├── board_tests/BitBoardTest.java                  # board state, make/undo, clocks, history limit
│   ├── move_tests/MoveTest.java                       # move encoding
│   ├── move_tests/MoveListTest.java                   # move container
│   ├── move_generator_tests/PrecomputeMovesTest.java   # lookup tables
│   ├── move_generator_tests/PrecomputeMasksTest.java   # check, pin, attack detection
│   ├── move_generator_tests/MoveGeneratorTest.java     # legal move generation
│   ├── search_tests/FenTranslatorTest.java            # FEN parsing
│   └── search_tests/EvaluationTest.java               # evaluation function (Search.BotV2)
├── perft_testing/                               # PERFT TESTS (move-count regression)
│   ├── PerftRegressionTest.java                 # 504 regression cases
│   └── PerftReferenceTest.java                  # published reference values
├── integration_testing/                                # INTEGRATION TESTS (see INTEGRATION_TESTING.md)
├── mutation_testing/                            # tests added after MUTATION TESTING (see MUTATION_TESTING.md)
├── performance_testing/                         # PERFORMANCE TESTS: time budgets (see PERFORMANCE_TESTING.md)
├── static_analysis/                             # tests that confirm STATIC ANALYSIS warnings (see STATIC_ANALYSIS.md)
├── robustness_testing/                          # ROBUSTNESS / FUZZ TESTS: bad input (see ROBUSTNESS_TESTING.md)
├── system_testing/                              # SYSTEM TESTS of the JavaFX screens (see SYSTEM_TESTING.md)
└── testsupport/ChessTestSupport.java            # shared helpers: squares, FEN, moves, snapshots
```

---

## 🗺️ Roadmap: what comes next

| Phase | Test type | Planned tests | Status |
|---|---|---|---|
| 1 | Unit testing + perft regression | 94 methods / 1,118 cases | ✅ **Done** |
| 2 | Integration testing (bot + generator + board) | 610 cases, see `INTEGRATION_TESTING.md` | ✅ **Done** |
| 3 | Property-based testing (jqwik, random positions) | 6 properties, see `PROPERTY_BASED_TESTING.md` | ✅ **Done** |
| 4 | Mutation testing (PIT): mutation score | 1,089 mutants, score 95.4 %, see `MUTATION_TESTING.md` | ✅ **Done** |
| 5 | System / GUI testing (real JavaFX screens) | 25 automated + 6 manual, see `SYSTEM_TESTING.md` | ✅ **Done** |
| 6 | Performance testing (time budgets) | 12 cases, see `PERFORMANCE_TESTING.md` | ✅ **Done** |
| 7 | Static analysis (PMD + SpotBugs) | 221 warnings reviewed, 4 confirming tests, see `STATIC_ANALYSIS.md` | ✅ **Done** |
| 8 | Robustness / fuzz testing | 10,000 fuzzed FENs + 14 position cases, defects R1–R7, see `ROBUSTNESS_TESTING.md` | ✅ **Done** |
| 9 | Continuous integration (optional) · acceptance testing, see `ACCEPTANCE_TESTING.md` | optional | 🔜 CI optional · ✅ acceptance |
| 10 | Differential testing (vs. the chesslib reference engine) | ~900,000 positions compared, found new defect D12, see `DIFFERENTIAL_TESTING.md` | ✅ **Done** |
| 11 | Concurrency testing (UI thread vs. game thread) | 5 cases, found defects C1–C4 (all fixed), see `CONCURRENCY_TESTING.md` | ✅ **Done** |

---

<p align="center"><b>♟️ Every bug found is a bug that will never reach a user. ♟️</b></p>
