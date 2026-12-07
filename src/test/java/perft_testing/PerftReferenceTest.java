package perft_testing;

import Search.Perft;

import Board.BitBoard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static testsupport.ChessTestSupport.*;

/**
 * Perft against independent, published reference values (test oracle).
 * Sources: chessprogramming.org "Perft Results" (positions 1-6) and the
 * well-known TalkChess perft edge-case collection.
 */
@DisplayName("Perft vs. published reference values")
class PerftReferenceTest { // referrence rakhsi tar por oitar sathe amader engine er ta milaisi

    @ParameterizedTest(name = "{0} depth {2} = {3}")
    @CsvSource(delimiter = '|', value = {
            "Start position                    | rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1                | 5 | 4865609",
            "Position 2 (Kiwipete)             | r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1    | 4 | 4085603",
            "Position 3 (shallow)              | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1                               | 4 | 43238",
            "Position 4                        | r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1        | 4 | 422333",
            "Position 4 (mirrored)             | r2q1rk1/pP1p2pp/Q4n2/bbp1p3/Np6/1B3NBn/pPPP1PPP/R3K2R b KQ - 0 1        | 4 | 422333",
            "Position 5                        | rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8               | 3 | 62379",
            "Position 6                        | r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10 | 4 | 3894594",
            "ep capture gives check            | 8/8/1k6/2b5/2pP4/8/5K2/8 b - d3 0 1                                     | 6 | 1440467",
            "short castling gives check        | 5k2/8/8/8/8/8/8/4K2R w K - 0 1                                          | 6 | 661072",
            "long castling gives check         | 3k4/8/8/8/8/8/8/R3K3 w Q - 0 1                                          | 6 | 803711",
            "castling, losing rights           | r3k2r/1b4bq/8/8/8/8/7B/R3K2R w KQkq - 0 1                               | 4 | 1274206",
            "castling prevented                | r3k2r/8/3Q4/8/8/5q2/8/R3K2R b KQkq - 0 1                                | 4 | 1720476",
            "promote out of check              | 2K2r2/4P3/8/8/8/8/8/3k4 w - - 0 1                                       | 6 | 3821001",
            "discovered check                  | 8/8/1P2K3/8/2n5/1q6/8/5k2 b - - 0 1                                     | 5 | 1004658",
            "promote to give check             | 4k3/1P6/8/8/8/8/K7/8 w - - 0 1                                          | 6 | 217342",
            "under-promote to avoid stalemate  | 8/P1k5/K7/8/8/8/8/8 w - - 0 1                                           | 6 | 92683",
            "self stalemate                    | K1k5/8/P7/8/8/8/8/8 w - - 0 1                                           | 6 | 2217",
            "stalemate and checkmate           | 8/k1P5/8/1K6/8/8/8/8 w - - 0 1                                          | 7 | 567584",
            "double check                      | 8/8/2k5/5q2/5n2/8/5K2/8 b - - 0 1                                       | 4 | 23527",
    })
    @DisplayName("passing reference positions")
    void reference(String name, String fen, int depth, long expected) {
        assertEquals(expected, Perft.count_nodes(fromFen(fen), depth));
    }

    @Nested
    @Tag("known-defect")
    @DisplayName("[D4] en passant with a pawn pinned along a rank")
    class RankPinnedEnPassant {

        @ParameterizedTest(name = "{0} depth {2} = {3}")
        @CsvSource(delimiter = '|', value = {
                "Position 3                | 8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1 | 5 | 674624",
                "avoid illegal ep (rank)   | 3k4/3p4/8/K1P4r/8/8/8/8 b - - 0 1          | 6 | 1134888",
        })
        void reference(String name, String fen, int depth, long expected) {
            assertEquals(expected, Perft.count_nodes(fromFen(fen), depth));
        }
    }

    @Nested
    @DisplayName("hand-derived en passant edge cases (move-level oracle)")
    class EnPassantEdgeCases {

        @Test
        @Tag("known-defect")
        @DisplayName("[D2] en passant may capture the pawn that is giving check")
        void enPassantCapturesCheckingPawn() {
            // White just played d2-d4, checking the black king on c5. exd3 e.p. removes the checker -> legal.
            // Legal moves: Kb4 Kb5 Kb6 Kc4 Kc6 Kxd4 Kd5 Kd6 exd3  = 9
            BitBoard b = fromFen("8/8/8/2k5/3Pp3/8/8/4K3 b - d3 0 1");
            List<String> moves = legalMoveStrings(b);
            assertAll(
                    () -> assertTrue(moves.contains("e4d3"), "e4d3 (en passant) missing from " + moves),
                    () -> assertEquals(9, moves.size(), "number of legal moves " + moves)
            );
        }

        @Test
        @Tag("known-defect")
        @DisplayName("[D3] en passant must not expose own king along a diagonal")
        void enPassantDiagonalDiscoveredCheck() {
            // Black bishop e6 - pawn d5 - c4 - b3 - white king a2. exd6 e.p. removes d5 and opens the diagonal.
            // Legal moves: Ka1 Ka3 Kb1 Kb2 Kb3 = 5
            BitBoard b = fromFen("8/8/4b3/3pP3/8/8/K7/7k w - d6 0 1");
            List<String> moves = legalMoveStrings(b);
            assertAll(
                    () -> assertFalse(moves.contains("e5d6"), "illegal e5d6 was generated: " + moves),
                    () -> assertEquals(5, moves.size(), "number of legal moves " + moves)
            );
        }

        @Test
        @DisplayName("ordinary en passant is generated when legal")
        void ordinaryEnPassant() {
            assertTrue(legalMoveStrings(fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")).contains("e5d6"));
        }
    }
}
