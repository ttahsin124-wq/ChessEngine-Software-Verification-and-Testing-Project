package memory_stress_endurance_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;
import Search.FenTranslator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static memory_stress_endurance_testing.MseSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Endurance testing: the engine keeps working correctly when it is used for a long time without a restart,
 * i.e. many complete games in a row and long bot-vs-bot sessions. Errors that only show up after many moves
 * (drifting state, corrupted history, slow corruption of the board) are the target.
 */
@Tag("endurance")
@DisplayName("Endurance: long-running use of the engine")
class EnduranceTest {

    private static final int GAMES = 1_000;

    @Test
    @DisplayName("1,000 random games in a row: every position stays consistent and every game undoes back to its start")
    void thousandRandomGames() {
        Random rnd = new Random(SEED);
        long plies = 0;
        int longest = 0, noMoves = 0, fiftyMove = 0;
        for (int g = 0; g < GAMES; g++) {
            BitBoard b = fromFen(START_FEN);
            String start = state(b);
            Game game = playRandomGame(b, rnd);

            List<Integer> moves = game.moves();
            for (int i = moves.size() - 1; i >= 0; i--) b.undoMove(moves.get(i));
            assertEquals(start, state(b), "game " + g + " did not undo back to the start position");

            plies += moves.size();
            longest = Math.max(longest, moves.size());
            if (game.end() == End.NO_MOVES) noMoves++; else fiftyMove++;
        }
        System.out.printf("[endurance] %d games, %d plies, longest game %d plies, ended by no moves %d / 50-move rule %d%n",
                GAMES, plies, longest, noMoves, fiftyMove);
    }

    @Test
    @DisplayName("One board reused for 200 games (play, then undo everything): no state drifts between games")
    void oneBoardReusedForManyGames() {
        Random rnd = new Random(SEED + 1);
        BitBoard b = fromFen(START_FEN);
        String start = state(b);
        List<String> startMoves = legalMoveStrings(b).stream().sorted().toList();
        for (int g = 0; g < 200; g++) {
            Game game = playRandomGame(b, rnd);
            for (int i = game.moves().size() - 1; i >= 0; i--) b.undoMove(game.moves().get(i));
            assertEquals(start, state(b), "state drifted after game " + g);
            assertEquals(startMoves, legalMoveStrings(b).stream().sorted().toList(), "legal moves changed after game " + g);
        }
    }

    @Test
    @DisplayName("Bot-vs-bot session: 10 complete BotV2 games (depth 2 vs depth 1), every bot move legal")
    void botVsBotSession() {
        String[] starts = FenTranslator.FENS;
        int totalPlies = 0;
        for (int g = 0; g < 10; g++) {
            BitBoard b = fromFen(starts[g * 7 % starts.length]);
            int plies = 0;
            // same loop as BotVsBotController.start(): stop on 50-move rule or when the side to move has no moves
            while (b.getHalfMoveClock() < 100 && legalMoves(b).getSize() > 0 && plies < 600) {
                int depth = b.isWhiteTurn ? 2 : 1;
                BotV2.bestMove(b, depth, depth);
                int move = BotV2.getBestMove();
                assertTrue(legalMoveStrings(b).contains(toUci(move)),
                        "game " + g + ", ply " + plies + ": bot played illegal move " + toUci(move));
                b.makeMove(move);
                plies++;
                assertNull(inconsistency(b), "game " + g + ", ply " + plies);
            }
            totalPlies += plies;
        }
        System.out.printf("[endurance] bot-vs-bot session: 10 games, %d plies%n", totalPlies);
    }
}
