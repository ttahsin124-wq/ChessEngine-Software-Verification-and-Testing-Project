package performance_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static performance_testing.PerftPerformanceTest.KIWIPETE;
import static testsupport.ChessTestSupport.fromFen;
import static testsupport.ChessTestSupport.legalMoves;
import static testsupport.ChessTestSupport.toUci;

/**
 * Response-time tests for the bot (BotV2 minimax search): a player waits for this call after every move,
 * so it must answer within a budget. The returned move must also be legal, otherwise a fast answer is worthless.
 */
@Tag("performance")
@DisplayName("Performance: bot response time")
class BotResponseTimePerformanceTest {

    @BeforeAll
    static void warmUpJit() {
        for (int i = 0; i < 3; i++) BotV2.bestMove(fromFen(KIWIPETE), 2, 2);
    }

    @ParameterizedTest(name = "{0} depth {1} answers within {2} ms")
    @CsvSource({
            "start,     2, 500",
            "start,     3, 2000",
            "kiwipete,  2, 500",
            "kiwipete,  3, 3000",
            "position4, 3, 3000",
    })
    void botAnswersWithinBudget(String name, int depth, long budgetMs) {
        BitBoard board = fromFen(PerftPerformanceTest.fen(name));

        assertTimeout(Duration.ofMillis(budgetMs),
                () -> PerftPerformanceTest.timed("bot " + name + " d" + depth, () -> BotV2.bestMove(board, depth, depth)));

        String move = toUci(BotV2.getBestMove());
        boolean legal = false;
        for (int i = 0; i < legalMoves(board).getSize(); i++) legal |= toUci(legalMoves(board).getMoves()[i]).equals(move);
        assertTrue(legal, "bot returned " + move + ", which is not a legal move");
    }
}
