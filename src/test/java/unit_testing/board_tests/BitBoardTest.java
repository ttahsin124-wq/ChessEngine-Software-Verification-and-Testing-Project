package unit_testing.board_tests;

import Board.BitBoard;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import testsupport.ChessTestSupport.Snapshot;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

@DisplayName("BitBoard")
class BitBoardTest {

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("initial position")
    class InitialPosition {
        private final BitBoard b = new BitBoard(10);

        @Test
        @DisplayName("has the correct number of each piece")
        void pieceCounts() {
            assertAll(
                    () -> assertEquals(8, Long.bitCount(b.getWhitePawnBoard()), "white pawns"),
                    () -> assertEquals(2, Long.bitCount(b.getWhiteKnightBoard()), "white knights"),
                    () -> assertEquals(2, Long.bitCount(b.getWhiteBishopBoard()), "white bishops"),
                    () -> assertEquals(2, Long.bitCount(b.getWhiteRookBoard()), "white rooks"),
                    () -> assertEquals(1, Long.bitCount(b.getWhiteQueenBoard()), "white queen"),
                    () -> assertEquals(1, Long.bitCount(b.getWhiteKingBoard()), "white king"),
                    () -> assertEquals(8, Long.bitCount(b.getBlackPawnBoard()), "black pawns"),
                    () -> assertEquals(2, Long.bitCount(b.getBlackKnightBoard()), "black knights"),
                    () -> assertEquals(2, Long.bitCount(b.getBlackBishopBoard()), "black bishops"),
                    () -> assertEquals(2, Long.bitCount(b.getBlackRookBoard()), "black rooks"),
                    () -> assertEquals(1, Long.bitCount(b.getBlackQueenBoard()), "black queen"),
                    () -> assertEquals(1, Long.bitCount(b.getBlackKingBoard()), "black king"),
                    () -> assertEquals(32, Long.bitCount(b.getWhitePieces() | b.getBlackPieces()), "total pieces")
            );
        }

        @Test
        @DisplayName("places pieces on the correct squares")
        void pieceSquares() {
            assertAll(
                    () -> assertEquals(1L << sq("e1"), b.getWhiteKingBoard(), "white king on e1"),
                    () -> assertEquals(1L << sq("d1"), b.getWhiteQueenBoard(), "white queen on d1"),
                    () -> assertEquals(1L << sq("e8"), b.getBlackKingBoard(), "black king on e8"),
                    () -> assertEquals(1L << sq("d8"), b.getBlackQueenBoard(), "black queen on d8"),
                    () -> assertEquals((1L << sq("a1")) | (1L << sq("h1")), b.getWhiteRookBoard(), "white rooks a1/h1"),
                    () -> assertEquals(0x000000000000FF00L, b.getWhitePawnBoard(), "white pawns on rank 2"),
                    () -> assertEquals(0x00FF000000000000L, b.getBlackPawnBoard(), "black pawns on rank 7")
            );
        }

        @Test
        @DisplayName("white and black pieces never overlap")
        void colorsDisjoint() {
            assertEquals(0L, b.getWhitePieces() & b.getBlackPieces());
        }

        @Test
        @DisplayName("white to move, all castling rights, no en passant, clock 0")
        void gameState() {
            assertAll(
                    () -> assertTrue(b.isWhiteTurn),
                    () -> assertTrue(b.isWhiteKingCastle()),
                    () -> assertTrue(b.isWhiteQueenCastle()),
                    () -> assertTrue(b.isBlackKingCastle()),
                    () -> assertTrue(b.isBlackQueenCastle()),
                    () -> assertEquals(-1, b.getEnPassantSquare()),
                    () -> assertEquals(0, b.getHalfMoveClock()),
                    () -> assertEquals(600.0, b.getTimeForWhite()),
                    () -> assertEquals(600.0, b.getTimeForBlack())
            );
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("makeMove state transitions")
    class MakeMove {

        @Test
        @DisplayName("double pawn push sets the en passant square and switches the turn")
        void doublePushSetsEnPassant() {
            BitBoard b = new BitBoard(10);
            b.makeMove(findMove(b, "e2e4"));
            assertAll(
                    () -> assertEquals(sq("e3"), b.getEnPassantSquare()),
                    () -> assertFalse(b.isWhiteTurn),
                    () -> assertNotEquals(0L, b.getWhitePawnBoard() & (1L << sq("e4"))),
                    () -> assertEquals(0L, b.getWhitePawnBoard() & (1L << sq("e2")))
            );
        }

        @Test
        @DisplayName("any move other than a double push clears the en passant square")
        void otherMoveClearsEnPassant() {
            BitBoard b = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
            b.makeMove(findMove(b, "e1e2"));
            assertEquals(-1, b.getEnPassantSquare());
        }

        // State-transition table for castling rights after a move
        @ParameterizedTest(name = "{0} -> K={1} Q={2} k={3} q={4}")
        @CsvSource({
                "e1e2, false, false, true,  true",   // king move: lose both white rights
                "h1h2, false, true,  true,  true",   // king-side rook move
                "a1a2, true,  false, true,  true",   // queen-side rook move
                "a1a8, true,  false, true,  false",  // rook captures rook on a8: both sides lose queen-side
                "h1h8, false, true,  false, true",   // rook captures rook on h8: both sides lose king-side
                "e1g1, false, false, true,  true",   // castling consumes both white rights
        })
        @DisplayName("castling rights follow the state-transition rules")
        void castlingRights(String move, boolean wK, boolean wQ, boolean bK, boolean bQ) {
            BitBoard b = fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1");
            b.makeMove(findMove(b, move));
            assertAll(
                    () -> assertEquals(wK, b.isWhiteKingCastle(), "white king-side"),
                    () -> assertEquals(wQ, b.isWhiteQueenCastle(), "white queen-side"),
                    () -> assertEquals(bK, b.isBlackKingCastle(), "black king-side"),
                    () -> assertEquals(bQ, b.isBlackQueenCastle(), "black queen-side")
            );
        }

        @ParameterizedTest(name = "{0}: rook ends on {1}, king on {2}")
        @CsvSource({
                "w, e1g1, f1, g1",
                "w, e1c1, d1, c1",
                "b, e8g8, f8, g8",
                "b, e8c8, d8, c8",
        })
        @DisplayName("castling moves both king and rook")
        void castlingMovesRook(String side, String move, String rookTo, String kingTo) { //check kore testing korle king er sathe rook o thik kore jay kina
            BitBoard b = fromFen("r3k2r/8/8/8/8/8/8/R3K2R " + side + " KQkq - 0 1");
            b.makeMove(findMove(b, move));
            long rooks = side.equals("w") ? b.getWhiteRookBoard() : b.getBlackRookBoard();
            long king = side.equals("w") ? b.getWhiteKingBoard() : b.getBlackKingBoard();
            assertAll(
                    () -> assertNotEquals(0L, rooks & (1L << sq(rookTo)), "rook on " + rookTo),
                    () -> assertEquals(2, Long.bitCount(rooks), "still two rooks"),
                    () -> assertEquals(1L << sq(kingTo), king, "king on " + kingTo)
            );
        }

        @Test
        @DisplayName("half-move clock: +1 on quiet piece move, reset on pawn move and on capture")
        void halfMoveClock() {
            BitBoard b = new BitBoard(10);
            b.makeMove(findMove(b, "g1f3"));
            assertEquals(1, b.getHalfMoveClock(), "after knight move");
            b.makeMove(findMove(b, "e7e5"));
            assertEquals(0, b.getHalfMoveClock(), "after pawn move");

            BitBoard c = fromFen("4k3/8/8/3p4/8/8/8/3RK3 w - - 10 1");
            c.makeMove(findMove(c, "d1d5"));
            assertEquals(0, c.getHalfMoveClock(), "after capture");
        }

        @Test
        @DisplayName("en passant capture removes the captured pawn")
        void enPassantRemovesPawn() { //move kore onno ghore khay pasher ghorer pawn k
            BitBoard b = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
            b.makeMove(findMove(b, "e5d6"));
            assertAll(
                    () -> assertEquals(0L, b.getBlackPawnBoard(), "black d5 pawn removed"),
                    () -> assertEquals(1L << sq("d6"), b.getWhitePawnBoard(), "white pawn on d6")
            );
        }

        @Test
        @DisplayName("promotion replaces the pawn with the chosen piece")
        void promotion() { // check kore pawn shesh row te pouchale pawn ta gayeb hoye notun piece (ekhane queen) boshe kina.
            BitBoard b = fromFen("4k3/P7/8/8/8/8/8/4K3 w - - 0 1");
            b.makeMove(findMove(b, "a7a8q"));
            assertAll(
                    () -> assertEquals(0L, b.getWhitePawnBoard(), "pawn gone"),
                    () -> assertEquals(1L << sq("a8"), b.getWhiteQueenBoard(), "queen on a8")
            );
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("clocks")
    class Clocks { // dabar ghori thik vabe shuru hoy kina

        @ParameterizedTest(name = "{0} minutes -> {1} seconds each")
        @CsvSource({"10, 600", "5, 300", "1, 60", "0.5, 30"})
        @DisplayName("constructor converts minutes to seconds for both players")
        void initialTime(double minutes, double seconds) {
            BitBoard b = new BitBoard(minutes);
            assertEquals(seconds, b.getTimeForWhite());
            assertEquals(seconds, b.getTimeForBlack());
        }

        @Test
        @DisplayName("decrementing one player's clock does not change the other")
        void independentClocks() {
            BitBoard b = new BitBoard(10);
            b.decrementTimeForWhite(12.5);
            b.decrementTimeForBlack(3.25);
            assertEquals(587.5, b.getTimeForWhite());
            assertEquals(596.75, b.getTimeForBlack());
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("long games (move history limit)") //check kore onek lomba game e undo er history thik thake kina
    class LongGames {

        private static final String[] KNIGHT_SHUFFLE = {"g1f3", "g8f6", "f3g1", "f6g8"};

        @Test
        @DisplayName("1000 plies made and then undone return exactly to the start position")
        void thousandPliesRoundTrip() {
            BitBoard b = new BitBoard(10);
            Snapshot start = Snapshot.of(b);
            int[] played = new int[1000];
            for (int i = 0; i < played.length; i++) { // 1000 move khelo
                played[i] = findMove(b, KNIGHT_SHUFFLE[i % 4]);
                b.makeMove(played[i]);
            }
            for (int i = played.length - 1; i >= 0; i--) b.undoMove(played[i]); //ulto dike undo koro 1000 ta
            assertArrayEquals(start.pieces(), Snapshot.of(b).pieces());
            assertTrue(b.isWhiteTurn);
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[D10] a game longer than 2048 plies does not crash")
        void moreThan2048Plies() {
            // savedBoardState has a fixed size of 2048 and there is no draw rule (50-move / repetition),
            // so a bot-vs-bot game that shuffles pieces eventually crashes with ArrayIndexOutOfBoundsException.
            BitBoard b = new BitBoard(10);
            assertDoesNotThrow(() -> {
                for (int i = 0; i < 2100; i++) b.makeMove(findMove(b, KNIGHT_SHUFFLE[i % 4]));
            });
        }
    }

    // ------------------------------------------------------------------------------------------
    @Nested
    @DisplayName("undoMove restores the previous state")
    class UndoMove {

        // check kore undo move ekta move k puropuri muche ager obosthay ane kina
        @ParameterizedTest(name = "{0}: {2}")
        @CsvSource(delimiter = '|', value = {
                "quiet move           | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1 | g1f3",
                "double pawn push     | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1 | e2e4",
                "capture              | 4k3/8/8/3p4/4P3/8/8/4K3 w - - 7 1                         | e4d5",
                "white en passant     | 4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1                         | e5d6",
                "black en passant     | 4k3/8/8/8/3Pp3/8/8/4K3 b - d3 0 1                         | e4d3",
                "white O-O            | r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 3 1                      | e1g1",
                "white O-O-O          | r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 3 1                      | e1c1",
                "black O-O            | r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 3 1                      | e8g8",
                "black O-O-O          | r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 3 1                      | e8c8",
                "rook move (rights)   | r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 3 1                      | h1h5",
                "rook takes rook      | r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 3 1                      | a1a8",
                "promotion            | 4k3/P7/8/8/8/8/8/4K3 w - - 0 1                            | a7a8q",
                "under-promotion      | 4k3/P7/8/8/8/8/8/4K3 w - - 0 1                            | a7a8n",
                "capture + promotion  | 1n2k3/P7/8/8/8/8/8/4K3 w - - 0 1                          | a7b8q",
                "black promotion      | 4k3/8/8/8/8/8/p7/4K3 b - - 0 1                            | a2a1r",
        })
        void makeThenUndo(String type, String fen, String uci) {
            BitBoard b = fromFen(fen);
            Snapshot before = Snapshot.of(b);
            int move = findMove(b, uci);

            b.makeMove(move);
            b.undoMove(move);
            Snapshot after = Snapshot.of(b);

            assertAll(
                    () -> assertArrayEquals(before.pieces(), after.pieces(), "piece bitboards"),
                    () -> assertEquals(before.whiteTurn(), after.whiteTurn(), "side to move"),
                    () -> assertEquals(before.wK(), after.wK(), "white king-side right"),
                    () -> assertEquals(before.wQ(), after.wQ(), "white queen-side right"),
                    () -> assertEquals(before.bK(), after.bK(), "black king-side right"),
                    () -> assertEquals(before.bQ(), after.bQ(), "black queen-side right"),
                    () -> assertEquals(before.halfMoveClock(), after.halfMoveClock(), "half-move clock")
            );
        }

        @Test
        @DisplayName("restores an existing en passant square (d6)")
        void restoresExistingEnPassantSquare() {
            BitBoard b = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
            int move = findMove(b, "e1e2");
            b.makeMove(move);
            b.undoMove(move);
            assertEquals(sq("d6"), b.getEnPassantSquare());
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[D1] restores 'no en passant square' (-1) after undo")
        void restoresNoEnPassantSquare() {
            // Defect D1: saveGameState() stores (enPassantSquare & 0xFF), so -1 is saved as 255
            // and loadGameState() restores 255 instead of -1.
            BitBoard b = new BitBoard(10);
            int move = findMove(b, "g1f3");
            b.makeMove(move);
            b.undoMove(move);
            assertEquals(-1, b.getEnPassantSquare(), "en passant square after undo");
        }

        @Test
        @DisplayName("a sequence of 4 moves undone in reverse order returns to the start position")
        void multiMoveSequence() {
            BitBoard b = new BitBoard(10);
            Snapshot start = Snapshot.of(b);
            String[] line = {"e2e4", "d7d5", "e4d5", "d8d5"};
            int[] played = new int[line.length];
            for (int i = 0; i < line.length; i++) {
                played[i] = findMove(b, line[i]);
                b.makeMove(played[i]);
            }
            for (int i = line.length - 1; i >= 0; i--) b.undoMove(played[i]);

            assertArrayEquals(start.pieces(), Snapshot.of(b).pieces());
            assertTrue(b.isWhiteTurn);
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[D9] undo with no move history fails with a clear error, not an array crash")
        void undoWithoutHistory() {
            // Robustness requirement: calling undo on a fresh board should raise IllegalStateException.
            // Actual: ArrayIndexOutOfBoundsException from savedBoardState[-1].
            assertThrows(IllegalStateException.class, () -> new BitBoard(10).undoMove(0));
        }
    }
}
