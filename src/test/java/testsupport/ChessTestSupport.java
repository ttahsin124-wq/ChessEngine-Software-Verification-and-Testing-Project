package testsupport;

import Board.BitBoard;
import Move.Move;
import Move.MoveList;
import MoveGenerator.MoveGenerator;
import Search.FenTranslator;
import Search.Perft;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Shared helpers for the engine tests.
 *
 * Square indexing used by the engine: h1 = 0, g1 = 1, ..., a1 = 7, h2 = 8, ..., a8 = 63
 * i.e. index = (7 - file) + rank * 8, with file a = 0 and rank 1 = 0.
 */
public final class ChessTestSupport {

    public static final String START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    /** Indices of the 12 piece bitboards (6 white, 6 black) inside BitBoard.getBoard(). */
    public static final int[] PIECE_BOARDS = {0, 1, 2, 3, 4, 5, 8, 9, 10, 11, 12, 13};

    private ChessTestSupport() {}

    /** Converts algebraic notation ("e4") to the engine's square index. */
    public static int sq(String square) {
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        return (7 - file) + rank * 8;
    }

    public static BitBoard fromFen(String fen) {
        BitBoard board = new BitBoard(10);
        FenTranslator.translate(fen, board);
        return board;
    }

    public static MoveList legalMoves(BitBoard board) {
        return MoveGenerator.generateMoves(board, board.isWhiteTurn);
    }

    /** Legal moves as coordinate strings, e.g. "e2e4" or "a7a8q" for promotions. */
    public static List<String> legalMoveStrings(BitBoard board) {
        MoveList list = legalMoves(board);
        List<String> result = new ArrayList<>();
        for (int i = 0; i < list.getSize(); i++) {
            result.add(toUci(list.getMoves()[i]));
        }
        return result;
    }

    /** Legal moves that start on the given square, sorted, e.g. movesFrom(b, "e2") -> [e2e3, e2e4]. */
    public static List<String> movesFrom(BitBoard board, String square) {
        return legalMoveStrings(board).stream().filter(m -> m.startsWith(square)).sorted().toList();
    }

    /**
     * Colour-mirrors a FEN: ranks are flipped, piece colours swapped, side to move swapped.
     * A correct move generator must produce the same number of moves for both positions.
     */
    public static String mirrorFen(String fen) {
        String[] f = fen.split(" ");
        String[] ranks = f[0].split("/");
        StringBuilder board = new StringBuilder();
        for (int i = ranks.length - 1; i >= 0; i--) {
            board.append(swapCase(ranks[i]));
            if (i > 0) board.append('/');
        }
        String side = f[1].equals("w") ? "b" : "w";
        String castling = f[2].equals("-") ? "-" : sortCastling(swapCase(f[2]));
        String ep = f[3].equals("-") ? "-" : "" + f[3].charAt(0) + (f[3].charAt(1) == '3' ? '6' : '3');
        return board + " " + side + " " + castling + " " + ep + " " + f[4] + " " + (f.length > 5 ? f[5] : "1");
    }

    private static String swapCase(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray())
            sb.append(Character.isUpperCase(c) ? Character.toLowerCase(c) : Character.toUpperCase(c));
        return sb.toString();
    }

    private static String sortCastling(String c) {
        StringBuilder sb = new StringBuilder();
        for (char x : "KQkq".toCharArray()) if (c.indexOf(x) >= 0) sb.append(x);
        return sb.toString();
    }

    public static String toUci(int move) {
        String s = Perft.printMoveFromTo(move);
        if (Move.isPromotion(move)) {
            s += "nrbq".charAt((Move.getPromotion(move) % 8) - 1);
        }
        return s;
    }

    /** Finds a legal move by its coordinate string; fails the test if it isn't generated. */
    public static int findMove(BitBoard board, String uci) {
        MoveList list = legalMoves(board);
        for (int i = 0; i < list.getSize(); i++) {
            if (toUci(list.getMoves()[i]).equals(uci)) return list.getMoves()[i];
        }
        throw new AssertionError("Move " + uci + " is not generated. Legal moves: " + legalMoveStrings(board));
    }

    /** Immutable copy of everything make/undo is supposed to preserve. */
    public record Snapshot(long[] pieces, boolean whiteTurn,
                           boolean wK, boolean wQ, boolean bK, boolean bQ,
                           int enPassant, int halfMoveClock) {

        public static Snapshot of(BitBoard b) {
            long[] pieces = new long[PIECE_BOARDS.length];
            for (int i = 0; i < PIECE_BOARDS.length; i++) pieces[i] = b.getBoard()[PIECE_BOARDS[i]];
            return new Snapshot(pieces, b.isWhiteTurn,
                    b.isWhiteKingCastle(), b.isWhiteQueenCastle(), b.isBlackKingCastle(), b.isBlackQueenCastle(),
                    b.getEnPassantSquare(), b.getHalfMoveClock());
        }

        public String piecesString() { return Arrays.toString(pieces); }
    }
}
