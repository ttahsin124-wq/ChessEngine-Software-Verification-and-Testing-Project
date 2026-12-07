package unit_testing.move_generator_tests;

import MoveGenerator.MoveGenerator;
import MoveGenerator.PrecomputeMasks;

import Board.BitBoard;
import Move.Move;
import Move.MoveList;
import Search.FenTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Unit tests for legal move generation, one rule at a time, on small hand-counted positions.
 * Techniques: equivalence partitioning (piece type / rule), boundary values (board edges,
 * promotion rank, maximum move count), decision tables (castling), and two properties
 * checked over all suite positions (legality, colour symmetry).
 */
@DisplayName("MoveGenerator")
class MoveGeneratorTest {

    private static List<String> list(String... moves) { return Stream.of(moves).sorted().toList(); }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("piece mobility on an otherwise empty board")
    class Mobility {

        @ParameterizedTest(name = "{0} on d4 has {1} moves")
        @CsvSource({"N, 8", "B, 13", "R, 14", "Q, 27"})
        void centreMobility(String piece, int expected) { // check kore move genrator khali board e ekta piece er jonno thik shonkhok move banay kina
            BitBoard b = fromFen("k7/8/8/8/3" + piece + "4/8/8/7K w - - 0 1");
            assertEquals(expected, movesFrom(b, "d4").size());
        }

        @ParameterizedTest(name = "king on {0} has {1} moves")
        @CsvSource({"a1, 3", "e1, 5", "e4, 8"})
        void kingMobility(String square, int expected) { //king er jonno shothik move banay kina
            String fen = switch (square) {
                case "a1" -> "7k/8/8/8/8/8/8/K7 w - - 0 1";
                case "e1" -> "7k/8/8/8/8/8/8/4K3 w - - 0 1";
                default -> "7k/8/8/8/4K3/8/8/8 w - - 0 1";
            };
            assertEquals(expected, movesFrom(fromFen(fen), square).size());
        }

        @Test
        @DisplayName("start position: 20 moves (16 pawn + 4 knight) for white, and 20 for black")
        void startPosition() { // game er shurute engine thik 20 ta legal move banay kina
            BitBoard b = new BitBoard(10);
            List<String> moves = legalMoveStrings(b);
            assertEquals(20, moves.size());
            b.makeMove(findMove(b, "e2e4"));
            assertEquals(20, legalMoveStrings(b).size(), "black replies");
        }

        @Test
        @DisplayName("boundary: the known maximum of 218 legal moves is generated (MoveList holds 256)")
        void maximumMoveCount() { //chess er shobcheye beshi movewala position e 218 ta move banay kina
            BitBoard b = fromFen("R6R/3Q4/1Q4Q1/4Q3/2Q4Q/Q4Q2/pp1Q4/kBNN1KB1 w - - 0 1");
            assertEquals(218, legalMoves(b).getSize());
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("sliding pieces and captures")
    class Sliding {

        @Test
        @DisplayName("rook stops before own piece and stops on (captures) enemy piece")
        void rookBlocking() { //check kore rook er ratsay piece thakle engine thik jaygay theme jay kina
            BitBoard b = fromFen("k7/8/3P4/8/3R4/8/3p4/7K w - - 0 1");
            assertEquals(list("d4d5", "d4d3", "d4d2", "d4a4", "d4b4", "d4c4", "d4e4", "d4f4", "d4g4", "d4h4"),
                    movesFrom(b, "d4"));
        }

        @Test
        @DisplayName("capture moves are flagged and record the correct captured piece")
        void captureEncoding() { //chevk kore capture move er bhitore thik info rakhe kina
            BitBoard b = fromFen("k7/8/3P4/8/3R4/8/3p4/7K w - - 0 1");
            int capture = findMove(b, "d4d2");
            int quiet = findMove(b, "d4d3");
            assertAll(
                    () -> assertTrue(Move.isCapture(capture)),
                    () -> assertEquals(8, Move.getCapture(capture), "captured black pawn (index 8)"),
                    () -> assertFalse(Move.isCapture(quiet))
            );
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[D11] quiet moves store capture field 0 for every piece type (knights store 15)")
        void quietMoveCaptureFieldIsZero() { //normal move a killed piece always 0 thake kina
            BitBoard b = new BitBoard(10);
            MoveList moves = legalMoves(b);
            for (int i = 0; i < moves.getSize(); i++) {
                int m = moves.getMoves()[i];
                assertEquals(0, Move.getCapture(m), "capture field of quiet move " + toUci(m));
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("pawns")
    class Pawns { //check kore pawn er shob niyom mane kina

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "single and double push from rank 2   | 4k3/8/8/8/8/8/4P3/4K3 w - - 0 1     | e2 | e2e3 e2e4",
                "blocked directly in front            | 4k3/8/8/8/8/4n3/4P3/4K3 w - - 0 1   | e2 | -",
                "double push blocked on target square | 4k3/8/8/8/4n3/8/4P3/4K3 w - - 0 1   | e2 | e2e3",
                "captures on both diagonals           | 4k3/8/8/8/8/3r1r2/4P3/4K3 w - - 0 1 | e2 | e2e3 e2e4 e2d3 e2f3",
                "cannot capture own piece             | 4k3/8/8/8/8/3N4/4P3/4K3 w - - 0 1   | e2 | e2e3 e2e4",
                "a-pawn does not wrap to the h-file   | 4k3/8/8/8/8/7n/P7/4K3 w - - 0 1     | a2 | a2a3 a2a4",
                "h-pawn does not wrap to the a-file   | 4k3/8/8/8/8/n7/7P/4K3 w - - 0 1     | h2 | h2h3 h2h4",
                "only single push from rank 3         | 4k3/8/8/8/8/4P3/8/4K3 w - - 0 1     | e3 | e3e4",
                "black pawn pushes downwards          | 4k3/4p3/8/8/8/8/8/4K3 b - - 0 1     | e7 | e7e6 e7e5",
        })
        void pawnMoves(String name, String fen, String from, String expected) {
            List<String> want = expected.equals("-") ? List.of() : list(expected.split(" "));
            assertEquals(want, movesFrom(fromFen(fen), from));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "white push promotion: 4 pieces          | 4k3/P7/8/8/8/8/8/4K3 w - - 0 1  | a7 | a7a8n a7a8b a7a8r a7a8q",
                "push + capture promotion: 8 moves       | 1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1 | a7 | a7a8n a7a8b a7a8r a7a8q a7b8n a7b8b a7b8r a7b8q",
                "black promotion                         | 4k3/8/8/8/8/8/p7/4K3 b - - 0 1  | a2 | a2a1n a2a1b a2a1r a2a1q",
        })
        @DisplayName("promotion generates one move per piece type")
        void promotions(String name, String fen, String from, String expected) {   //engine shob 4 ta pochonder move banay kina check kore
            assertEquals(list(expected.split(" ")), movesFrom(fromFen(fen), from));
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("pins")
    class Pins {  //check kore pinned er jonno engine shudhu legal move banay kina
        //Engine pinn chinte na parle pinned piece er illegal move banabe tokhon lister sathe milbe na
        //pin beshi kore dhorle legal move bad pore jay

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                "pinned knight cannot move                 | 4k3/8/8/8/8/8/8/r2NK3 w - - 0 1   | d1 | -",
                "rook pinned on a rank slides along it     | 4k3/8/8/8/8/8/8/r2RK3 w - - 0 1   | d1 | d1c1 d1b1 d1a1",
                "bishop pinned on a rank cannot move       | 4k3/8/8/8/8/8/8/r2BK3 w - - 0 1   | d1 | -",
                "diagonally pinned pawn may only capture   | 4k3/8/8/8/8/6b1/5P2/4K3 w - - 0 1 | f2 | f2g3",
                "vertically pinned pawn may still push     | 4k3/4r3/8/8/8/8/4P3/4K3 w - - 0 1 | e2 | e2e3 e2e4",
                "pinned queen moves along the pin line     | 4k3/8/8/b7/8/2Q5/8/4K3 w - - 0 1  | c3 | c3d2 c3b4 c3a5",
        })
        void pinnedPieces(String name, String fen, String from, String expected) {
            List<String> want = expected.equals("-") ? List.of() : list(expected.split(" "));
            assertEquals(want, movesFrom(fromFen(fen), from));
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("check evasion and king safety")
    class Checks {
        //check kore king cheke thakle shudhu legal move banay kina
        @Test
        @DisplayName("single check: only king moves, blocks or capture of the checker")
        void singleCheck() {
            // Rook a1 checks e1. Block with b2b1; king to d2/e2/f2 (d1, f1 are on the rook's line).
            BitBoard b = fromFen("4k3/8/8/8/8/8/1R6/r3K3 w - - 0 1");
            assertEquals(list("b2b1", "e1d2", "e1e2", "e1f2"), legalMoveStrings(b).stream().sorted().toList());
        }

        @Test
        @DisplayName("double check: only the king may move")
        void doubleCheck() {
            // Rook a1 + knight f3 both check e1. The rook on b2 could block, but that is not enough.
            BitBoard b = fromFen("4k3/8/8/8/8/5n2/1R6/r3K3 w - - 0 1");
            assertEquals(list("e1e2", "e1f2"), legalMoveStrings(b).stream().sorted().toList());
        }

        @Test
        @DisplayName("king cannot step backwards along the line of the checking rook")
        void noRetreatAlongCheckLine() {
            BitBoard b = fromFen("4k3/8/8/8/8/8/8/r3K3 w - - 0 1");
            assertEquals(list("e1d2", "e1e2", "e1f2"), movesFrom(b, "e1"));
        }

        @Test
        @DisplayName("kings may not stand next to each other")
        void opposingKings() {
            BitBoard b = fromFen("8/8/8/4k3/8/4K3/8/8 w - - 0 1");
            assertEquals(list("e3d2", "e3e2", "e3f2", "e3d3", "e3f3"), movesFrom(b, "e3"));
        }

        @Test
        @DisplayName("checkmate: no legal moves (fool's mate)")
        void checkmate() {
            BitBoard b = fromFen("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3");
            assertEquals(0, legalMoves(b).getSize());
        }

        @Test
        @DisplayName("stalemate: no legal moves while not in check")
        void stalemate() {
            BitBoard b = fromFen("k7/2Q5/1K6/8/8/8/8/8 b - - 0 1");
            assertEquals(0, legalMoves(b).getSize());
            assertTrue(PrecomputeMasks.calculateCheckMask(b, false), "not in check");
            assertEquals(-1L, PrecomputeMasks.checkMask[0]);
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("castling (decision table)")
    class Castling {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', value = {
                // condition                               | FEN                                          | O-O  | O-O-O
                "all conditions met                        | r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1          | true  | true",
                "no castling rights                        | r3k2r/8/8/8/8/8/8/R3K2R w - - 0 1             | false | false",
                "only king-side right                      | r3k2r/8/8/8/8/8/8/R3K2R w K - 0 1             | true  | false",
                "pieces between king and rooks             | r3k2r/8/8/8/8/8/8/RN2K1NR w KQkq - 0 1        | false | false",
                "king passes through attacked f1           | r3kr2/8/8/8/8/8/8/R3K2R w KQq - 0 1           | false | true",
                "king lands on attacked c1                 | 2r1k3/8/8/8/8/8/8/R3K2R w KQ - 0 1            | true  | false",
                "king is in check                          | 4k3/4r3/8/8/8/8/8/R3K2R w KQ - 0 1            | false | false",
                "attacked b1 does NOT prevent O-O-O        | 1r2k3/8/8/8/8/8/8/R3K2R w KQ - 0 1            | true  | true",
                "black: all conditions met                 | r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1          | true  | true",
                "black: passes through attacked d8         | r3k2r/8/8/8/8/8/8/R2RK3 b kq - 0 1            | true  | false",
        })
        void castling(String condition, String fen, boolean kingSide, boolean queenSide) {
            BitBoard b = fromFen(fen);
            List<String> moves = legalMoveStrings(b);
            String rank = b.isWhiteTurn ? "1" : "8";
            assertAll(
                    () -> assertEquals(kingSide, moves.contains("e" + rank + "g" + rank), "O-O"),
                    () -> assertEquals(queenSide, moves.contains("e" + rank + "c" + rank), "O-O-O")
            );
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("properties over all suite positions")
    class Properties {
        // niyom check kore j niyom gula shbshmy shotti howar kotha sheta 126 ta position e ekbare chck kore
        static Stream<String> suitePositions() {
            return Stream.of(FenTranslator.FENS);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("suitePositions")
        @DisplayName("no generated move leaves the mover's own king in check (2 plies deep)")
        void everyMoveIsLegal(String fen) {
            checkLegality(fromFen(fen), 2);
        }

        private void checkLegality(BitBoard b, int depth) {
            if (depth == 0) return;
            MoveList moves = legalMoves(b);
            int[] arr = moves.getMoves().clone();
            int n = moves.getSize();
            for (int i = 0; i < n; i++) {
                boolean moverIsWhite = b.isWhiteTurn;
                b.makeMove(arr[i]);
                long king = moverIsWhite ? b.getWhiteKingBoard() : b.getBlackKingBoard();
                assertFalse(PrecomputeMasks.isSquareAttacked(b, Long.numberOfTrailingZeros(king), moverIsWhite),
                        "illegal move " + toUci(arr[i]) + " leaves own king in check");
                checkLegality(b, depth - 1);
                b.undoMove(arr[i]);
            }
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("suitePositions")
        @DisplayName("metamorphic: colour-mirrored position has the same number of legal moves")
        void colourSymmetry(String fen) {
            assertEquals(legalMoves(fromFen(fen)).getSize(), legalMoves(fromFen(mirrorFen(fen))).getSize(),
                    "mirror: " + mirrorFen(fen));
        }
    }
}
