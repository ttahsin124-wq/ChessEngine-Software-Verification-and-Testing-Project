package robustness_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;
import Search.Perft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static robustness_testing.RobustnessSupport.problems;
import static testsupport.ChessTestSupport.*;

/**
 * Robustness of the ENGINE (move generator, perft, bot) when it is given a strange or impossible position.
 * The FEN reader accepts these positions without an error (see FenFuzzTest R2), so the engine receives them.
 *
 * Requirement: the engine must never crash and never produce a move that is impossible in chess.
 */
@DisplayName("Robustness: engine with unusual and impossible positions")
class ImpossiblePositionTest { // oshomvob board e engine ki kore ,oshombob position e engine venge jay king na thakle crash kore ,king ke khete pare ,duita king banay ar kichhu na kheye kill kore

    @Nested
    @DisplayName("unusual but LEGAL positions are handled correctly")
    class UnusualButLegal {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "only the two kings                | 4k3/8/8/8/8/8/8/4K3 w - - 0 1           | 5",
                "kings in opposite corners         | k7/8/8/8/8/8/8/7K b - - 0 1             | 3",
                "stalemate (no legal move)         | 7k/5Q2/6K1/8/8/8/8/8 b - - 0 1          | 0",
                "checkmate (no legal move)         | 7k/6Q1/6K1/8/8/8/8/8 b - - 0 1          | 0",
                "half-move clock far above 100     | 4k3/8/8/8/8/8/8/4K3 w - - 150 1         | 5",
                "8 pawns ready to promote (4 x 8)  | 8/PPPPPPPP/8/8/8/8/8/k3K3 w - - 0 1     | 37",
        })
        void engineHandlesPosition(String description, String fen, int expectedMoves) {
            BitBoard board = fromFen(fen);
            assertEquals(expectedMoves, legalMoves(board).getSize(), legalMoveStrings(board).toString());
            assertDoesNotThrow(() -> Perft.count_nodes(fromFen(fen), 3));
        }

        @Test
        @DisplayName("the bot still answers with a legal move when it has only one")
        void botWithOnlyOneMove() {
            // black king h8, white rook a7 controls the 7th rank: the only legal move is Kh8-g8
            BitBoard board = fromFen("7k/R7/8/8/8/8/8/K7 b - - 0 1");
            assertEquals(List.of("h8g8"), legalMoveStrings(board));
            BotV2.bestMove(board, 3, 3);
            assertEquals("h8g8", toUci(BotV2.getBestMove()));
        }
    }

    @Nested
    @Tag("known-defect")
    @DisplayName("[R4] a position without a king makes the engine crash")
    class MissingKing {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "no white king, white to move   | 4k3/8/8/8/8/8/8/8 w - - 0 1",
                "no white king, black to move   | 4k3/8/8/8/8/8/8/8 b - - 0 1",
                "no black king, white to move   | 8/8/8/8/8/8/8/4K3 w - - 0 1",
                "empty board                    | 8/8/8/8/8/8/8/8 w - - 0 1",
        })
        void engineDoesNotCrash(String description, String fen) {
            // Long.numberOfTrailingZeros(0) = 64 is used as the king's square -> index 64 in a 64-entry table
            assertDoesNotThrow(() -> Perft.count_nodes(fromFen(fen), 2), "move generation crashed");
            assertDoesNotThrow(() -> BotV2.bestMove(fromFen(fen), 2, 2), "the bot crashed");
        }
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R5] the side that is NOT to move is in check: the engine generates a move that captures the king")
    void noKingCapture() {
        // White rook h8 already gives check to the black king e8, and it is WHITE to move (impossible position).
        BitBoard board = fromFen("4k2R/8/8/8/8/8/8/4K3 w - - 0 1");
        assertFalse(legalMoveStrings(board).contains("h8e8"), "Rxe8 captures the king: " + legalMoveStrings(board));
        assertDoesNotThrow(() -> Perft.count_nodes(fromFen("4k2R/8/8/8/8/8/8/4K3 w - - 0 1"), 2),
                "after the king is captured, the engine crashes");
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R6] castling right without the king on e1: the engine castles a king that is not there")
    void noCastlingWithoutKingOnHomeSquare() {
        // The FEN says White may castle king-side (K), but the white king is on e2.
        BitBoard board = fromFen("4k3/8/8/8/8/8/4K3/7R w K - 0 1");
        List<String> moves = legalMoveStrings(board);

        // and the bot even CHOOSES this move; check what it does to the board
        BotV2.bestMove(board, 2, 2);
        String botMove = toUci(BotV2.getBestMove());
        board.makeMove(BotV2.getBestMove());
        List<String> afterBotMove = problems(board);

        assertAll(
                () -> assertFalse(moves.contains("e1g1"), "castling e1-g1 generated although e1 is empty: " + moves),
                () -> assertEquals(List.of(), afterBotMove, "bot played " + botMove + " and the board became impossible"));
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R7] en passant square without a pawn to capture: the engine plays en passant against nothing")
    void noEnPassantWithoutPawn() {
        // En passant square d6 means "a black pawn just moved d7-d5". But there is no black pawn on d5.
        BitBoard board = fromFen("4k3/8/8/4P3/8/8/8/4K3 w - d6 0 1");
        assertFalse(legalMoveStrings(board).contains("e5d6"),
                "en passant e5xd6 generated although there is no pawn on d5: " + legalMoveStrings(board));
    }
}
