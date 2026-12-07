package static_analysis;

import Board.BitBoard;
import Controller.BotVsBotController;
import Controller.PlayerBotController;
import Controller.TestBitBoardController;
import Search.FenTranslator;
import Search.Perft;
import javafx.fxml.FXML;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.START_FEN;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Static analysis (PMD + SpotBugs, see STATIC_ANALYSIS.md) only READS the code, so a warning is a suspicion,
 * not a proven bug. Each test here takes one warning and checks it by running the code:
 *   - a known-defect test FAILS, which proves the warning points at a real bug;
 *   - a normal test PASSES, which proves the warning is a false positive.
 */
@DisplayName("Static analysis - confirming the tool warnings by running the code")
class StaticAnalysisFindingsTest {

    static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"; //chess programming er ekta well known test position

    @Test
    @DisplayName("SA1 (SpotBugs MS_*): the move generator gives wrong results when two games run at the same time")
    void moveGeneratorIsNotThreadSafe() throws Exception { // duita game eksathe chjolle engine er move guna thik thakekina
        // SpotBugs: MoveGenerator.pinnedMaskBoard / checkMask and PrecomputeMasks.* are public, static and mutable,
        // and MoveGenerator.isWhite / BotV2.bestMove are static too. Every game shares ONE copy.
        // The portal (Main) can open "Player vs Bot" and "Bot vs Bot" at the same time, and each runs the engine
        // on its own thread, so two searches really can run in parallel.
        // Each board below is separate; on its own each count is correct (see perft tests).
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<String> wrong = new ArrayList<>();
            for (int round = 0; round < 5; round++) {
                Future<Long> a = pool.submit(() -> Perft.count_nodes(fromFen(START_FEN), 4));
                Future<Long> b = pool.submit(() -> Perft.count_nodes(fromFen(KIWIPETE), 3));
                check(wrong, round, "start position d4", a, 197_281);
                check(wrong, round, "Kiwipete d3", b, 97_862);
            }
            assertTrue(wrong.isEmpty(), "parallel searches disturbed each other:\n" + String.join("\n", wrong));
        } finally {
            pool.shutdownNow();
        }
    }

    /** Records a wrong node count, or the exception the engine threw (the shared state can even crash it). */
    private static void check(List<String> wrong, int round, String what, Future<Long> result, long expected) throws InterruptedException {
        try {
            long nodes = result.get();
            if (nodes != expected) wrong.add("round " + round + ": " + what + " = " + nodes + " (expected " + expected + ")");
        } catch (ExecutionException e) {
            wrong.add("round " + round + ": " + what + " crashed with " + e.getCause());
        }
    }

    @Test
    @DisplayName("SA2 (PMD NonExhaustiveSwitch / SpotBugs SF_SWITCH_NO_DEFAULT): a FEN with an unknown piece letter is silently accepted")
    void fenWithUnknownPieceIsRejected() {
        // FenTranslator.translate line 37/48: the piece switch has no default branch, so a wrong letter is skipped.
        // Here the white king is written as 'X': the board is loaded WITHOUT a white king and no error is given.
        BitBoard board = new BitBoard(10);
        try {
            FenTranslator.translate("4k3/8/8/8/8/8/8/4X3 w - - 0 1", board);
        } catch (IllegalArgumentException expected) {
            return;                                                     // correct: invalid input rejected
        }
        fail("the invalid FEN was accepted without an error; the board now has white king bitboard = "
                + board.getWhiteKingBoard() + " (0 = no white king at all)");
    }

    @Test
    @DisplayName("SA3 (PMD UnusedPrivateMethod / SpotBugs UPM_UNCALLED_PRIVATE_METHOD) is a false positive: every @FXML handler is used by a view")
    void fxmlHandlersAreNotDeadCode() throws IOException {
        // The tools report 18 private controller methods as "never called". They are called by JavaFX's
        // FXMLLoader through reflection (onAction="#onWhitePawnClick" in the .fxml file), which a static tool can't see.
        StringBuilder views = new StringBuilder();
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/views"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".fxml")).toList()) {
                views.append(Files.readString(p, StandardCharsets.UTF_8).replaceAll("(?s)<!--.*?-->", ""));
            }
        }
        List<String> handlers = new ArrayList<>();
        for (Class<?> controller : List.of(PlayerBotController.class, BotVsBotController.class, TestBitBoardController.class)) {
            for (Method m : controller.getDeclaredMethods()) {
                if (m.isAnnotationPresent(FXML.class) && Modifier.isPrivate(m.getModifiers()) && !m.getName().equals("initialize")) {
                    handlers.add(controller.getSimpleName() + "." + m.getName());
                    assertTrue(views.indexOf("\"#" + m.getName() + "\"") >= 0,
                            controller.getSimpleName() + "." + m.getName() + " is not referenced by any .fxml view");
                }
            }
        }
        assertEquals(13, handlers.size(), "handlers checked: " + handlers);   // 12 piece buttons + Start
    }

    @Test
    @DisplayName("SA4 (PMD UnusedAssignment on BotV2.bestMove) is a false positive: the stored move is read by the game")
    void botBestMoveFieldIsRead() {
        // PMD says the value assigned to the field 'bestMove' is never used. It is: getBestMove() (Lombok) returns it,
        // and both game screens play that move. PMD can't see the Lombok-generated getter.
        BitBoard board = fromFen("4k3/8/8/8/8/8/8/R3K3 w - - 0 1");
        Search.BotV2.BotV2.bestMove(board, 1, 1);
        assertNotEquals(0, Search.BotV2.BotV2.getBestMove());
    }
}
