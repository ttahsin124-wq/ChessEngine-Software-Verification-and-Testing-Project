package integration_testing;

import Board.BitBoard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static integration_testing.IntegrationSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Purpose 2: the bot finds a mate in 1.
 * The positions have exactly one mating move and no stalemating move, so the expected answer is unique.
 * The result is checked twice: the expected move string AND the real game state after playing it
 * (opponent has no legal moves and is in check = checkmate).
 */
@Tag("integration")
@DisplayName("Integration 2 - bot finds mate in 1")
class BotMateInOneIntegrationTest {

    @ParameterizedTest(name = "{2}: {1} in {0}")
    @CsvSource(delimiter = '|', value = {
            "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1      | a1a8 | white back-rank rook mate",
            "r5k1/8/8/8/8/8/5PPP/6K1 b - - 0 1      | a8a1 | black back-rank rook mate",
            "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1      | g5f7 | white smothered knight mate",
            "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1  | d1d8 | white back-rank mate, both sides have pawns",
    })
    @DisplayName("BotV2 plays the mating move")
    void botFindsMateInOne(String fen, String expectedMove, String description) {
        BitBoard board = fromFen(fen.trim());

        int move = botV2Move(board, BOT_DEPTH);
        assertEquals(expectedMove.trim(), describe(move), "bot did not choose the mating move");

        board.makeMove(move);
        assertEquals(Outcome.CHECKMATE, outcome(board), "position after the bot move is not checkmate");
    }
}
