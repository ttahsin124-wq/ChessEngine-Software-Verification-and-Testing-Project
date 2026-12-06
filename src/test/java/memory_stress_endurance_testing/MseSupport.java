package memory_stress_endurance_testing;

import Board.BitBoard;
import Move.MoveList;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import testsupport.ChessTestSupport.Snapshot;

import static testsupport.ChessTestSupport.PIECE_BOARDS;
import static testsupport.ChessTestSupport.legalMoves;

/** Shared helpers for the memory, stress and endurance tests. See MEMORY_STRESS_ENDURANCE_TESTING.md. */
final class MseSupport {

    static final long SEED = 20261207L;

    private MseSupport() {}

    /** Heap in use after asking the JVM to collect garbage (several times, so the value settles). */
    static long usedHeapAfterGc() throws InterruptedException {
        Runtime rt = Runtime.getRuntime();
        for (int i = 0; i < 4; i++) {
            System.gc();
            Thread.sleep(50);
        }
        return rt.totalMemory() - rt.freeMemory();
    }

    static String mb(long bytes) { return String.format("%.1f MB", bytes / 1_048_576.0); }

    /**
     * Board invariants that must hold after every move: exactly one king per side and no square holding two pieces.
     * Returns null when the board is consistent, otherwise a description of the problem.
     */
    static String inconsistency(BitBoard b) {
        long[] bb = b.getBoard();
        if (Long.bitCount(bb[5]) != 1 || Long.bitCount(bb[13]) != 1)
            return "kings: white " + Long.bitCount(bb[5]) + ", black " + Long.bitCount(bb[13]);
        long seen = 0;
        for (int i : PIECE_BOARDS) {
            if ((seen & bb[i]) != 0) return "two pieces on one square (board " + i + ")";
            seen |= bb[i];
        }
        return null;
    }

    /**
     * Everything make/undo must restore, as text: pieces, side to move, castling rights and half-move clock.
     * The en passant square is left out on purpose: undoMove restores it as 255 instead of -1 (known defect D1,
     * covered by BitBoardTest), and including it would make these tests fail for that already-known reason.
     */
    static String state(BitBoard b) {
        Snapshot s = Snapshot.of(b);
        return s.piecesString() + " turn=" + s.whiteTurn() + " castle=" + s.wK() + s.wQ() + s.bK() + s.bQ()
                + " clock=" + s.halfMoveClock();
    }

    /** How a game ended: the same rules the Bot-vs-Bot screen uses (no legal moves, or 50-move rule). */
    enum End { NO_MOVES, FIFTY_MOVE_RULE }

    /** A finished game: the moves played (in order) and how it ended. */
    record Game(List<Integer> moves, End end) {}

    /**
     * Plays one game of random legal moves on the given board until no legal moves are left or the
     * 50-move rule applies (halfMoveClock >= 100, as in BotVsBotController). Checks the board after every move.
     */
    static Game playRandomGame(BitBoard b, Random rnd) {
        List<Integer> played = new ArrayList<>();
        while (true) {
            if (b.getHalfMoveClock() >= 100) return new Game(played, End.FIFTY_MOVE_RULE);
            MoveList moves = legalMoves(b);
            if (moves.getSize() == 0) return new Game(played, End.NO_MOVES);
            int move = moves.getMoves()[rnd.nextInt(moves.getSize())];
            b.makeMove(move);
            played.add(move);
            String problem = inconsistency(b);
            if (problem != null) throw new AssertionError("after " + played.size() + " plies: " + problem);
        }
    }
}
