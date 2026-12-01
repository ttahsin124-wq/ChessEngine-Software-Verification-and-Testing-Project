package property_testing;

import Board.BitBoard;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static property_testing.PropertySupport.isKingAttacked;
import static property_testing.PropertySupport.movesOf;
import static property_testing.PropertySupport.playRandomGame;
import static testsupport.ChessTestSupport.toUci;

/**
 * Property 4: every move the generator returns is legal,
 * i.e. after playing it the mover's own king is NOT in check.
 *
 * Check detection uses PropertySupport.isKingAttacked, which is written independently
 * of the engine, so the engine is not used to judge itself.
 */
@Label("Property: all generated moves are legal")
class LegalMovePropertyTest {

    @Property
    @Label("no generated move leaves the mover's own king in check")
    void allGeneratedMovesAreLegal(@ForAll("startPositions") String fen,
                                   @ForAll("moveChoices") List<Integer> choices) {
        playRandomGame(fen, choices, LegalMovePropertyTest::assertEveryMoveIsLegal);
    }

    private static void assertEveryMoveIsLegal(BitBoard board) {
        boolean whiteMoves = board.isWhiteTurn;
        int enPassantSquare = board.getEnPassantSquare();

        for (int move : movesOf(board)) {
            board.makeMove(move);
            boolean leftKingInCheck = isKingAttacked(board, whiteMoves);
            board.undoMove(move);
            board.setEnPassantSquare(enPassantSquare);   // work around defect D1 so it cannot affect this property

            assertFalse(leftKingInCheck, "illegal move generated: " + toUci(move) + " leaves own king in check");
        }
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
