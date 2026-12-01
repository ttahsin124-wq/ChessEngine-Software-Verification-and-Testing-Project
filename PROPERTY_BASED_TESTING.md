# Property-Based Testing (jqwik)

**Branch:** `svt-testing-tuhura`
**Level:** Property-based testing (builds on the unit, perft, integration and system tests)
**Tool:** [jqwik](https://jqwik.net) 1.8.5, which runs on the JUnit Platform next to the existing JUnit 5 tests
**Components under test:** `Board.BitBoard` (make / undo) and `MoveGenerator.MoveGenerator`

A normal unit test checks **one example** that a person picked, for example "after e2e4 the pawn is on e4".
A property-based test checks a **rule that must hold for every input**. jqwik then makes up
**1,000 random inputs per property** and tries to break the rule.

Here every input is a **random chess game**. jqwik picks a start position and a list of numbers.
At each ply the game plays `legalMoves[number % legalMoves.size]`. The properties are then checked
in the positions the game reaches.

When a property fails, jqwik **shrinks** the input: it keeps removing and lowering numbers until it finds
the **shortest game that still fails**. That makes a failure easy to reproduce and debug.

---

## 1. Properties under test

| # | Property (must hold in every random game) | Test class | Result |
|---|-------------------------------------------|------------|--------|
| 1a | `makeMove` + `undoMove` of **every legal move** restores the pieces, side to move, castling rights and half-move clock | `MakeUndoPropertyTest` | ✅ passes |
| 1b | Undoing a **whole game** in reverse order returns to the start position | `MakeUndoPropertyTest` | ✅ passes |
| 1c | `makeMove` + `undoMove` restores the **en passant square** | `MakeUndoPropertyTest` | ❌ fails: defect **D1** |
| 2 | **No overlapping pieces**: no two pieces ever stand on the same square | `BoardInvariantPropertyTest` | ✅ passes |
| 3 | **Exactly one king each**: white and black always have one king | `BoardInvariantPropertyTest` | ✅ passes |
| 4 | **All moves legal**: no generated move leaves the mover's own king in check | `LegalMovePropertyTest` | ✅ passes |

All files are in `src/test/java/property_testing/`:

| File | What it contains |
|------|------------------|
| `MakeUndoPropertyTest.java` | Properties 1a, 1b, 1c |
| `BoardInvariantPropertyTest.java` | Properties 2 and 3 |
| `LegalMovePropertyTest.java` | Property 4 |
| `PropertySupport.java` | Shared helpers: the random game generator, the start positions, a `BoardState` record for comparing boards, and an independent check detector |

### Start positions

Each random game starts from one of five positions from the chessprogramming.org perft suite.
They make sure the random games reach castling, en passant, promotions and pinned pieces:

| Position | Why it is included |
|----------|--------------------|
| Standard start position | Normal openings |
| Kiwipete (Position 2) | Castling on both sides, many captures, en passant |
| Position 3 | Endgame with pins along a rank, en passant |
| Position 4 | Promotions, castling rights already lost, checks |
| Position 5 | Promotion with capture, the king has already moved |

---

## 2. How each property is checked

**1a. Make / undo restores the board.** jqwik plays a random game. In the final position every legal move is
made and then undone. The board before and after is compared with a `BoardState` record. The record holds the
12 piece bitboards, side to move, the 4 castling rights and the half-move clock.

**1b. Undo a whole game.** jqwik plays a random game of up to 40 plies, then undoes all its moves in reverse
order. The result must be equal to the start position.

**1c. En passant square (known defect D1).** The same check as 1a, but for `getEnPassantSquare()`.
`saveGameState()` stores `enPassantSquare & 0xFF`, so "no square" (`-1`) is restored as `255`.
jqwik shrinks the failure to the **empty game**: it already fails in the start position.
```
Shrunk Sample (2 steps)
  arg0: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"   <- start position
  arg1: []                                                          <- no moves played
Original Sample
  arg0: "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
  arg1: [255]
en passant square after make + undo ==> expected: <-1> but was: <255>
```
This test is tagged `known-defect`, like the other tests that reproduce real bugs in this project.
It turns green when D1 is fixed.

**2. No overlapping pieces.** After every ply the 12 piece bitboards must not share a bit.
A square that is set in one bitboard must be empty in all the others.

**3. Exactly one king each.** After every ply `Long.bitCount(whiteKing) == 1` and `Long.bitCount(blackKing) == 1`.
If the engine ever generated a king capture, this property would catch it.

**4. All moves legal.** In every position of the game, every generated move is made. The test then checks that the
mover's king is not attacked, and undoes the move. The check detection (`PropertySupport.isKingAttacked`) is
**written from scratch in the test code** and does not call the engine. That way the engine is not used to judge
itself. It covers pawns, knights, kings and sliding pieces (rooks, bishops, queens), and it stops a sliding ray
at the first piece in the way.

> Property 4 restores the en passant square after each undo. That way defect D1 cannot affect the legality check,
> and each property tests one thing only.

---

## 3. How to run the tests

> **Requirement: JDK 17**, the same as for the rest of the project. Lombok does not compile on JDK 25.
> ```powershell
> $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.15.6-hotspot"
> ```

| What you want | Command (Windows) |
|---|---|
| Run **all property tests** (D1 included, so 1 expected FAILURE) | `gradlew.bat propertyTest` |
| Run only the properties that **should pass** | `gradlew.bat propertyTest -PskipKnownDefects` |
| Run **one class** | `gradlew.bat test --tests LegalMovePropertyTest` |
| Run the **whole project** (property tests included) | `gradlew.bat test` |

> On macOS / Linux / Git Bash use `./gradlew`. In PowerShell use `.\gradlew.bat`.

### Expected output

```
Property: board invariants hold in every position > no two pieces ever occupy the same square PASSED
Property: board invariants hold in every position > each side always has exactly one king PASSED
Property: all generated moves are legal > no generated move leaves the mover's own king in check PASSED
Property: make / undo restores the board > make + undo of every legal move restores pieces, side to move, castling rights and clock PASSED
Property: make / undo restores the board > [D1] make + undo restores the en passant square FAILED
Property: make / undo restores the board > undoing a whole random game in reverse order returns to the start position PASSED
property_testing: 6 tests, 5 passed, 1 failed, 0 skipped -> FAILURE
```

With `-PskipKnownDefects`, the result is `5 tests, 5 passed` and `BUILD SUCCESSFUL`.

### Reading the jqwik report

For each property jqwik prints a short report. You can find it in the terminal and in
`build/test-results/propertyTest/*.xml` under `system-out`:

```
tries = 1000                  | # of calls to property
checks = 1000                 | # of not rejected calls
seed = 4841891163423827417    | random seed to reproduce generated values
```

* **tries**: the number of random games generated for this property.
* **seed**: the random seed. To replay exactly the same games, put it in the annotation:
  `@Property(seed = "4841891163423827417")`.
* When a property fails, the report also shows the **original sample** and the **shrunk sample**
  (the shortest failing game).
* jqwik saves failed samples in `.jqwik-database` and tries them again first on the next run. That file is
  listed in `.gitignore`.

---

## 4. Changes made for this suite

| File | Change |
|------|--------|
| `build.gradle` | Added `testImplementation 'net.jqwik:jqwik:1.8.5'` and a `propertyTest` task (same style as `unitTest`, `integrationTest`, ...) |
| `.gitignore` | Ignores `.jqwik-database` |
| `src/test/java/property_testing/` | New: 4 files listed above |

No other test files were changed. The new tests use the existing shared helper `testsupport.ChessTestSupport`
(`fromFen`, `legalMoves`, `toUci`, `PIECE_BOARDS`) and do not modify it.
