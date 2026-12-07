package system_testing;

import Board.BitBoard;
import Controller.Loader.BoardDisplay;
import javafx.scene.layout.GridPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ExecutorService;

import static system_testing.SystemTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.fromFen;

/**
 * SYSTEM TESTS - "Player vs Bot" screen (the main feature of the application).
 *
 * Each test opens the real Player-vs-Bot screen (views/player-bot-board.fxml + PlayerBotController),
 * plays as the user (white) by clicking squares, and checks only what the user can see:
 * the pieces drawn on the board, the "Current Turn" / "Move Count" / timer labels, and pop-up messages.
 *
 * Positions other than the normal start are prepared by the test harness (precondition), exactly
 * like the application itself does in PlayerBotApplication: controller.setBoard(board) + redraw.
 *
 * Tests tagged "known-defect" describe the CORRECT behaviour and fail because of a defect (S1..S6).
 */
@Tag("system")
@DisplayName("System - Player vs Bot")
class PlayerVsBotSystemTest {

    private Screen screen;
    private GridPane board;
    private ExecutorService worker;

    @BeforeAll
    static void startJavaFx() throws Exception {
        startApplicationToolkit();
    }

    @BeforeEach
    void openScreen() throws Exception {
        screen = load("/views/player-bot-board.fxml");
        board = screen.grid("chessBoard");
        worker = field(screen.controller(), "clockExecutor");
        // same as PlayerBotApplication.start(): a fresh 10-minute game
        onFx(() -> ((Controller.PlayerBotController) screen.controller()).setBoard(new BitBoard(10))); // test app e 10 min er chessboard deya hoy
    }

    @AfterEach
    void closeScreen() {
        worker.shutdownNow();
    }

    /** Precondition helper: start the game from the given position (white = player to move). */
    private BitBoard startFrom(String fen) throws Exception {
        BitBoard b = fromFen(fen);
        onFx(() -> {
            ((Controller.PlayerBotController) screen.controller()).setBoard(b);    // test er jonno screen k ekta bishesh position deya
            BoardDisplay.updateBoardDisplay(squaresOf(board), b);
        });
        return b;
    }

    /** The user drags nothing - they click the piece, then the target square. */
    private void play(String from, String to) throws Exception {
        click(board, from);
        waitForWorker(worker);
        click(board, to);
        waitForWorker(worker);   // includes the bot's reply
    }

    private static int count(String placement, boolean white) {
        int n = 0;
        for (char c : placement.toCharArray())
            if (Character.isLetter(c) && Character.isUpperCase(c) == white) n++;
        return n;
    }

    // =============================================================================================
    @Nested
    @DisplayName("1. Starting a game")
    class StartingAGame {

        @Test
        @DisplayName("ST-PB-01 the screen opens with the standard start position")
        void startPosition() throws Exception {
            assertEquals(START_PLACEMENT, shownPlacement(board));
        }

        @Test
        @DisplayName("ST-PB-02 the status panel starts with: turn White, 0 moves")
        void statusPanel() throws Exception {
            assertAll(
                    () -> assertEquals("White", screen.text("currentTurnLabel")),
                    () -> assertEquals("0", screen.text("moveCountLabel")));
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S1] ST-PB-03 both clocks show 10:00 at the start (mm:ss format)")
        void clockFormat() throws Exception {
            // Defect S1: BoardDisplay.updateBoardTimer prints seconds without a leading zero -> "10:0"
            assertAll(
                    () -> assertEquals("10:00", screen.text("whiteTimerLabel"), "white clock"),
                    () -> assertEquals("10:00", screen.text("blackTimerLabel"), "black clock"));
        }
    }

    // =============================================================================================
    @Nested
    @DisplayName("2. Selecting and moving pieces")
    class SelectingAndMoving {

        @Test
        @DisplayName("ST-PB-04 selecting a piece highlights exactly its legal target squares (knight g1 -> f3, h3)")
        void highlightsLegalTargets() throws Exception {
            click(board, "g1");
            waitForWorker(worker);
            assertAll(
                    () -> assertEquals(Set.of("f3", "h3"), squaresWithStyle(board, "after-available-position")),
                    () -> assertEquals(Set.of("g1"), squaresWithStyle(board, "selected-square")));
        }

        @Test
        @DisplayName("ST-PB-05 a legal move (e2-e4) is shown, then the bot answers with one black move")
        void legalMoveAndBotReply() throws Exception {
            play("e2", "e4");
            String shown = shownPlacement(board);

            // black placement before / after: exactly one black piece moved (16 pieces, no capture possible)
            String afterWhiteMove = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR";
            int changed = 0;
            String[] a = expand(afterWhiteMove), b = expand(shown);
            for (int i = 0; i < 64; i++)
                if (!a[i].equals(b[i]) && (Character.isLowerCase(a[i].charAt(0)) || Character.isLowerCase(b[i].charAt(0))))
                    changed++;
            final int blackSquaresChanged = changed;

            assertAll(
                    () -> assertEquals('P', pieceOn(board, "e4"), "white pawn is on e4"),
                    () -> assertEquals('.', pieceOn(board, "e2"), "e2 is empty"),
                    () -> assertEquals(16, count(shown, true), "white still has 16 pieces"),
                    () -> assertEquals(16, count(shown, false), "black still has 16 pieces"),
                    () -> assertEquals(2, blackSquaresChanged, "exactly one black piece moved (one square left, one square entered)"),
                    () -> assertEquals("White", screen.text("currentTurnLabel"), "it is the player's turn again"),
                    () -> assertEquals("2", screen.text("moveCountLabel"), "two half-moves were played"));
        }

        @Test
        @DisplayName("ST-PB-06 an illegal target square (e2 -> e5) is ignored: nothing moves, the bot does not move")
        void illegalMoveIgnored() throws Exception {
            play("e2", "e5");
            assertAll(
                    () -> assertEquals(START_PLACEMENT, shownPlacement(board)),
                    () -> assertEquals("0", screen.text("moveCountLabel")),
                    () -> assertEquals("White", screen.text("currentTurnLabel")),
                    () -> assertEquals(Set.of(), squaresWithStyle(board, "after-available-position"), "highlights are cleared"));
        }

        @Test
        @DisplayName("ST-PB-07 the player cannot move the bot's (black) pieces")
        void cannotMoveOpponentPieces() throws Exception {
            click(board, "e7");
            waitForWorker(worker);
            Set<String> highlighted = squaresWithStyle(board, "after-available-position");
            click(board, "e5");
            waitForWorker(worker);
            assertAll(
                    () -> assertEquals(Set.of(), highlighted, "no targets are offered for a black piece"),
                    () -> assertEquals(START_PLACEMENT, shownPlacement(board)),
                    () -> assertEquals("0", screen.text("moveCountLabel")));
        }

        @Test
        @DisplayName("ST-PB-08 clicking an empty square selects nothing")
        void emptySquare() throws Exception {
            click(board, "e4");
            waitForWorker(worker);
            assertAll(
                    () -> assertEquals(Set.of(), squaresWithStyle(board, "selected-square")),
                    () -> assertEquals(Set.of(), squaresWithStyle(board, "after-available-position")),
                    () -> assertEquals(START_PLACEMENT, shownPlacement(board)));
        }
    }

    // =============================================================================================
    @Nested
    @DisplayName("3. Special moves through the user interface")
    class SpecialMoves {

        @Test
        @DisplayName("ST-PB-09 castling: clicking king e1 then g1 moves the king to g1 AND the rook to f1")
        void castling() throws Exception {
            startFrom("4k3/8/8/8/8/8/8/4K2R w K - 0 1");
            play("e1", "g1");
            assertAll(
                    () -> assertEquals('K', pieceOn(board, "g1")),
                    () -> assertEquals('R', pieceOn(board, "f1")),
                    () -> assertEquals('.', pieceOn(board, "e1")),
                    () -> assertEquals('.', pieceOn(board, "h1")),
                    () -> assertEquals("2", screen.text("moveCountLabel")));
        }

        @Test
        @DisplayName("ST-PB-10 en passant: pawn e5 takes d5 by moving to d6, and the black pawn disappears")
        void enPassant() throws Exception {
            startFrom("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
            play("e5", "d6");
            assertAll(
                    () -> assertEquals('P', pieceOn(board, "d6")),
                    () -> assertEquals('.', pieceOn(board, "d5"), "captured pawn removed from the screen"),
                    () -> assertEquals('.', pieceOn(board, "e5")),
                    () -> assertEquals(0, count(shownPlacement(board).replace("k", ""), false), "black has only its king left"));
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S2] ST-PB-11 promotion: pawn a7 -> a8 plays ONE move and a new piece appears on a8")
        void promotion() throws Exception {
            // Defect S2: the generator creates 4 promotion moves with the same from/to squares (N, R, B, Q).
            // PlayerBotController.makePlayerAndBotMove() loops over ALL moves matching the clicked square
            // and has no 'break', so it plays the promotion (and a bot reply) up to four times.
            startFrom("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
            play("a7", "a8");
            String shown = shownPlacement(board);
            assertAll(
                    () -> assertTrue("QRBN".indexOf(pieceOn(board, "a8")) >= 0, "a promoted white piece on a8, was " + pieceOn(board, "a8")),
                    () -> assertEquals(2, count(shown, true), "white has king + promoted piece, screen shows " + shown),
                    () -> assertEquals("2", screen.text("moveCountLabel"), "one player move + one bot move"));
        }
    }

    // =============================================================================================
    @Nested
    @DisplayName("4. End of the game")
    class EndOfGame {

        @Test
        @Tag("known-defect")
        @DisplayName("[S3] ST-PB-12 when the player checkmates the bot, 'White wins' is shown and the bot does not move")
        void playerGivesCheckmate() throws Exception {
            // Defect S3: after the player's move the controller always calls botMoves(). The bot has no legal
            // move, so BotV2 leaves the PREVIOUS best move in its static field and that stale move is played.
            // The game-over check only runs on the player's NEXT click.
            startFrom("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1");
            play("a1", "a8");   // Ra8#
            String shownAfterMate = shownPlacement(board);
            Message msg = waitForMessageAndPressOk(10);
            assertAll(
                    () -> assertEquals("R5k1/5ppp/8/8/8/8/8/6K1", shownAfterMate, "the bot must not move after being mated"),
                    () -> assertNotNull(msg, "a game-over message is shown"),
                    () -> assertEquals("White wins!", msg == null ? null : msg.content()));
        }

        @Test
        @DisplayName("ST-PB-13 when the player is checkmated and tries to move, a 'Checkmate!' message appears and the game closes")
        void playerIsCheckmated() throws Exception {
            startFrom("4k3/8/8/8/8/8/5PPP/r5K1 w - - 0 1");   // white king g1 is mated by the rook a1
            int exitsBefore = exitAttempts();
            play("g1", "f1");                                 // the player tries to move the king
            Message msg = waitForMessageAndPressOk(10);
            assertNotNull(msg, "a game-over message is shown");
            assertEquals("Checkmate!", msg.header());
            assertTrue(waitForExitAttempt(exitsBefore, 10), "after OK the application closes");
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S7] ST-PB-18 checkmate is announced as soon as the mated player clicks one of their pieces")
        void checkmateAnnouncedOnFirstClick() throws Exception {
            // Defect S7: selectSquare() checks  allValidMoves.getMoves().length == 0 , but getMoves() returns the
            // internal array of 256 slots, so the length is never 0. The check should use getSize().
            // Result: the first click just "selects" the mated king; the message only comes after a second click.
            startFrom("4k3/8/8/8/8/8/5PPP/r5K1 w - - 0 1");
            click(board, "g1");
            waitForWorker(worker);
            assertNotNull(waitForMessageAndPressOk(5), "a game-over message is shown after the first click");
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S4] ST-PB-14 the checkmate message names the winner: 'Black wins!'")
        void checkmateMessageText() throws Exception {
            // Defect S4: operator precedence in checkMate():
            //   board.isWhiteTurn ? "Black" : "White" + " wins!"   ->  shows just "Black"
            startFrom("4k3/8/8/8/8/8/5PPP/r5K1 w - - 0 1");
            play("g1", "f1");
            Message msg = waitForMessageAndPressOk(10);
            assertNotNull(msg, "a game-over message is shown");
            assertEquals("Black wins!", msg.content());
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S5] ST-PB-15 stalemate is reported as a draw, not as 'Checkmate!'")
        void stalemate() throws Exception {
            // Defect S5: the controller treats "no legal moves" as checkmate without checking whether the king is in check.
            startFrom("k7/8/8/8/8/8/5q2/7K w - - 0 1");      // white king h1 has no moves and is NOT in check
            play("h1", "g1");
            Message msg = waitForMessageAndPressOk(10);
            assertNotNull(msg, "a game-over message is shown");
            String text = (msg.header() + " " + msg.content()).toLowerCase();
            assertAll(
                    () -> assertFalse(text.contains("checkmate"), "must not say checkmate, said: " + msg),
                    () -> assertTrue(text.contains("stalemate") || text.contains("draw"), "should say stalemate/draw, said: " + msg));
        }
    }

    // =============================================================================================
    @Nested
    @DisplayName("5. Chess clocks")
    class Clocks {

        @Test
        @DisplayName("ST-PB-16 both clocks count down after the player and the bot have moved")
        void clocksCountDown() throws Exception {
            startFrom("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1");
            Thread.sleep(1500);   // the player "thinks" for 1.5 s
            play("e2", "e4");
            String white = screen.text("whiteTimerLabel");
            String black = screen.text("blackTimerLabel");
            assertAll(
                    () -> assertTrue(white.startsWith("9:"), "white clock went below 10 minutes, shows " + white),
                    () -> assertTrue(black.startsWith("9:"), "black clock went below 10 minutes, shows " + black));
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[S6] ST-PB-17 when the player's clock runs out the game ends with a 'time' message")
        void timeRunsOut() throws Exception {
            // Defect S6: the clock is only decremented; nothing checks for 0, so it goes negative (e.g. "0:-2").
            BitBoard b = startFrom("4k3/8/8/8/8/8/4P3/4K3 w - - 0 1");
            b.decrementTimeForWhite(599.5);           // white has half a second left
            Thread.sleep(2500);                        // ... and uses 2.5 seconds
            play("e2", "e4");
            Message msg = waitForMessageAndPressOk(10);
            String white = screen.text("whiteTimerLabel");
            assertAll(
                    () -> assertNotNull(msg, "a 'time is up' message is shown"),
                    () -> assertFalse(white.contains("-"), "the clock never shows a negative time, shows " + white),
                    () -> assertEquals('P', pieceOn(board, "e2"), "a move made after time ran out is not accepted"));
        }
    }

    // ---------------------------------------------------------------------------------------------

    /** FEN placement -> 64 one-character strings (rank 8 first). */
    private static String[] expand(String placement) {
        String[] out = new String[64];
        int i = 0;
        for (char c : placement.toCharArray()) {
            if (c == '/') continue;
            if (Character.isDigit(c)) for (int k = 0; k < c - '0'; k++) out[i++] = ".";
            else out[i++] = String.valueOf(c);
        }
        return out;
    }
}
