package concurrency_testing;

import Board.BitBoard;
import Controller.Loader.BoardDisplay;
import Controller.PlayerBotController;
import javafx.event.Event;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static concurrency_testing.ConcurrencySupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static system_testing.SystemTestSupport.*;
import static testsupport.ChessTestSupport.fromFen;

/**
 * CONCURRENCY TESTS - "Player vs Bot" screen.
 *
 * PlayerBotController handles every click on a background worker (clockExecutor) and sends screen updates to the
 * JavaFX thread with Platform.runLater. These tests check that the two threads never see each other's half-done work.
 * The bot's reply is searched at depth 5, so the tests use a small position (kings and one pawn) to keep it fast.
 */
@Tag("concurrency")
@DisplayName("Concurrency - Player vs Bot")
class PlayerVsBotConcurrencyTest {

    /** White: Ke1, pawn e2. Black: Ke8. The player can play e2-e4 and the bot answers quickly. */
    private static final String SMALL_POSITION = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1";

    /** How long a test keeps the JavaFX thread busy at most. */
    private static final long HOLD_MS = 3000;

    private Screen screen;
    private GridPane grid;
    private ExecutorService worker;
    private BitBoard board;

    @BeforeAll
    static void startJavaFx() throws Exception {
        startApplicationToolkit();
    }

    @BeforeEach
    void openScreen() throws Exception {
        screen = load("/views/player-bot-board.fxml");
        grid = screen.grid("chessBoard");
        worker = field(screen.controller(), "clockExecutor");
        board = fromFen(SMALL_POSITION);
        onFx(() -> {
            ((PlayerBotController) screen.controller()).setBoard(board);
            BoardDisplay.updateBoardDisplay(squaresOf(grid), board);
            recordFxErrors();
        });
    }

    @AfterEach
    void closeScreen() throws Exception {
        worker.shutdownNow();
        onFx(() -> Thread.currentThread().setUncaughtExceptionHandler(null));
    }

    /** Fires a real mouse click on a square. Must run on the JavaFX thread. */
    private void clickNow(String square) {
        //button click ,input change ba form submit hole ki kore ta testing er jonno fireevent
        Event.fireEvent(squareAt(grid, square), new MouseEvent(MouseEvent.MOUSE_CLICKED,
                40, 40, 40, 40, MouseButton.PRIMARY, 1, // ekta mouse clicked event create kore pathay
                false, false, false, false, true, false, false, true, false, true, null));
    }

    /** Must run on the JavaFX thread: keeps it busy until the worker has done everything queued so far. */
    private void holdFxUntilWorkerIdle() throws InterruptedException {
        Future<?> idle = worker.submit(() -> { });
        holdFxThread(idle::isDone, HOLD_MS);
    }

    @Test
    @DisplayName("[C1] CT-PB-01 a busy UI thread does not break the player's move (move counter, no UI errors)")
    void busyUiDuringPlayerMove() throws Exception { //player chal deyar shmy screen busy thakle chal thikmoto hoy kina
        click(grid, "e2");
        waitForWorker(worker);

        // The player clicks the target square while the UI thread is busy until the worker has finished.
        onFx(() -> { clickNow("e4"); holdFxUntilWorkerIdle(); return null; });
        waitForWorker(worker);

        assertAll(
                () -> assertEquals(0, FX_ERRORS.size(), "UI updates threw: " + FX_ERRORS),
                () -> assertEquals("2", screen.text("moveCountLabel"), "player move + bot reply are both counted"),
                () -> assertEquals('P', pieceOn(grid, "e4"), "the pawn is drawn on e4"),
                () -> assertEquals(placementOf(board), shownPlacement(grid), "screen shows the real position"));
    }

    @Test
    @DisplayName("[C2] CT-PB-02 two quick clicks (piece, then target) make the move")
    void twoQuickClicks() throws Exception { //druto duita clicke e chal hariye jay kina sheta check kore
        // Both clicks reach the worker before the UI thread has drawn the first selection.
        onFx(() -> { clickNow("e2"); clickNow("e4"); holdFxUntilWorkerIdle(); return null; });
        waitForWorker(worker);

        assertAll(
                () -> assertEquals(0, FX_ERRORS.size(), "UI updates threw: " + FX_ERRORS),
                () -> assertEquals('P', pieceOn(grid, "e4"), "the pawn moved to e4"),
                () -> assertEquals('.', pieceOn(grid, "e2"), "e2 is empty"),
                () -> assertEquals(placementOf(board), shownPlacement(grid), "screen shows the real position"));
    }

    @Test
    @DisplayName("[C3] CT-PB-03 the click worker is a daemon thread, so closing the window ends the program")
    void workerDoesNotKeepProgramAlive() throws Exception { //windhow bondho hole prgrm bondho hoy kina
        click(grid, "e2");
        waitForWorker(worker);
        boolean daemon = worker.submit(() -> Thread.currentThread().isDaemon()).get(10, TimeUnit.SECONDS);
        assertTrue(daemon, "the click worker is a normal thread: it keeps the JVM running after the window closes");
    }
}
