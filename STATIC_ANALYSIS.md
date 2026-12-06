# Static Analysis: finding bugs without running the code

**Level:** static testing (the code is **read**, not executed)
**Tools:** [PMD](https://pmd.github.io) 7.7.0 (source code rules) and [SpotBugs](https://spotbugs.github.io) 4.8.6 (bug patterns in the compiled bytecode)
**Configuration:** `static_analysis/pmd-ruleset.xml`, `static_analysis/spotbugs-exclude.xml`, `build.gradle`
**Confirming tests:** `src/test/java/static_analysis/StaticAnalysisFindingsTest.java`
**Reports (after a run):** `build/reports/pmd/main.html`, `build/reports/spotbugs/spotbugs.html`

Every other test level runs the program and checks the output. Static analysis looks at the code itself and
reports patterns that are often bugs. Examples are a `switch` without `default`, a stream that is never closed,
or mutable `static` data that every thread shares.

A static analysis warning is only a **suspicion**. So every warning was reviewed by hand and put into a group
(section 4). For the most important ones we wrote a test that runs the code. If the test fails, the warning is a
**real defect**. If it passes, the warning is a **false positive**.

---

## 1. Scope

| | Included | Not included (why) |
|---|---|---|
| **Code analysed** | all production code in `src/main/java` (engine, JavaFX controllers, start-up, dev tools): 3,615 lines | the test code (it is not delivered to users) |
| **PMD rules** | PMD's `quickstart` rule set (the rules most Java projects agree on) plus extra rules for complexity, threads, internal arrays, unused assignments | naming rules: the project deliberately uses names like `count_nodes` and package names that start with a capital letter. Reporting these 100+ times would hide the real findings |
| **SpotBugs** | effort `max`, every priority (`-low`), all bug categories | nothing excluded, so the exclude file is empty on purpose |

The tools **report** findings but do not fail the build (`ignoreFailures = true`), so the team decides what to fix.

---

## 2. How to run

| What | Command (Windows) |
|---|---|
| Run both tools (about 15 seconds) | `gradlew.bat staticAnalysis` |
| Only PMD | `gradlew.bat pmdMain` |
| Only SpotBugs | `gradlew.bat spotbugs` |
| Run the tests that confirm the warnings | `gradlew.bat staticAnalysisTest` |

In IntelliJ: Gradle panel → `Tasks` → `verification` → double-click `staticAnalysis`, then open the two HTML
reports in a browser.

---

## 3. Results

### 3.1 Overall

| Tool | Warnings | High priority | Medium | Low |
|---|---|---|---|---|
| SpotBugs | 95 | 3 | 68 | 24 |
| PMD | 126 | – | 31 (priority 2) | 95 (priority 3–4) |
| **Total** | **221** | | | |

| Classification after manual review | Warnings | Share |
|---|---|---|
| **Real defect, confirmed by a new failing test** (SA1, SA2) | 31 | 14 % |
| Real defect already found by an earlier test level (S7, exit handling, unused `isCheckMate`) | 5 | 2 % |
| Real defect found by code review, no test (swallowed exceptions, broken dev tool) | 7 | 3 % |
| Dead code (never called / never used) | 7 | 3 % |
| **False positive** (confirmed by tests SA3, SA4, or the rule doesn't apply) | 43 | 19 % |
| Design risk accepted (public fields, shared references) | 39 | 18 % |
| Maintainability / style (complexity, `System.out`, layout) | 89 | 40 % |
| **Total** | **221** | 100 % |

**50 of the 221 warnings (23 %) point at a real problem in the code.** About one in five warnings is a false
positive, which is why the manual review is needed.

### 3.2 SpotBugs warnings by type

| Bug type | Count | Meaning | Group |
|---|---|---|---|
| `MS_PKGPROTECT` | 28 | public static field can be changed by any class | 16 engine → **SA1**; 12 `ImageLoader` → design |
| `UPM_UNCALLED_PRIVATE_METHOD` | 18 | private method never called | 16 FXML handlers → **false positive (SA3)**; 2 dead code |
| `PA_PUBLIC_PRIMITIVE_ATTRIBUTE` | 14 | public non-final field | design |
| `MS_MUTABLE_ARRAY` | 9 | public static array, contents can be changed | 7 engine → **SA1**; 2 `FenTranslator.FENS/RESULTS` → design |
| `MS_FINAL_PKGPROTECT` | 4 | `pinnedMaskBoard`, `checkMask`: static, not final, public | **SA1** |
| `UI_INHERITANCE_UNSAFE_GETRESOURCE` | 4 | `getClass().getResource` in a non-final class | design (classes are not extended) |
| `EI_EXPOSE_REP` / `EI_EXPOSE_REP2` / `EI_EXPOSE_STATIC_REP2` | 6 | returns or stores a mutable object | `MoveList.getMoves` → **S7**; others design |
| `DM_EXIT` | 2 | `System.exit` in the controllers | real (see 4.2) |
| `DMI_HARDCODED_ABSOLUTE_FILENAME`, `OS_OPEN_STREAM`, `DM_DEFAULT_ENCODING` | 4 | `PerftTesting` | real (dev tool, 4.3) |
| `RV_RETURN_VALUE_IGNORED_BAD_PRACTICE` | 1 | `executor.submit(...)` result ignored | real (4.3) |
| `SF_SWITCH_NO_DEFAULT` | 1 | FEN piece `switch` without `default` | **SA2** |
| `URF_UNREAD_PUBLIC_OR_PROTECTED_FIELD` | 1 | `BitBoard.isCheckMate` never read | dead code (also found by mutation testing) |
| `UUF_UNUSED_PUBLIC_OR_PROTECTED_FIELD`, `NM_METHOD_NAMING_CONVENTION`, `DMI_RANDOM_USED_ONLY_ONCE` | 3 | unused `startBtn`, `TestPerft()`, `new Random()` per call | dead code / design |

### 3.3 PMD warnings by rule

| Rule | Count | Group |
|---|---|---|
| `SystemPrintln` | 31 | style: console output instead of a logger (mostly debug and benchmark code) |
| `CyclomaticComplexity` + `NPathComplexity` | 27 | maintainability (section 4.5) |
| `UnusedPrivateMethod` | 18 | 16 FXML handlers → **false positive (SA3)**; 2 dead code |
| `UseUtilityClass` | 13 | style: classes with only static methods have a public constructor |
| `OneDeclarationPerLine` | 10 | style |
| `DoNotUseThreads` | 9 | false positive: the rule is meant for Java EE web servers, this is a desktop app |
| `NonExhaustiveSwitch` | 3 | **SA2** (piece and castling letters in `FenTranslator`) |
| `AvoidReassigningParameters`, `LiteralsFirstInComparisons`, `SingularField`, `UnnecessaryFullyQualifiedName` | 8 | style |
| `UnusedAssignment` | 2 | `BotV2.bestMove` → **false positive (SA4)** |
| `CloseResource` | 2 | real (`PerftTesting`, 4.3) |
| `MethodReturnsInternalArray` | 1 | `MoveList.getMoves` → **S7** |
| `AvoidFieldNameMatchingMethodName` | 1 | design: field `bestMove` and method `bestMove()` share a name |
| `UnusedFormalParameter` | 1 | dead code: `Main.openApp(..., portalStage)` |

---

## 4. Analysis

### 4.1 Real defects confirmed by a new test (`StaticAnalysisFindingsTest`)

| ID | Warning | What the test does | Result |
|---|---|---|---|
| **SA1** | SpotBugs `MS_MUTABLE_ARRAY`, `MS_FINAL_PKGPROTECT`, `MS_PKGPROTECT` on `MoveGenerator`, `PrecomputeMasks`, `PrecomputeMoves` (27 warnings) | runs two perft searches **at the same time** on two separate boards (start position depth 4 and Kiwipete depth 3), 5 rounds | ✅ **passes (fixed)**. Before the fix it failed every run: wrong counts (e.g. Kiwipete 4,453 instead of 97,862), and sometimes the engine **crashed** with `ArrayIndexOutOfBoundsException: Index 64 out of bounds for length 64` |
| **SA2** | SpotBugs `SF_SWITCH_NO_DEFAULT`, PMD `NonExhaustiveSwitch` (4 warnings) | loads the FEN `4k3/8/8/8/8/8/8/4X3 w - - 0 1` (`X` is not a chess piece) | ✅ **passes (fixed)**. Before the fix the FEN was accepted without an error, and the board had **no white king** |

**SA1 (thread safety).** The move generator keeps its working data in `static` fields: `pinnedMaskBoard`,
`checkMask`, `isWhite` and the `pinnedPieces` array. `BotV2` also stores its answer in the static field
`bestMove`. All games in the program share this one copy. That is fine while only one search runs, but the
portal window (`Main`) can open *Player vs Bot* and *Bot vs Bot* together, and each of them runs the engine on
its own thread. Then one game overwrites the other's pin and check masks halfway through a search, so the engine
generates illegal moves, misses legal ones, or crashes. In *Bot vs Bot*, clicking **Start** twice also starts two
threads on the same board. No functional test found this, because every other test uses one thread.
*Fix (applied):* `MoveGenerator.generateMoves` is now `synchronized`. The masks are only used during one call,
so two games can no longer overwrite each other's masks: they take turns per call. All performance budgets still pass.
Not fixed: `BotV2.bestMove` is still a static field shared by all games. The cleaner long-term fix is still to move
the masks into an object owned by each search and to return the best move instead of storing it.

**SA2 (input validation).** `FenTranslator.translate` has no `default` branch in its piece and castling
`switch` statements, so unknown letters are skipped without any message. The *Test Interface* screen loads
FENs, so a typing mistake gives a broken position (no king), and then the move generator works on an
impossible board. *Fix (applied):* the piece `switch` statements now have
`default: throw new IllegalArgumentException("Unknown piece ...")`, and the castling field is checked
(`-` or only `KQkq`) before the board is changed, so a bad FEN never half-loads.

Both tests were tagged `known-defect` until the fixes. They now pass and stay in the suite as regression tests.
The SA2 fix also makes two cases of the D9 test pass (`garbage board`, `unknown piece letter X`).

### 4.2 Real defects that earlier test levels had already found

| Warning | Earlier finding |
|---|---|
| `EI_EXPOSE_REP` / `MethodReturnsInternalArray` on `MoveList.getMoves()` | returns the whole 256-slot array. `PlayerBotController` uses `getMoves().length` (always 256) to detect checkmate → system test defect **S7** |
| `DM_EXIT` in `PlayerBotController.checkMate` / `BotVsBotController.checkMate` | after the message the JavaFX thread sleeps 5 s and calls `System.exit(0)`: the window freezes, then the program closes without asking. The system tests needed an exit guard because of this (`SYSTEM_TESTING.md`) |
| `URF_UNREAD_PUBLIC_OR_PROTECTED_FIELD` on `BitBoard.isCheckMate` | the same dead code that mutation testing found (equivalent mutants, `MUTATION_TESTING.md` 4.3) |

So the static tools found some of the same problems as the dynamic tests, without running the program.
The opposite also happens: mutation testing found the unused `board[6]` / `board[7]` array elements, which
neither static tool can see.

### 4.3 Real defects found by the review (no automated test)

| Warning | Problem |
|---|---|
| `RV_RETURN_VALUE_IGNORED_BAD_PRACTICE`, `PlayerBotController` line 80 | each click runs in `clockExecutor.submit(...)` and the returned `Future` is thrown away. If the click handler throws an exception (for example the SA1 crash), **nobody sees it**: no message, no stack trace, and the game stops reacting. *Fix:* use `execute(...)` or catch and show the exception |
| `DMI_HARDCODED_ABSOLUTE_FILENAME` ×2, `OS_OPEN_STREAM`, `DM_DEFAULT_ENCODING`, PMD `CloseResource` ×2, `search/testing/PerftTesting.java` | the dev tool reads `D:\Chess\Algorithms\Chess_Bot\...\expected.csv`, a path that only exists on the original author's PC, and never closes the two readers. It can't work on any other machine. *Fix:* use a relative path or resource and `try-with-resources` |

### 4.4 False positives (the warning is wrong)

| Warning | Why it is wrong | Proof |
|---|---|---|
| 16× SpotBugs `UPM_UNCALLED_PRIVATE_METHOD` and 16× PMD `UnusedPrivateMethod` on the `@FXML` methods (`initialize`, `onStartClick`, `onWhitePawnClick`, ...) | JavaFX's `FXMLLoader` calls them by **reflection** (`onAction="#onWhitePawnClick"` in the `.fxml` file), which a static tool can't see | **SA3** checks that every private `@FXML` handler is named in a view → ✅ passes (13 handlers). The system tests also click these buttons |
| 2× PMD `UnusedAssignment` on `BotV2.bestMove` | the value is read by the getter that **Lombok** generates at compile time; PMD only reads the source, where the getter doesn't exist | **SA4** calls the bot and reads `getBestMove()` → ✅ passes |
| 9× PMD `DoNotUseThreads` | the rule is for Java EE web applications, where the server manages threads; a JavaFX desktop app has to use a background thread so the window doesn't freeze | rule doesn't apply |

The FXML and Lombok cases are typical limits of static analysis: code that is connected by reflection or
generated at compile time is invisible to the tool.

### 4.5 Maintainability: complexity

| Method | Cyclomatic complexity | NPath complexity |
|---|---|---|
| `MoveGenerator.generateQueenMoves` | **46** | **20,155,394** |
| `MoveGenerator.generateRookMoves` / `generateBishopMoves` | 26 / 26 | 15,554 / 15,554 |
| `FenTranslator.translate` | 26 | 204 |
| `PrecomputeMoves.precomputeRayMovement` | 26 | 65,537 |
| `MoveGenerator.generateKingMoves` | 25 | 676 |
| `MoveGenerator.generatePawnMoves` | 21 | 6,946 |
| `PrecomputeMasks.calculatePinnedMask` | 14 | 200 |

PMD's limits are 10 (cyclomatic) and 200 (NPath). Cyclomatic complexity is the number of independent paths
through a method, so it is also the minimum number of test cases for full branch coverage. `generateQueenMoves`
would need at least 46. The complex methods are also where earlier phases found defects: for example **D4**
(en passant with a rank-pinned pawn) is in `generatePawnMoves` / `calculatePinnedMask`, and the 16 equivalent
mutants in mutation testing come from the repeated ray code in the rook, bishop and queen methods.
*Recommendation:* the queen generator could reuse the rook and bishop code (a queen = rook + bishop), which
would remove most of the duplicate branches.

### 4.6 Accepted design risks and style

* **Public fields** (`BitBoard.isWhiteTurn`, the 12 `ImageLoader` images, the static lookup tables): any class
  can change them. This is harmless today, but it makes bugs like SA1 possible.
* **Shared `BitBoard` reference** (`setBoard` in the three controllers): intended, because the screen and the
  engine work on the same board.
* **`System.out` in 31 places**: debug printers (`Move.printMove`, `Debugging`, `Benchmark`, `Perft`). Not a bug,
  but a logger would let the output be switched off.
* **Static-only classes with public constructors**, several declarations on one line: style only.

---

## 5. Defects found

| ID | Severity | Defect | Found by | Test |
|---|---|---|---|---|
| SA1 | **High** | move generator and bot use shared static state; two games at once give wrong moves or crash | SpotBugs (27 warnings) | `StaticAnalysisFindingsTest.moveGeneratorIsNotThreadSafe` ✅ fixed |
| SA2 | Medium | FEN with an unknown piece / castling letter is accepted silently; board without a king | SpotBugs + PMD (4) | `StaticAnalysisFindingsTest.fenWithUnknownPieceIsRejected` ✅ fixed |
| SA5 | Medium | exceptions in a Player vs Bot click are swallowed; the game freezes without a message | SpotBugs (1) | code review |
| SA6 | Low | `PerftTesting` uses an absolute path of the author's PC and leaks file readers | SpotBugs + PMD (6) | code review |
| SA7 | Low | dead code: `isCheckMate`, `Benchmark.TestPerft()`, `Debugging.printWithMessage`, `BotVsBotController.startBtn`, `Main.openApp` parameter | SpotBugs + PMD (7) | code review |

(SA3 and SA4 are the false positive checks; they pass.)

---

## 6. Files

```
build.gradle                                              plugin 'pmd', configuration 'spotbugs', tasks 'spotbugs', 'staticAnalysis', 'staticAnalysisTest'
static_analysis/pmd-ruleset.xml                           PMD rules used
static_analysis/spotbugs-exclude.xml                      SpotBugs filter (empty: nothing hidden)
src/test/java/static_analysis/StaticAnalysisFindingsTest.java   SA1-SA4
build/reports/pmd/main.html, main.xml                     PMD report (generated, not committed)
build/reports/spotbugs/spotbugs.html, spotbugs.xml        SpotBugs report (generated, not committed)
```
