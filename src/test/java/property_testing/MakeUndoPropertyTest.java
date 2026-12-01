package property_testing;

import Board.BitBoard;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Assume;
import net.jqwik.api.ForAll;
import net.jqwik.api.Label;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;
import property_testing.PropertySupport.BoardState;
import property_testing.PropertySupport.Game;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static property_testing.PropertySupport.movesOf;
import static property_testing.PropertySupport.playRandomGame;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Property 1: makeMove followed by undoMove always restores the board.
 *
 * jqwik plays a random game, then checks the property in the position it reached.
 */
@Label("Property: make / undo restores the board")
class MakeUndoPropertyTest {

    @Property
    @Label("make + undo of every legal move restores pieces, side to move, castling rights and clock")
    void makeThenUndoRestoresTheBoard(@ForAll("startPositions") String fen,
                                      @ForAll("moveChoices") List<Integer> choices) {
        BitBoard board = playRandomGame(fen, choices).board();

        for (int move : movesOf(board)) {
            BoardState before = BoardState.of(board);

            board.makeMove(move);
            board.undoMove(move);

            assertEquals(before, BoardState.of(board), "make + undo changed the board");
        }
    }

    @Property
    @Label("undoing a whole random game in reverse order returns to the start position")
    void undoingAWholeGameRestoresTheStart(@ForAll("startPositions") String fen,
                                           @ForAll("moveChoices") List<Integer> choices) {
        BoardState start = BoardState.of(fromFen(fen));
        Game game = playRandomGame(fen, choices);

        List<Integer> moves = game.moves();
        for (int i = moves.size() - 1; i >= 0; i--) {
            game.board().undoMove(moves.get(i));
        }

        assertEquals(start, BoardState.of(game.board()), "undoing the game did not restore the start position");
    }

    @Property
    @Tag("known-defect")
    @Label("[D1] make + undo restores the en passant square")
    void makeThenUndoRestoresEnPassantSquare(@ForAll("startPositions") String fen,
                                             @ForAll("moveChoices") List<Integer> choices) {
        // Expected to FAIL: saveGameState() stores (enPassantSquare & 0xFF), so "no square" (-1) comes back as 255.
        BitBoard board = playRandomGame(fen, choices).board();
        List<Integer> moves = movesOf(board);
        Assume.that(!moves.isEmpty());                           // game over: nothing to check
        int move = moves.get(0);

        int before = board.getEnPassantSquare();
        board.makeMove(move);
        board.undoMove(move);

        assertEquals(before, board.getEnPassantSquare(), "en passant square after make + undo");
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
