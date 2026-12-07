package perft_testing;

import Search.FenTranslator;
import Search.Perft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Regression suite built from the engine's own perft data (FenTranslator.FENS x FenTranslator.RESULTS).
 * Previously this only existed as an unused private method in Benchmark; now every position/depth
 * pair is an individual automated test case (126 positions x 4 depths = 504 tests).
 *
 * Depth 5 is excluded to keep the suite fast (the Kiwipete position alone is ~194 million nodes).
 */
@DisplayName("Perft regression (built-in suite)")
class PerftRegressionTest {   // eta engine er move genration e pahara de j kuno change korle ager move genration ta thik vabe kaj korche kina sheta bole de

    private static final int MAX_DEPTH = 4;

    static Stream<Arguments> builtInSuite() {
        return IntStream.rangeClosed(1, MAX_DEPTH).boxed().flatMap(depth ->
                IntStream.range(0, FenTranslator.FENS.length).mapToObj(i ->
                        Arguments.of(i, depth, FenTranslator.FENS[i], (long) FenTranslator.RESULTS[depth - 1][i])));
    }

    @ParameterizedTest(name = "#{0} depth {1}: {2} -> {3}")
    @MethodSource("builtInSuite")
    void perftMatchesExpected(int index, int depth, String fen, long expected) {
        assertEquals(expected, Perft.count_nodes(fromFen(fen), depth));
    }
}
