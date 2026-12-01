package property_testing;

import Board.BitBoard;
import Move.MoveList;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static testsupport.ChessTestSupport.PIECE_BOARDS;
import static testsupport.ChessTestSupport.fromFen;
import static testsupport.ChessTestSupport.legalMoves;

/**
 * Shared helpers for the property-based tests.
 *
 * How a random game is built:
 *   jqwik generates a list of numbers ("choices"). At every ply the game plays
 *   legalMoves[choice % numberOfLegalMoves]. When a property fails, jqwik shrinks
 *   the list (fewer and smaller numbers), so the report shows the SHORTEST game
 *   that still breaks the property.
 */
final class PropertySupport {

    /** Bitboard indices inside BitBoard.getBoard(). */
    static final int WHITE_KING = 5;
    static final int BLACK_KING = 13;

    private PropertySupport() {}

    // ------------------------------------------------------------------ generators

    /** Start positions that cover castling, en passant, promotions and pins (chessprogramming.org perft suite). */
    static Arbitrary<String> startPositions() {
        return Arbitraries.of(
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",               // standard start
                "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",   // Kiwipete
                "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1",                              // Position 3
                "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1",       // Position 4
                "rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8");             // Position 5
    }

    /** Up to 40 move choices: a random game of 0 to 40 plies. */
    static Arbitrary<List<Integer>> moveChoices() {
        return Arbitraries.integers().between(0, 255).list().ofMaxSize(40);
    }

    // ------------------------------------------------------------------ playing games

    /**
     * Plays a random game from {@code fen}, calling {@code checkPosition} on the start
     * position and after every ply. Stops early when the side to move has no legal moves.
     *
     * @return the board in the final position and the moves that were played
     */
    static Game playRandomGame(String fen, List<Integer> choices, Consumer<BitBoard> checkPosition) {
        BitBoard board = fromFen(fen);
        List<Integer> played = new ArrayList<>();
        checkPosition.accept(board);

        for (int choice : choices) {
            MoveList moves = legalMoves(board);
            if (moves.getSize() == 0) break;                    // checkmate or stalemate

            int move = moves.getMoves()[choice % moves.getSize()];
            board.makeMove(move);
            played.add(move);
            checkPosition.accept(board);
        }
        return new Game(board, played);
    }

    static Game playRandomGame(String fen, List<Integer> choices) {
        return playRandomGame(fen, choices, board -> {});
    }

    record Game(BitBoard board, List<Integer> moves) {}

    /** All legal moves of the side to move, as a plain list. */
    static List<Integer> movesOf(BitBoard board) {
        MoveList list = legalMoves(board);
        List<Integer> moves = new ArrayList<>();
        for (int i = 0; i < list.getSize(); i++) moves.add(list.getMoves()[i]);
        return moves;
    }

    // ------------------------------------------------------------------ board state

    /**
     * Everything makeMove/undoMove must restore, except the en passant square
     * (that one has its own property because of defect D1).
     * A record, so two states can be compared with assertEquals.
     */
    record BoardState(List<Long> pieces, boolean whiteToMove,
                      boolean whiteKingSide, boolean whiteQueenSide,
                      boolean blackKingSide, boolean blackQueenSide,
                      int halfMoveClock) {

        static BoardState of(BitBoard b) {
            List<Long> pieces = new ArrayList<>();
            for (int index : PIECE_BOARDS) pieces.add(b.getBoard()[index]);
            return new BoardState(pieces, b.isWhiteTurn,
                    b.isWhiteKingCastle(), b.isWhiteQueenCastle(),
                    b.isBlackKingCastle(), b.isBlackQueenCastle(),
                    b.getHalfMoveClock());
        }
    }

    // ------------------------------------------------------------------ independent check detection

    /**
     * Is the king of the given colour attacked? Written from scratch (no engine code),
     * so it is an independent oracle for the move generator.
     */
    static boolean isKingAttacked(BitBoard board, boolean whiteKing) {
        long king = board.getBoard()[whiteKing ? WHITE_KING : BLACK_KING];
        int square = Long.numberOfTrailingZeros(king);
        return isAttackedBy(board, square, !whiteKing);
    }

    /** Is {@code square} attacked by any piece of the given colour? */
    static boolean isAttackedBy(BitBoard board, int square, boolean byWhite) {
        int file = fileOf(square);
        int rank = rankOf(square);
        int offset = byWhite ? 0 : 8;                        // white boards 0-5, black boards 8-13
        long pawns = board.getBoard()[offset], knights = board.getBoard()[offset + 1],
             rooks = board.getBoard()[offset + 2], bishops = board.getBoard()[offset + 3],
             queens = board.getBoard()[offset + 4], king = board.getBoard()[offset + 5];

        // pawns attack one rank forward, diagonally: look one rank "behind" the square
        int pawnRank = byWhite ? rank - 1 : rank + 1;
        if (has(pawns, file - 1, pawnRank) || has(pawns, file + 1, pawnRank)) return true;

        int[][] knightJumps = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
        for (int[] j : knightJumps) if (has(knights, file + j[0], rank + j[1])) return true;

        int[][] kingSteps = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};
        for (int[] s : kingSteps) if (has(king, file + s[0], rank + s[1])) return true;

        long occupied = board.getWhitePieces() | board.getBlackPieces();
        int[][] straight = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        int[][] diagonal = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] d : straight) if ((firstPieceOnRay(occupied, file, rank, d) & (rooks | queens)) != 0) return true;
        for (int[] d : diagonal) if ((firstPieceOnRay(occupied, file, rank, d) & (bishops | queens)) != 0) return true;

        return false;
    }

    /** Walks from (file, rank) in direction d and returns the first occupied square as a bitboard (0 if none). */
    private static long firstPieceOnRay(long occupied, int file, int rank, int[] d) {
        for (int f = file + d[0], r = rank + d[1]; onBoard(f, r); f += d[0], r += d[1]) {
            long bit = bit(f, r);
            if ((occupied & bit) != 0) return bit;
        }
        return 0;
    }

    // Engine square index: h1 = 0, g1 = 1, ..., a1 = 7, h2 = 8, ..., a8 = 63  (file a = 0, rank 1 = 0)
    private static int fileOf(int square)          { return 7 - square % 8; }
    private static int rankOf(int square)          { return square / 8; }
    private static boolean onBoard(int f, int r)   { return f >= 0 && f < 8 && r >= 0 && r < 8; }
    private static long bit(int f, int r)          { return 1L << ((7 - f) + r * 8); }
    private static boolean has(long pieces, int f, int r) { return onBoard(f, r) && (pieces & bit(f, r)) != 0; }
}
