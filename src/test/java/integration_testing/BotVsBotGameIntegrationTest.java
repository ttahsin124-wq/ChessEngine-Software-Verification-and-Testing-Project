package integration_testing;

import Board.BitBoard;
import Search.BotV1.Bot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.ToIntFunction;

import static integration_testing.IntegrationSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.START_FEN;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Purpose 5: a full bot vs bot game runs without error.
 *
 * Mirrors BotVsBotController.start() without the GUI: before each turn check whether the side to move
 * has legal moves (game over) and the 50-move rule (halfMoveClock >= 100), otherwise ask the bot for a
 * move and play it on the board. After every move the board is checked for consistency.
 *
 * The game is capped at MAX_PLIES so it always finishes (BitBoard has a fixed 2048-move history, D10).
 */
@Tag("integration")
@DisplayName("Integration 5 - full bot vs bot game")
class BotVsBotGameIntegrationTest {

    private static final int MAX_PLIES = 300;

    enum Result { CHECKMATE, STALEMATE, FIFTY_MOVE_DRAW, MOVE_LIMIT }

    record GameLog(Result result, int plies, List<String> moves) {}

    /** Plays one game; white uses {@code white}, black uses {@code black}. Fails the test on any illegal state. */
    private static GameLog playGame(ToIntFunction<BitBoard> white, ToIntFunction<BitBoard> black) {
        BitBoard board = fromFen(START_FEN);
        List<String> moves = new ArrayList<>();

        for (int ply = 0; ply < MAX_PLIES; ply++) {
            Outcome state = outcome(board);
            if (state == Outcome.CHECKMATE) return new GameLog(Result.CHECKMATE, ply, moves);
            if (state == Outcome.STALEMATE) return new GameLog(Result.STALEMATE, ply, moves);
            if (board.getHalfMoveClock() >= 100) return new GameLog(Result.FIFTY_MOVE_DRAW, ply, moves);

            List<Integer> legal = legalMoveInts(board);
            boolean whiteToMove = board.isWhiteTurn;
            int move = (whiteToMove ? white : black).applyAsInt(board);

            final int p = ply;
            assertTrue(legal.contains(move), () -> "ply " + (p + 1) + ": bot played illegal move "
                    + describe(move) + " after " + moves);

            board.makeMove(move);
            moves.add(describe(move));

            assertNotEquals(whiteToMove, board.isWhiteTurn, "turn did not change after ply " + (ply + 1));
            assertEquals(1, Long.bitCount(board.getWhiteKingBoard()), "white king missing/duplicated after " + moves);
            assertEquals(1, Long.bitCount(board.getBlackKingBoard()), "black king missing/duplicated after " + moves);
            assertEquals(0, board.getWhitePieces() & board.getBlackPieces(), "overlapping pieces after " + moves);
        }
        return new GameLog(Result.MOVE_LIMIT, MAX_PLIES, moves);
    }

    private static void report(String title, GameLog log) {
        System.out.println(title + " -> " + log.result() + " after " + log.plies() + " plies");
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    @DisplayName("BotV2 (depth 2) vs BotV2 (depth 3) completes without error")
    void botV2VsBotV2() {
        GameLog log = assertDoesNotThrow(() -> playGame(b -> botV2Move(b, 2), b -> botV2Move(b, 3)));
        report("BotV2 d2 vs BotV2 d3", log);
        assertTrue(log.plies() > 0);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    @DisplayName("BotV2 (depth 2) vs BotV1 (random) completes without error")
    void botV2VsBotV1() {
        GameLog log = assertDoesNotThrow(() -> playGame(b -> botV2Move(b, BOT_DEPTH), Bot::bestMove));
        report("BotV2 vs BotV1", log);
        assertTrue(log.plies() > 0);
    }

    @RepeatedTest(value = 10, name = "random game {currentRepetition}/{totalRepetitions}")
    @Timeout(value = 2, unit = TimeUnit.MINUTES)
    @DisplayName("BotV1 (random) vs BotV1 (random) completes without error")
    void botV1VsBotV1() {
        GameLog log = assertDoesNotThrow(() -> playGame(Bot::bestMove, Bot::bestMove));
        report("BotV1 vs BotV1", log);
        assertTrue(log.plies() > 0);
    }
}
