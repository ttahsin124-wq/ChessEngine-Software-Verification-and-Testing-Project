package memory_stress_endurance_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;
import Search.FenTranslator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static memory_stress_endurance_testing.MseSupport.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Memory testing: the heap in use (measured after garbage collection) must stop growing during long use.
 * A memory leak would show as heap that keeps rising with every search or game. Java's garbage collector makes
 * single measurements noisy, so the limits are broad (megabytes), not exact byte counts.
 */
@Tag("memory")
@DisplayName("Memory: heap use of the engine")
class MemoryTest {

    /** Allowed heap growth between the warm-up measurement and the end. Real leaks grow far beyond this. */
    private static final long MAX_GROWTH = 8L * 1024 * 1024;

    @Test
    @DisplayName("2,000 BotV2 searches (depth 2): heap does not keep growing")
    void searchesDoNotLeak() throws InterruptedException {
        String[] fens = FenTranslator.FENS;
        for (int i = 0; i < 200; i++) BotV2.bestMove(fromFen(fens[i % fens.length]), 2, 2);   // warm-up
        long before = usedHeapAfterGc();

        for (int i = 0; i < 2_000; i++) BotV2.bestMove(fromFen(fens[i % fens.length]), 2, 2);
        long after = usedHeapAfterGc();

        System.out.printf("[memory] 2,000 searches: heap %s -> %s (growth %s)%n", mb(before), mb(after), mb(after - before));
        assertTrue(after - before < MAX_GROWTH, "heap grew by " + mb(after - before) + " over 2,000 searches");
    }

    @Test
    @DisplayName("500 complete random games, a new board each game: heap does not keep growing")
    void gamesDoNotLeak() throws InterruptedException {
        Random rnd = new Random(SEED);
        for (int g = 0; g < 50; g++) playRandomGame(fromFen(testsupport.ChessTestSupport.START_FEN), rnd);   // warm-up
        long before = usedHeapAfterGc();

        for (int g = 0; g < 500; g++) playRandomGame(fromFen(testsupport.ChessTestSupport.START_FEN), rnd);
        long after = usedHeapAfterGc();

        System.out.printf("[memory] 500 games: heap %s -> %s (growth %s)%n", mb(before), mb(after), mb(after - before));
        assertTrue(after - before < MAX_GROWTH, "heap grew by " + mb(after - before) + " over 500 games");
    }

    @Test
    @DisplayName("Memory per board: each BitBoard costs under 16 KB (its fixed 2,048-move history is about 8 KB)")
    void memoryPerBoard() throws InterruptedException {
        int n = 20_000;
        List<BitBoard> boards = new ArrayList<>(n);
        long before = usedHeapAfterGc();
        for (int i = 0; i < n; i++) boards.add(new BitBoard(10));
        long after = usedHeapAfterGc();

        long perBoard = (after - before) / n;
        System.out.printf("[memory] %,d boards: %s, about %,d bytes per board%n", n, mb(after - before), perBoard);
        assertTrue(boards.size() == n);                     // keeps the boards reachable until after the measurement
        assertTrue(perBoard < 16 * 1024, "one BitBoard uses " + perBoard + " bytes");
    }
}
