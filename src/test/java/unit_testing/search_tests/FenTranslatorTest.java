package unit_testing.search_tests;

import Search.FenTranslator;

import Board.BitBoard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import testsupport.ChessTestSupport.Snapshot;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * FEN parsing.
 * Technique: equivalence partitioning of each FEN field (valid / invalid classes)
 * and boundary value analysis (first/last file and rank, clock limits).
 */
@DisplayName("FenTranslator")
class FenTranslatorTest {

    @Nested
    @DisplayName("valid input partitions")
    class Valid {

        @Test
        @DisplayName("start-position FEN produces the same board as the BitBoard constructor")
        void startPositionMatchesConstructor() {
            assertArrayEquals(Snapshot.of(new BitBoard(10)).pieces(), Snapshot.of(fromFen(START_FEN)).pieces());
        }

        @Test
        @DisplayName("pieces on the four corner squares (a1, h1, a8, h8) are placed correctly")
        void cornerSquares() {
            BitBoard b = fromFen("r6q/8/8/8/8/8/8/R6Q w - - 0 1");
            assertAll(
                    () -> assertEquals(1L << sq("a1"), b.getWhiteRookBoard()),
                    () -> assertEquals(1L << sq("h1"), b.getWhiteQueenBoard()),
                    () -> assertEquals(1L << sq("a8"), b.getBlackRookBoard()),
                    () -> assertEquals(1L << sq("h8"), b.getBlackQueenBoard())
            );
        }

        @ParameterizedTest(name = "side ''{0}'' -> white to move = {1}")
        @CsvSource({"w, true", "b, false"})
        void sideToMove(String side, boolean white) {
            assertEquals(white, fromFen("4k3/8/8/8/8/8/8/4K3 " + side + " - - 0 1").isWhiteTurn);
        }

        @ParameterizedTest(name = "castling ''{0}''")
        @CsvSource({
                "-,    false, false, false, false",
                "KQkq, true,  true,  true,  true",
                "K,    true,  false, false, false",
                "Q,    false, true,  false, false",
                "k,    false, false, true,  false",
                "q,    false, false, false, true",
                "Kq,   true,  false, false, true",
        })
        @DisplayName("castling field")
        void castling(String rights, boolean wK, boolean wQ, boolean bK, boolean bQ) {
            BitBoard b = fromFen("r3k2r/8/8/8/8/8/8/R3K2R w " + rights + " - 0 1");
            assertAll(
                    () -> assertEquals(wK, b.isWhiteKingCastle(), "K"),
                    () -> assertEquals(wQ, b.isWhiteQueenCastle(), "Q"),
                    () -> assertEquals(bK, b.isBlackKingCastle(), "k"),
                    () -> assertEquals(bQ, b.isBlackQueenCastle(), "q")
            );
        }

        @ParameterizedTest(name = "en passant ''{0}''")
        @ValueSource(strings = {"a3", "h3", "e3", "a6", "h6", "d6"})
        @DisplayName("en passant field (boundary files a/h, ranks 3/6)")
        void enPassantSquare(String square) {
            assertEquals(sq(square), fromFen("4k3/8/8/8/8/8/8/4K3 w - " + square + " 0 1").getEnPassantSquare());
        }

        @Test
        @DisplayName("en passant '-' means no square (-1)")
        void noEnPassant() {
            assertEquals(-1, fromFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1").getEnPassantSquare());
        }

        @ParameterizedTest(name = "half-move clock {0}")
        @ValueSource(ints = {0, 1, 99, 100})
        @DisplayName("half-move clock field (50-move-rule boundary 99/100)")
        void halfMoveClock(int clock) {
            assertEquals(clock, fromFen("4k3/8/8/8/8/8/8/4K3 w - - " + clock + " 1").getHalfMoveClock());
        }
    }

    @Nested
    @Tag("known-defect")
    @DisplayName("[D9] invalid input partitions are rejected with IllegalArgumentException")
    class Invalid {
        // Requirement: malformed FEN must be rejected with a clear IllegalArgumentException.
        // Actual: raw StringIndexOutOfBounds / ArrayIndexOutOfBounds exceptions, or the FEN is accepted silently.

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "empty string                | ''",
                "missing clock fields        | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq -",
                "only 7 ranks                | 8/8/8/8/8/8/8 w - - 0 1",
                "garbage board               | xyz w - - 0 1",
                "rank with 9 squares         | rnbqkbnr/pppppppp/9/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "unknown piece letter X      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNX w KQkq - 0 1",
                "invalid side to move x      | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR x KQkq - 0 1",
                "en passant off the board    | 4k3/8/8/8/8/8/8/4K3 w - z9 0 1",
                "negative half-move clock    | 4k3/8/8/8/8/8/8/4K3 w - - -1 1",
        })
        void rejectsMalformedFen(String description, String fen) {
            assertThrows(IllegalArgumentException.class, () -> fromFen(fen));
        }
    }
}
