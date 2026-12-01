package unit_testing.move_tests;

import Move.Move;

import Search.Perft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the 32-bit move encoding.
 * Technique: boundary value analysis on every bit field (min / max values) + field isolation.
 */
@DisplayName("Move encoding")
class MoveTest {

    @ParameterizedTest(name = "from={0} to={1} piece={2} capture={3} flags={4}{5}{6}{7} promo={8}")
    @CsvSource({
            // from, to, piece, capture, isCapture, isPromotion, isCastling, isEnPassant, promo
            "0,  0,  0,  0,  0, 0, 0, 0, 0",      // all minimum values
            "63, 63, 15, 15, 1, 1, 1, 1, 15",     // all maximum values of each field
            "11, 27, 0,  0,  0, 0, 0, 0, 0",      // e2e4 quiet pawn move
            "3,  1,  5,  0,  0, 0, 1, 0, 0",      // white king-side castle
            "59, 61, 13, 0,  0, 0, 1, 0, 0",      // black queen-side castle
            "36, 43, 0,  8,  1, 0, 0, 1, 0",      // en passant capture
            "55, 63, 0,  10, 1, 1, 0, 0, 4",      // capture + promotion to queen
            "8,  0,  8,  0,  0, 1, 0, 0, 9",      // black promotion to knight
    })
    @DisplayName("encode -> decode returns every field unchanged")
    void roundTrip(int from, int to, int piece, int capture,
                   int isCapture, int isPromotion, int isCastling, int isEnPassant, int promo) {
        int m = Move.encode(from, to, piece, capture, isCapture, isPromotion, isCastling, isEnPassant, promo);

        assertAll(
                () -> assertEquals(from, Move.getFrom(m), "from"),
                () -> assertEquals(to, Move.getTo(m), "to"),
                () -> assertEquals(piece, Move.getPiece(m), "piece"),
                () -> assertEquals(capture, Move.getCapture(m), "capture"),
                () -> assertEquals(isCapture == 1, Move.isCapture(m), "isCapture"),
                () -> assertEquals(isPromotion == 1, Move.isPromotion(m), "isPromotion"),
                () -> assertEquals(isCastling == 1, Move.isCastling(m), "isCastling"),
                () -> assertEquals(isEnPassant == 1, Move.isEnPassant(m), "isEnPassant"),
                () -> assertEquals(promo, Move.getPromotion(m), "promotion")
        );
    }

    @Test
    @DisplayName("each flag is isolated: setting one flag does not set the others")
    void flagsAreIndependent() {
        int capture = Move.encode(0, 0, 0, 0, 1, 0, 0, 0, 0);
        int promo = Move.encode(0, 0, 0, 0, 0, 1, 0, 0, 0);
        int castle = Move.encode(0, 0, 0, 0, 0, 0, 1, 0, 0);
        int ep = Move.encode(0, 0, 0, 0, 0, 0, 0, 1, 0);

        assertAll(
                () -> assertTrue(Move.isCapture(capture) && !Move.isPromotion(capture) && !Move.isCastling(capture) && !Move.isEnPassant(capture)),
                () -> assertTrue(!Move.isCapture(promo) && Move.isPromotion(promo) && !Move.isCastling(promo) && !Move.isEnPassant(promo)),
                () -> assertTrue(!Move.isCapture(castle) && !Move.isPromotion(castle) && Move.isCastling(castle) && !Move.isEnPassant(castle)),
                () -> assertTrue(!Move.isCapture(ep) && !Move.isPromotion(ep) && !Move.isCastling(ep) && Move.isEnPassant(ep))
        );
    }

    @Test
    @DisplayName("out-of-range values are masked and do not leak into neighbouring fields")
    void outOfRangeValuesAreMasked() {
        int m = Move.encode(64, 64, 16, 16, 2, 2, 2, 2, 16); // each value is one past its field width
        assertAll(
                () -> assertEquals(0, Move.getFrom(m)),
                () -> assertEquals(0, Move.getTo(m)),
                () -> assertEquals(0, Move.getPiece(m)),
                () -> assertEquals(0, Move.getCapture(m)),
                () -> assertFalse(Move.isCapture(m)),
                () -> assertFalse(Move.isPromotion(m)),
                () -> assertFalse(Move.isCastling(m)),
                () -> assertFalse(Move.isEnPassant(m)),
                () -> assertEquals(0, Move.getPromotion(m))
        );
    }

    @ParameterizedTest(name = "squares {0}->{1} print as {2}")
    @CsvSource({"0, 63, h1a8", "7, 56, a1h8", "11, 27, e2e4", "59, 57, e8g8"})
    @DisplayName("square indices map to correct algebraic notation (h1 = 0, a8 = 63)")
    void algebraicNotation(int from, int to, String expected) {
        assertEquals(expected, Perft.printMoveFromTo(Move.encode(from, to, 0, 0, 0, 0, 0, 0, 0)));
    }
}
