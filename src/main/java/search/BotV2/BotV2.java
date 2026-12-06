package Search.BotV2;

import Board.BitBoard;
import MoveGenerator.MoveGenerator;
import MoveGenerator.PrecomputeMasks;
import Move.MoveList;

public class BotV2 {
    private static final int MATE = 1_000_000;

    // MSE1: one best-move slot per thread, so searches running at the same time (e.g. two game screens)
    // cannot overwrite each other's move. Callers search and then call getBestMove() on the same thread.
    private static final ThreadLocal<int[]> bestMove = ThreadLocal.withInitial(() -> new int[1]);

    public static int getBestMove() {
        return bestMove.get()[0];
    }

    public static int bestMove(BitBoard board, int depth, int initialDepth){

        if(depth == 0){
            return Evaluation.evaluate(board);
        }

        boolean isMaximizing = board.isWhiteTurn;
        int bestScore = isMaximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        MoveList moves = MoveGenerator.generateMoves(board, board.isWhiteTurn);

        // D5: no legal moves is checkmate only when in check, otherwise stalemate (a draw).
        // Mate scores are symmetric (+-MATE, unlike Integer.MIN/MAX) and a faster mate (more depth left) scores higher.
        if (moves.getSize() == 0) {
            long king = board.isWhiteTurn ? board.getWhiteKingBoard() : board.getBlackKingBoard();
            if (!PrecomputeMasks.isSquareAttacked(board, Long.numberOfTrailingZeros(king), board.isWhiteTurn)) return 0;
            return isMaximizing ? -(MATE + depth) : MATE + depth;
        }

        for(int i = 0; i < moves.getSize(); i++){
            board.makeMove(moves.getMoves()[i]);

            int evaluation = BotV2.bestMove(board, depth - 1, initialDepth);


            if(isMaximizing){
                if(evaluation > bestScore){
                    bestScore = evaluation;
                    if (depth == initialDepth) bestMove.get()[0] = moves.getMoves()[i];
                }
            }else{
                if(evaluation < bestScore) {
                    bestScore = evaluation;
                    if (depth == initialDepth) bestMove.get()[0] = moves.getMoves()[i];
                }
            }

            board.undoMove(moves.getMoves()[i]);
        }

        return bestScore;
    }
}
