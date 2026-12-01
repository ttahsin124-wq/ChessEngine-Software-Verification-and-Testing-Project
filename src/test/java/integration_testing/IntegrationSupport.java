package integration_testing;

import Board.BitBoard;
import Move.MoveList;
import MoveGenerator.MoveGenerator;
import MoveGenerator.PrecomputeMasks;
import Search.BotV2.BotV2;

import java.util.ArrayList;
import java.util.List;

import static testsupport.ChessTestSupport.toUci;

/**
 * Helpers shared by the integration tests (Bot + MoveGenerator + BitBoard working together).
 *
 * The "oracle" for legality is the MoveGenerator: a bot move is legal if it is one of the
 * moves the generator produces for the side to move.
 */
final class IntegrationSupport {

    /** Search depth used for BotV2 in the tests (depth 2 = bot move + opponent reply). */
    static final int BOT_DEPTH = 2;

    enum Outcome { ONGOING, CHECKMATE, STALEMATE }

    private IntegrationSupport() {}

    /** All legal moves for the side to move, as raw encoded ints. */
    static List<Integer> legalMoveInts(BitBoard board) {
        MoveList list = MoveGenerator.generateMoves(board, board.isWhiteTurn);
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < list.getSize(); i++) result.add(list.getMoves()[i]);
        return result;
    }

    /** Is the king of the side to move currently attacked? */
    static boolean sideToMoveInCheck(BitBoard board) {
        long king = board.isWhiteTurn ? board.getWhiteKingBoard() : board.getBlackKingBoard();
        return PrecomputeMasks.isSquareAttacked(board, Long.numberOfTrailingZeros(king), board.isWhiteTurn);
    }

    /** Game state for the side to move: checkmate, stalemate or still going. */
    static Outcome outcome(BitBoard board) {
        if (!legalMoveInts(board).isEmpty()) return Outcome.ONGOING;
        return sideToMoveInCheck(board) ? Outcome.CHECKMATE : Outcome.STALEMATE;
    }

    /** Runs a BotV2 search exactly the way the GUI controllers do, and returns the chosen move. */
    static int botV2Move(BitBoard board, int depth) {
        BotV2.bestMove(board, depth, depth);
        return BotV2.getBestMove();
    }

    static String describe(int move) {
        return move <= 0 ? String.valueOf(move) : toUci(move);
    }
}
