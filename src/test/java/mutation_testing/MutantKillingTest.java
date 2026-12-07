package mutation_testing;

import Board.BitBoard;
import Search.BotV2.BotV2;
import Search.FenTranslator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Tests added BECAUSE OF mutation testing (see MUTATION_TESTING.md).
 *
 * The first PIT run showed mutants that survived because no existing test checked the behaviour.
 * Each test below describes correct behaviour of the ORIGINAL code (so it passes) and fails when
 * the mutant named in its display name is applied (so the mutant is now killed).
 */
@DisplayName("Mutation testing - tests that kill surviving mutants")
class MutantKillingTest {

    @Test
    @DisplayName("M1 FenTranslator: loading a FEN without en passant into a used board clears the old en passant square")
    void fenClearsOldEnPassantSquare() {
        // Mutant killed: FenTranslator.translate line 103 - removed call to setEnPassantSquare(-1)
        // (the Test Interface screen loads one FEN after another into the SAME board)
        BitBoard board = fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1");
        assertNotEquals(-1, board.getEnPassantSquare(), "precondition: en passant square is set");

        FenTranslator.translate("4k3/8/8/8/8/8/8/4K3 w - - 0 1", board);

        assertEquals(-1, board.getEnPassantSquare());
    }

    @Test
    @DisplayName("M2 BotV2: the bot wins material - white rook takes an undefended knight")
    void botCapturesHangingPiece() { // ei test check kore bot piece er man bujhe kina,pit dekhiyechilo bot er scpre er hishab muche dileo kuno test dhorena ,so ei test ekhon sheta dhore
        BitBoard board = fromFen("4k3/7n/8/8/8/8/P7/1N2K2R w - - 0 1");
        BotV2.bestMove(board, 2, 2);
        assertEquals("h1h7", toUci(BotV2.getBestMove()));
    }

    @Test
    @DisplayName("M2b BotV2: black also wins material - black rook takes an undefended knight")
    void blackBotCapturesHangingPiece() {
        // same idea for black: the mutant would play the first generated move (a pawn move a7-a5)
        BitBoard board = fromFen("4k2r/p7/8/8/8/8/8/4K2N b - - 0 1");
        BotV2.bestMove(board, 2, 2);
        assertEquals("h8h1", toUci(BotV2.getBestMove()));
    }

    @Test
    @DisplayName("M3 PrecomputeMasks: a pawn next to an enemy pawn on the king's rank may still capture the piece behind it")
    void enPassantPinCheckDoesNotBlockNormalCapture() { // bishesh ghore pawn k jete de na kintu opponent er pawn thkle sheta kill korte pare ei test dara eta clear howa jay j engine ei jinishta bujhe
        // Mutant killed: PrecomputeMasks.calculatePinnedMask line 82 - "destination occupied by an enemy" check removed.
        // Rank 5: white king a5, white pawn d5, black pawn e5, black rook h5 (two pawns between king and rook,
        // so nothing is pinned). A black knight stands on e6. dxe6 is a normal legal capture.
        BitBoard board = fromFen("4k3/8/4n3/K2Pp2r/8/8/8/8 w - - 0 1");
        List<String> moves = movesFrom(board, "d5");
        assertTrue(moves.contains("d5e6"), "d5xe6 must be legal, moves from d5 were " + moves);
        assertTrue(moves.contains("d5d6"), "d5-d6 must be legal, moves from d5 were " + moves);
    }
}
