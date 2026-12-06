# Concurrency Testing

**Folder:** `src/test/java/concurrency_testing/`
**Test classes:** `PlayerVsBotConcurrencyTest`, `BotVsBotConcurrencyTest` (helpers in `ConcurrencySupport`)
**Run:** `gradlew.bat concurrencyTest` (opens the real JavaFX screens, so it needs a desktop, like the system tests)
**System under test:** the two game screens, `controller/PlayerBotController.java` and `controller/BotVsBotController.java`

---

## 1. What is concurrency testing?

A program is concurrent when two or more threads run at the same time and share data. Bugs appear when one thread
reads data that another thread is still changing (a **race condition**), or when a thread lives longer than it
should (a **thread lifecycle** bug). These bugs depend on timing, so a normal test usually passes, and the bug only
shows up on a slow PC, under load, or when the user clicks fast.

## 2. Why this project needs it

Both game screens use two threads:

| Screen | Background thread | What it does | JavaFX (UI) thread |
|---|---|---|---|
| Player vs Bot | `clockExecutor` (single-thread executor) | handles every click, makes the player's move, runs the bot's search | draws the board, via `Platform.runLater` |
| Bot vs Bot | `new Thread(...)` started by **Start** | plays the whole game in an endless loop | draws the board, via `Platform.runLater` |

`Platform.runLater` does **not** run the update now. It queues it for the UI thread, which runs it "a bit later".
Meanwhile, the background thread keeps going and changes the same fields and the same `BitBoard`. None of the
other test levels look at this: the unit, perft, property, differential and metamorphic tests run on one thread,
and the system tests wait for every step to finish before the next one starts.

## 3. How the tests make races repeatable

A race only happens when one thread is slow at the wrong moment. Instead of running a test 1,000 times and hoping,
the tests **make the UI thread busy on purpose** (`ConcurrencySupport.holdFxThread`) while the background thread
works. This is what happens on a slow PC or while the window is being resized, but now it happens on every run, so
every test result is deterministic.

* **Player vs Bot:** the test sends the click(s) and keeps the UI thread busy until the click worker is idle
  (at most 3 s), then lets the queued screen updates run.
* **Bot vs Bot:** the test uses `PausingBoard`, the normal start position with one hook. After the game's first real
  move it records the position. On the next move of the bot's search, it pauses the game thread. At that moment the
  shared board holds a position from inside the search, not a real game position.
* Exceptions thrown by screen updates on the UI thread never reach the test by themselves, so the tests record them
  (`recordFxErrors`) and assert that there are none.
* Each Bot-vs-Bot test stops its game thread and waits for it to end. Otherwise its search would keep writing
  BotV2's **static** `bestMove` during the next test.

## 4. Test cases

| ID | Test | Scenario | Checks | Before fix | After fix |
|---|---|---|---|---|---|
| CT-PB-01 | `busyUiDuringPlayerMove` | select e2, click e4 while the UI thread is busy | no UI exception, move counter = 2, pawn on e4, screen = real board | ❌ C1 | ✅ |
| CT-PB-02 | `twoQuickClicks` | click e2 and e4 straight after each other | pawn moved to e4, e2 empty, screen = real board | ❌ C2 | ✅ |
| CT-PB-03 | `workerDoesNotKeepProgramAlive` | make one click | the click worker is a daemon thread | ❌ C3 | ✅ |
| CT-BB-01 | `lateUpdateDrawsRealPosition` | press Start while the UI thread is busy | screen shows the position after the first move | ❌ C4 | ✅ |
| CT-BB-02 | `gameThreadDoesNotKeepProgramAlive` | press Start | the game thread is a daemon thread | ❌ C3 | ✅ |

Position for the Player-vs-Bot tests: `4k3/8/8/8/8/8/4P3/4K3 w - - 0 1` (kings and one pawn), so that the bot's
depth-5 search takes milliseconds.

**Total: 5 test cases: all pass after the fixes** (before the fixes: 0 pass, 5 fail). They run in about 20 seconds.
Stability check: 10 runs in a row of `gradlew.bat concurrencyTest`, all green. The tests were also run against the
original controllers (fix removed): all 5 fail every time.

## 5. Defects found (all fixed)

| ID | Severity | Defect | Observed failure | Location |
|---|---|---|---|---|
| **C1** | High | `playerMoves` queues `movePiece(selectedRow, selectedCol, ...)` with `Platform.runLater`. The lambda reads the **fields** when it runs, and the worker has set them back to `-1` by then | `ArrayIndexOutOfBoundsException: Index -1 out of bounds for length 8` (twice) on the UI thread, and the move counter misses the player's move | `PlayerBotController.playerMoves` |
| **C2** | Medium | `selectedSquare` is set inside `Platform.runLater`, but the worker reads it to decide whether a click is "select" or "move". When two clicks arrive before the UI thread has drawn the selection, the second click is treated as a new selection and the move is lost | after clicking e2 then e4 the pawn stays on e2 | `PlayerBotController.selectSquare` |
| **C3** | Medium | The click worker and the Bot-vs-Bot game thread are normal (non-daemon) threads, and nothing stops them. After the user closes the window the JVM keeps running, and in Bot vs Bot the endless loop keeps using the CPU | `isDaemon()` is `false` for both threads | `PlayerBotController.clockExecutor`, `BotVsBotController.start` |
| **C4** | Medium | After a move the background thread queues a redraw and **immediately** starts the next search on the same `BitBoard`. A late redraw draws whatever position the search is looking at | screen showed `rnbqkbnr/ppppppp1/8/7p/8/7P/PPPPPPP1/RNBQKBNR` (a black move the bot was only *considering*) instead of `rnbqkbnr/pppppppp/8/8/8/7P/PPPPPPP1/RNBQKBNR` | `BotVsBotController.makeMove`, `PlayerBotController.playerMoves` |

**Fixes:**

* **C1, C4:** the background thread now copies the fields it needs into local variables and **waits until the redraw
  is finished** (a `FutureTask` passed to `Platform.runLater`, then `get()`) before it changes the board again.
  This also replaces the old `Thread.sleep(50)` that `playerMoves` used to give the UI time to draw.
* **C2:** `selectedSquare` is set on the worker thread. Only the CSS highlight is drawn with `Platform.runLater`.
* **C3:** both threads are created as daemon threads (named `player-bot-worker` and `bot-vs-bot-game`).

The tests stay in the suite as regression tests for the fixes.

## 6. How to run

```
gradlew.bat concurrencyTest                      the 5 concurrency tests
gradlew.bat test -PskipKnownDefects              whole green suite (concurrency tests included)
```

Report: `build/reports/tests/concurrencyTest/index.html`

## 7. Limitations / not covered

* **Static shared state is not fixed.** `BotV2.bestMove` and `BoardDisplay.squares` are `static`. If the user opens
  two game screens from the portal (`Main`), both games share them. The tests avoid this by stopping each game
  thread, but the application does not.
* The tests force specific bad timings that we know are dangerous. They do not explore **every** possible
  interleaving. A tool such as `jcstress` or a model checker would be needed for that.
* Thread safety of the engine itself (`BitBoard`, `MoveGenerator`) is not tested: the engine is single-threaded by
  design, and each screen gives the engine to only one background thread at a time.
* The Bot-vs-Bot screen still has no Stop button and no clean shut-down. C3 makes closing the window end the
  program, but the game is not stopped in a controlled way.
