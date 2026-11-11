package com.spellwise.distance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Checks Levenshtein and Damerau-Levenshtein on known examples, symmetry,
 * agreement between distance() and computeMatrix(), and the backtracking steps.
 */
class EditDistanceTest {

    private final EditDistance levenshtein = new LevenshteinDistance();
    private final EditDistance damerau = new DamerauLevenshteinDistance();
    private final Random random = new Random(42); // fixed seed: same words every run

    private String randomWord() {
        int length = random.nextInt(11); // 0..10 letters, so the empty word is covered too
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append((char) ('a' + random.nextInt(6))); // small alphabet -> many shared letters
        }
        return sb.toString();
    }

    @Test
    void kittenSitting() {
        assertEquals(3, levenshtein.distance("kitten", "sitting"));
    }

    @Test
    void flawLawn() {
        assertEquals(2, levenshtein.distance("flaw", "lawn"));
    }

    @Test
    void emptyToWordIsItsLength() {
        assertEquals(3, levenshtein.distance("", "abc"));
        assertEquals(3, levenshtein.distance("abc", ""));
    }

    @Test
    void sameWordIsZero() {
        assertEquals(0, levenshtein.distance("spelling", "spelling"));
        assertEquals(0, damerau.distance("spelling", "spelling"));
    }

    @Test
    void swapCostsTwoInLevenshteinButOneInDamerau() {
        assertEquals(2, levenshtein.distance("teh", "the"));
        assertEquals(1, damerau.distance("teh", "the"));
    }

    @Test
    void distanceIsSymmetric() {
        for (int k = 0; k < 100; k++) {
            String a = randomWord();
            String b = randomWord();
            assertEquals(levenshtein.distance(a, b), levenshtein.distance(b, a), a + " / " + b);
            assertEquals(damerau.distance(a, b), damerau.distance(b, a), a + " / " + b);
        }
    }

    @Test
    void matrixDistanceEqualsDistance() {
        for (int k = 0; k < 100; k++) {
            String a = randomWord();
            String b = randomWord();
            assertEquals(levenshtein.distance(a, b), levenshtein.computeMatrix(a, b).getDistance(), a + " / " + b);
            assertEquals(damerau.distance(a, b), damerau.computeMatrix(a, b).getDistance(), a + " / " + b);
        }
    }

    @Test
    void backtrackingStepsAddUpToTheDistance() {
        for (int k = 0; k < 100; k++) {
            String a = randomWord();
            String b = randomWord();
            for (EditDistance algorithm : List.of(levenshtein, damerau)) {
                DistanceMatrix matrix = algorithm.computeMatrix(a, b);
                long edits = matrix.getSteps().stream().filter(s -> !s.startsWith("Keep")).count();
                assertEquals(matrix.getDistance(), edits, algorithm.name() + ": " + a + " / " + b);
            }
        }
    }

    @Test
    void pathRunsFromTopLeftToBottomRight() {
        for (int k = 0; k < 100; k++) {
            String a = randomWord();
            String b = randomWord();
            for (EditDistance algorithm : List.of(levenshtein, damerau)) {
                DistanceMatrix matrix = algorithm.computeMatrix(a, b);
                assertTrue(matrix.isOnPath(0, 0), a + " / " + b);
                assertTrue(matrix.isOnPath(a.length(), b.length()), a + " / " + b);
                int cells = 0;
                for (int i = 0; i <= a.length(); i++) {
                    for (int j = 0; j <= b.length(); j++) {
                        if (matrix.isOnPath(i, j)) {
                            cells++;
                        }
                    }
                }
                // each move goes one step right/down (or two on a swap), so the path is neither too short nor too long
                assertTrue(cells >= Math.max(a.length(), b.length()) / 2 + 1, a + " / " + b);
                assertTrue(cells <= a.length() + b.length() + 1, a + " / " + b);
            }
        }
    }

    @Test
    void pathEndsAtTheAnswerCellAndSkipsOffPathCorners() {
        DistanceMatrix matrix = levenshtein.computeMatrix("kitten", "sitting");
        assertTrue(matrix.isOnPath(6, 7));
        assertFalse(matrix.isOnPath(0, 7), "top-right corner is not on the path");
    }

    @Test
    void swapKeepsThePathConnected() {
        DistanceMatrix matrix = damerau.computeMatrix("teh", "the");
        assertTrue(matrix.isOnPath(1, 1));
        assertTrue(matrix.isOnPath(2, 2), "the cell jumped over by the swap is marked too");
        assertTrue(matrix.isOnPath(3, 3));
    }

    @Test
    void backtrackingShowsTheSwap() {
        assertEquals(List.of("Keep 't'", "Swap 'eh' to 'he'"), damerau.computeMatrix("teh", "the").getSteps());
        assertTrue(levenshtein.computeMatrix("teh", "the").getSteps().stream().noneMatch(s -> s.startsWith("Swap")));
    }
}
