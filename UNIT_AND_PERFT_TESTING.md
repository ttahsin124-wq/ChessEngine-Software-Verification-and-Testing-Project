# Unit Testing and Perft Testing

**Folders:** `src/test/java/unit_testing/`, `src/test/java/perft_testing/`
**Test classes:** `MoveTest`, `MoveListTest`, `BitBoardTest`, `FenTranslatorTest`, `PrecomputeMovesTest`,
`PrecomputeMasksTest`, `MoveGeneratorTest`, `EvaluationTest` (unit) and `PerftRegressionTest`, `PerftReferenceTest` (perft)
**Run:** `gradlew.bat unitTest`, `gradlew.bat perftTest`
**System under test:** board (`BitBoard`), move encoding (`Move`, `MoveList`), move generator (`MoveGenerator`,
`PrecomputeMoves`, `PrecomputeMasks`), FEN reader (`FenTranslator`), perft (`Perft`) and evaluation (`Evaluation`)

This was the first testing phase of the project (formerly the report `CHECKMATE_THE_BUGS.md`). The other 12 testing
types have their own reports; the overview of all 14 is in `README.md`.

---

## 1. What are unit testing and perft testing?

**Unit testing** checks the smallest parts of the program, one class or method at a time, without the rest of the
program. Each test follows **Arrange → Act → Assert**: build a board, make a move, check the result.

**Perft** ("performance test", also called *move path enumeration*) plays every legal move from a position down to a
given depth and counts the positions reached. The correct counts are known, so any difference means a bug in the move
generator, `makeMove` or `undoMove`. In this project perft is used two ways:

* **Regression testing** (`PerftRegressionTest`): the engine's own 126 positions (`FenTranslator.FENS`) × depths 1–4 =
  **504** counts (`FenTranslator.RESULTS`) that must never change after a code change.
* **Oracle-based testing** (`PerftReferenceTest`): counts compared with **published** values from chessprogramming.org
  and the TalkChess edge-case collection, plus small positions whose legal moves are counted by hand.

## 2. Summary

| | Test cases | ✅ Passed | ❌ Failed (`known-defect`) |
|---|---|---|---|
| Unit tests (8 classes) | 590 | 579 | 11 |
| Perft tests (2 classes) | 528 | 524 | 4 |
| **Total** | **1,118** | **1,103** | **15** |

Every failing test is tagged `known-defect`: it checks the **correct** behaviour and fails because of a real bug
(section 5). When a bug is fixed, its test turns green and stays as a regression test.
(Before the SA2 fix in `STATIC_ANALYSIS.md`: 1,101 passed, 17 failed.)

## 3. Testing techniques used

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

## 4. Results per test class

### 4.1 Unit tests: 590 test cases (579 ✅ / 11 ❌)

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

#### 4. `FenTranslatorTest`: FEN parsing (24 ✅ / 7 ❌)
| # | Test | Cases | Result |
|---|---|---|---|
| 1 | Start FEN equals the constructor's board | 1 | ✅ |
| 2 | Corner squares (a1, h1, a8, h8) placed correctly | 1 | ✅ |
| 3 | Side to move field | 2 | ✅ |
| 4 | Castling field (7 combinations) | 7 | ✅ |
| 5 | En passant field (boundary files / ranks) | 6 | ✅ |
| 6 | En passant `-` means none | 1 | ✅ |
| 7 | Half-move clock (0, 1, 99, 100) | 4 | ✅ |
| 8 | **[D9]** Invalid FEN rejected with `IllegalArgumentException` | 9 | 2 ✅ / 7 ❌ (`unknown piece letter X` and `garbage board` pass since the SA2 fix) |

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

### 4.2 Perft (regression / oracle) tests: 528 test cases (524 ✅ / 4 ❌)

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

## 5. Defects found

| ID | Severity | Defect | Location | Found by |
|---|---|---|---|---|
| **D1** | High | `undoMove` restores the en passant square as **255** instead of **-1** (`& 0xFF` mask) | `Board/BitBoard.java:234`, `:434` | `BitBoardTest` |
| **D2** | High | Legal en passant capture of the **checking pawn** is not generated (9 moves expected, 8 generated) | `moveGenerator/MoveGenerator.java:92` | `PerftReferenceTest` |
| **D3** | High | **Illegal** en passant that exposes own king on a diagonal is generated (5 expected, 6 generated) | `moveGenerator/PrecomputeMasks.java` | `PerftReferenceTest` |
| **D4** | Medium | Wrong perft counts with a rank-pinned pawn in en passant positions (Position 3 depth 5: 674,543 vs 674,624) | `moveGenerator/PrecomputeMasks.java:73` | `PerftReferenceTest` |
| **D5** | High | Bot chooses **stalemate** in a won position (scores stalemate like checkmate). **Fixed:** no legal moves now scores 0 for stalemate and ±mate for checkmate | `search/BotV2/BotV2.java:19` | exploratory run, `BotStalemateIntegrationTest`, `MetamorphicTest` |
| **D6** | Medium | Bot returns a **stale move** from an earlier search when it has no legal moves | `search/BotV2/BotV2.java:10` | exploratory run, `BotNoMovesIntegrationTest` |
| **D7** | High | Checkmate never detected on click: `Moves.length == 0` checks capacity (256), not size. **Also found by system testing as S7** (`ST-PB-18`) | `controller/PlayerBotController.java:116` | code review, `PlayerVsBotSystemTest` (S7) |
| **D9** | Medium | Malformed FEN / undo without history crash with raw exceptions instead of clear errors. **Partly fixed:** unknown piece and castling letters are now rejected (SA2 fix, `STATIC_ANALYSIS.md`) | `search/FenTranslator.java`, `Board/BitBoard.java` | `FenTranslatorTest`, `BitBoardTest` |
| **D10** | Medium | Crash (`ArrayIndexOutOfBoundsException`) after **2,048 moves**: fixed-size history, no draw rule | `Board/BitBoard.java:12` | `BitBoardTest` |
| **D11** | Low | Knight quiet moves store **15** in the capture field; all other pieces store 0 | `moveGenerator/MoveGenerator.java` | `MoveGeneratorTest` |
| **D12** | Medium | A pawn on a line with its king, an enemy pawn and an enemy rook/queen can **never move to h5**: the mask starts as `0xFFFFFFFEFFFFFFFFL` (bit 32 = h5 cleared) instead of `-1L`. Found by differential testing | `moveGenerator/PrecomputeMasks.java:73` | `MoveGenDifferentialTest` |

D8 (wrong win message, operator precedence) was found by code review; system testing confirmed it as **S4**.
Defects found by the later testing types are listed in their own reports (S1–S9, R1–R7, SA1–SA7, C1–C4, MSE1) and
summarised in `README.md`.

## 6. Code coverage (JaCoCo, whole test suite)

| Package | Line coverage | Branch coverage |
|---|---|---|
| `MoveGenerator` | **99.2 %** | **98 %** |
| `Board` | **99.0 %** | **96 %** |
| `Search.BotV2` | 94.7 % | 100 % |
| `Search` (FEN, perft) | 75.7 % | 80 % |
| `Move` | 67.9 % | 100 % |
| **Total** | **83.4 %** (1,446 of 1,733 lines) | **90 %** |

**Lesson learned:** `MoveGenerator` has 98 % branch coverage, yet perft and differential testing still found bugs in it
(D2, D3, D4, D12). Coverage shows that code was *executed*, not that it is *correct*. That is why the project also
uses oracles, metamorphic relations and mutation testing.

## 7. How to run

```
gradlew.bat unitTest                            all unit tests
gradlew.bat perftTest                           all perft tests
gradlew.bat unitTest -PskipKnownDefects         only the tests that must pass
gradlew.bat test --tests MoveGeneratorTest      one test class
```

Reports: `build/reports/tests/unitTest/index.html`, `build/reports/tests/perftTest/index.html`,
coverage in `build/reports/jacoco/test/html/index.html`.

## 8. Files

```
src/test/java/
├── unit_testing/
│   ├── board_tests/BitBoardTest.java                   board state, make/undo, clocks, history limit
│   ├── move_tests/MoveTest.java                        move encoding
│   ├── move_tests/MoveListTest.java                    move container
│   ├── move_generator_tests/PrecomputeMovesTest.java   lookup tables
│   ├── move_generator_tests/PrecomputeMasksTest.java   check, pin, attack detection
│   ├── move_generator_tests/MoveGeneratorTest.java     legal move generation
│   ├── search_tests/FenTranslatorTest.java             FEN parsing
│   └── search_tests/EvaluationTest.java                evaluation function
├── perft_testing/
│   ├── PerftRegressionTest.java                        504 regression cases
│   └── PerftReferenceTest.java                         published reference values + hand-counted en passant cases
└── testsupport/ChessTestSupport.java                   shared helpers: squares, FEN, moves, snapshots
```
