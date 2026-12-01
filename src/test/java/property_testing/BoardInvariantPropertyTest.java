package property_testing;

import Board.BitBoard;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static property_testing.PropertySupport.BLACK_KING;
import static property_testing.PropertySupport.WHITE_KING;
import static property_testing.PropertySupport.playRandomGame;
import static testsupport.ChessTestSupport.PIECE_BOARDS;

/**
 * Properties 2 and 3: in every position of every random game
 *   - no two pieces stand on the same square, and
 *   - each side has exactly one king.
 */
@Label("Property: board invariants hold in every position")
class BoardInvariantPropertyTest {

    @Property
    @Label("no two pieces ever occupy the same square")
    void noOverlappingPieces(@ForAll("startPositions") String fen,
                             @ForAll("moveChoices") List<Integer> choices) {
        playRandomGame(fen, choices, BoardInvariantPropertyTest::assertNoOverlap);
    }

    @Property
    @Label("each side always has exactly one king")
    void exactlyOneKingEach(@ForAll("startPositions") String fen,
                            @ForAll("moveChoices") List<Integer> choices) {
        playRandomGame(fen, choices, BoardInvariantPropertyTest::assertOneKingEach);
    }

    /** The 12 piece bitboards must be disjoint: a square set in one board is set in no other. */
    private static void assertNoOverlap(BitBoard board) {
        long seen = 0;
        for (int index : PIECE_BOARDS) {
            long pieces = board.getBoard()[index];
            assertEquals(0L, seen & pieces, "bitboard " + index + " overlaps another piece");
            seen |= pieces;
        }
    }

    private static void assertOneKingEach(BitBoard board) {
        assertEquals(1, Long.bitCount(board.getBoard()[WHITE_KING]), "number of white kings");
        assertEquals(1, Long.bitCount(board.getBoard()[BLACK_KING]), "number of black kings");
    }

    @Provide
    Arbitrary<String> startPositions() {
        return PropertySupport.startPositions();
    }

    @Provide
    Arbitrary<List<Integer>> moveChoices() {
        return PropertySupport.moveChoices();
    }
}
