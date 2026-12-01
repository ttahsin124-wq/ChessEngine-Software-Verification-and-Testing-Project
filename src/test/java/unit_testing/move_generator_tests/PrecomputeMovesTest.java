package unit_testing.move_generator_tests;

import MoveGenerator.PrecomputeMoves;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.sq;

/**
 * Unit tests for the precomputed lookup tables.
 *
 * Technique:
 *  - Reference-implementation oracle: each table is compared, for all 64 squares, against a
 *    deliberately simple (file, rank) loop implementation written independently in this test.
 *  - Boundary value analysis: corners, edges and centre squares checked with hand-counted values.
 */
@DisplayName("PrecomputeMoves (lookup tables)")
class PrecomputeMovesTest {

    // ---- independent reference implementation (slow but obviously correct) ----

    private static int file(int i) { return 7 - (i % 8); }   // a = 0 ... h = 7
    private static int rank(int i) { return i / 8; }          // 1 = 0 ... 8 = 7
    private static boolean onBoard(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }
    private static long bit(int f, int r) { return 1L << ((7 - f) + r * 8); }

    private static long stepAttacks(int i, int[][] deltas) {
        long result = 0;
        for (int[] d : deltas) {
            int f = file(i) + d[0], r = rank(i) + d[1];
            if (onBoard(f, r)) result |= bit(f, r);
        }
        return result;
    }

    /** All squares along one direction until the board edge (empty board). */
    private static long slide(int i, int df, int dr) {
        long result = 0;
        int f = file(i) + df, r = rank(i) + dr;
        while (onBoard(f, r)) { result |= bit(f, r); f += df; r += dr; }
        return result;
    }

    private static final int[][] KNIGHT = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    private static final int[][] KING = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    // ---- full-table comparisons (64 squares each) ----

    @Test
    @DisplayName("knight table matches reference on all 64 squares")
    void knightTable() {
        for (int i = 0; i < 64; i++)
            assertEquals(stepAttacks(i, KNIGHT), PrecomputeMoves.knightMoves[i], "knight on square " + i);
    }

    @Test
    @DisplayName("king table matches reference on all 64 squares")
    void kingTable() {
        for (int i = 0; i < 64; i++)
            assertEquals(stepAttacks(i, KING), PrecomputeMoves.kingMoves[i], "king on square " + i);
    }

    @Test
    @DisplayName("rook table = all orthogonal squares to the edge, on all 64 squares")
    void rookTable() {
        for (int i = 0; i < 64; i++) {
            long expected = slide(i, 1, 0) | slide(i, -1, 0) | slide(i, 0, 1) | slide(i, 0, -1);
            assertEquals(expected, PrecomputeMoves.rookMoves[i], "rook on square " + i);
        }
    }

    @Test
    @DisplayName("bishop table = all diagonal squares to the edge, on all 64 squares")
    void bishopTable() {
        for (int i = 0; i < 64; i++) {
            long expected = slide(i, 1, 1) | slide(i, -1, 1) | slide(i, 1, -1) | slide(i, -1, -1);
            assertEquals(expected, PrecomputeMoves.bishopMoves[i], "bishop on square " + i);
        }
    }

    @Test
    @DisplayName("queen table = rook | bishop on all 64 squares")
    void queenTable() {
        for (int i = 0; i < 64; i++)
            assertEquals(PrecomputeMoves.rookMoves[i] | PrecomputeMoves.bishopMoves[i], PrecomputeMoves.queenMoves[i]);
    }

    @Test
    @DisplayName("the 8 single-direction tables match reference (0=W 1=N 2=E 3=S 4=NW 5=NE 6=SE 7=SW)")
    void directionTables() {
        int[][] dirs = {{-1, 0}, {0, 1}, {1, 0}, {0, -1}, {-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        for (int d = 0; d < 8; d++)
            for (int i = 0; i < 64; i++)
                assertEquals(slide(i, dirs[d][0], dirs[d][1]), PrecomputeMoves.precomputedDirections[d][i],
                        "direction " + d + " from square " + i);
    }

    @Test
    @DisplayName("white pawn pushes: 1 or 2 from rank 2, 1 from ranks 3-7")
    void whitePawnPushes() {
        for (int i = 8; i < 56; i++) {
            long expected = bit(file(i), rank(i) + 1);
            if (rank(i) == 1) expected |= bit(file(i), 3);
            assertEquals(expected, PrecomputeMoves.pawnMoves[0][i], "white pawn on square " + i);
        }
    }

    @Test
    @DisplayName("black pawn pushes: 1 or 2 from rank 7, 1 from ranks 6-2")
    void blackPawnPushes() {
        for (int i = 8; i < 56; i++) {
            long expected = bit(file(i), rank(i) - 1);
            if (rank(i) == 6) expected |= bit(file(i), 4);
            assertEquals(expected, PrecomputeMoves.pawnMoves[2][i], "black pawn on square " + i);
        }
    }

    @Test
    @DisplayName("white pawn captures: diagonally forward, never wrapping around the a/h files (ranks 1-7)")
    void whitePawnCaptures() {
        for (int i = 0; i < 56; i++)
            assertEquals(stepAttacks(i, new int[][]{{-1, 1}, {1, 1}}), PrecomputeMoves.pawnMoves[1][i], "square " + i);
    }

    @Test
    @DisplayName("black pawn captures: diagonally forward, never wrapping around the a/h files (ranks 2-8)")
    void blackPawnCaptures() {
        for (int i = 8; i < 64; i++)
            assertEquals(stepAttacks(i, new int[][]{{-1, -1}, {1, -1}}), PrecomputeMoves.pawnMoves[3][i], "square " + i);
    }

    // ---- boundary values with hand-counted results (readable examples for the report) ----

    @ParameterizedTest(name = "knight on {0} has {1} moves")
    @CsvSource({"a1, 2", "h8, 2", "b1, 3", "a4, 4", "b2, 4", "d4, 8", "e5, 8"})
    void knightMoveCounts(String square, int count) {
        assertEquals(count, Long.bitCount(PrecomputeMoves.knightMoves[sq(square)]));
    }

    @ParameterizedTest(name = "king on {0} has {1} moves")
    @CsvSource({"a1, 3", "h1, 3", "a8, 3", "h8, 3", "e1, 5", "a5, 5", "e4, 8"})
    void kingMoveCounts(String square, int count) {
        assertEquals(count, Long.bitCount(PrecomputeMoves.kingMoves[sq(square)]));
    }

    @ParameterizedTest(name = "on {0}: rook {1}, bishop {2}, queen {3}")
    @CsvSource({"a1, 14, 7, 21", "h8, 14, 7, 21", "d4, 14, 13, 27", "e1, 14, 7, 21", "b2, 14, 9, 23"})
    void slidingMoveCounts(String square, int rook, int bishop, int queen) {
        int i = sq(square);
        assertAll(
                () -> assertEquals(rook, Long.bitCount(PrecomputeMoves.rookMoves[i]), "rook"),
                () -> assertEquals(bishop, Long.bitCount(PrecomputeMoves.bishopMoves[i]), "bishop"),
                () -> assertEquals(queen, Long.bitCount(PrecomputeMoves.queenMoves[i]), "queen")
        );
    }

    @Test
    @DisplayName("a piece never attacks its own square")
    void neverAttacksOwnSquare() {
        for (int i = 0; i < 64; i++) {
            long self = 1L << i;
            assertEquals(0, (PrecomputeMoves.knightMoves[i] | PrecomputeMoves.kingMoves[i] | PrecomputeMoves.queenMoves[i]) & self,
                    "square " + i);
        }
    }

    @Test
    @DisplayName("tables are symmetric: if A attacks B then B attacks A (knight, king, rook, bishop)")
    void attackSymmetry() {
        for (int a = 0; a < 64; a++)
            for (int b = 0; b < 64; b++) {
                long ba = 1L << a, bb = 1L << b;
                assertEquals((PrecomputeMoves.knightMoves[a] & bb) != 0, (PrecomputeMoves.knightMoves[b] & ba) != 0);
                assertEquals((PrecomputeMoves.kingMoves[a] & bb) != 0, (PrecomputeMoves.kingMoves[b] & ba) != 0);
                assertEquals((PrecomputeMoves.rookMoves[a] & bb) != 0, (PrecomputeMoves.rookMoves[b] & ba) != 0);
                assertEquals((PrecomputeMoves.bishopMoves[a] & bb) != 0, (PrecomputeMoves.bishopMoves[b] & ba) != 0);
            }
    }

    @Test
    @DisplayName("rayMovement[a][b] (minus a) = exactly the squares strictly between aligned squares a and b")
    void rayBetween() {
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
        for (int a = 0; a < 64; a++) {
            for (int[] d : dirs) {
                long between = 0;
                int f = file(a) + d[0], r = rank(a) + d[1];
                while (onBoard(f, r)) {
                    int b = (7 - f) + r * 8;
                    assertEquals(between, PrecomputeMoves.rayMovement[a][b] & ~(1L << a),
                            "between squares " + a + " and " + b);
                    between |= 1L << b;
                    f += d[0]; r += d[1];
                }
            }
        }
    }
}
