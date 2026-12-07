package system_testing;

import Board.BitBoard;
import Controller.BotVsBotController;
import Controller.Loader.BoardDisplay;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static system_testing.SystemTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.fromFen;

/**
 * SYSTEM TESTS - "Bot vs Bot" screen.
 *
 * Opens the real Bot-vs-Bot screen (views/bot-vs-bot.fxml + BotVsBotController), presses "Start" like
 * the user, and watches the board, the labels and the pop-up messages.
 *
 * Note: the game runs in an endless background thread and the screen has no "Stop" button.
 * To end it after a test, the harness gives the controller an empty board (setBoard(null)); the
 * thread then stops on its next step. This is test clean-up only.
 *
 * NOT automated: a Bot-vs-Bot game that ends in CHECKMATE. After the mate the game loop never stops and
 * keeps queueing "Checkmate!" dialogs (defect S9); see SYSTEM_TESTING.md, test ST-BB-05 (manual).
 */
@Tag("system")
@DisplayName("System - Bot vs Bot")
class BotVsBotSystemTest {

    private Screen screen;
    private GridPane board;
    private BotVsBotController controller;

    @BeforeAll
    static void startJavaFx() throws Exception {
        startApplicationToolkit();
    }

    @BeforeEach
    void openScreen() throws Exception {
        screen = load("/views/bot-vs-bot.fxml"); // ei line test er jonno bot vs bot screen khule de
        board = screen.grid("chessBoard");
        controller = (BotVsBotController) screen.controller();
    }

    @AfterEach
    void stopGame() throws Exception {
        onFx(() -> controller.setBoard(null));        // makes the endless game thread stop
        Thread.sleep(500);
        while (waitForMessageAndPressOk(1) != null) { /* close anything still open */ }
    }

    private void startFrom(String fen) throws Exception {
        BitBoard b = fromFen(fen);
        onFx(() -> {
            controller.setBoard(b);
            BoardDisplay.updateBoardDisplay(squaresOf(board), b);
        });
    }

    private void pressStart() throws Exception {
        clickButton((Button) screen.root().lookup("#startBtn"));
    }

    private int moveCount() throws Exception {
        return Integer.parseInt(screen.text("moveCountLabel"));
    }

    // ---------------------------------------------------------------------------------------------

    @Test
    @DisplayName("ST-BB-01 the screen opens with the start position, 0 moves and a Start button")
    void opens() throws Exception {
        assertAll(
                () -> assertEquals(START_PLACEMENT, shownPlacement(board)),
                () -> assertEquals("0", screen.text("moveCountLabel")),
                () -> assertNotNull(screen.root().lookup("#startBtn"), "Start button"),
                () -> assertEquals("Start", onFx(() -> ((Button) screen.root().lookup("#startBtn")).getText())));
    }

    @Test
    @DisplayName("ST-BB-02 after Start both bots play: moves appear on the board and the move counter goes up")
    void botsPlay() throws Exception {
        pressStart();
        long deadline = System.currentTimeMillis() + BOT_TIMEOUT_SECONDS * 1000;
        while (moveCount() < 4 && System.currentTimeMillis() < deadline) Thread.sleep(200);

        String shown = shownPlacement(board);
        assertAll(
                () -> assertTrue(moveCount() >= 4, "at least 4 half-moves were played, counter shows " + moveCount()),
                () -> assertNotEquals(START_PLACEMENT, shown, "the position on screen changed"),
                () -> assertFalse(shown.contains("?"), "never two pieces drawn on one square: " + shown),
                () -> assertTrue(shown.contains("K") && shown.contains("k"), "both kings are still on the board: " + shown));
    }

    @Test
    @DisplayName("ST-BB-03 fifty-move rule: a game whose half-move clock reached 100 ends at once with 'Draw!'")
    void fiftyMoveRule() throws Exception { //Game already 50-move rule e draw thakle, Start chaplei 'Draw!' message ashe ar kono chal khela hoy na. Eta test kore
        startFrom("4k3/8/8/8/8/8/R7/4K3 w - - 100 80");
        pressStart();
        Message msg = waitForMessageAndPressOk(15);
        assertNotNull(msg, "a draw message is shown");
        assertAll(
                () -> assertEquals("Draw!", msg.header()),
                () -> assertEquals("0", screen.text("moveCountLabel"), "no move is played after the draw"));
    }

    @Test
    @DisplayName("ST-BB-04 a game is drawn by the fifty-move rule after the bots play the remaining moves")
    void fiftyMoveRuleReachedDuringPlay() throws Exception {
        // Clock 96 theke shuru kore, bot ra thik 4 ta chal khelar por clock 100 e pouchay, ar tokhon-i 'Draw!' ashe. Eta test kore.
        startFrom("7k/8/8/8/8/8/8/R3K3 w - - 96 80");
        pressStart();
        Message msg = waitForMessageAndPressOk(60);
        assertNotNull(msg, "a draw message is shown");
        assertAll(
                () -> assertEquals("Draw!", msg.header()),
                () -> assertEquals("4", screen.text("moveCountLabel"), "exactly 4 half-moves were played"));
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[S8] ST-BB-06 king vs king (insufficient material) is a draw immediately, without playing on")
    void insufficientMaterial() throws Exception {
        //Board e shudhu duita king thakle game shathe shathe draw howa uchit. Amader app sheta chene na, 98 chal khele tarpor draw dey. Ei test bug S8 proman kore.
        startFrom("4k3/8/8/8/8/8/8/4K3 w - - 0 1");
        pressStart();
        Message msg = waitForMessageAndPressOk(3);
        int played = moveCount();
        assertAll(
                () -> assertNotNull(msg, "a draw message is shown right away"),
                () -> assertEquals(0, played, "no moves are played in a dead-drawn position"));
    }
}
