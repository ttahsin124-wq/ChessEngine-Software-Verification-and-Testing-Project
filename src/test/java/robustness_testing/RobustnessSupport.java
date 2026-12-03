package robustness_testing;

import Board.BitBoard;
import Search.FenTranslator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static testsupport.ChessTestSupport.PIECE_BOARDS;

/**
 * Helpers for the robustness tests: an input generator (fuzzer) for FEN strings and an oracle that
 * decides whether a loaded board is a possible chess position.
 */
final class RobustnessSupport {

    private RobustnessSupport() {}

    /** Fixed seed: every run produces exactly the same inputs, so a failure can always be reproduced. */
    static final long SEED = 20261203L;

    private static final String FEN_CHARS = "pnbrqkPNBRQK123456789/ -wbKQkqabcdefgh0xX";

    // ------------------------------------------------------------------------------------------------
    // Oracle: is this board a possible position?
    // ------------------------------------------------------------------------------------------------

    /** Returns the list of broken rules (empty list = the position is possible). */
    static List<String> problems(BitBoard board) {
        List<String> p = new ArrayList<>();
        long[] b = board.getBoard();
        if (Long.bitCount(board.getWhiteKingBoard()) != 1) p.add(Long.bitCount(board.getWhiteKingBoard()) + " white kings");
        if (Long.bitCount(board.getBlackKingBoard()) != 1) p.add(Long.bitCount(board.getBlackKingBoard()) + " black kings");
        long seen = 0;
        for (int i : PIECE_BOARDS) {
            if ((seen & b[i]) != 0) { p.add("two pieces on one square"); break; }
            seen |= b[i];
        }
        long backRanks = 0xFF000000000000FFL;
        if (((board.getWhitePawnBoard() | board.getBlackPawnBoard()) & backRanks) != 0) p.add("pawn on rank 1 or 8");
        if (Long.bitCount(board.getWhitePawnBoard()) > 8 || Long.bitCount(board.getBlackPawnBoard()) > 8) p.add("more than 8 pawns");
        if (Long.bitCount(seen) > 32) p.add("more than 32 pieces");
        int ep = board.getEnPassantSquare();
        if (ep != -1) {
            int rank = ep / 8;                                     // 0 = rank 1
            boolean ok = ep >= 0 && ep < 64 && rank == (board.isWhiteTurn ? 5 : 2);
            if (!ok) p.add("impossible en passant square (index " + ep + ")");
        }
        if (board.getHalfMoveClock() < 0) p.add("negative half-move clock");
        return p;
    }

    // ------------------------------------------------------------------------------------------------
    // Fuzzer
    // ------------------------------------------------------------------------------------------------

    /** One generated input with the strategy that produced it. */
    record Input(String strategy, String fen) {}

    /** Generates count inputs with three strategies (random text, mutated real FENs, valid structure with bad values). */
    static List<Input> generate(int count) {
        Random r = new Random(SEED);
        List<Input> inputs = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int kind = i % 10;                                     // 20 % random text, 60 % mutations, 20 % bad fields
            if (kind < 2) inputs.add(new Input("random text", randomText(r)));
            else if (kind < 8) inputs.add(new Input("mutated FEN", mutate(r, pick(r, FenTranslator.FENS))));
            else inputs.add(new Input("bad field values", badFields(r)));
        }
        return inputs;
    }

    private static String randomText(Random r) {
        int len = r.nextInt(60);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < len; i++) {
            s.append(r.nextInt(4) == 0 ? (char) (32 + r.nextInt(95)) : FEN_CHARS.charAt(r.nextInt(FEN_CHARS.length())));
        }
        return s.toString();
    }

    private static String mutate(Random r, String fen) {
        String s = fen;
        int n = 1 + r.nextInt(3);
        for (int k = 0; k < n; k++) {
            int op = r.nextInt(6);
            if (s.isEmpty()) op = 1;
            int at = s.isEmpty() ? 0 : r.nextInt(s.length());
            char c = FEN_CHARS.charAt(r.nextInt(FEN_CHARS.length()));
            String[] f = s.split(" ", -1);
            switch (op) {
                case 0 -> s = s.substring(0, at) + s.substring(at + 1);                 // delete a character
                case 1 -> s = s.substring(0, at) + c + s.substring(at);                 // insert a character
                case 2 -> s = s.substring(0, at) + c + s.substring(at + 1);             // replace a character
                case 3 -> {                                                              // drop a whole field
                    List<String> l = new ArrayList<>(List.of(f));
                    l.remove(r.nextInt(l.size()));
                    s = String.join(" ", l);
                }
                case 4 -> {                                                              // swap two fields
                    int a = r.nextInt(f.length), b = r.nextInt(f.length);
                    String t = f[a]; f[a] = f[b]; f[b] = t;
                    s = String.join(" ", f);
                }
                default -> {                                                             // change one rank
                    String[] ranks = f[0].split("/", -1);
                    ranks[r.nextInt(ranks.length)] = pick(r, new String[]{"9", "44", "pppppppp1", "", "7", "K7", "P7", "0"});
                    f[0] = String.join("/", ranks);
                    s = String.join(" ", f);
                }
            }
        }
        return s;
    }

    private static String badFields(Random r) {
        String board = pick(r, FenTranslator.FENS).split(" ")[0];
        return board
                + " " + pick(r, new String[]{"w", "b", "x", "W", "white", ""})
                + " " + pick(r, new String[]{"KQkq", "-", "KQkqKQ", "X", "kq", "", "Kx"})
                + " " + pick(r, new String[]{"-", "e3", "e6", "z9", "e", "e33", "-1", "a1"})
                + " " + pick(r, new String[]{"0", "99", "-1", "abc", "99999999999", ""})
                + " " + pick(r, new String[]{"1", "0", "-5", "x"});
    }

    private static String pick(Random r, String[] values) { return values[r.nextInt(values.length)]; }

    // ------------------------------------------------------------------------------------------------
    // Running a campaign
    // ------------------------------------------------------------------------------------------------

    /** What happened to one input. */
    enum Outcome { ACCEPTED_VALID, REJECTED_CLEANLY, ACCEPTED_INVALID, CRASHED }

    /** Result of a fuzz campaign: counts and up to 3 example inputs per finding. */
    static final class Campaign {
        final Map<Outcome, Integer> outcomes = new LinkedHashMap<>();
        final Map<String, Integer> crashes = new LinkedHashMap<>();          // exception type -> count
        final Map<String, List<String>> crashExamples = new LinkedHashMap<>();
        final Map<String, Integer> silent = new LinkedHashMap<>();           // broken rule -> count
        final Map<String, List<String>> silentExamples = new LinkedHashMap<>();
        final Map<String, Map<Outcome, Integer>> perStrategy = new LinkedHashMap<>();
        int total;

        String crashReport() { return report(crashes, crashExamples); }
        String silentReport() { return report(silent, silentExamples); }

        private static String report(Map<String, Integer> counts, Map<String, List<String>> examples) {
            StringBuilder s = new StringBuilder();
            counts.forEach((k, n) -> s.append(String.format("%n  %5d x %s   e.g. %s", n, k, examples.get(k))));
            return s.toString();
        }
    }

    static Campaign run(List<Input> inputs) {
        Campaign c = new Campaign();
        for (Outcome o : Outcome.values()) c.outcomes.put(o, 0);
        for (Input in : inputs) {
            Outcome o;
            BitBoard board = new BitBoard(10);
            try {
                FenTranslator.translate(in.fen(), board);
                List<String> p = problems(board);
                if (p.isEmpty()) {
                    o = Outcome.ACCEPTED_VALID;
                } else {
                    o = Outcome.ACCEPTED_INVALID;
                    for (String rule : p) {
                        String key = rule.replaceAll(" \\(.*\\)$", "").replaceAll("^\\d+ ", "N ");
                        c.silent.merge(key, 1, Integer::sum);
                        List<String> ex = c.silentExamples.computeIfAbsent(key, k -> new ArrayList<>());
                        if (ex.size() < 3) ex.add("\"" + in.fen() + "\"");
                    }
                }
            } catch (IllegalArgumentException e) {
                // NumberFormatException is a subclass, but it is the raw Integer.parseInt error, not a clear message
                if (e instanceof NumberFormatException) o = crash(c, e, in); else o = Outcome.REJECTED_CLEANLY;
            } catch (RuntimeException | StackOverflowError e) {
                o = crash(c, e, in);
            }
            c.outcomes.merge(o, 1, Integer::sum);
            c.perStrategy.computeIfAbsent(in.strategy(), k -> new LinkedHashMap<>()).merge(o, 1, Integer::sum);
            c.total++;
        }
        return c;
    }

    private static Outcome crash(Campaign c, Throwable e, Input in) {
        String type = e.getClass().getSimpleName();
        c.crashes.merge(type, 1, Integer::sum);
        List<String> ex = c.crashExamples.computeIfAbsent(type, k -> new ArrayList<>());
        if (ex.size() < 3) ex.add("\"" + in.fen() + "\"");
        return Outcome.CRASHED;
    }
}
