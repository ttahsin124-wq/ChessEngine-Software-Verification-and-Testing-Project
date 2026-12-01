package integration_testing;

import Board.BitBoard;
import Search.BotV1.Bot;
import Search.FenTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import testsupport.ChessTestSupport.Snapshot;

import java.util.List;
import java.util.stream.Stream;

import static integration_testing.IntegrationSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static testsupport.ChessTestSupport.*;

/**
 * Purpose 1: the bot only plays legal moves.
 * Bot + MoveGenerator + BitBoard: the bot searches on the real board, the generator is the oracle.
 */
@Tag("integration")
@DisplayName("Integration 1 - bot only plays legal moves")
class BotLegalMoveIntegrationTest {

    /** Every position of the engine's own FEN suite (start position, perft positions, castling, en passant...). */
    static Stream<String> suitePositions() { return Stream.of(FenTranslator.FENS); }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("suitePositions")
    @DisplayName("BotV2 move is one of the generated legal moves")
    void botV2PlaysLegalMove(String fen) {
        BitBoard board = fromFen(fen);
        List<Integer> legal = legalMoveInts(board);
        assumeFalse(legal.isEmpty(), "position has no legal moves (covered by the D6 tests)");

        int move = botV2Move(board, BOT_DEPTH);

        assertTrue(legal.contains(move),
                "BotV2 chose " + describe(move) + " which is not legal. Legal: " + legalMoveStrings(board));
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("suitePositions")
    @DisplayName("BotV2 search leaves the board exactly as it found it (make/undo integration)")
    void botV2SearchDoesNotCorruptBoard(String fen) {
        BitBoard board = fromFen(fen);
        assumeFalse(legalMoveInts(board).isEmpty());
        Snapshot before = Snapshot.of(board);

        botV2Move(board, BOT_DEPTH);

        Snapshot after = Snapshot.of(board);
        assertEquals(before.piecesString(), after.piecesString(), "piece bitboards changed during search");
        assertEquals(before.whiteTurn(), after.whiteTurn(), "side to move changed during search");
        assertEquals(List.of(before.wK(), before.wQ(), before.bK(), before.bQ()),
                List.of(after.wK(), after.wQ(), after.bK(), after.bQ()), "castling rights changed during search");
    }

    /**
     * D1 seen through the bot: BotV2 makes/undoes thousands of moves on the REAL game board.
     * undoMove restores "no en passant" as 255 instead of -1, so after one search the live board is corrupted.
     */
    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("suitePositions")
    @Tag("known-defect")
    @DisplayName("[D1] BotV2 search restores the en passant square of the game board")
    void botV2SearchRestoresEnPassant(String fen) {
        BitBoard board = fromFen(fen);
        assumeFalse(legalMoveInts(board).isEmpty());
        int before = board.getEnPassantSquare();

        botV2Move(board, BOT_DEPTH);

        assertEquals(before, board.getEnPassantSquare(), "D1: en passant square changed during search");
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @MethodSource("suitePositions")
    @DisplayName("Playing the BotV2 move on the board keeps the position valid")
    void botV2MoveCanBePlayed(String fen) {
        BitBoard board = fromFen(fen);
        assumeFalse(legalMoveInts(board).isEmpty());
        boolean whiteMoved = board.isWhiteTurn;

        int move = botV2Move(board, BOT_DEPTH);
        board.makeMove(move);

        assertNotEquals(whiteMoved, board.isWhiteTurn, "turn did not pass to the opponent");
        assertEquals(1, Long.bitCount(board.getWhiteKingBoard()), "white must have exactly one king");
        assertEquals(1, Long.bitCount(board.getBlackKingBoard()), "black must have exactly one king");
        assertEquals(0, board.getWhitePieces() & board.getBlackPieces(), "two pieces on the same square");
        // the side that just moved must not have left its own king in check
        board.isWhiteTurn = whiteMoved;
        assertFalse(sideToMoveInCheck(board), "bot move " + describe(move) + " leaves its own king in check");
    }

    @RepeatedTest(value = 50, name = "random move {currentRepetition}/{totalRepetitions}")
    @DisplayName("BotV1 (random) move from the start position is legal")
    void botV1PlaysLegalMove() {
        BitBoard board = fromFen(START_FEN);
        List<Integer> legal = legalMoveInts(board);
        int move = Bot.bestMove(board);
        assertTrue(legal.contains(move), "BotV1 chose " + describe(move) + " which is not legal");
    }

    @RepeatedTest(value = 20, name = "random move {currentRepetition}/{totalRepetitions}")
    @DisplayName("BotV1 (random) move in a tactical middlegame position is legal")
    void botV1PlaysLegalMoveKiwipete() {
        BitBoard board = fromFen("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1");
        List<Integer> legal = legalMoveInts(board);
        int move = Bot.bestMove(board);
        assertTrue(legal.contains(move), "BotV1 chose " + describe(move) + " which is not legal");
    }
}
