# Chess Engine

This project is a high-performance, custom-built Chess Engine implemented in Java. It features an optimized bitboard representation, move generator, and search algorithms for the bot implementations.
I chose this project idea because I wanted to build a strong foundation in the java architecture and memory optimization.
<p align="center">
    <img src = "assets/demo1.png" width = 40% height = 40%>
    <img src = "assets/demo2.png" width = 40% height = 40%>
</p>

## Features & Architecture

### Software Architecture

The program has two layers. The **presentation layer** (JavaFX) shows the screens and handles clicks. The **chess engine**
is plain Java with no JavaFX code, so it can be tested on its own. An arrow means "uses".

```mermaid
flowchart TD
    subgraph ENTRY["Start-up"]
        Launcher["Launcher"] --> Main["Main<br/>Chess Portal with 3 buttons"]
    end

    subgraph UI["Presentation layer - JavaFX"]
        PBA["PlayerBotApplication"]
        BBA["BotVsBotApplication"]
        TBA["TestBoardApplication"]
        PBV[/"player-bot-board.fxml"/]
        BBV[/"bot-vs-bot.fxml"/]
        TBV[/"test-bit-board.fxml"/]
        PBC["PlayerBotController<br/>click worker thread"]
        BBC["BotVsBotController<br/>game thread"]
        TBC["TestBitBoardController"]
        BD["BoardDisplay"]
        IL["ImageLoader"]
        MA["MessageAlert"]
    end

    subgraph ENGINE["Chess engine"]
        BOT["BotV2<br/>minimax search"]
        EV["Evaluation<br/>material score"]
        FEN["FenTranslator<br/>FEN to board"]
        MG["MoveGenerator<br/>legal moves"]
        PMASK["PrecomputeMasks<br/>check and pin masks"]
        PMOVE["PrecomputeMoves<br/>lookup tables"]
        BB["BitBoard<br/>implements Board"]
        MV["Move and MoveList<br/>32-bit move encoding"]
    end

    subgraph DEV["Developer tools - not used by the game"]
        BM["Benchmark"]
        PERFT["Perft"]
        BOT1["BotV1<br/>random moves"]
    end

    Main --> PBA
    Main --> BBA
    Main --> TBA
    PBA -->|"loads"| PBV
    BBA -->|"loads"| BBV
    TBA -->|"loads"| TBV
    PBV -.->|"controller"| PBC
    BBV -.->|"controller"| BBC
    TBV -.->|"controller"| TBC

    PBC --> BOT
    BBC --> BOT
    PBC --> MG
    BBC --> MG
    TBC --> MG
    TBC --> FEN
    PBC --> BD
    BBC --> BD
    TBC --> BD
    PBC --> MA
    BBC --> MA
    BD --> IL
    BD -->|"reads"| BB

    BOT --> EV
    BOT --> MG
    BOT --> PMASK
    MG --> PMASK
    MG --> PMOVE
    PMASK --> PMOVE
    MG --> MV
    MG --> BB
    EV --> BB
    FEN --> BB
    BB --> MV

    BM --> PERFT
    BM --> FEN
    PERFT --> MG
    BOT1 --> MG
```

| Part | Classes | Role |
|---|---|---|
| Start-up | `Launcher`, `Main` | `Launcher` starts `Main`, the "Chess Portal" window with one button per screen |
| Screens | `*Application`, `views/*.fxml` | each Application loads its FXML view; the view names its controller |
| Controllers | `PlayerBotController`, `BotVsBotController`, `TestBitBoardController` | handle clicks, run the engine on a background thread and redraw the board on the JavaFX thread (`Platform.runLater`) |
| Display | `BoardDisplay`, `ImageLoader`, `MessageAlert` | draw the pieces from the bitboards, load the piece images, show pop-up messages |
| Search | `BotV2`, `Evaluation` | minimax search that scores positions by material; both game screens use it (Bot vs Bot runs it at depth 2 against depth 5) |
| Move generation | `MoveGenerator`, `PrecomputeMasks`, `PrecomputeMoves` | legal moves from precomputed tables, check masks and pin masks |
| Board | `BitBoard` (implements `Board`), `Move`, `MoveList`, `FenTranslator` | board state as 64-bit bitboards, make / undo, moves packed into an `int`, FEN loading |
| Developer tools | `Benchmark`, `Perft`, `BotV1` | speed and correctness checks and the first random bot; the game screens do not use them (`Perft` is used by the tests) |

To keep the diagram readable, some "uses" arrows to the basic types are left out: the controllers, `PlayerBotApplication`,
`TestBoardApplication`, `PrecomputeMasks`, `Perft` and the bots also use `BitBoard`, `Move` or `MoveList` directly.
`views/board.fxml` is a template that no screen loads, and `PerftTesting` / `Debugging` are stand-alone debug helpers, so they are not in the diagram.

### BitBoard Representation
The core of the chess engine is the `BitBoard` class. To optimize performance and minimize memory usage, the board state is implemented using 64-bit `long` primitives. 
- **Board Representation**: The `BitBoard` class is a lightweight representation of the chess board. It consists of a series of variables for game state tracking and a 12-element array of longs for piece tracking (pieces: Pawn, Rook, Knight, Bishop, Queen, King | 6 - for individual white pieces, 6 - for individual black pieces and 2 - for all white and black pieces).
- **64-bit Piece Mapping**: Each bit in a 64-bit long corresponds to a specific square on the 8x8 chess board (64 squares). A bit set to `1` indicates the presence of a piece, while `0` indicates the absence of that piece.
- **Make Move Method**: By leveraging bitwise operations (AND, OR, XOR, and bit shifting), the engine can perform ultra-fast operations, without the massive overhead of object instantiation and garbage collection. This method is responsible for physically moving the piece on the board (given a specified Move) while preserving a legal game state. It checks for EnPassant square, captures, castling and promotions.
- **State Preservation**: The `BitBoard` efficiently handles game state preservation (`makeMove` and `undoMove`) using a small memory footprint. It stores necessary historical data (castling rights, en passant squares, half-move clock) in an array (`savedBoardState`) for efficient implementation of the undo method.

<p align="center">
    <img src = "assets/Bitboard.png" width = 34% height = 34%>
</p>

--------------------------------------------------------------------------------------

### Move Encoding (`Move`)
The `Move` class is a collection of static methods efficiently encoding and decoding a move action inside a 32-bit `int`. It stores the starting and ending squares, the piece moved, any captured piece, any promotion piece, and some extra flags. This encoding is crucial for optimizing the search algorithms, as it allows for efficient storage and retrieval of move information.

<p align="center">
    <img src = "assets/move.png" width = 80% height = 80%>
</p>


--------------------------------------------------------------------------------------

### Move Generation(`MoveGenerator`)
The `MoveGenerator` is a highly optimized engine component responsible for generating all legal moves for a given board state.
- **Precomputed Movements**: To avoid expensive calculations during the search tree traversal, `PrecomputeMoves` class precomputes movement capabilities (pawn captures and moves, knight jumps, king steps, and sliding piece rays for rooks, bishops and queen) for every square on the board during class initialization.
- **Masks**: The `calculateCheckMask` is used to calculate the check mask (used to determine the only available positions that an ally piece can move to in case of check) for a given board state. The `calculatePinnedMask` method calculates the mask for the pinned pieces (pieces that cannot be moved because it will result in a check)
- **Move Generation**: At runtime, generating moves consists of calculating check masks and pinned piece masks and then masking the precomputed rays with the occupied squares to quickly extract valid destination squares. As it generates moves, it adds them to a custom MoveList that will be later used to make decisions in the search tree.

<p align="center">
    <img src = "assets/precomputeMoves.png" width = 80% height = 80%>
</p>

--------------------------------------------------------------------------------------

### Bot Implementations & Search
The project contains different implementations of the bot to allow for iterative improvements in the evaluation and search algorithms.
- **search/BotV1**: The initial version of the chess-playing algorithm uses random moves to test how the MoveGenerator works.
- **search/BotV2**: This version of the bot includes an `Evaluation` class and more robust recursive search mechanisms (Minimax algorithm) to find the absolute best move at a given depth. The evaluation process is based on given piece values, so the bot will prioritize captures and promotions.
- **Perft (Performance Test) Interface**: Located in the search module, is a crucial debugging and verification tool. It generates the total number of possible board permutations up to a specific depth and compares them against the known outputs (stored in `FenTranslator.RESULTS`). This guarantees that `MoveGenerator` handles complex scenarios (pins, en passant, castling and promotions). I also used it to benchmark the engine, and it reached a speed of 110 million moves per second.

<p align="center">
    <img src = "assets/speed.png" width = 22% height = 22%>
</p>

--------------------------------------------------------------------------------------

### UI & Controllers
The Graphical User Interface is built using JavaFX to provide an interactive and responsive interface for the user.

- **Interfaces**: There are three available interfaces:
  - `PlayerVsBotApplication` (used if the client wants to play against BotV2), 
  - `BotVsBotApplication` (used if the client wants to watch BotV2 at depth 2 play against BotV2 at depth 5)
  - `TestBoardApplication` (used for testing precomputed rays and moves and for testing Fen strings).
- **Responsiveness**: 
  - In `BotVsBotController` I am creating a new thread responsible for the engine calculations and with the help of the method `runLater(Runnable runnable)` from the `Platform` class I can keep the UI responsive as the engine calculates the next move in the background.
  - `PlayerVsBotController` uses a different approach because the method `handleSquareClick(int row,  int col)` only runs when a click event happens, so I can't keep the method running all the time. To navigate around this problem, I am using the `ExecutorService` interface to create a new `Executors.newSingleThreadExecutor()`. By doing this every time the click is pressed the Thread wakes up and runs the method `handleSquareClick(int row,  int col)`.

<p align="center">
    <img src = "assets/executorService.png" width = 60% height = 60%>
</p>

--------------------------------------------------------------------------------------

### Running the project

To run this project you can install the `ChessBot.zip` archive from `app/ChessBot.zip` and execute the `ChessBot.exe` file.

--------------------------------------------------------------------------------------

## Software Verification & Testing

The engine and the game screens are tested with **14 testing types** (JUnit 5, jqwik, PIT, PMD, SpotBugs, JaCoCo).

### At a glance

| | |
|---|---|
| **Testing types** | **14** |
| **Automated test cases** | **2,238** (+ 6 manual system test cases) |
| ✅ **Passed** | **2,070** |
| ❌ **Failed** | **168**: every one is tagged `known-defect` and proves a real bug that is not fixed yet |
| **Green suite** (`-PskipKnownDefects`) | **2,068 / 2,068 passed** (100 %) |
| **Bugs found** | **38** (D1–D12, S1–S9, R1–R7, SA1–SA2 + SA5–SA7, C1–C4, MSE1) |
| **Bugs fixed** | **8** (D5, SA1, SA2, C1, C2, C3, C4, MSE1): their tests now pass and stay as regression tests |
| **Code coverage** (JaCoCo) | 83 % lines, 90 % branches, 90 % instructions |
| **Mutation score** (PIT) | 95.4 % (1,039 of 1,089 mutants killed) |

### Testing types

| # | Testing type | Folder (`src/test/java/`) | Test cases | What it checks | Report |
|---|---|---|---|---|---|
| 1 | **Unit testing** | `unit_testing/` | 590 | each class on its own: board, moves, FEN reader, move generator, evaluation | [UNIT_AND_PERFT_TESTING.md](UNIT_AND_PERFT_TESTING.md) |
| 2 | **Perft / regression testing** | `perft_testing/` | 528 | move counts vs. 504 built-in results and published reference values | [UNIT_AND_PERFT_TESTING.md](UNIT_AND_PERFT_TESTING.md) |
| 3 | **Integration testing** | `integration_testing/` | 610 | bot + move generator + board working together | [INTEGRATION_TESTING.md](INTEGRATION_TESTING.md) |
| 4 | **System testing** | `system_testing/` | 25 (+6 manual) | the real JavaFX screens, used like a user | [SYSTEM_TESTING.md](SYSTEM_TESTING.md) |
| 5 | **Acceptance testing** | `acceptance_testing/` | 27 | user stories written as Given / When / Then | [ACCEPTANCE_TESTING.md](ACCEPTANCE_TESTING.md) |
| 6 | **Property-based testing** | `property_testing/` | 6 | rules that must hold in random positions (jqwik) | [PROPERTY_BASED_TESTING.md](PROPERTY_BASED_TESTING.md) |
| 7 | **Performance testing** | `performance_testing/` | 12 | perft and bot answers stay within time budgets | [PERFORMANCE_TESTING.md](PERFORMANCE_TESTING.md) |
| 8 | **Mutation testing** | `mutation_testing/` + PIT | 4 (+1,089 mutants) | whether the tests catch small bugs put into the code | [MUTATION_TESTING.md](MUTATION_TESTING.md) |
| 9 | **Static analysis** | `static_analysis/` + PMD, SpotBugs | 4 (221 warnings reviewed) | code checked without running it; key warnings confirmed by tests | [STATIC_ANALYSIS.md](STATIC_ANALYSIS.md) |
| 10 | **Robustness / fuzz testing** | `robustness_testing/` | 19 (+10,000 fuzzed FENs) | wrong, damaged and impossible input | [ROBUSTNESS_TESTING.md](ROBUSTNESS_TESTING.md) |
| 11 | **Differential testing** | `differential_testing/` | 10 (~900,000 positions) | our move generator vs. the chesslib reference engine | [DIFFERENTIAL_TESTING.md](DIFFERENTIAL_TESTING.md) |
| 12 | **Metamorphic testing** | `metamorphic_testing/` | 385 | mirrored / transposed positions give matching results | [METAMORPHIC_TESTING.md](METAMORPHIC_TESTING.md) |
| 13 | **Concurrency testing** | `concurrency_testing/` | 5 | races between the UI thread and the game thread | [CONCURRENCY_TESTING.md](CONCURRENCY_TESTING.md) |
| 14 | **Memory, stress & endurance testing** | `memory_stress_endurance_testing/` | 13 | memory leaks, heavy load and long use | [MEMORY_STRESS_ENDURANCE_TESTING.md](MEMORY_STRESS_ENDURANCE_TESTING.md) |
| | **Total** | | **2,238** | | |

### Bugs found

| IDs | Found by | Count | Fixed |
|---|---|---|---|
| D1–D12 | unit, perft, integration, differential testing and code review | 12 | D5 |
| S1–S9 | system testing | 9 | – |
| R1–R7 | robustness / fuzz testing | 7 | – |
| SA1–SA2, SA5–SA7 | static analysis | 5 | SA1, SA2 |
| C1–C4 | concurrency testing | 4 | all 4 |
| MSE1 | stress testing | 1 | MSE1 |
| **Total** | | **38** | **8** |

Each defect is described, with its location and the test that proves it, in the report of the testing type that found it
(D1–D12 in [UNIT_AND_PERFT_TESTING.md](UNIT_AND_PERFT_TESTING.md)).

### Running the tests

```
gradlew.bat test                      all tests (known-defect tests fail on purpose)
gradlew.bat test -PskipKnownDefects   only the tests that must pass
gradlew.bat unitTest                  one testing type at a time:
                                      unitTest, perftTest, integrationTest, systemTest, acceptanceTest,
                                      propertyTest, performanceTest, staticAnalysisTest, robustnessTest,
                                      differentialTest, metamorphicTest, concurrencyTest
gradlew.bat test --tests "memory_stress_endurance_testing.*"
gradlew.bat mutationTest              PIT mutation testing    -> build/reports/pitest/index.html
gradlew.bat staticAnalysis            PMD + SpotBugs          -> build/reports/pmd, build/reports/spotbugs
```

System and concurrency tests open the real JavaFX screens, so they need a desktop.
The test report is in `build/reports/tests/test/index.html` and the coverage report in `build/reports/jacoco/test/html/index.html`.

