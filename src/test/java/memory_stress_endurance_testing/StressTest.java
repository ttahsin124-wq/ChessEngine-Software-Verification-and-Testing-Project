package memory_stress_endurance_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;
import Search.Perft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Stress testing: load beyond normal use. The most legal moves a position can have, the bot's search at the
 * depth the GUI really uses and deeper, and several bot searches running at the same time.
 * Normal-use time budgets are in performance_testing/; these tests go past them.
 */
@Tag("stress")
@DisplayName("Stress: the engine beyond normal load")
class StressTest {

    /** The known position with the most legal moves in chess: 218. */
    static final String MAX_MOVES = "R6R/3Q4/1Q4Q1/4Q3/2Q4Q/Q4Q2/pp1Q4/kBNN1KB1 w - - 0 1";
    static final String KIWIPETE = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1";

    // ------------------------------------------------------------------ biggest move lists

    @Test
    @DisplayName("Position with the maximum 218 legal moves: all generated, the 256-entry move list does not overflow")
    void maximumMoves() {
        assertEquals(218, legalMoves(fromFen(MAX_MOVES)).getSize());
        assertEquals(218, legalMoves(fromFen(mirrorFen(MAX_MOVES))).getSize(), "same position for black");
    }

    @Test
    @DisplayName("Maximum-moves position: perft depth 3 and a BotV2 depth-3 search run without error")
    void maximumMovesSearch() {
        assertDoesNotThrow(() -> Perft.count_nodes(fromFen(MAX_MOVES), 3));
        BitBoard b = fromFen(MAX_MOVES);
        BotV2.bestMove(b, 3, 3);
        assertTrue(legalMoveStrings(b).contains(toUci(BotV2.getBestMove())));
    }

    // ------------------------------------------------------------------ deep searches

    @ParameterizedTest(name = "{0} at depth {1} finishes within {2} s")
    @CsvSource({
            "start,    5, 60",    // the depth PlayerBotController and BotVsBotController really use
            "kiwipete, 4, 60",    // a busy middlegame: about 4 million positions
            "start,    6, 120",   // one ply deeper than the GUI ever searches: about 119 million positions
    })
    @DisplayName("Deep BotV2 searches finish and return a legal move")
    void deepSearch(String name, int depth, int budgetSeconds) {
        BitBoard b = fromFen(name.equals("start") ? START_FEN : KIWIPETE);
        long t0 = System.nanoTime();
        // the timeout runs the search on another thread, so the move is read there too (getBestMove is per thread)
        int move = assertTimeoutPreemptively(Duration.ofSeconds(budgetSeconds), () -> {
            BotV2.bestMove(b, depth, depth);
            return BotV2.getBestMove();
        });
        System.out.printf("[stress] BotV2 %s depth %d: %.1f s%n", name, depth, (System.nanoTime() - t0) / 1e9);
        assertTrue(legalMoveStrings(b).contains(toUci(move)), "bot move must be legal");
    }

    // ------------------------------------------------------------------ several searches at once

    private static final String[] PARALLEL_POSITIONS = {
            START_FEN,                                                   // white to move
            "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 2",  // black to move
            KIWIPETE,
            "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",
    };
    private static final int THREADS = 4, ROUNDS = 25;

    /** Runs a search per thread on its own board, ROUNDS times; collects what each thread saw. */
    private static List<String> runInParallel(boolean checkMove) throws Exception {
        Map<String, Integer> expectedScore = new HashMap<>();
        for (String fen : PARALLEL_POSITIONS) expectedScore.put(fen, BotV2.bestMove(fromFen(fen), 2, 2));

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<String> problems = Collections.synchronizedList(new ArrayList<>());
        try {
            List<Future<?>> jobs = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                String fen = PARALLEL_POSITIONS[t % PARALLEL_POSITIONS.length];
                jobs.add(pool.submit(() -> {
                    for (int r = 0; r < ROUNDS; r++) {
                        BitBoard b = fromFen(fen);
                        int score = BotV2.bestMove(b, 2, 2);
                        int move = BotV2.getBestMove();
                        if (score != expectedScore.get(fen)) problems.add("score " + score + " instead of " + expectedScore.get(fen) + " for " + fen);
                        if (checkMove && !legalMoveStrings(b).contains(toUci(move)))
                            problems.add("move " + toUci(move) + " is not legal in " + fen);
                    }
                    return null;
                }));
            }
            for (Future<?> job : jobs) job.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        return problems;
    }

    @Test
    @DisplayName("4 BotV2 searches at the same time on separate boards: every search returns the correct score")
    void parallelSearchScores() throws Exception {
        List<String> problems = runInParallel(false);
        assertTrue(problems.isEmpty(), problems.size() + " wrong results, e.g. " + problems.stream().limit(5).toList());
    }

    /**
     * MSE1 (fixed, kept as a regression test): BotV2 used to store its chosen move in one static field and the caller
     * read it afterwards with getBestMove(). With two searches running at the same time (e.g. two game screens opened
     * from the portal), one search overwrote the other's move, so a game could receive a move that is illegal on its
     * own board. The move is now kept per thread.
     */
    @Test
    @DisplayName("[MSE1] 4 BotV2 searches at the same time: each caller gets a legal move for its own board")
    void parallelSearchMoves() throws Exception {
        List<String> problems = runInParallel(true);
        assertTrue(problems.isEmpty(), "MSE1: " + problems.size() + " of " + THREADS * ROUNDS
                + " searches got a wrong move, e.g. " + problems.stream().limit(5).toList());
    }
}
