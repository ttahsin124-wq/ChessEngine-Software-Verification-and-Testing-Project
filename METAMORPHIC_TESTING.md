# Metamorphic Testing

**Folder:** `src/test/java/metamorphic_testing/`
**Test class:** `MetamorphicTest`
**Run:** `gradlew.bat metamorphicTest`
**System under test:** move generator (`MoveGenerator`, `Perft`), board (`BitBoard`), FEN loading (`FenTranslator`),
evaluation (`Evaluation`) and search (`BotV2`).

The unit tests already contain two single metamorphic checks (`UNIT_AND_PERFT_TESTING.md`, unit test tables:
colour mirror keeps the move count, colour swap negates the evaluation). This suite turns metamorphic testing
into its own testing level with five relations, random positions and the search.

---

## 1. What is metamorphic testing?

A normal test needs an **oracle**: the correct answer to compare with. For most chess positions nobody knows the
correct answer. Nobody knows by heart how many positions are reachable in 3 moves from a random middlegame,
or what score a bot should give it. This is the **oracle problem**.

Metamorphic testing avoids it. We change the input in a way whose effect on the output is known from the rules of
chess, run the program on both inputs, and check that the two outputs are related as expected.
That rule is called a **metamorphic relation (MR)**.

Example: flip the board and swap the colours of every piece. Chess is symmetric, so the new position must have
**exactly** the same number of legal moves as the old one. We don't need to know that number. We only
check that both runs agree.

## 2. Why use it on a chess engine?

* It works on **any** position, including hundreds of random ones, with no hand-written expected values.
* Chess has many exact symmetries, so the relations are strict: any difference is a bug.
* It finds **one-sided bugs** that ordinary tests miss: code that is correct for white but wrong for black
  (pawn direction, black castling, black en passant, black promotion), or correct on the king side but wrong on
  the queen side.
* It complements differential testing (`DIFFERENTIAL_TESTING.md`): that compares us with another engine, while this
  compares our engine **with itself**, so it needs no external reference.

## 3. Metamorphic relations

| MR | Change to the input | Expected relation on the output | Checks |
|---|---|---|---|
| **MR1** | Colour mirror: flip ranks, swap piece colours, side to move, castling rights and en passant square (`mirrorFen`) | perft counts are equal | move generation for both colours |
| **MR2** | Left-right mirror: a-file ↔ h-file (`flipFilesFen`). Castling rights are removed first, because castling is not left-right symmetric | perft counts are equal | king side vs queen side, a/h-file edge handling, en passant to both sides |
| **MR3** | Colour mirror | `Evaluation.evaluate` and the BotV2 minimax score are **negated** | evaluation and search treat both colours equally |
| **MR4** | Transposition: reach the same position by a different move order, or by loading its FEN | same legal moves, perft and evaluation | `makeMove` leaves no hidden state behind |
| **MR5** | FEN round trip: load FEN → write board back as FEN | same FEN | `FenTranslator` and the board store the whole position |

## 4. Source positions

* **Suite positions:** the 126 positions in `FenTranslator.FENS` (castling, en passant, promotion and endgame
  positions). MR1 and MR2 are checked at perft depth 1, 2 and 3.
* **Random positions:** 200 positions reached by random legal games (1–30 moves) from the suite positions.
  The random seed is fixed (`SEED = 20261206`), so every run uses the same positions and failures can be repeated.
  MR1 and MR2 are checked at perft depth 2.
* A self-check (`transformationsAreCorrect`) confirms the transformations themselves: applying a mirror twice gives
  back the original FEN, and one hand-checked left-right mirror with en passant gives the expected FEN.

## 5. Test cases — `MetamorphicTest`

| Test | MR | Inputs | Cases | Result |
|---|---|---|---|---|
| `colourMirrorPerftSuite` | MR1 | suite positions, depth 1–3 | 126 | pass |
| `colourMirrorPerftRandom` | MR1 | 200 random positions, depth 2 | 1 | pass |
| `fileMirrorPerftSuite` | MR2 | suite positions, depth 1–3 | 126 | pass |
| `fileMirrorPerftRandom` | MR2 | 200 random positions, depth 2 | 1 | pass |
| `colourMirrorNegatesEvaluation` | MR3 | 200 random positions | 1 | pass |
| `colourMirrorNegatesSearchScore` | MR3 | suite positions, BotV2 depth 2 | 125 | pass |
| `colourMirrorNegatesSearchScoreWithStalemate` | MR3 | `6qk/8/8/8/8/8/8/7K b - - 0 1` | 1 | pass (D5 fixed) |
| `transpositionGivesSamePosition` | MR4 | Nf3/Nf6/Nc3/Nc6 in two orders | 1 | pass |
| `playedGameEqualsLoadedFen` | MR4 | Italian game played vs loaded from FEN | 1 | pass |
| `fenRoundTrip` | MR5 | 200 random positions | 1 | pass |
| `transformationsAreCorrect` | – | self-check | 1 | pass |

**Total: 385 test cases: all pass** (before the D5 fix: 384 pass, 1 known-defect failure). The whole suite runs in about 1 second.

## 6. Defect found: D5 also breaks colour symmetry (now fixed)

Position `6qk/8/8/8/8/8/8/7K b - - 0 1` (black to move, black queen and king vs lone white king), and its colour
mirror `7k/8/8/8/8/8/8/6QK w - - 0 1`:

```
expected: <-2147483648> but was: <-2147483647>
```

**Cause** (`search/BotV2/BotV2.java`): when the side to move has no legal moves, the search returns
`Integer.MIN_VALUE` (white to move) or `Integer.MAX_VALUE` (black to move), and it does not check whether the
king is in check. Two problems follow:

1. **Stalemate is scored as checkmate.** Here black can stalemate the white king (e.g. ...Qg3), and the search
   rates that as a win. This is defect **D5** from `UNIT_AND_PERFT_TESTING.md`, already covered by
   `BotStalemateIntegrationTest`. Metamorphic testing found it again independently.
2. **The two colours are not scored equally.** `Integer.MIN_VALUE` is not `-Integer.MAX_VALUE`
   (−2147483648 vs −2147483647), so the same position gets a different score depending on which colour has it.

**Fix (applied):** when there are no legal moves, `BotV2` now returns 0 for stalemate, and ±a large mate score such as
`±1_000_000` (plus the remaining depth, so a faster mate is preferred) for checkmate, so the value can be negated safely.

The test stays in the suite as a regression test for the fix.

## 7. How to run

```
gradlew.bat metamorphicTest                      all metamorphic tests
gradlew.bat metamorphicTest -PskipKnownDefects   same result: no metamorphic test is a known defect any more
```

Report: `build/reports/tests/metamorphicTest/index.html`

## 8. Limitations

* Metamorphic relations can show **that** something is wrong, not **what** the right answer is. If a bug affects
  both a position and its mirror in the same way, the relation still holds and the bug is missed
  (e.g. a bug in knight moves that is identical for both colours). Perft reference values (`perft_testing`) and
  differential testing cover that case.
* MR2 removes castling rights, so castling is checked only by MR1.
* Random positions come from random games starting at the suite positions, so they are legal but not
  representative of real games.
* The BotV2 search relation is checked at depth 2 only, to keep the suite fast.
