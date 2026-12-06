package concurrency_testing;

import Board.BitBoard;
import javafx.application.Platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

/**
 * Helpers for the concurrency tests. The screens themselves are opened with system_testing.SystemTestSupport.
 *
 * The key trick: a race only shows up when one thread is slow at the wrong moment. Instead of hoping for bad luck,
 * the tests make the JavaFX thread "busy" on purpose (holdFxThread) while the game's background thread works.
 * That is exactly what happens on a slow PC or while the window is being resized, but now it happens every run.
 */
final class ConcurrencySupport {

    private ConcurrencySupport() {}

    /** Exceptions thrown by UI updates on the JavaFX thread (they never reach the test thread by themselves). */
    static final List<Throwable> FX_ERRORS = new CopyOnWriteArrayList<>();

    /** Call ON the JavaFX thread: records every exception a queued UI update throws. */
    static void recordFxErrors() {
        FX_ERRORS.clear();
        Thread.currentThread().setUncaughtExceptionHandler((t, e) -> FX_ERRORS.add(e));
    }

    /**
     * Call ON the JavaFX thread: keeps it busy until {@code done} is true or {@code millis} have passed.
     * UI updates queued with Platform.runLater meanwhile wait, like on a slow or busy UI.
     */
    static void holdFxThread(BooleanSupplier done, long millis) throws InterruptedException {
        if (!Platform.isFxApplicationThread()) throw new IllegalStateException("must run on the JavaFX thread");
        long deadline = System.currentTimeMillis() + millis;
        while (!done.getAsBoolean() && System.currentTimeMillis() < deadline) Thread.sleep(10);
    }

    /** The position of a BitBoard as the first FEN field, using the same square mapping as BoardDisplay. */
    static String placementOf(BitBoard b) {
        long[] boards = {b.getWhitePawnBoard(), b.getWhiteKnightBoard(), b.getWhiteBishopBoard(), b.getWhiteRookBoard(),
                b.getWhiteQueenBoard(), b.getWhiteKingBoard(), b.getBlackPawnBoard(), b.getBlackKnightBoard(),
                b.getBlackBishopBoard(), b.getBlackRookBoard(), b.getBlackQueenBoard(), b.getBlackKingBoard()};
        String letters = "PNBRQKpnbrqk";
        StringBuilder sb = new StringBuilder();
        for (int row = 0; row < 8; row++) {
            int empty = 0;
            for (int col = 0; col < 8; col++) {
                int index = (7 - row) * 8 + (7 - col);
                char c = '.';
                for (int p = 0; p < 12; p++) if (((boards[p] >>> index) & 1) == 1) c = letters.charAt(p);
                if (c == '.') { empty++; continue; }
                if (empty > 0) { sb.append(empty); empty = 0; }
                sb.append(c);
            }
            if (empty > 0) sb.append(empty);
            if (row < 7) sb.append('/');
        }
        return sb.toString();
    }

    /** The live thread whose stack is inside the given class (e.g. the Bot-vs-Bot game thread), or null. */
    static Thread threadRunning(String className) {
        for (var entry : Thread.getAllStackTraces().entrySet())
            for (StackTraceElement frame : entry.getValue())
                if (frame.getClassName().equals(className)) return entry.getKey();
        return null;
    }
}
