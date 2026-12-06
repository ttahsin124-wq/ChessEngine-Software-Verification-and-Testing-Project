package concurrency_testing;

import Board.BitBoard;
import Controller.BotVsBotController;
import Controller.Loader.BoardDisplay;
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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static concurrency_testing.ConcurrencySupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static system_testing.SystemTestSupport.*;

/**
 * CONCURRENCY TESTS - "Bot vs Bot" screen.
 *
 * BotVsBotController plays the game on its own thread. The bots search on the SAME board object that the
 * JavaFX thread draws, so a screen update that runs late can draw a position from inside the search.
 */
@Tag("concurrency")
@DisplayName("Concurrency - Bot vs Bot")
class BotVsBotConcurrencyTest {

    private static final long HOLD_MS = 5000;

    private Screen screen;
    private GridPane grid;
    private BotVsBotController controller;
    private PausingBoard board;

    /**
     * The normal start position, with one hook: after the first real game move it records the position, and on the
     * next search move it pauses the game thread. The board is then in a search position, not a real one.
     */
    static class PausingBoard extends BitBoard {
        final CountDownLatch paused = new CountDownLatch(1);
        final CountDownLatch resume = new CountDownLatch(1);
        volatile String afterRealMove;
        private volatile boolean armed = true;

        PausingBoard() { super(10); }

        @Override
        public void makeMove(int move) {
            super.makeMove(move);
            if (!armed) return;
            if (calledByControllerMakeMove()) {
                afterRealMove = placementOf(this);
            } else if (afterRealMove != null) {          // first search move after the real move
                armed = false;
                paused.countDown();
                try { resume.await(60, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }

        private static boolean calledByControllerMakeMove() {
            return StackWalker.getInstance().walk(frames -> frames.anyMatch(f ->
                    f.getClassName().equals("Controller.BotVsBotController") && f.getMethodName().equals("makeMove")));
        }
    }

    @BeforeAll
    static void startJavaFx() throws Exception {
        startApplicationToolkit();
    }

    @BeforeEach
    void openScreen() throws Exception {
        screen = load("/views/bot-vs-bot.fxml");
        grid = screen.grid("chessBoard");
        controller = (BotVsBotController) screen.controller();
        board = new PausingBoard();
        onFx(() -> {
            controller.setBoard(board);
            BoardDisplay.updateBoardDisplay(squaresOf(grid), board);
        });
    }

    @AfterEach
    void stopGame() throws Exception {
        board.resume.countDown();
        onFx(() -> controller.setBoard(null));        // makes the endless game thread stop (same as the system tests)
        Thread.sleep(500);
    }

    /** Presses Start. Must run on the JavaFX thread. */
    private void pressStartNow() {
        Event.fireEvent(screen.root().lookup("#startBtn"), new MouseEvent(MouseEvent.MOUSE_CLICKED,
                5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, true, null));
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[C4] CT-BB-01 a late screen update draws the real position, not a position from inside the bot's search")
    void lateUpdateDrawsRealPosition() throws Exception {
        // Start, and keep the UI thread busy while the game thread plays its first move and starts the next search.
        onFx(() -> { pressStartNow(); holdFxThread(() -> board.paused.getCount() == 0, HOLD_MS); return null; });
        assertTrue(board.paused.await(60, TimeUnit.SECONDS), "the game thread reached the next search");
        flushFx();

        assertEquals(board.afterRealMove, shownPlacement(grid),
                "the screen must show the position after the first move");
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[C3] CT-BB-02 the game thread is a daemon thread, so closing the window ends the program")
    void gameThreadDoesNotKeepProgramAlive() throws Exception {
        onFx(() -> { pressStartNow(); return null; });
        assertTrue(board.paused.await(60, TimeUnit.SECONDS), "the game is running");

        Thread game = threadRunning("Controller.BotVsBotController");
        assertNotNull(game, "found the game thread");
        assertTrue(game.isDaemon(), "the endless game thread is a normal thread: it keeps the JVM running after the window closes");
    }
}
