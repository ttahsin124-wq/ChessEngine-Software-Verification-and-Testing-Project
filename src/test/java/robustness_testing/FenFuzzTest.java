package robustness_testing;

import Board.BitBoard;
import Search.FenTranslator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static robustness_testing.RobustnessSupport.*;
import static testsupport.ChessTestSupport.START_FEN;
import static testsupport.ChessTestSupport.fromFen;

/**
 * Fuzz testing of the FEN reader (FenTranslator.translate): 10,000 generated inputs.
 *
 * Requirement for robust input handling: for EVERY input the reader either
 *   - loads a possible position, or
 *   - rejects the input with an IllegalArgumentException (a clear "invalid FEN" error).
 * Any other exception (crash) or a silently loaded impossible board is a robustness defect.
 */
@DisplayName("Robustness: FEN reader fuzz testing (10,000 inputs)")
class FenFuzzTest {

    static final int INPUTS = 10_000;
    static Campaign campaign;

    @BeforeAll
    static void runCampaign() {
        campaign = run(generate(INPUTS));
        System.out.printf("[fuzz] %d inputs, seed %d: %s%n", campaign.total, SEED, campaign.outcomes);
        campaign.perStrategy.forEach((k, v) -> System.out.printf("[fuzz]   %-17s %s%n", k, v));
        System.out.println("[fuzz] crashes:" + campaign.crashReport());
        System.out.println("[fuzz] silently accepted impossible boards:" + campaign.silentReport());
    }

    @Test
    @DisplayName("oracle check: every reference FEN of the project loads as a possible position")
    void referenceFensAreValid() {
        // Makes sure the oracle itself is right: real positions must never be reported as broken.
        for (String fen : FenTranslator.FENS) {
            assertEquals(List.of(), problems(fromFen(fen)), fen);
        }
    }

    @Test
    @DisplayName("the fuzzer is reproducible: the same seed gives the same inputs")
    void fuzzerIsReproducible() {
        assertEquals(generate(200), generate(200));
        assertEquals(INPUTS, campaign.total);
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R1] no input makes the FEN reader crash with an unexpected exception")
    void noCrashes() {
        assertEquals(0, campaign.outcomes.get(Outcome.CRASHED),
                "inputs that crashed the reader (expected: IllegalArgumentException with a clear message):" + campaign.crashReport());
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R2] no input is silently loaded as an impossible position")
    void noSilentlyAcceptedImpossibleBoards() {
        assertEquals(0, campaign.outcomes.get(Outcome.ACCEPTED_INVALID),
                "inputs accepted without an error although the board is impossible:" + campaign.silentReport());
    }

    @Test
    @Tag("known-defect")
    @DisplayName("[R3] a rejected FEN leaves the board unchanged (no half-loaded board)")
    void failedLoadLeavesBoardUnchanged() {
        // The Test Interface screen loads FENs into the board that is on screen.
        // The pieces of this FEN are fine, only the en passant field "z9" is wrong.
        BitBoard board = fromFen(START_FEN);
        long[] before = board.getBoard().clone();
        try {
            FenTranslator.translate("4k3/8/8/8/8/8/8/4K3 b - z9 0 1", board);
        } catch (RuntimeException expectedRejection) {
            // rejecting is correct; what matters is the state afterwards
        }
        assertArrayEquals(before, board.getBoard(), "the pieces were replaced although the FEN was rejected");
        assertTrue(board.isWhiteTurn, "the side to move was changed although the FEN was rejected");
    }
}
