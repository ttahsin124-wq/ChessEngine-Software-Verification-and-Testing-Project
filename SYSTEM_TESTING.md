# System Testing — the complete Chess application

**Level:** System testing (after unit + perft tests in `UNIT_AND_PERFT_TESTING.md` and integration tests in `INTEGRATION_TESTING.md`)
**Folder:** `src/test/java/system_testing/`
**System under test:** the whole JavaFX application — screens (FXML views), controllers, board display, bots, move generator and board, working together as the user sees them.

Unit tests check one class. Integration tests check that the engine parts (bot + move generator + board) work together.
**System tests check the finished program from the user's point of view:** open a screen, click squares and buttons,
and check what appears on the screen (pieces, labels, clocks, pop-up messages).

---

## 1. Scope

| Screen (start-menu button) | FXML view + controller | Test class | Automated cases |
|---|---|---|---|
| **Player VS Bot** — the user plays white against BotV2 | `player-bot-board.fxml` + `PlayerBotController` | `PlayerVsBotSystemTest` | 18 |
| **Bot VS Bot** — BotV2 (depth 2) vs BotV2 (depth 5) | `bot-vs-bot.fxml` + `BotVsBotController` | `BotVsBotSystemTest` | 5 |
| **Test Interface** — developer view of bitboards | `test-bit-board.fxml` + `TestBitBoardController` | `TestBoardScreenSystemTest` | 2 |
| **Start menu (portal)** and window behaviour | `Main.Main` | manual (section 5) | – |

**Total: 25 automated system test cases + 6 manual test cases.**

---

## 2. How the system tests work

* The tests load the **real** FXML screens with the **real** controllers, exactly as the application does.
* They act **only like a user**: a mouse click on a square / a button press / choosing from a list.
* They check **only what the user can see**: which piece image is drawn on each square, the *Current Turn*,
  *Move Count* and clock labels, the highlighted squares, and the text of pop-up messages.
* **Preconditions** (a special starting position, e.g. "one move before checkmate") are set the same way the
  application sets its own board: `controller.setBoard(board)` followed by a redraw.
* Two technical helpers (in `SystemTestSupport.java`) make this possible inside Gradle:
  1. JavaFX is started once without opening the main window; screens are not shown on the desktop.
     Only the game's own pop-up messages appear for a moment and are closed automatically by pressing **OK**.
  2. When a game ends the application calls `System.exit(0)`, which would kill the test run.
     An **exit guard** catches that call and records it, so a test can check *"the application tried to close"*.

```
src/test/java/system_testing/
├── SystemTestSupport.java          harness: start JavaFX, load screens, click, read board / labels / messages, exit guard
├── PlayerVsBotSystemTest.java      18 cases  (ST-PB-01 .. ST-PB-18)
├── BotVsBotSystemTest.java          5 cases  (ST-BB-01 .. ST-BB-06)
└── TestBoardScreenSystemTest.java   2 cases  (ST-TB-01 .. ST-TB-02)
```

---

## 3. How to run

> The system tests open JavaFX, so they need a normal Windows/macOS/Linux **desktop session** (not a headless server).
> While they run you may see a few small "Checkmate!" / "Draw!" message boxes flash up — that is expected.

| What you want | Command (Windows) |
|---|---|
| Run **all system tests** (known defects included → 8 expected FAILURES) | `gradlew.bat systemTest` |
| Run only the system tests that **should pass** | `gradlew.bat systemTest -PskipKnownDefects` |
| Run **one screen** only | `gradlew.bat test --tests PlayerVsBotSystemTest` |
| Run the **whole project** (unit + perft + integration + system) | `gradlew.bat test` |

On macOS / Linux / Git Bash use `./gradlew`, in PowerShell `.\gradlew.bat`.

---

## 4. Automated test cases

`known-defect` = the test describes the **correct** behaviour and **fails** because of the defect in the last column.

### 4.1 Player vs Bot — `PlayerVsBotSystemTest`

| ID | Test case | Steps (as the user) | Expected result | Result |
|---|---|---|---|---|
| ST-PB-01 | Start position | open screen | standard start position drawn | ✅ Pass |
| ST-PB-02 | Status panel | open screen | *Current Turn* = White, *Move Count* = 0 | ✅ Pass |
| ST-PB-03 | Clock format | open screen | both clocks show `10:00` | ❌ **S1** – shows `10:0` |
| ST-PB-04 | Move hints | click knight g1 | exactly f3 and h3 highlighted, g1 marked selected | ✅ Pass |
| ST-PB-05 | Legal move + bot reply | click e2, click e4 | pawn on e4; then exactly one black piece moves; turn = White; count = 2 | ✅ Pass |
| ST-PB-06 | Illegal move | click e2, click e5 | nothing moves, bot does not move, hints cleared | ✅ Pass |
| ST-PB-07 | Opponent's piece | click e7 (black), click e5 | no hints, nothing moves | ✅ Pass |
| ST-PB-08 | Empty square | click e4 (empty) | nothing selected | ✅ Pass |
| ST-PB-09 | Castling | position `4k3/8/8/8/8/8/8/4K2R w K`; click e1, g1 | king g1 **and** rook f1 drawn | ✅ Pass |
| ST-PB-10 | En passant | position `4k3/8/8/3pP3/8/8/8/4K3 w - d6`; click e5, d6 | pawn d6, black pawn d5 removed | ✅ Pass |
| ST-PB-11 | Promotion | position `4k3/P7/…`; click a7, a8 | one move: a promoted piece on a8, count = 2 | ❌ **S2** – count = 5, two pieces drawn on a8 |
| ST-PB-12 | Player gives mate | position `6k1/5ppp/8/8/8/8/8/R5K1 w`; click a1, a8 | "White wins!" message, bot does not move | ❌ **S3** – no message, bot plays an old move |
| ST-PB-13 | Player is mated | white is mated; click g1, then f1 | "Checkmate!" message; after OK the application closes | ✅ Pass |
| ST-PB-14 | Winner text | same as ST-PB-13 | message text "Black wins!" | ❌ **S4** – text is "Black" |
| ST-PB-15 | Stalemate | white is stalemated; click h1, g1 | "Stalemate"/"Draw" message | ❌ **S5** – says "Checkmate!" |
| ST-PB-16 | Clocks run | wait 1.5 s, play e2-e4 | both clocks below 10 minutes | ✅ Pass |
| ST-PB-17 | Time runs out | white has 0.5 s left, waits 2.5 s, plays e2-e4 | "time is up" message, move refused, clock never negative | ❌ **S6** – move accepted, clock shows `0:-2` |
| ST-PB-18 | Mate announced on first click | white is mated; click g1 | "Checkmate!" message right away | ❌ **S7** – nothing until a 2nd click |

### 4.2 Bot vs Bot — `BotVsBotSystemTest`

| ID | Test case | Steps | Expected result | Result |
|---|---|---|---|---|
| ST-BB-01 | Screen opens | open screen | start position, count 0, *Start* button | ✅ Pass |
| ST-BB-02 | Bots play | press Start | ≥ 4 half-moves shown, both kings present, never two pieces on one square | ✅ Pass |
| ST-BB-03 | 50-move rule (already reached) | position with half-move clock 100; press Start | "Draw!" at once, no move played | ✅ Pass |
| ST-BB-04 | 50-move rule (reached in play) | position with half-move clock 96; press Start | "Draw!" after exactly 4 half-moves | ✅ Pass |
| ST-BB-06 | Insufficient material | king vs king; press Start | "Draw!" at once, no move played | ❌ **S8** – bots play 98 moves first |

(ST-BB-05 is manual, see section 5.)

### 4.3 Test Interface — `TestBoardScreenSystemTest`

| ID | Test case | Steps | Expected result | Result |
|---|---|---|---|---|
| ST-TB-01 | Load position | choose the 2nd FEN in the list | that position is drawn | ✅ Pass |
| ST-TB-02 | Piece button | press *White Pawns* | squares a2–h2 marked `1`, all others `0` | ✅ Pass |

### 4.4 Result summary

| Test class | Cases | Pass | Fail (known defect) |
|---|---|---|---|
| PlayerVsBotSystemTest | 18 | 11 | 7 |
| BotVsBotSystemTest | 5 | 4 | 1 |
| TestBoardScreenSystemTest | 2 | 2 | 0 |
| **Total** | **25** | **17** | **8** |

With `-PskipKnownDefects` all 17 remaining tests pass (checked on two runs in a row: the results are stable).

---

## 5. Manual test cases

These are about things a test cannot check well on its own (real windows, full screen, visual look) or that
would harm the test run. A tester starts the application as usual (e.g. run `Main.Launcher` in IntelliJ) and fills in the **Actual / Result** columns.

| ID | Test case | Steps | Expected result | Actual / Result |
|---|---|---|---|---|
| ST-PO-01 | Start menu | run the application | full-screen "Chess Portal" with 3 buttons: *Launch Player VS Bot*, *Launch Bot VS Bot*, *Launch Test Interface* | |
| ST-PO-02 | Open Player VS Bot | click *Launch Player VS Bot* | new full-screen window "Player Bot Page" with the board and the status panel | |
| ST-PO-03 | Open Bot VS Bot | click *Launch Bot VS Bot* | new full-screen window "Bot VS Bot" with a *Start* button | |
| ST-PO-04 | Open Test Interface | click *Launch Test Interface* | new full-screen window "Test Board Page" | |
| ST-PO-05 | Look of the board | open Player VS Bot | light/dark squares alternate, a1 is dark, all 32 piece images visible and not cut off | |
| ST-BB-05 | Bot vs Bot ends in checkmate | open Bot VS Bot, press *Start* and let the bots play until one side is checkmated | one "Checkmate! … wins!" message, game stops | **Not run automatically – see S9** |

**Why ST-BB-05 is not automated (S9, found by code review):** in `BotVsBotController.start()` the loop is `while (true)`
and only `break`s for the 50-move rule. After a checkmate, `botV1Move()` / `botV2Move()` just call `checkMate()` and return,
so the loop keeps running without any pause and queues a new "Checkmate!" message box every time round.
Running this inside the test suite would flood the screen with message boxes. Expected: one message and the game stops.

---

## 6. Defects found by system testing

| ID | Where | Defect | Seen by |
|---|---|---|---|
| **S1** | `BoardDisplay.updateBoardTimer` | Seconds are printed without a leading zero: `10:0`, `9:5` instead of `10:00`, `9:05`. | ST-PB-03 |
| **S2** | `PlayerBotController.makePlayerAndBotMove` | A promotion produces 4 moves with the same squares (N, R, B, Q). The loop over matching moves has no `break`, so the player's promotion **and a bot reply** are played up to 4 times; two piece images end up on a8. | ST-PB-11 |
| **S3** | `PlayerBotController.makePlayerAndBotMove` / `BotV2` | After the player gives checkmate the bot is still asked to move. It has no legal move, so `BotV2.getBestMove()` returns the **previous** best move (static field) and that stale move is played on the board. No game-over message. | ST-PB-12 |
| **S4** | `checkMate()` in both controllers | Operator precedence: `isWhiteTurn ? "Black" : "White" + " wins!"` → the text is just `Black` when black wins. Needs brackets: `(isWhiteTurn ? "Black" : "White") + " wins!"`. | ST-PB-14 |
| **S5** | `PlayerBotController` | "No legal moves" is always reported as checkmate; stalemate (a draw) is never recognised. | ST-PB-15 |
| **S6** | `PlayerBotController` / `BitBoard` clocks | Running out of time is never checked: the clock goes negative (`0:-2`) and the move is still accepted. | ST-PB-17 |
| **S7** | `PlayerBotController.selectSquare` | Checks `getMoves().length == 0`, but `getMoves()` returns the internal array of 256 slots, so the check is never true. Should use `getSize() == 0`. The mated player only gets the message after a second click. | ST-PB-18 |
| **S8** | `BotVsBotController.start` | Only the 50-move rule ends a game as a draw; insufficient material (e.g. king vs king) and threefold repetition are not detected. | ST-BB-06 |
| **S9** | `BotVsBotController.start` | After checkmate the game loop never stops and keeps queueing "Checkmate!" messages. | code review (ST-BB-05) |

---

## 7. Coverage

JaCoCo line coverage of the whole project (`gradlew.bat test`, report in `build/reports/jacoco/test/html/index.html`):

| Package | Before system tests | After system tests |
|---|---|---|
| `Controller` | 0 % | **77 %** |
| `Controller.Loader` (board drawing) | 0 % | **93 %** |
| **Whole project** | 64 % | **84 %** |

The remaining uncovered code is mainly the start-up classes `Main`, `Applications.*` (covered by the manual tests in section 5)
and developer tools (`Benchmark`, `search.testing`, `MoveGenerator.utils.Debugging`) that are not part of the game.
