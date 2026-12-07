package differential_testing;

import Board.BitBoard;
import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.move.Move;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static testsupport.ChessTestSupport.*;

/**
 * Differential testing: the same position is given to our engine and to an independent reference engine
 * (chesslib, a widely used open-source Java chess library). Both must produce exactly the same set of
 * legal moves. Any difference is a bug in one of the two engines. See DIFFERENTIAL_TESTING.md.
 */
@Tag("differential")
@DisplayName("Differential: our move generator vs. chesslib")
class MoveGenDifferentialTest {

    /** Stop collecting after this many different positions; one is enough to fail, a few help diagnosis. */
    private static final int MAX_REPORTED = 10;

    // ------------------------------------------------------------------ comparison

    private static Map<String, Move> referenceMoves(Board ref) {
        Map<String, Move> moves = new TreeMap<>();
        for (Move m : ref.legalMoves()) moves.put(m.toString().toLowerCase(), m);
        return moves;
    }

    /** Records a mismatch for this position, if any. Returns the moves both engines agree on. */
    private static Map<String, Move> compare(BitBoard ours, Board ref, Map<String, String> mismatches) {
        Map<String, Move> theirs = referenceMoves(ref);
        Set<String> mine = new TreeSet<>(legalMoveStrings(ours));

        if (!mine.equals(theirs.keySet()) && mismatches.size() < MAX_REPORTED) {
            Set<String> extra = new TreeSet<>(mine);
            extra.removeAll(theirs.keySet());
            Set<String> missing = new TreeSet<>(theirs.keySet());
            missing.removeAll(mine);
            mismatches.putIfAbsent(ref.getFen(), "extra (illegal) " + extra + ", missing (legal) " + missing);
        }
        theirs.keySet().retainAll(mine);
        return theirs;
    }

    private static Board reference(String fen) {
        Board ref = new Board();
        ref.loadFromFen(fen);
        return ref;
    }

    private static String report(Map<String, String> mismatches) {
        StringBuilder sb = new StringBuilder("engines disagree in " + mismatches.size() + " position(s):");
        mismatches.forEach((fen, diff) -> sb.append("\n  ").append(fen).append("  ->  ").append(diff));
        return sb.toString();
    }

    // ------------------------------------------------------------------ 1. every node of a search tree

    /** Walks the whole game tree to the given depth and compares the move lists at every node. */
    private static long walk(BitBoard ours, Board ref, int depth, Map<String, String> mismatches) {
        Map<String, Move> common = compare(ours, ref, mismatches);
        if (depth == 0) return 1;
        long nodes = 1;
        for (Map.Entry<String, Move> e : common.entrySet()) {
            int move = findMove(ours, e.getKey());
            ours.makeMove(move);
            ref.doMove(e.getValue());
            nodes += walk(ours, ref, depth - 1, mismatches);
            ref.undoMove();
            ours.undoMove(move);
        }
        return nodes;
    }

    @ParameterizedTest(name = "{0} to depth {2}")
    @CsvSource(delimiter = '|', value = {
            "Start position | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1                | 4",
            "Kiwipete       | r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1    | 3",
            "Position 3     | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                               | 3",
            "Position 4     | r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1        | 3",
            "Position 5     | rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8               | 3",
            "Position 6     | r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10 | 3",
    })
    @DisplayName("same legal moves at every node of the search tree")
    void sameMovesInWholeTree(String name, String fen, int depth) {
        Map<String, String> mismatches = new LinkedHashMap<>();
        long nodes = walk(fromFen(fen.trim()), reference(fen.trim()), depth, mismatches);
        System.out.println("[differential] " + name.trim() + ": " + nodes + " positions compared");
        assertTrue(mismatches.isEmpty(), report(mismatches));
    }

    // ------------------------------------------------------------------ 2. disagreements = known defects

    /**
     * These tests are expected to FAIL until the engine is fixed: the reference engine shows that ours is wrong.
     * D2  = en passant capture of the pawn that gives check is missing (already known, see UNIT_AND_PERFT_TESTING.md).
     * D12 = new, found by this differential test: a pawn "pinned" through an enemy pawn may never move to h5,
     *       because the mask in PrecomputeMasks.calculatePinnedMask starts as 0xFFFFFFFEFFFFFFFFL (bit 32 = h5) instead of -1L.
     */
    @Nested
    @Tag("known-defect")
    @DisplayName("disagreements found (known defects)")
    class KnownDefects {

        @Test
        @DisplayName("[D2] Position 3 to depth 4: en passant capture of the checking pawn is missing")
        void position3Depth4() {
            sameMovesInWholeTree("Position 3", "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1", 4);
        }

        @ParameterizedTest(name = "{1}")
        @CsvSource(delimiter = '|', value = {
                "7k/7p/8/8/7P/8/8/7Q b - - 0 1        | black pawn h7 may not play h7h5",
                "6rk/8/8/6pp/6P1/8/8/6K1 w - - 0 1    | white pawn g4 may not capture g4h5",
        })
        @DisplayName("[D12] minimal reproduction: a legal move to h5 is missing")
        void moveToH5Missing(String fen, String description) {
            Map<String, String> mismatches = new LinkedHashMap<>();
            compare(fromFen(fen.trim()), reference(fen.trim()), mismatches);
            assertTrue(mismatches.isEmpty(), report(mismatches));
        }

        // random games from the start position

        @Test
        @DisplayName("[D12, D2] same legal moves in every position of 2,000 random games")
        void sameMovesInRandomGames() {
            Random random = new Random(20261203);                 // fixed seed: a failure can be reproduced
            Map<String, String> mismatches = new LinkedHashMap<>();
            long positions = 0;

            for (int game = 0; game < 2000; game++) {
                BitBoard ours = fromFen(START_FEN);
                Board ref = reference(START_FEN);
                for (int ply = 0; ply < 200; ply++) {
                    List<String> common = new ArrayList<>(compare(ours, ref, mismatches).keySet());
                    positions++;
                    if (common.isEmpty() || ref.isInsufficientMaterial()) break;
                    String uci = common.get(random.nextInt(common.size()));
                    ref.doMove(referenceMoves(ref).get(uci));
                    ours.makeMove(findMove(ours, uci));
                }
            }
            System.out.println("[differential] random games: " + positions + " positions compared");
            assertTrue(mismatches.isEmpty(), report(mismatches));
        }
    }
}
