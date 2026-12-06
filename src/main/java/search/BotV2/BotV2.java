package Search.BotV2;

import Board.BitBoard;
import MoveGenerator.MoveGenerator;
import MoveGenerator.PrecomputeMasks;
import Move.MoveList;
import lombok.Getter;

public class BotV2 {
    private static final int MATE = 1_000_000;

    @Getter
    private static int bestMove = 0;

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
                    if (depth == initialDepth) bestMove = moves.getMoves()[i];
                }
            }else{
                if(evaluation < bestScore) {
                    bestScore = evaluation;
                    if (depth == initialDepth) bestMove = moves.getMoves()[i];
                }
            }

            board.undoMove(moves.getMoves()[i]);
        }

        return bestScore;
    }
}
