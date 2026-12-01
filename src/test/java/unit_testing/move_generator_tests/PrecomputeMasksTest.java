package unit_testing.move_generator_tests;

import MoveGenerator.PrecomputeMasks;

import Board.BitBoard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Unit tests for check detection, pin detection and square-attack detection.
 * Technique: equivalence partitioning by attacker type (pawn, knight, rook, bishop, queen),
 * plus decision coverage of "blocked / not blocked" and "one / two checkers".
 */
@DisplayName("PrecomputeMasks (check, pin and attack detection)")
class PrecomputeMasksTest {

    private static long squares(String... names) {
        long mask = 0;
        for (String n : names) mask |= 1L << sq(n);
        return mask;
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("calculateCheckMask")
    class CheckMask {

        @Test
        @DisplayName("not in check -> returns true and the mask allows every square")
        void notInCheck() {
            BitBoard b = new BitBoard(10);
            assertTrue(PrecomputeMasks.calculateCheckMask(b, true));
            assertEquals(-1L, PrecomputeMasks.checkMask[0]);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "knight check: only capture the knight     | 4k3/8/8/8/8/5n2/8/4K3 w - - 0 1 | f3",
                "pawn check: only capture the pawn         | 4k3/8/8/8/8/8/3p4/4K3 w - - 0 1 | d2",
                "rook check: block on b1-d1 or capture a1  | 4k3/8/8/8/8/8/8/r3K3 w - - 0 1  | a1 b1 c1 d1",
                "bishop check: block or capture            | 4k3/8/8/b7/8/8/8/4K3 w - - 0 1  | a5 b4 c3 d2",
                "queen check (diagonal)                    | 4k3/8/8/8/8/2q5/8/4K3 w - - 0 1 | c3 d2",
                "black king in check from a rook on e1     | 4k3/8/8/8/8/8/8/4R1K1 b - - 0 1 | e1 e2 e3 e4 e5 e6 e7",
        })
        @DisplayName("single check -> mask = checker square + squares in between")
        void singleCheck(String name, String fen, String expected) {
            BitBoard b = fromFen(fen);
            assertTrue(PrecomputeMasks.calculateCheckMask(b, b.isWhiteTurn), "single check returns true");
            assertEquals(squares(expected.split(" ")), PrecomputeMasks.checkMask[0]);
        }

        @Test
        @DisplayName("slider behind a blocking piece is not a check")
        void blockedSlider() {
            BitBoard b = fromFen("4k3/8/8/8/8/8/8/r1N1K3 w - - 0 1");
            assertTrue(PrecomputeMasks.calculateCheckMask(b, true));
            assertEquals(-1L, PrecomputeMasks.checkMask[0]);
        }

        @Test
        @DisplayName("double check (rook + knight) -> returns false: only the king may move")
        void doubleCheck() {
            BitBoard b = fromFen("4k3/8/8/8/8/5n2/8/r3K3 w - - 0 1");
            assertFalse(PrecomputeMasks.calculateCheckMask(b, true));
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("calculatePinnedMask")
    class PinnedMask {

        @Test
        @DisplayName("piece between king and enemy rook is pinned; it may move only along the pin line")
        void orthogonalPin() {
            BitBoard b = fromFen("4k3/8/8/8/8/8/8/r2NK3 w - - 0 1");
            PrecomputeMasks.calculatePinnedMask(b, true);
            assertEquals(squares("d1"), PrecomputeMasks.pinnedMaskBoard[0], "pinned pieces");
            assertEquals(squares("a1", "b1", "c1", "d1"), PrecomputeMasks.pinnedPieces[sq("d1")], "allowed squares");
        }

        @Test
        @DisplayName("piece between king and enemy bishop is pinned along the diagonal")
        void diagonalPin() {
            BitBoard b = fromFen("4k3/8/8/b7/8/2N5/8/4K3 w - - 0 1");
            PrecomputeMasks.calculatePinnedMask(b, true);
            assertEquals(squares("c3"), PrecomputeMasks.pinnedMaskBoard[0]);
            assertEquals(squares("a5", "b4", "c3", "d2"), PrecomputeMasks.pinnedPieces[sq("c3")]);
        }

        @Test
        @DisplayName("black pieces can be pinned too")
        void blackPin() {
            BitBoard b = fromFen("4k3/4n3/8/8/8/8/8/4R1K1 b - - 0 1");
            PrecomputeMasks.calculatePinnedMask(b, false);
            assertEquals(squares("e7"), PrecomputeMasks.pinnedMaskBoard[0]);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "two own pieces in between            | 4k3/8/8/8/8/8/8/rN1NK3 w - - 0 1",
                "own and enemy piece in between       | 4k3/8/8/8/8/8/8/rn1NK3 w - - 0 1",
                "enemy rook not on a line with king   | 4k3/8/8/8/8/8/1r6/3NK3 w - - 0 1",
                "enemy knight cannot pin              | 4k3/8/8/8/8/8/8/n2NK3 w - - 0 1",
                "rook cannot pin along a diagonal     | 4k3/8/8/r7/8/2N5/8/4K3 w - - 0 1",
        })
        @DisplayName("no pin")
        void noPin(String name, String fen) {
            PrecomputeMasks.calculatePinnedMask(fromFen(fen), true);
            assertEquals(0L, PrecomputeMasks.pinnedMaskBoard[0]);
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("isSquareAttacked (from white's point of view)")
    class SquareAttacked {

        @ParameterizedTest(name = "{0}: {2} attacked = {3}")
        @CsvSource(delimiter = '|', value = {
                "pawn attacks diagonally         | 4k3/8/8/8/8/3p4/8/4K3 w - - 0 1 | e2 | true",
                "pawn does not attack forward    | 4k3/8/8/8/8/3p4/8/4K3 w - - 0 1 | d2 | false",
                "knight attack                   | 4k3/8/8/8/8/5n2/8/4K3 w - - 0 1 | g1 | true",
                "knight non-attack               | 4k3/8/8/8/8/5n2/8/4K3 w - - 0 1 | f2 | false",
                "enemy king attacks neighbours   | 8/8/8/4k3/8/4K3/8/8 w - - 0 1   | e4 | true",
                "rook attack on open file        | 4k3/8/8/8/8/8/r7/4K3 w - - 0 1  | f2 | true",
                "rook blocked by a piece         | 4k3/8/8/8/8/8/r1N5/4K3 w - - 0 1 | d2 | false",
                "square in front of blocker      | 4k3/8/8/8/8/8/r1N5/4K3 w - - 0 1 | b2 | true",
                "bishop attack                   | 4k3/8/8/8/8/2b5/8/4K3 w - - 0 1 | a1 | true",
                "queen attack                    | 4k3/8/8/8/8/8/8/q3K3 w - - 0 1  | c1 | true",
                "x-ray through own king          | 4k3/8/8/8/8/8/8/r2K4 w - - 0 1  | e1 | true",
                "own pieces do not attack        | 4k3/8/8/8/8/8/8/R3K3 w - - 0 1  | b1 | false",
        })
        void attacked(String name, String fen, String square, boolean expected) {
            assertEquals(expected, PrecomputeMasks.isSquareAttacked(fromFen(fen), sq(square), true));
        }
    }
}
