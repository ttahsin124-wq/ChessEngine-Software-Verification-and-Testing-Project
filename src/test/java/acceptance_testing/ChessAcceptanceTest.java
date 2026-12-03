package acceptance_testing;

import Board.BitBoard;
import MoveGenerator.PrecomputeMasks;
import Search.BotV2.BotV2;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Acceptance tests: each @Nested class is one user story, each test is one acceptance criterion
 * written as Given / When / Then. They use only what a player can do or see (start a game, play moves,
 * see whose turn it is, see check / checkmate / stalemate, get a bot reply), not engine internals.
 * See ACCEPTANCE_TESTING.md.
 */
@Tag("acceptance")
@DisplayName("Acceptance: chess engine user stories")
class ChessAcceptanceTest {

    /** The Player VS Bot screen searches 5 plies; 3 uses the same code path and keeps the suite fast. */
    private static final int BOT_DEPTH = 3;

    // ------------------------------------------------------------------ player-level helpers

    /** Plays a space-separated list of moves; fails if any of them is refused. */
    private static BitBoard play(String fen, String moves) {
        BitBoard board = fromFen(fen);
        for (String m : moves.trim().split("\\s+")) board.makeMove(findMove(board, m));
        return board;
    }

    private static boolean kingAttacked(BitBoard b, boolean white) {
        long king = white ? b.getWhiteKingBoard() : b.getBlackKingBoard();
        return PrecomputeMasks.isSquareAttacked(b, Long.numberOfTrailingZeros(king), white);
    }

    private static boolean inCheck(BitBoard b) { return kingAttacked(b, b.isWhiteTurn); }

    private static boolean isCheckmate(BitBoard b) { return legalMoves(b).getSize() == 0 && inCheck(b); }

    private static boolean isStalemate(BitBoard b) { return legalMoves(b).getSize() == 0 && !inCheck(b); }

    private static boolean has(long bitboard, String square) { return ((bitboard >>> sq(square)) & 1L) != 0; }

    private static String botReply(BitBoard board) {
        BotV2.bestMove(board, BOT_DEPTH, BOT_DEPTH);
        return toUci(BotV2.getBestMove());
    }

    // ------------------------------------------------------------------ US1

    @Nested
    @DisplayName("US1: As a player I can start a new game")
    class StartNewGame {

        @Test
        @DisplayName("Given a new game, then white moves first and has the 20 standard opening moves")
        void newGameHasStandardSetup() {
            BitBoard board = fromFen(START_FEN);

            assertTrue(board.isWhiteTurn);
            assertEquals(20, legalMoves(board).getSize());
            assertTrue(board.isWhiteKingCastle() && board.isWhiteQueenCastle()
                    && board.isBlackKingCastle() && board.isBlackQueenCastle(), "all castling rights at start");
            assertFalse(inCheck(board));
        }

        @Test
        @DisplayName("Given a new game, when white plays e2e4, then the pawn is on e4 and it is black's turn")
        void turnsAlternate() {
            BitBoard board = play(START_FEN, "e2e4");

            assertFalse(board.isWhiteTurn);
            assertTrue(has(board.getWhitePawnBoard(), "e4"));
            assertFalse(has(board.getWhitePawnBoard(), "e2"));
        }
    }

    // ------------------------------------------------------------------ US2

    @Nested
    @DisplayName("US2: As a player I can only make legal moves")
    class OnlyLegalMoves {

        @ParameterizedTest(name = "{1}: {2} is refused")
        @CsvSource(delimiter = '|', value = {
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1 | pawn moves three squares     | e2e5",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1 | bishop jumps over a pawn     | f1c4",
                "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1 | black moves on white's turn  | e7e5",
                "4k3/8/8/8/8/8/5r2/4K3 w - - 0 1                          | king steps into check        | e1e2",
                "4k3/4r3/8/8/8/8/4B3/4K3 w - - 0 1                        | pinned bishop leaves the pin | e2d3",
        })
        @DisplayName("Given an illegal move, then the game does not offer it")
        void illegalMoveIsRefused(String fen, String description, String move) {
            assertFalse(legalMoveStrings(fromFen(fen.trim())).contains(move.trim()), description);
        }

        @Test
        @DisplayName("Given my king is in check, then every move I am offered gets out of check")
        void mustAnswerCheck() {
            String fen = "4k3/8/8/8/8/8/3PPP2/r3K3 w - - 0 1";            // black rook a1 checks along rank 1
            assertTrue(inCheck(fromFen(fen)));

            for (String m : legalMoveStrings(fromFen(fen))) {
                assertFalse(kingAttacked(play(fen, m), true), m + " leaves the white king in check");
            }
        }
    }

    // ------------------------------------------------------------------ US3

    @Nested
    @DisplayName("US3: As a player I can use the special chess rules")
    class SpecialRules {

        @Test
        @DisplayName("Given the path is clear, when I castle king side, then king is on g1 and rook on f1")
        void castleKingSide() {
            BitBoard board = play("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", "e1g1");

            assertTrue(has(board.getWhiteKingBoard(), "g1"));
            assertTrue(has(board.getWhiteRookBoard(), "f1"));
            assertFalse(board.isWhiteKingCastle() || board.isWhiteQueenCastle(), "white loses both castling rights");
        }

        @Test
        @DisplayName("Given the path is clear, when I castle queen side, then king is on c1 and rook on d1")
        void castleQueenSide() {
            BitBoard board = play("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", "e1c1");

            assertTrue(has(board.getWhiteKingBoard(), "c1"));
            assertTrue(has(board.getWhiteRookBoard(), "d1"));
        }

        @Test
        @DisplayName("Given my king would pass an attacked square, then castling is not offered")
        void noCastlingThroughCheck() {
            assertFalse(legalMoveStrings(fromFen("4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1")).contains("e1g1"));
        }

        @Test
        @DisplayName("Given black just played d7d5 next to my e5 pawn, when I capture en passant, then the d5 pawn is gone")
        void enPassant() {
            BitBoard board = play(START_FEN, "e2e4 a7a6 e4e5 d7d5 e5d6");

            assertTrue(has(board.getWhitePawnBoard(), "d6"));
            assertFalse(has(board.getBlackPawnBoard(), "d5"), "captured pawn must be removed");
        }

        @ParameterizedTest(name = "promotion to {1}")
        @CsvSource({"a7a8q, queen", "a7a8n, knight", "a7a8r, rook", "a7a8b, bishop"})
        @DisplayName("Given my pawn reaches the last rank, then I can choose the promotion piece")
        void promotion(String move, String piece) {
            BitBoard board = play("8/P6k/8/8/8/8/8/K7 w - - 0 1", move);

            long target = switch (piece) {
                case "queen" -> board.getWhiteQueenBoard();
                case "knight" -> board.getWhiteKnightBoard();
                case "rook" -> board.getWhiteRookBoard();
                default -> board.getWhiteBishopBoard();
            };
            assertTrue(has(target, "a8"), piece + " must stand on a8");
            assertFalse(has(board.getWhitePawnBoard(), "a8"), "the pawn must be replaced");
        }
    }

    // ------------------------------------------------------------------ US4

    @Nested
    @DisplayName("US4: As a player I see when the game is over")
    class GameOver {

        @Test
        @DisplayName("Given Fool's mate is played, then white is checkmated")
        void foolsMate() {
            assertTrue(isCheckmate(play(START_FEN, "f2f3 e7e5 g2g4 d8h4")));
        }

        @Test
        @DisplayName("Given Scholar's mate is played, then black is checkmated")
        void scholarsMate() {
            assertTrue(isCheckmate(play(START_FEN, "e2e4 e7e5 f1c4 b8c6 d1h5 g8f6 h5f7")));
        }

        @Test
        @DisplayName("Given the side to move has no legal move and is not in check, then it is stalemate, not checkmate")
        void stalemate() {
            BitBoard board = fromFen("k7/8/1Q6/8/8/8/8/K7 b - - 0 1");
            assertTrue(isStalemate(board));
            assertFalse(isCheckmate(board));
        }

        @Test
        @DisplayName("Given a check that can be blocked, then the game is not over")
        void checkIsNotMate() {
            BitBoard board = play(START_FEN, "e2e4 f7f6 d1h5");
            assertTrue(inCheck(board));
            assertFalse(isCheckmate(board), "g7g6 blocks the check");
        }
    }

    // ------------------------------------------------------------------ US5

    @Nested
    @DisplayName("US5: As a player I can play against the bot")
    class PlayAgainstBot {

        @ParameterizedTest(name = "after {0}")
        @CsvSource({"e2e4", "d2d4", "g1f3", "e2e4 e7e5 g1f3"})
        @DisplayName("Given I made my move, then the bot answers with a legal move within 5 seconds")
        void botRepliesLegallyAndInTime(String myMoves) {
            BitBoard board = play(START_FEN, myMoves);
            List<String> legal = legalMoveStrings(board);

            String reply = assertTimeoutPreemptively(Duration.ofSeconds(5), () -> botReply(board));
            assertTrue(legal.contains(reply), "bot played illegal move " + reply);
        }

        @Test
        @DisplayName("Given I leave my queen unprotected, then the bot takes it")
        void botTakesHangingQueen() {
            // black rook d3 can take the undefended white queen on d5
            assertEquals("d3d5", botReply(fromFen("4k3/8/8/3Q4/8/3r4/8/4K3 b - - 0 1")));
        }

        @Test
        @DisplayName("Given the bot has mate in one, then it plays the mating move")
        void botMatesInOne() {
            BitBoard board = fromFen("6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1");
            board.makeMove(findMove(board, botReply(board)));
            assertTrue(isCheckmate(board));
        }
    }

    // ------------------------------------------------------------------ US6

    @Nested
    @DisplayName("US6: As a developer I can load any position from FEN")
    class LoadPosition {

        @Test
        @DisplayName("Given a FEN with black to move and limited castling, then the board shows exactly that")
        void fenIsLoaded() {
            BitBoard board = fromFen("r3k2r/8/8/8/4P3/8/8/R3K2R b Kq e3 0 1");

            assertFalse(board.isWhiteTurn);
            assertTrue(board.isWhiteKingCastle());
            assertFalse(board.isWhiteQueenCastle());
            assertFalse(board.isBlackKingCastle());
            assertTrue(board.isBlackQueenCastle());
            assertTrue(has(board.getWhitePawnBoard(), "e4"));
            assertTrue(has(board.getBlackRookBoard(), "a8") && has(board.getBlackRookBoard(), "h8"));
        }
    }
}
