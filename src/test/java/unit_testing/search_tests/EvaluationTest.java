package unit_testing.search_tests;

import Search.BotV2.Evaluation;

import Board.BitBoard;
import Search.FenTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static testsupport.ChessTestSupport.*;

/**
 * Unit tests for the material evaluation function.
 * Score is from white's point of view: positive = white is ahead.
 */
@DisplayName("Evaluation (material score)")
class EvaluationTest {

    @Test
    @DisplayName("start position is balanced (score 0)")
    void startPosition() {
        assertEquals(0, Evaluation.evaluate(new BitBoard(10)));
    }

    @Test
    @DisplayName("only the two kings: score 0")
    void kingsOnly() {
        assertEquals(0, Evaluation.evaluate(fromFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1")));
    }

    @ParameterizedTest(name = "extra white {0} = +{1}, extra black {0} = -{1}")
    @CsvSource({"P, 100", "N, 320", "B, 330", "R, 500", "Q, 900"})
    @DisplayName("each piece has its documented value")
    void pieceValues(String piece, int value) {
        BitBoard white = fromFen("4k3/8/8/8/3" + piece + "4/8/8/4K3 w - - 0 1");
        BitBoard black = fromFen("4k3/8/8/8/3" + piece.toLowerCase() + "4/8/8/4K3 w - - 0 1");
        assertEquals(value, Evaluation.evaluate(white), "white piece");
        assertEquals(-value, Evaluation.evaluate(black), "black piece");
    }

    @Test
    @DisplayName("start position without the black queen = +900")
    void missingQueen() {
        assertEquals(900, Evaluation.evaluate(fromFen("rnb1kbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")));
    }

    @Test
    @DisplayName("score does not depend on the side to move")
    void independentOfSideToMove() {
        String pos = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R ";
        assertEquals(Evaluation.evaluate(fromFen(pos + "w KQkq - 0 1")),
                Evaluation.evaluate(fromFen(pos + "b KQkq - 0 1")));
    }

    static Stream<String> suitePositions() { return Stream.of(FenTranslator.FENS); }

    @ParameterizedTest(name = "{0}")
    @MethodSource("suitePositions")
    @DisplayName("metamorphic: swapping colours negates the score")
    void colourSwapNegates(String fen) {
        assertEquals(-Evaluation.evaluate(fromFen(fen)), Evaluation.evaluate(fromFen(mirrorFen(fen))));
    }
}
