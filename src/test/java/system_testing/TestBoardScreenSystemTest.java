package system_testing;

import Board.BitBoard;
import Controller.TestBitBoardController;
import Search.FenTranslator;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static system_testing.SystemTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * SYSTEM TESTS - "Test Interface" screen (developer tool opened from the start menu).
 *
 * Opens the real screen (views/test-bit-board.fxml + TestBitBoardController) the same way
 * TestBoardApplication does, and uses its FEN list and piece buttons like a user.
 */
@Tag("system")
@DisplayName("System - Test Interface screen") // eikhane duita testing hoy ekta check kore FEN list theke position bachai korle board e thik position dekhay ,arekta check kore piece er button chaple bitboard grid a thik ghor gula chinnito hoy
class TestBoardScreenSystemTest {

    private Screen screen;

    @BeforeAll
    static void startJavaFx() throws Exception {
        startApplicationToolkit();
    }

    @BeforeEach
    void openScreen() throws Exception { // screen khule notun board de
        screen = load("/views/test-bit-board.fxml");
        // same as TestBoardApplication.start()
        onFx(() -> ((TestBitBoardController) screen.controller()).setBoard(new BitBoard(10)));
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("ST-TB-01 choosing a position in the FEN list draws that position on the board")
    void fenListDrawsPosition() throws Exception { // list theke position bachai korle load e shei position dekhay
        ComboBox<String> fens = (ComboBox<String>) screen.root().lookup("#fenCombo");
        GridPane images = screen.grid("boardImagesGrid");
        String fen = FenTranslator.FENS[1];

        onFx(() -> fens.getSelectionModel().select(fen));   // the user picks the 2nd position in the list

        assertEquals(fen.split(" ")[0], shownPlacement(images));
    }

    @Test
    @DisplayName("ST-TB-02 the 'White Pawns' button marks the 8 white pawn squares (a2-h2) with 1")
    void whitePawnsButton() throws Exception { // white pawn button chaple a2-h2 te 1 dekhay
        Button whitePawns = onFx(() -> (Button) screen.root().lookupAll(".button").stream()
                .filter(n -> n instanceof Button b && "White Pawns".equals(b.getText()))
                .findFirst().orElseThrow());
        GridPane bits = screen.grid("boardGrid");

        onFx(whitePawns::fire);

        Set<String> marked = onFx(() -> {
            Set<String> s = new TreeSet<>();
            for (Node n : bits.getChildren()) {
                if (n instanceof Label l && "1".equals(l.getText())) {
                    int row = GridPane.getRowIndex(l), col = GridPane.getColumnIndex(l);
                    s.add("" + (char) ('a' + col) + (char) ('1' + (7 - row)));
                }
            }
            return s;
        });
        assertEquals(Set.of("a2", "b2", "c2", "d2", "e2", "f2", "g2", "h2"), marked); // check kore button chaple thik ghor chinnito hoy kina
    }
}
