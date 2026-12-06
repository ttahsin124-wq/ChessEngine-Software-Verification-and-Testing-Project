package metamorphic_testing;

import Board.BitBoard;
import Move.MoveList;
import Search.BotV2.BotV2;
import Search.BotV2.Evaluation;
import Search.FenTranslator;
import Search.Perft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Metamorphic testing: for most positions nobody knows the correct perft count or score (the "oracle problem").
 * Instead we transform the input in a way whose effect on the output is known by the rules of chess,
 * and check that relation. See METAMORPHIC_TESTING.md.
 *
 *   MR1  colour mirror            -> same perft counts
 *   MR2  left-right (file) mirror -> same perft counts (no castling rights, since castling is not symmetric)
 *   MR3  colour mirror            -> evaluation and minimax score are negated
 *   MR4  transposition            -> same position by another move order gives the same moves and perft
 *   MR5  FEN round trip           -> board written out as FEN and read back is the same position
 */
@Tag("metamorphic")
@DisplayName("Metamorphic relations of the chess engine")
class MetamorphicTest {

    private static final long SEED = 20261206L;
    private static final int RANDOM_POSITIONS = 200;

    // ------------------------------------------------------------------ transformations (inputs)

    /** Left-right mirror: a-file <-> h-file. Castling rights are dropped (castling is not mirror-symmetric). */
    static String flipFilesFen(String fen) {
        String[] f = fen.split(" ");
        String[] ranks = f[0].split("/");
        StringBuilder board = new StringBuilder();
        for (int i = 0; i < ranks.length; i++) {
            board.append(new StringBuilder(ranks[i]).reverse());
            if (i < ranks.length - 1) board.append('/');
        }
        String ep = f[3].equals("-") ? "-" : "" + (char) ('h' - (f[3].charAt(0) - 'a')) + f[3].charAt(1);
        return board + " " + f[1] + " - " + ep + " " + f[4] + " " + (f.length > 5 ? f[5] : "1");
    }

    static String withoutCastling(String fen) {
        String[] f = fen.split(" ");
        f[2] = "-";
        return String.join(" ", f);
    }

    /** Writes a BitBoard back out as FEN (the engine does not store the full-move number, so it is always 1). */
    static String toFen(BitBoard b) {
        long[] bb = b.getBoard();
        StringBuilder sb = new StringBuilder();
        for (int rank = 7; rank >= 0; rank--) {
            int empty = 0;
            for (int file = 0; file < 8; file++) {
                long bit = 1L << ((7 - file) + rank * 8);
                char piece = 0;
                for (int i = 0; i < 6; i++) {
                    if ((bb[i] & bit) != 0) piece = "PNRBQK".charAt(i);
                    if ((bb[i + 8] & bit) != 0) piece = "pnrbqk".charAt(i);
                }
                if (piece == 0) { empty++; continue; }
                if (empty > 0) { sb.append(empty); empty = 0; }
                sb.append(piece);
            }
            if (empty > 0) sb.append(empty);
            if (rank > 0) sb.append('/');
        }
        String castling = (b.isWhiteKingCastle() ? "K" : "") + (b.isWhiteQueenCastle() ? "Q" : "")
                + (b.isBlackKingCastle() ? "k" : "") + (b.isBlackQueenCastle() ? "q" : "");
        int ep = b.getEnPassantSquare();
        String epStr = ep < 0 ? "-" : "" + (char) ('h' - ep % 8) + (ep / 8 + 1);
        return sb + " " + (b.isWhiteTurn ? "w" : "b") + " " + (castling.isEmpty() ? "-" : castling)
                + " " + epStr + " " + b.getHalfMoveClock() + " 1";
    }

    // ------------------------------------------------------------------ source positions

    static Stream<String> suitePositions() { return Stream.of(FenTranslator.FENS); }

    /** Positions reached by random legal games from the suite positions (fixed seed, so reproducible). */
    static List<String> randomPositions() {
        Random rnd = new Random(SEED);
        List<String> result = new ArrayList<>();
        String[] starts = FenTranslator.FENS;
        while (result.size() < RANDOM_POSITIONS) {
            BitBoard b = fromFen(starts[rnd.nextInt(starts.length)]);
            int plies = 1 + rnd.nextInt(30);
            for (int p = 0; p < plies; p++) {
                MoveList moves = legalMoves(b);
                if (moves.getSize() == 0) break;
                b.makeMove(moves.getMoves()[rnd.nextInt(moves.getSize())]);
            }
            result.add(toFen(b));
        }
        return result;
    }

    private static long perft(String fen, int depth) { return Perft.count_nodes(fromFen(fen), depth); }

    private static void assertRelation(List<String> failures, int checked) {
        assertTrue(failures.isEmpty(), failures.size() + " of " + checked + " positions break the relation:\n  "
                + String.join("\n  ", failures.subList(0, Math.min(10, failures.size()))));
    }

    // ------------------------------------------------------------------ MR1: colour mirror

    @ParameterizedTest(name = "{0}")
    @MethodSource("suitePositions")
    @DisplayName("MR1 colour mirror: perft depth 1-3 is unchanged (suite positions)")
    void colourMirrorPerftSuite(String fen) {
        String mirrored = mirrorFen(fen);
        for (int d = 1; d <= 3; d++) {
            assertEquals(perft(fen, d), perft(mirrored, d), "depth " + d + ", mirrored FEN: " + mirrored);
        }
    }

    @Test
    @DisplayName("MR1 colour mirror: perft depth 2 is unchanged (200 random positions)")
    void colourMirrorPerftRandom() {
        List<String> positions = randomPositions(), failures = new ArrayList<>();
        for (String fen : positions) {
            long a = perft(fen, 2), b = perft(mirrorFen(fen), 2);
            if (a != b) failures.add(fen + "  ->  " + a + " vs " + b + " (mirrored)");
        }
        assertRelation(failures, positions.size());
    }

    // ------------------------------------------------------------------ MR2: left-right mirror

    @ParameterizedTest(name = "{0}")
    @MethodSource("suitePositions")
    @DisplayName("MR2 left-right mirror: perft depth 1-3 is unchanged (suite positions, castling removed)")
    void fileMirrorPerftSuite(String fen) {
        String source = withoutCastling(fen), flipped = flipFilesFen(source);
        for (int d = 1; d <= 3; d++) {
            assertEquals(perft(source, d), perft(flipped, d), "depth " + d + ", flipped FEN: " + flipped);
        }
    }

    @Test
    @DisplayName("MR2 left-right mirror: perft depth 2 is unchanged (200 random positions, castling removed)")
    void fileMirrorPerftRandom() {
        List<String> positions = randomPositions(), failures = new ArrayList<>();
        for (String fen : positions) {
            String source = withoutCastling(fen);
            long a = perft(source, 2), b = perft(flipFilesFen(source), 2);
            if (a != b) failures.add(source + "  ->  " + a + " vs " + b + " (flipped)");
        }
        assertRelation(failures, positions.size());
    }

    // ------------------------------------------------------------------ MR3: score symmetry

    @Test
    @DisplayName("MR3 colour mirror: evaluation is negated (200 random positions)")
    void colourMirrorNegatesEvaluation() {
        List<String> positions = randomPositions(), failures = new ArrayList<>();
        for (String fen : positions) {
            int a = Evaluation.evaluate(fromFen(fen)), b = Evaluation.evaluate(fromFen(mirrorFen(fen)));
            if (a != -b) failures.add(fen + "  ->  " + a + " vs " + b + " (mirrored)");
        }
        assertRelation(failures, positions.size());
    }

    /** Suite positions where the search reaches a stalemate within 2 plies: they hit defect D5 (see below). */
    private static final Set<String> D5_POSITIONS = Set.of("6qk/8/8/8/8/8/8/7K b - - 0 1");

    static Stream<String> searchPositions() { return suitePositions().filter(f -> !D5_POSITIONS.contains(f)); }

    private static void assertSearchScoreNegated(String fen) {
        int a = BotV2.bestMove(fromFen(fen), 2, 2);
        int b = BotV2.bestMove(fromFen(mirrorFen(fen)), 2, 2);
        assertEquals(a, -b, "mirrored FEN: " + mirrorFen(fen));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("searchPositions")
    @DisplayName("MR3 colour mirror: BotV2 depth-2 minimax score is negated")
    void colourMirrorNegatesSearchScore(String fen) {
        assertSearchScoreNegated(fen);
    }

    /**
     * D5 (fixed, kept as a regression test): with no legal moves BotV2 used to return Integer.MIN_VALUE (white to move) or Integer.MAX_VALUE (black to move),
     * for checkmate and stalemate alike. MIN_VALUE is not -MAX_VALUE, so the same stalemate scores differently
     * for the two colours (-2147483648 vs -2147483647), and stalemate is scored as a win for the stalemating side.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("d5Positions")
    @DisplayName("[D5] MR3 colour mirror: score is negated when a stalemate is reachable")
    void colourMirrorNegatesSearchScoreWithStalemate(String fen) {
        assertSearchScoreNegated(fen);
    }

    static Stream<String> d5Positions() { return D5_POSITIONS.stream(); }

    // ------------------------------------------------------------------ MR4: transposition

    @Test
    @DisplayName("MR4 transposition: two move orders reaching the same position give the same moves and perft")
    void transpositionGivesSamePosition() {
        BitBoard a = play(START_FEN, "g1f3", "g8f6", "b1c3", "b8c6");
        BitBoard b = play(START_FEN, "b1c3", "b8c6", "g1f3", "g8f6");
        assertEquals(sorted(legalMoveStrings(a)), sorted(legalMoveStrings(b)));
        assertEquals(Perft.count_nodes(a, 3), Perft.count_nodes(b, 3));
        assertEquals(Evaluation.evaluate(a), Evaluation.evaluate(b));
    }

    @Test
    @DisplayName("MR4 transposition: playing the moves gives the same result as loading the final FEN")
    void playedGameEqualsLoadedFen() {
        BitBoard played = play(START_FEN, "e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6");
        BitBoard loaded = fromFen("r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4");
        assertEquals(sorted(legalMoveStrings(loaded)), sorted(legalMoveStrings(played)));
        assertEquals(Perft.count_nodes(loaded, 3), Perft.count_nodes(played, 3));
    }

    // ------------------------------------------------------------------ MR5: FEN round trip

    @Test
    @DisplayName("MR5 FEN round trip: board -> FEN -> board is the same position (200 random positions)")
    void fenRoundTrip() {
        List<String> positions = randomPositions(), failures = new ArrayList<>();
        for (String fen : positions) {
            String again = toFen(fromFen(fen));
            if (!fen.equals(again)) failures.add(fen + "  ->  " + again);
        }
        assertRelation(failures, positions.size());
    }

    // ------------------------------------------------------------------ self-check of the transformations

    @Test
    @DisplayName("The transformations themselves are correct")
    void transformationsAreCorrect() {
        for (String fen : FenTranslator.FENS) {
            assertEquals(fen, mirrorFen(mirrorFen(fen)), "colour mirror twice");
            String noCastle = withoutCastling(fen);
            assertEquals(noCastle, flipFilesFen(flipFilesFen(noCastle)), "file mirror twice");
        }
        assertEquals("8/8/8/8/3Pp3/8/8/K6k b - d3 0 1", flipFilesFen("8/8/8/8/3pP3/8/8/k6K b - e3 0 1"));
    }

    // ------------------------------------------------------------------ helpers

    private static BitBoard play(String fen, String... moves) {
        BitBoard b = fromFen(fen);
        for (String m : moves) b.makeMove(findMove(b, m));
        return b;
    }

    private static List<String> sorted(List<String> l) { return l.stream().sorted().toList(); }
}
