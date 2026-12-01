package system_testing;

import Controller.Loader.ImageLoader;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.security.Permission;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test harness for the system tests.
 *
 * The system tests run the REAL application screens (the same FXML views and controllers the
 * user sees) and interact with them only the way a user does: clicking squares and buttons and
 * reading what is shown (pieces on the board, labels, pop-up messages).
 *
 * Two things are done behind the scenes so the tests can run inside Gradle:
 *  1. The JavaFX toolkit is started once, without opening the main window.
 *  2. When the game ends, the application calls System.exit(0). That would kill the test run,
 *     so an "exit guard" intercepts the call from the JavaFX thread and records it instead
 *     (the tests then check that the application DID try to close).
 */
public final class SystemTestSupport {

    public static final String START_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR";

    /** How long the bot may think before a test gives up (BotV2 searches 5 plies with no pruning). */
    public static final long BOT_TIMEOUT_SECONDS = 180;

    private static final AtomicInteger EXIT_ATTEMPTS = new AtomicInteger();
    private static boolean started = false;

    private SystemTestSupport() {}

    // ------------------------------------------------------------------ JavaFX start-up

    /** Kept in a field so the logging setting below is not garbage-collected. */
    private static final java.util.logging.Logger JAVAFX_LOG = java.util.logging.Logger.getLogger("javafx");

    /** Starts JavaFX (once per test run) and installs the exit guard. */
    public static synchronized void startApplicationToolkit() throws Exception {
        if (started) return;
        // Hide the harmless start-up warning "Unsupported JavaFX configuration: classes were loaded from
        // 'unnamed module'" (Gradle runs tests on the classpath, the application itself runs as a module).
        JAVAFX_LOG.setLevel(java.util.logging.Level.SEVERE);
        installQuietGameStop();
        CompletableFuture<Void> ready = new CompletableFuture<>();
        try {
            Platform.startup(() -> ready.complete(null));
        } catch (IllegalStateException alreadyRunning) {
            ready.complete(null);
        }
        ready.get(30, TimeUnit.SECONDS);
        Platform.setImplicitExit(false);
        installExitGuard();
        started = true;
    }

    /**
     * The Bot-vs-Bot game runs in an endless thread with no Stop button. After each test the harness stops it
     * by giving the controller an empty board, so the thread ends with a NullPointerException. That is expected
     * clean-up, not a failure, so it is not printed. Any other uncaught exception is printed as usual.
     */
    private static void installQuietGameStop() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            boolean intentionalStop = error instanceof NullPointerException
                    && java.util.Arrays.stream(error.getStackTrace())
                    .anyMatch(f -> f.getClassName().equals("Controller.BotVsBotController"));
            if (!intentionalStop) {
                System.err.print("Exception in thread \"" + thread.getName() + "\" ");
                error.printStackTrace();
            }
        });
    }

    @SuppressWarnings("removal")
    private static void installExitGuard() {
        System.setSecurityManager(new SecurityManager() {
            @Override
            public void checkPermission(Permission perm) { /* allow everything */ }

            @Override
            public void checkExit(int status) {
                if (Platform.isFxApplicationThread()) {
                    EXIT_ATTEMPTS.incrementAndGet();
                    throw new SecurityException("System test: application tried to exit with status " + status);
                }
            }
        });
    }

    /** Number of times the application has tried to close itself (System.exit) so far. */
    public static int exitAttempts() {
        return EXIT_ATTEMPTS.get();
    }

    /** Waits until the application has tried to close itself more than {@code before} times. */
    public static boolean waitForExitAttempt(int before, long seconds) throws InterruptedException {
        long deadline = System.currentTimeMillis() + seconds * 1000;
        while (System.currentTimeMillis() < deadline) {
            if (EXIT_ATTEMPTS.get() > before) return true;
            Thread.sleep(100);
        }
        return false;
    }

    // ------------------------------------------------------------------ running on the UI thread

    /** Runs {@code action} on the JavaFX thread and returns its result. */
    public static <T> T onFx(Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.call());
            } catch (Throwable t) {
                result.completeExceptionally(t);
            }
        });
        return result.get(BOT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    public static void onFx(Runnable action) throws Exception {
        onFx(() -> { action.run(); return null; });
    }

    /** Waits until every UI update that is already queued has been drawn. */
    public static void flushFx() throws Exception {
        onFx(() -> null);
        onFx(() -> null);
    }

    /** Waits until the controller's background worker has finished everything queued (e.g. the bot's reply). */
    public static void waitForWorker(ExecutorService worker) throws Exception {
        worker.submit(() -> { }).get(BOT_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        flushFx();
    }

    // ------------------------------------------------------------------ loading a screen

    /** A loaded application screen: its root node and its controller. */
    public record Screen(Parent root, Object controller) {
        public Label label(String fxId) {
            return (Label) root.lookup("#" + fxId);
        }

        public String text(String fxId) throws Exception {
            return onFx(() -> label(fxId).getText());
        }

        public GridPane grid(String fxId) {
            return (GridPane) root.lookup("#" + fxId);
        }
    }

    /** Loads an FXML view exactly like the application does (same file, same controller). */
    public static Screen load(String fxmlPath) throws Exception {
        return onFx(() -> {
            FXMLLoader loader = new FXMLLoader(SystemTestSupport.class.getResource(fxmlPath));
            Parent root = loader.load();
            new Scene(root);   // attach to a scene (not shown on screen) so lookups and CSS work
            root.applyCss();   // create the controls' skins, as showing the window would
            root.layout();
            return new Screen(root, loader.getController());
        });
    }

    /** Reads a private field of a controller (used only for set-up / synchronisation, never as a test oracle). */
    @SuppressWarnings("unchecked")
    public static <T> T field(Object controller, String name) throws Exception {
        var f = controller.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return (T) f.get(controller);
    }

    // ------------------------------------------------------------------ the chess board on screen

    /** The 8x8 squares of a board GridPane, indexed [row][col] with row 0 = rank 8 and col 0 = file a. */
    public static StackPane[][] squaresOf(GridPane grid) {
        StackPane[][] squares = new StackPane[8][8];
        for (Node n : grid.getChildren()) {
            Integer r = GridPane.getRowIndex(n);
            Integer c = GridPane.getColumnIndex(n);
            if (n instanceof StackPane sp) {
                squares[r == null ? 0 : r][c == null ? 0 : c] = sp;
            }
        }
        return squares;
    }

    /** "e4" -> {row, col} on screen. */
    public static int[] rowCol(String square) {
        int file = square.charAt(0) - 'a';
        int rank = square.charAt(1) - '1';
        return new int[]{7 - rank, file};
    }

    public static StackPane squareAt(GridPane grid, String square) {
        int[] rc = rowCol(square);
        return squaresOf(grid)[rc[0]][rc[1]];
    }

    /** Clicks a square with the primary mouse button, like the user does. */
    public static void click(GridPane grid, String square) throws Exception {
        onFx(() -> {
            StackPane target = squareAt(grid, square);
            Event.fireEvent(target, new MouseEvent(MouseEvent.MOUSE_CLICKED,
                    40, 40, 40, 40, MouseButton.PRIMARY, 1,
                    false, false, false, false,
                    true, false, false, true, false, true, null));
        });
    }

    /** Clicks a button, like the user does. */
    public static void clickButton(Button button) throws Exception {
        onFx(() -> Event.fireEvent(button, new MouseEvent(MouseEvent.MOUSE_CLICKED,
                5, 5, 5, 5, MouseButton.PRIMARY, 1,
                false, false, false, false,
                true, false, false, true, false, true, null)));
    }

    private static Map<Image, Character> pieceImages() {
        Map<Image, Character> m = new IdentityHashMap<>();
        m.put(ImageLoader.whitePawnImg, 'P');
        m.put(ImageLoader.whiteKnightImg, 'N');
        m.put(ImageLoader.whiteBishopImg, 'B');
        m.put(ImageLoader.whiteRookImg, 'R');
        m.put(ImageLoader.whiteQueenImg, 'Q');
        m.put(ImageLoader.whiteKingImg, 'K');
        m.put(ImageLoader.blackPawnImg, 'p');
        m.put(ImageLoader.blackKnightImg, 'n');
        m.put(ImageLoader.blackBishopImg, 'b');
        m.put(ImageLoader.blackRookImg, 'r');
        m.put(ImageLoader.blackQueenImg, 'q');
        m.put(ImageLoader.blackKingImg, 'k');
        return m;
    }

    /** The piece shown on a square: 'P','n',... ; '.' if empty ; '?' if more than one image is drawn there. */
    public static char pieceOn(GridPane grid, String square) throws Exception {
        return onFx(() -> pieceOnFx(squareAt(grid, square)));
    }

    private static char pieceOnFx(StackPane sq) {
        if (sq.getChildren().isEmpty()) return '.';
        if (sq.getChildren().size() > 1) return '?';
        Node n = sq.getChildren().get(0);
        if (!(n instanceof ImageView iv)) return '?';
        Character c = pieceImages().get(iv.getImage());
        return c == null ? '?' : c;
    }

    /** What the screen shows, as the first field of a FEN string, e.g. "rnbqkbnr/pppppppp/8/...". */
    public static String shownPlacement(GridPane grid) throws Exception {
        return onFx(() -> {
            StackPane[][] squares = squaresOf(grid);
            StringBuilder sb = new StringBuilder();
            for (int row = 0; row < 8; row++) {
                int empty = 0;
                for (int col = 0; col < 8; col++) {
                    char c = pieceOnFx(squares[row][col]);
                    if (c == '.') { empty++; continue; }
                    if (empty > 0) { sb.append(empty); empty = 0; }
                    sb.append(c);
                }
                if (empty > 0) sb.append(empty);
                if (row < 7) sb.append('/');
            }
            return sb.toString();
        });
    }

    /** Squares currently highlighted with the given CSS class (e.g. "after-available-position"). */
    public static java.util.Set<String> squaresWithStyle(GridPane grid, String styleClass) throws Exception {
        return onFx(() -> {
            java.util.Set<String> result = new java.util.TreeSet<>();
            StackPane[][] squares = squaresOf(grid);
            for (int row = 0; row < 8; row++)
                for (int col = 0; col < 8; col++)
                    if (squares[row][col].getStyleClass().contains(styleClass))
                        result.add("" + (char) ('a' + col) + (char) ('1' + (7 - row)));
            return result;
        });
    }

    // ------------------------------------------------------------------ pop-up messages

    /** A message box shown by the application. */
    public record Message(String header, String content) {}

    /**
     * Waits for the application to show a message box, reads it, and presses its OK button
     * (like the user would). Returns null if no message appears in time.
     */
    public static Message waitForMessageAndPressOk(long seconds) throws Exception {
        long deadline = System.currentTimeMillis() + seconds * 1000;
        while (System.currentTimeMillis() < deadline) {
            Message m = onFx(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof Stage s && s.isShowing() && s.getScene() != null
                            && findDialogPane(s.getScene().getRoot()) != null) {
                        DialogPane pane = findDialogPane(s.getScene().getRoot());
                        Message msg = new Message(pane.getHeaderText(), pane.getContentText());
                        Node ok = pane.lookupButton(ButtonType.OK);
                        if (ok instanceof Button b) b.fire(); else s.close();
                        return msg;
                    }
                }
                return null;
            });
            if (m != null) return m;
            Thread.sleep(100);
        }
        return null;
    }

    /** A message box's window wraps its DialogPane in another root node, so search the scene graph. */
    private static DialogPane findDialogPane(Node node) {
        if (node instanceof DialogPane pane) return pane;
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                DialogPane found = findDialogPane(child);
                if (found != null) return found;
            }
        }
        return null;
    }
}
