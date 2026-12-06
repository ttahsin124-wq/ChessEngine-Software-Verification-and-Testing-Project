package Search;

import Board.BitBoard;

public class FenTranslator {


    public static void translate(String fen, BitBoard board){
        //r3k2r/8/8/8/8/8/8/R3K1R1 w Qkq - 0 1
        //rnbqkp - black pieces
        //RNBQKP - white pieces
        //Qkq - white can castle on white queen, black can castle on black queen and king
        //starting rank = 8
        // / = new rank
        // number = spaces

        String[] fenSplit = fen.split(" ");
        String[] boardSplit = fenSplit[0].split("/");
        // SA2: checked before the board is changed, so a bad FEN never half-loads
        if (fenSplit.length > 2 && !fenSplit[2].matches("-|[KQkq]+"))
            throw new IllegalArgumentException("Unknown castling rights '" + fenSplit[2] + "' in FEN: " + fen);

        long whitePawnBoard = 0, whiteKnightBoard = 0, whiteBishopBoard = 0, whiteRookBoard = 0, whiteQueenBoard = 0, whiteKingBoard = 0;
        long blackPawnBoard = 0, blackKnightBoard = 0, blackBishopBoard = 0, blackRookBoard = 0, blackQueenBoard = 0, blackKingBoard = 0;


        //set board pieces
        for(int i = 0; i < 8; i++){
            int index = 0;
            int position = 0;

            while(position < 8){
                if(boardSplit[i].charAt(index) >= '0' && boardSplit[i].charAt(index) <= '9'){
                    position += boardSplit[i].charAt(index) - '0';
                }
                else{
                    long l = 1L << ((7 - position) + (7 - i) * 8);
                    if(boardSplit[i].charAt(index) >= 'a' && boardSplit[i].charAt(index) <= 'z'){
                        //black piece
                        switch(boardSplit[i].charAt(index)){
                            case 'p': blackPawnBoard |= l; break;
                            case 'n': blackKnightBoard |= l; break;
                            case 'b': blackBishopBoard |= l; break;
                            case 'r': blackRookBoard |= l; break;
                            case 'q': blackQueenBoard |= l; break;
                            case 'k': blackKingBoard |= l; break;
                            default: throw new IllegalArgumentException("Unknown piece '" + boardSplit[i].charAt(index) + "' in FEN: " + fen);
                        }
                    }
                    else{
                        //white piece
                        switch(boardSplit[i].charAt(index)){
                            case 'P': whitePawnBoard |= l; break;
                            case 'N': whiteKnightBoard |= l; break;
                            case 'B': whiteBishopBoard |= l; break;
                            case 'R': whiteRookBoard |= l; break;
                            case 'Q': whiteQueenBoard |= l; break;
                            case 'K': whiteKingBoard |= l; break;
                            default: throw new IllegalArgumentException("Unknown piece '" + boardSplit[i].charAt(index) + "' in FEN: " + fen);
                        }
                    }
                    position ++;
                }
                index++;
            }
        }

        board.setWhitePawnBoard(whitePawnBoard);
        board.setWhiteKnightBoard(whiteKnightBoard);
        board.setWhiteBishopBoard(whiteBishopBoard);
        board.setWhiteRookBoard(whiteRookBoard);
        board.setWhiteQueenBoard(whiteQueenBoard);
        board.setWhiteKingBoard(whiteKingBoard);
        board.setBlackPawnBoard(blackPawnBoard);
        board.setBlackKnightBoard(blackKnightBoard);
        board.setBlackBishopBoard(blackBishopBoard);
        board.setBlackRookBoard(blackRookBoard);
        board.setBlackQueenBoard(blackQueenBoard);
        board.setBlackKingBoard(blackKingBoard);

        //set color to move
        board.setIsWhiteTurn(fenSplit[1].equals("w"));

        //set castling rights
        board.setWhiteKingCastle(false);
        board.setBlackKingCastle(false);
        board.setWhiteQueenCastle(false);
        board.setBlackQueenCastle(false);

        if(fenSplit[2].charAt(0) != '-'){
            for(int i = 0; i < fenSplit[2].length(); i++){
                switch(fenSplit[2].charAt(i)){
                    case 'K': board.setWhiteKingCastle(true); break;
                    case 'Q': board.setWhiteQueenCastle(true); break;
                    case 'k': board.setBlackKingCastle(true); break;
                    case 'q': board.setBlackQueenCastle(true); break;
                }
            }
        }

        //set en passant target square
        if(fenSplit[3].charAt(0) != '-'){
            int file = 'h' - fenSplit[3].charAt(0);
            int rank = Integer.parseInt(fenSplit[3].substring(1)) - 1;
            board.setEnPassantSquare(file + rank*8);
        }
        else{
            board.setEnPassantSquare(-1);
        }

        board.setHalfMoveClock(Integer.parseInt(fenSplit[4]));
    }





    public static final String[] FENS = {
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1",
            "4k3/8/8/8/8/8/8/4K2R w K - 0 1",
            "4k3/8/8/8/8/8/8/R3K3 w Q - 0 1",
            "4k2r/8/8/8/8/8/8/4K3 w k - 0 1",
            "r3k3/8/8/8/8/8/8/4K3 w q - 0 1",
            "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1",
            "r3k2r/8/8/8/8/8/8/4K3 w kq - 0 1",
            "8/8/8/8/8/8/6k1/4K2R w K - 0 1",
            "8/8/8/8/8/8/1k6/R3K3 w Q - 0 1",
            "4k2r/6K1/8/8/8/8/8/8 w k - 0 1",
            "r3k3/1K6/8/8/8/8/8/8 w q - 0 1",
            "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1",             //13
            "r3k2r/8/8/8/8/8/8/1R2K2R w Kkq - 0 1",
            "r3k2r/8/8/8/8/8/8/2R1K2R w Kkq - 0 1",
            "r3k2r/8/8/8/8/8/8/R3K1R1 w Qkq - 0 1",
            "1r2k2r/8/8/8/8/8/8/R3K2R w KQk - 0 1",
            "2r1k2r/8/8/8/8/8/8/R3K2R w KQk - 0 1",
            "r3k1r1/8/8/8/8/8/8/R3K2R w KQq - 0 1",
            "4k3/8/8/8/8/8/8/4K2R b K - 0 1",               //20th
            "4k3/8/8/8/8/8/8/R3K3 b Q - 0 1",
            "4k2r/8/8/8/8/8/8/4K3 b k - 0 1",
            "r3k3/8/8/8/8/8/8/4K3 b q - 0 1",
            "4k3/8/8/8/8/8/8/R3K2R b KQ - 0 1",
            "r3k2r/8/8/8/8/8/8/4K3 b kq - 0 1",
            "8/8/8/8/8/8/6k1/4K2R b K - 0 1",
            "8/8/8/8/8/8/1k6/R3K3 b Q - 0 1",
            "4k2r/6K1/8/8/8/8/8/8 b k - 0 1",
            "r3k3/1K6/8/8/8/8/8/8 b q - 0 1",
            "r3k2r/8/8/8/8/8/8/R3K2R b KQkq - 0 1",
            "r3k2r/8/8/8/8/8/8/1R2K2R b Kkq - 0 1",
            "r3k2r/8/8/8/8/8/8/2R1K2R b Kkq - 0 1",
            "r3k2r/8/8/8/8/8/8/R3K1R1 b Qkq - 0 1",
            "1r2k2r/8/8/8/8/8/8/R3K2R b KQk - 0 1",
            "2r1k2r/8/8/8/8/8/8/R3K2R b KQk - 0 1",
            "r3k1r1/8/8/8/8/8/8/R3K2R b KQq - 0 1",
            "8/1n4N1/2k5/8/8/5K2/1N4n1/8 w - - 0 1",
            "8/1k6/8/5N2/8/4n3/8/2K5 w - - 0 1",
            "8/8/4k3/3Nn3/3nN3/4K3/8/8 w - - 0 1",
            "K7/8/2n5/1n6/8/8/8/k6N w - - 0 1",
            "k7/8/2N5/1N6/8/8/8/K6n w - - 0 1",
            "8/1n4N1/2k5/8/8/5K2/1N4n1/8 b - - 0 1",
            "8/1k6/8/5N2/8/4n3/8/2K5 b - - 0 1",
            "8/8/3K4/3Nn3/3nN3/4k3/8/8 b - - 0 1",
            "K7/8/2n5/1n6/8/8/8/k6N b - - 0 1",
            "k7/8/2N5/1N6/8/8/8/K6n b - - 0 1",
            "B6b/8/8/8/2K5/4k3/8/b6B w - - 0 1",
            "8/8/1B6/7b/7k/8/2B1b3/7K w - - 0 1",
            "k7/B7/1B6/1B6/8/8/8/K6b w - - 0 1",
            "K7/b7/1b6/1b6/8/8/8/k6B w - - 0 1",
            "B6b/8/8/8/2K5/5k2/8/b6B b - - 0 1",
            "8/8/1B6/7b/7k/8/2B1b3/7K b - - 0 1",
            "k7/B7/1B6/1B6/8/8/8/K6b b - - 0 1",
            "K7/b7/1b6/1b6/8/8/8/k6B b - - 0 1",
            "7k/RR6/8/8/8/8/rr6/7K w - - 0 1",
            "R6r/8/8/2K5/5k2/8/8/r6R w - - 0 1",
            "7k/RR6/8/8/8/8/rr6/7K b - - 0 1",
            "R6r/8/8/2K5/5k2/8/8/r6R b - - 0 1",
            "6kq/8/8/8/8/8/8/7K w - - 0 1",
            "6KQ/8/8/8/8/8/8/7k b - - 0 1",
            "K7/8/8/3Q4/4q3/8/8/7k w - - 0 1",
            "6qk/8/8/8/8/8/8/7K b - - 0 1",
            "6KQ/8/8/8/8/8/8/7k b - - 0 1",
            "K7/8/8/3Q4/4q3/8/8/7k b - - 0 1",
            "8/8/8/8/8/K7/P7/k7 w - - 0 1",
            "8/8/8/8/8/7K/7P/7k w - - 0 1",
            "K7/p7/k7/8/8/8/8/8 w - - 0 1",
            "7K/7p/7k/8/8/8/8/8 w - - 0 1",
            "8/2k1p3/3pP3/3P2K1/8/8/8/8 w - - 0 1",
            "8/8/8/8/8/K7/P7/k7 b - - 0 1",
            "8/8/8/8/8/7K/7P/7k b - - 0 1",
            "K7/p7/k7/8/8/8/8/8 b - - 0 1",
            "7K/7p/7k/8/8/8/8/8 b - - 0 1",
            "8/2k1p3/3pP3/3P2K1/8/8/8/8 b - - 0 1",
            "8/8/8/8/8/4k3/4P3/4K3 w - - 0 1",
            "4k3/4p3/4K3/8/8/8/8/8 b - - 0 1",
            "8/8/7k/7p/7P/7K/8/8 w - - 0 1",
            "8/8/k7/p7/P7/K7/8/8 w - - 0 1",
            "8/8/3k4/3p4/3P4/3K4/8/8 w - - 0 1",
            "8/3k4/3p4/8/3P4/3K4/8/8 w - - 0 1",
            "8/8/3k4/3p4/8/3P4/3K4/8 w - - 0 1",
            "k7/8/3p4/8/3P4/8/8/7K w - - 0 1",
            "8/8/7k/7p/7P/7K/8/8 b - - 0 1",
            "8/8/k7/p7/P7/K7/8/8 b - - 0 1",
            "8/8/3k4/3p4/3P4/3K4/8/8 b - - 0 1",
            "8/3k4/3p4/8/3P4/3K4/8/8 b - - 0 1",
            "8/8/3k4/3p4/8/3P4/3K4/8 b - - 0 1",
            "k7/8/3p4/8/3P4/8/8/7K b - - 0 1",
            "7k/3p4/8/8/3P4/8/8/K7 w - - 0 1",
            "7k/8/8/3p4/8/8/3P4/K7 w - - 0 1",
            "k7/8/8/7p/6P1/8/8/K7 w - - 0 1",
            "k7/8/7p/8/8/6P1/8/K7 w - - 0 1",
            "k7/8/8/6p1/7P/8/8/K7 w - - 0 1",
            "k7/8/6p1/8/8/7P/8/K7 w - - 0 1",
            "k7/8/8/3p4/4p3/8/8/7K w - - 0 1",
            "k7/8/3p4/8/8/4P3/8/7K w - - 0 1",
            "7k/3p4/8/8/3P4/8/8/K7 b - - 0 1",
            "7k/8/8/3p4/8/8/3P4/K7 b - - 0 1",
            "k7/8/8/7p/6P1/8/8/K7 b - - 0 1",
            "k7/8/7p/8/8/6P1/8/K7 b - - 0 1",
            "k7/8/8/6p1/7P/8/8/K7 b - - 0 1",
            "k7/8/6p1/8/8/7P/8/K7 b - - 0 1",
            "k7/8/8/3p4/4p3/8/8/7K b - - 0 1",
            "k7/8/3p4/8/8/4P3/8/7K b - - 0 1",
            "7k/8/8/p7/1P6/8/8/7K w - - 0 1",
            "7k/8/p7/8/8/1P6/8/7K w - - 0 1",
            "7k/8/8/1p6/P7/8/8/7K w - - 0 1",
            "7k/8/1p6/8/8/P7/8/7K w - - 0 1",
            "k7/7p/8/8/8/8/6P1/K7 w - - 0 1",
            "k7/6p1/8/8/8/8/7P/K7 w - - 0 1",
            "3k4/3pp3/8/8/8/8/3PP3/3K4 w - - 0 1",
            "7k/8/8/p7/1P6/8/8/7K b - - 0 1",
            "7k/8/p7/8/8/1P6/8/7K b - - 0 1",
            "7k/8/8/1p6/P7/8/8/7K b - - 0 1",
            "7k/8/1p6/8/8/P7/8/7K b - - 0 1",
            "k7/7p/8/8/8/8/6P1/K7 b - - 0 1",
            "k7/6p1/8/8/8/8/7P/K7 b - - 0 1",
            "3k4/3pp3/8/8/8/8/3PP3/3K4 b - - 0 1",
            "8/Pk6/8/8/8/8/6Kp/8 w - - 0 1",
            "n1n5/1Pk5/8/8/8/8/5Kp1/5N1N w - - 0 1",
            "8/PPPk4/8/8/8/8/4Kppp/8 w - - 0 1",
            "n1n5/PPPk4/8/8/8/8/4Kppp/5N1N w - - 0 1",
            "8/Pk6/8/8/8/8/6Kp/8 b - - 0 1",
            "n1n5/1Pk5/8/8/8/8/5Kp1/5N1N b - - 0 1",
            "8/PPPk4/8/8/8/8/4Kppp/8 b - - 0 1",
            "n1n5/PPPk4/8/8/8/8/4Kppp/5N1N b - - 0 1",
    };

    public static final int[][] RESULTS = {
            {20, 48, 15, 16, 5, 5, 26, 5, 12, 15, 3, 4, 26, 25, 25, 25, 26, 25, 25, 5, 5, 15, 16, 5, 26, 3, 4, 12, 15, 26, 26, 25, 25,
                    25, 25, 25, 14, 11, 19, 3, 17, 15, 16, 4, 17, 3, 17, 21, 21, 7, 6, 17, 7, 21, 19, 36, 19, 36, 2, 2, 6, 22, 2, 6, 3, 3, 1,
                    1, 7, 1, 1, 3, 3, 5, 2, 2, 3, 3, 5, 8, 8, 4, 3, 3, 5, 8, 8, 4, 4, 5, 5, 4, 5, 4, 3, 4, 5, 4, 5, 4, 5, 4, 5, 4, 5, 4, 5, 4, 5, 5, 7,
                    5, 4, 5, 4, 5, 5, 7, 11, 24, 18, 24, 11, 24, 18, 24,
            },
            // Depth 2 results
            {400, 2039, 66, 71, 75, 80, 112, 130, 38, 65, 32, 49, 568, 567, 548, 547, 583, 560, 560, 75, 80, 66, 71, 130, 112,
                    32, 49, 38, 65, 568, 583, 560, 560, 567, 548, 547, 195, 156, 289, 51, 54, 193, 180, 68, 54, 51, 278, 316, 144, 143,
                    106, 309, 143, 144, 275, 1027, 275, 1027, 36, 36, 35, 43, 36, 35, 7, 7, 3, 3, 35, 3, 3, 7, 7, 35, 8, 8, 9, 9, 25, 61, 61, 15,
                    9, 9, 25, 61, 61, 15, 19, 19, 22, 16, 22, 16, 15, 16, 19, 19, 22, 16, 22, 16, 15, 16, 22, 16, 22, 16, 25, 25, 49, 22, 16, 22,
                    16, 25, 25, 49, 97, 421, 270, 496, 97, 421, 270, 496,
            },
            // Depth 3 results
            {8902, 97862, 1197, 1287, 459, 493, 3189, 782, 564, 1018, 134, 243, 13744, 14095, 13502, 13579, 14252, 13592, 13607, 459,
                    493, 1197, 1287, 782, 3189, 134, 243, 564, 1018, 13744, 14252, 13592, 13607, 14095, 13502, 13579, 2760, 1636, 4442, 345, 835,
                    2816, 2290, 1118, 835, 345, 4607, 5744, 3242, 1416, 1829, 5133, 1416, 3242, 5300, 29215, 5300, 29227, 143, 143, 495, 1015, 143,
                    495, 43, 43, 12, 12, 210, 12, 12, 43, 43, 182, 44, 44, 57, 57, 180, 483, 411, 90, 57, 57, 180, 411, 483, 89, 117, 116, 139, 101, 139,
                    101, 84, 101, 117, 117, 139, 101, 139, 101, 102, 101, 139, 101, 139, 101, 161, 161, 378, 139, 101, 139, 101, 161, 161, 378, 887, 7421, 4699, 9483, 887, 7421, 4699, 9483,
            },
            // Depth 4 results
            {197281, 4085603, 7059, 7626, 8290, 8897, 17945, 22180, 2219, 4573, 2073, 3991, 314346, 328965, 312835, 316214, 334705, 317324,
                    320792, 8290, 8897, 7059, 7626, 22180, 17945, 2073, 3991, 2219, 4573, 314346, 334705, 317324, 320792, 328965, 312835, 316214,
                    38675, 20534, 73584, 5301, 5910, 40039, 24640, 16199, 5910, 5301, 76778, 93338, 32955, 31787, 31151, 93603, 31787, 32955, 104342,
                    771461, 104342, 771368, 3637, 3637, 8349, 4167, 3637, 8349, 199, 199, 80, 80, 1091, 80, 80, 199, 199, 1091, 282, 282, 360, 360, 1294,
                    3213, 3213, 534, 360, 360, 1294, 3213, 3213, 537, 720, 716, 877, 637, 877, 637, 573, 637, 720, 712, 877, 637, 877, 637, 569, 637, 877, 637,
                    877, 637, 1035, 1035, 2902, 877, 637, 877, 637, 1035, 1035, 2902, 8048, 124608, 79355, 182838, 8048, 124608, 79355, 182838,
            },
            // Depth 5 results
            {4865609, 193690690, 133987, 145232, 47635, 52710, 532933, 118882, 37735, 80619, 10485, 20780, 7594526, 8153719, 7736373, 7878456,
                    8198901, 7710115, 7848606, 47635, 52710, 133987, 145232, 118882, 532933, 10485, 20780, 37735, 80619, 7594526, 8198901, 7710115, 7848606, 8153719,
                    7736373, 7878456, 570726, 223507, 1198299, 38348, 92250, 582642, 288141, 281190, 92250, 38348, 1320507, 1713368, 787524, 310862, 530585, 1591064,
                    310862, 787524, 2161211, 20506480, 2161211, 20521342, 14893, 14893, 166741, 105749, 14893, 166741, 1347, 1347, 342, 342, 7028, 342, 342, 1347, 1347,
                    5408, 1814, 1814, 1969, 1969, 8296, 23599, 21637, 3450, 1969, 1969, 8296, 21637, 23599, 3309, 4661, 4786, 6112, 4354, 6112, 4354, 3013, 4271, 5014, 4658,
                    6112, 4354, 6112, 4354, 4337, 4271, 6112, 4354, 6112, 4354, 7574, 7574, 24122, 6112, 4354, 6112, 4354, 7574, 7574, 24122, 90606, 2193768, 1533145, 3605103, 90606, 2193768, 1533145, 3605103,
            }
    };
}
