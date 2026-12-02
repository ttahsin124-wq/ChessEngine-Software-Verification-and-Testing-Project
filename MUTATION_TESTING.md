# Mutation Testing — how good are our tests?

**Level:** test-suite quality (runs on top of the unit, perft, integration and property tests)
**Tool:** [PIT / pitest](https://pitest.org) 1.15.8 with the JUnit 5 plugin 1.2.1
**New tests:** `src/test/java/mutation_testing/MutantKillingTest.java`
**Report (after a run):** `build/reports/pitest/index.html`

Code coverage only says that a line was **executed** by some test. Mutation testing asks the harder question:
*if this line were wrong, would any test notice?*

PIT makes one small change at a time in the engine code (a **mutant**), for example `<` → `<=`, `&` → `|`,
`return x` → `return 0`, or deleting a method call, and runs the tests that cover that line.

* a test fails → the mutant is **killed** (good: the tests protect that code)
* all tests pass → the mutant **survived** (either a gap in the tests, or a change that does not alter behaviour)
* no test runs the line → **no coverage**

**Mutation score = killed ÷ generated.**

---

## 1. Scope

| | Included | Not included (why) |
|---|---|---|
| **Code mutated** | the chess engine: `Board`, `Move`, `MoveGenerator`, `Search` (incl. `BotV1`, `BotV2`, `Evaluation`, `FenTranslator`, `Perft`) | JavaFX screens, `Main`, `Applications` (covered by system tests), dev tools `Search.testing`, `MoveGenerator.utils`, and three console debug printers `Move.printMove`, `Perft.DEBUG_count_nodes`, `Perft.print_count_nodes` (never used by the game) |
| **Tests run** | `unit_testing`, `perft_testing`, `integration_testing`, `property_testing`, `mutation_testing` | `system_testing` (opens real windows, far too slow to repeat for every mutant); tests tagged `known-defect` (PIT needs every test to pass before it starts) |
| **Mutators** | PIT `DEFAULTS`: conditionals boundary, negate / remove conditionals, math operators, increments, return values, void method calls | – |

---

## 2. How to run

| What | Command (Windows) |
|---|---|
| Run mutation testing (about 4–5 minutes on 16 cores) | `gradlew.bat mutationTest` |
| Same, with PIT's detailed log (for troubleshooting) | `gradlew.bat mutationTest -PpitVerbose` |
| Run only the new mutant-killing tests | `gradlew.bat test --tests MutantKillingTest` |

Open `build/reports/pitest/index.html` in a browser: every class is listed with its score, and each source line
is coloured (green = all mutants killed, red = a mutant survived; hover to see which change survived).

> PIT is started with its command-line tool from the Gradle task `mutationTest` (see `build.gradle`), because the
> project uses Gradle 9.6. PIT's JUnit 5 plugin brings an older JUnit Platform library; it is excluded so that the
> project's own version is used (otherwise PIT crashes with `NoSuchMethodError ... streamNestedClasses`).

---

## 3. Results

### 3.1 Overall

| | Run 1 (existing tests) | Run 2 (+ `MutantKillingTest`) |
|---|---|---|
| Mutants generated | 1089 | 1089 |
| **Killed** | 1035 | **1039** |
| Survived | 47 | 43 |
| No coverage | 7 | 7 |
| **Mutation score** | **95.0 %** | **95.4 %** |
| Test strength (killed ÷ covered) | 95.7 % | 96.0 % |
| Line coverage of mutated classes | 95 % | 95 % |
| Tests executed by PIT | 50,500 | 49,412 |

Run 1 numbers are shown with the three debug printers excluded, the same as in run 2. Run 1 originally included them,
which added 26 mutants with no coverage (1115 in total).

**All 50 mutants that are still alive are equivalent or unreachable (section 4).** No test can kill them because
the mutated program behaves exactly like the original, so **every killable mutant is killed**.

### 3.2 Per class (run 2)

| Class | Mutants | Killed | Survived | No coverage | Score |
|---|---|---|---|---|---|
| `Board.BitBoard` | 225 | 210 | 15 | 0 | 93 % |
| `Move.Move` | 56 | 56 | 0 | 0 | 100 % |
| `Move.MoveList` | 3 | 3 | 0 | 0 | 100 % |
| `MoveGenerator.MoveGenerator` | 548 | 521 | 20 | 7 | 95 % |
| `MoveGenerator.PrecomputeMasks` | 126 | 124 | 2 | 0 | 98 % |
| `Search.BotV1.Bot` | 3 | 3 | 0 | 0 | 100 % |
| `Search.BotV2.BotV2` | 17 | 15 | 2 | 0 | 88 % |
| `Search.BotV2.Evaluation` | 24 | 24 | 0 | 0 | 100 % |
| `Search.FenTranslator` | 65 | 61 | 4 | 0 | 94 % |
| `Search.Perft` | 22 | 22 | 0 | 0 | 100 % |
| **Total** | **1089** | **1039** | **43** | **7** | **95.4 %** |

---

## 4. Analysis of every surviving mutant

Each survivor from run 1 was checked against the source code and put in one group.

### 4.1 Real test gaps → new tests written (all killed in run 2)

| Test | Mutant | Why it survived before | New test checks |
|---|---|---|---|
| **M1** | `FenTranslator.translate` line 103: removed `setEnPassantSquare(-1)` | every test loaded a FEN into a **new** board, whose en passant square is already -1 | loading a FEN without en passant into a board that had one clears it (the *Test Interface* screen does exactly this) |
| **M2**, **M2b** | `BotV2.bestMove` line 15: leaf evaluation replaced by `0` | the bot tests only used mates (scored ±∞), so the material evaluation was never really needed | white and black bot each capture an undefended knight instead of playing the first generated move |
| **M3** | `PrecomputeMasks.calculatePinnedMask` line 82: removed the "square behind the enemy pawn is occupied" check | no position had a piece behind the enemy pawn in the en-passant-pin situation | with K-P-p-r on one rank and a knight behind the black pawn, the white pawn can still capture the knight |

### 4.2 Equivalent mutants (the change does not alter behaviour) — 50 mutants

| Mutants | Where | Why the program behaves the same |
|---|---|---|
| 16 | `MoveGenerator` rook / bishop / queen, e.g. line 188 `if ((southRay & rMap) != 0)` → `\|` | the `if` is only a shortcut that skips an empty direction; the moves are computed from `rMap & ray` inside anyway |
| 1 | `MoveGenerator` knight line 320 `(captureMask & enemyPieces)` → `\|` | `getPieceAt` on an empty square returns -1, the same value the variable already has |
| 1 | `MoveGenerator` pawn line 103 en passant `!= -1` check removed | with no en passant square the mask is bit 63 (a8), which a pawn can never capture en passant |
| 9 | `MoveGenerator.getPieceAt` lines 728–740 | the last two checks are for the **king** and the final `return -1`; a king is never captured in a legal game, so those lines can't be reached (the queen check before them is then the only option) |
| 9 | `BitBoard` constructor lines 206 / 215 (`board[6]`, `board[7]`) | these "all white / all black pieces" values are computed but **never read**: the getters build them again from the piece boards → **dead code** |
| 5 | `BitBoard` `isCheckMate` lines 263, 269, 413, 414, 419 | the public field `isCheckMate` is written but **never read** anywhere in the project → **dead code** |
| 1 | `BitBoard.undoMove` line 409 (put the pawn back after a promotion) | the general undo has already put the pawn back on its start square, so this line repeats it → **redundant code** |
| 2 | `PrecomputeMasks` lines 56 / 95 `& ~(1L << kingIndex)` | the ray between king and attacker never contains the king's own square, so removing it changes nothing |
| 4 | `FenTranslator` lines 30 / 35, `>= '0'`, `<= '9'`, `>= 'a'`, `<= 'z'` → `>` / `<` | a FEN never contains the characters `0`, `9`, `a` or `z` at those places |
| 2 | `BotV2` lines 29 / 34 `>` → `>=` (and `<` → `<=`) | only changes **which** of several equally scored moves is chosen; that choice is not part of the requirements |

*Note:* in run 2 PIT reported one mutant on `BitBoard` line 215 as killed, with the killing test named
`BotLegalMoveIntegrationTest.[engine:jqwik]`. That is a mix of a JUnit test class and the jqwik engine. Because
`board[7]` is never read, this "kill" is noise. It probably comes from the property tests' randomly generated inputs.

### 4.3 Findings for the developers

Mutation testing does not only measure the tests; the equivalent mutants also point at code that can be removed:

* `BitBoard.board[6]` / `board[7]` (constructor) are computed but never used.
* `BitBoard.isCheckMate` is set in `makeMove` / `undoMove` but never read (the GUI decides checkmate itself, see system-test defects S3/S5/S7).
* `BitBoard.undoMove` line 409 repeats work already done by `undoMovePiece`.
* The first `if ((ray & map) != 0)` in each sliding direction is only an optimisation. That's fine, but it can't be tested.

---

## 5. Files

```
build.gradle                                         configuration 'pitest' + task 'mutationTest'
src/test/java/mutation_testing/MutantKillingTest.java   M1, M2, M2b, M3
build/reports/pitest/index.html                      HTML report (generated, not committed)
build/reports/pitest/mutations.xml / mutations.csv   every mutant with status and killing test
```
