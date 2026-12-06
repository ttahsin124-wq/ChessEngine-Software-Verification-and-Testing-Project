package integration_testing;

import Board.BitBoard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static integration_testing.IntegrationSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Purpose 3: the bot avoids stalemate when it is winning  -> defect D5 (fixed; these are now regression tests).
 *
 * Before the fix BotV2 had no checkmate/stalemate scoring: when the opponent had no legal moves the search
 * returned Integer.MAX_VALUE / MIN_VALUE whether the opponent was mated or stalemated.
 * So a stalemating move looks exactly as good as a mate, and the bot happily throws away a win.
 *
 * The positions below are completely winning for the side to move (a queen up), have NO mate in 1,
 * but DO have at least one move that stalemates the opponent.
 */
@Tag("integration")
@DisplayName("Integration 3 - bot avoids stalemate (D5)")
class BotStalemateIntegrationTest {

    @Test
    @DisplayName("precondition: the test positions really contain a stalemate trap")
    void stalemateTrapExists() {
        // Qc5-b6 stalemates the black king on a8
        BitBoard board = fromFen("k7/8/8/2Q5/8/8/8/K7 w - - 0 1");
        board.makeMove(testsupport.ChessTestSupport.findMove(board, "c5b6"));
        assertEquals(Outcome.STALEMATE, outcome(board));
    }

    @ParameterizedTest(name = "{1}: {0}")
    @CsvSource(delimiter = '|', value = {
            "k7/8/8/2Q5/8/8/8/K7 w - - 0 1  | white queen vs lone king",
            "k7/8/8/8/2q5/8/8/K7 b - - 0 1  | black queen vs lone king",
            "7k/8/8/6Q1/8/8/8/K7 w - - 0 1  | white queen vs king in the corner h8",
    })
    @DisplayName("[D5] BotV2 does not stalemate the opponent in a won position")
    void botDoesNotChooseStalemate(String fen, String description) {
        BitBoard board = fromFen(fen.trim());
        int move = botV2Move(board, BOT_DEPTH);
        assertTrue(legalMoveInts(board).contains(move), "bot move must be legal");

        board.makeMove(move);

        assertNotEquals(Outcome.STALEMATE, outcome(board),
                "D5: bot played " + describe(move) + " which stalemates the opponent and throws away the win");
    }
}
