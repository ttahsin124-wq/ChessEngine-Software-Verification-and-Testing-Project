package performance_testing;

import Board.BitBoard;
import MoveGenerator.MoveGenerator;
import Search.Perft;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static testsupport.ChessTestSupport.START_FEN;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Performance tests for the move generator (measured through perft = counting every position to a depth).
 * Each test checks two things: the node count is still correct, and it was produced within a time budget.
 * Budgets are deliberately generous (several times the measured time) so slower machines do not fail,
 * but a large slow-down (e.g. an accidental O(n^2) loop or an allocation per move) is caught.
 */
@Tag("performance")
@DisplayName("Performance: move generation (perft)")
class PerftPerformanceTest {

    static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";
    // Position 3 is left out on purpose: its depth-5 count is wrong (known defect D4, see PerftReferenceTest).
    static final String POSITION_4 = "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1";

    /** Lower bound for raw speed. A normal laptop is far above this; it only catches big regressions. */
    static final long MIN_NODES_PER_SECOND = 1_000_000;

    @BeforeAll
    static void warmUpJit() {
        // The first runs are interpreted; warm up so the measurements show compiled-code speed.
        for (int i = 0; i < 3; i++) Perft.count_nodes(fromFen(KIWIPETE), 3);
    }

    static String fen(String name) {
        return switch (name) {
            case "start" -> START_FEN;
            case "kiwipete" -> KIWIPETE;
            default -> POSITION_4;
        };
    }

    @ParameterizedTest(name = "{0} depth {1}: {2} nodes within {3} ms")
    @CsvSource({
            "start,     4, 197281,   1000",
            "start,     5, 4865609,  3000",
            "kiwipete,  3, 97862,    1000",
            "kiwipete,  4, 4085603,  3000",
            "position4, 4, 422333,   2000",
    })
    void perftFinishesWithinBudget(String name, int depth, long expectedNodes, long budgetMs) {
        BitBoard board = fromFen(fen(name));

        long nodes = assertTimeout(Duration.ofMillis(budgetMs),
                () -> timed(name + " d" + depth, () -> Perft.count_nodes(board, depth)));

        assertEquals(expectedNodes, nodes, "speed means nothing if the count is wrong");
    }

    @Test
    void nodesPerSecondAboveFloor() {
        BitBoard board = fromFen(KIWIPETE);
        long start = System.nanoTime();
        long nodes = Perft.count_nodes(board, 4);
        double seconds = (System.nanoTime() - start) / 1e9;
        long nps = (long) (nodes / seconds);
        System.out.printf("[perf] perft speed: %,d nodes/s (%,d nodes in %.2f s)%n", nps, nodes, seconds);

        assertTrue(nps >= MIN_NODES_PER_SECOND, "only " + nps + " nodes/s, expected at least " + MIN_NODES_PER_SECOND);
    }

    @Test
    void singleMoveGenerationIsFast() {
        BitBoard board = fromFen(KIWIPETE);
        int calls = 200_000;
        long total = 0;
        long start = System.nanoTime();
        for (int i = 0; i < calls; i++) total += MoveGenerator.generateMoves(board, board.isWhiteTurn).getSize();
        double microsPerCall = (System.nanoTime() - start) / 1e3 / calls;
        System.out.printf("[perf] generateMoves on Kiwipete: %.2f us per call%n", microsPerCall);

        assertEquals(48L * calls, total);                     // Kiwipete has 48 legal moves
        assertTrue(microsPerCall < 20, "generateMoves took " + microsPerCall + " us per call, budget is 20 us");
    }

    /** Runs the work, prints how long it took, and returns its result. */
    static <T> T timed(String label, Supplier<T> work) {
        long start = System.nanoTime();
        T result = work.get();
        System.out.printf("[perf] %-16s %9.1f ms%n", label, (System.nanoTime() - start) / 1e6);
        return result;
    }
}
