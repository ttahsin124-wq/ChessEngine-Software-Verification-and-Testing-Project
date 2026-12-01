package integration_testing;

import Board.BitBoard;
import Search.BotV1.Bot;
import Search.BotV2.BotV2;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import testsupport.ChessTestSupport.Snapshot;

import static integration_testing.IntegrationSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Purpose 4: the bot handles "no legal moves" (checkmate / stalemate on the board)  -> defect D6.
 *
 * BotV2 keeps its answer in a STATIC field (BotV2.bestMove). When the current position has no legal
 * moves the search loop never runs, so the field still holds the move from the PREVIOUS search.
 * A caller that reads getBestMove() gets a stale move that belongs to a different position.
 *
 * Expected behaviour: when there is nothing to play, the bot reports "no move" (0 or -1),
 * never a real move left over from an earlier position.
 */
@Tag("integration")
@DisplayName("Integration 4 - bot handles no legal moves (D6)")
class BotNoMovesIntegrationTest {

    private static final String WARM_UP_FEN = START_FEN;   // any normal position, fills BotV2.bestMove

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
            "R5k1/5ppp/8/8/8/8/8/6K1 b - - 0 1  | black is checkmated  | CHECKMATE",
            "6k1/8/8/8/8/8/5PPP/r5K1 w - - 0 1  | white is checkmated  | CHECKMATE",
            "k7/8/1Q6/8/8/8/8/K7 b - - 0 1      | black is stalemated  | STALEMATE",
            "K7/8/1q6/8/8/8/8/k7 w - - 0 1      | white is stalemated  | STALEMATE",
    })
    @DisplayName("precondition: move generator and board agree the game is over")
    void positionHasNoLegalMoves(String fen, String description, Outcome expected) {
        assertEquals(expected, outcome(fromFen(fen.trim())));
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
            "R5k1/5ppp/8/8/8/8/8/6K1 b - - 0 1  | black is checkmated",
            "6k1/8/8/8/8/8/5PPP/r5K1 w - - 0 1  | white is checkmated",
            "k7/8/1Q6/8/8/8/8/K7 b - - 0 1      | black is stalemated",
            "K7/8/1q6/8/8/8/8/k7 w - - 0 1      | white is stalemated",
    })
    @DisplayName("BotV2 search on a finished game does not crash and leaves the board unchanged")
    void botV2SearchIsSafe(String fen, String description) {
        BitBoard board = fromFen(fen.trim());
        Snapshot before = Snapshot.of(board);

        assertDoesNotThrow(() -> BotV2.bestMove(board, BOT_DEPTH, BOT_DEPTH));

        assertEquals(before.piecesString(), Snapshot.of(board).piecesString());
        assertEquals(before.whiteTurn(), board.isWhiteTurn);
    }

    @ParameterizedTest(name = "{1}: {0}")
    @Tag("known-defect")
    @CsvSource(delimiter = '|', value = {
            "R5k1/5ppp/8/8/8/8/8/6K1 b - - 0 1  | black is checkmated",
            "6k1/8/8/8/8/8/5PPP/r5K1 w - - 0 1  | white is checkmated",
            "k7/8/1Q6/8/8/8/8/K7 b - - 0 1      | black is stalemated",
            "K7/8/1q6/8/8/8/8/k7 w - - 0 1      | white is stalemated",
    })
    @DisplayName("[D6] BotV2 returns 'no move' instead of a stale move from an earlier search")
    void botV2DoesNotReturnStaleMove(String fen, String description) {
        int previous = botV2Move(fromFen(WARM_UP_FEN), BOT_DEPTH);   // earlier game / earlier search
        assertTrue(previous > 0, "warm-up search should produce a real move");

        int move = botV2Move(fromFen(fen.trim()), BOT_DEPTH);

        assertTrue(move == 0 || move == -1,
                "D6: no legal moves, but BotV2 returned " + describe(move)
                        + " (the stale move from the previous search was " + describe(previous) + ")");
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
            "R5k1/5ppp/8/8/8/8/8/6K1 b - - 0 1  | black is checkmated",
            "6k1/8/8/8/8/8/5PPP/r5K1 w - - 0 1  | white is checkmated",
            "k7/8/1Q6/8/8/8/8/K7 b - - 0 1      | black is stalemated",
            "K7/8/1q6/8/8/8/8/k7 w - - 0 1      | white is stalemated",
    })
    @DisplayName("BotV1 returns -1 when there are no legal moves")
    void botV1ReturnsMinusOne(String fen, String description) {
        assertEquals(-1, Bot.bestMove(fromFen(fen.trim())));
    }
}
