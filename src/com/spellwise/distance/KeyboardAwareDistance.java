package com.spellwise.distance;

import java.util.Objects;

/**
 * Damerau-Levenshtein that knows the QWERTY keyboard: replacing a letter by a key right next to it
 * (a typing slip such as "thw" for "the") costs 0.5 instead of 1. Everything else costs the same as
 * in Damerau-Levenshtein. Costs can now be halves, so the weighted result is a double.
 *
 * The whole-number distance() and the DP table stay the plain Damerau ones (the search indexes need
 * whole numbers); weightedDistance() is the keyboard-aware value the ranking uses.
 */
public class KeyboardAwareDistance extends DamerauLevenshteinDistance {

    /** Cost of replacing a letter by a neighbouring key. */
    public static final double NEIGHBOUR_COST = 0.5;

    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

    @Override
    public String name() {
        return "Keyboard-aware";
    }

    /** Same DP as the parent, with doubles and a cheaper substitution for neighbouring keys. */
    @Override
    public double weightedDistance(String source, String target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        int m = source.length();
        int n = target.length();
        double[][] table = new double[m + 1][n + 1];
        for (int i = 0; i <= m; i++) {
            table[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            table[0][j] = j;
        }
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                char a = source.charAt(i - 1);
                char b = target.charAt(j - 1);
                double best = Math.min(table[i - 1][j] + 1, table[i][j - 1] + 1);       // delete, insert
                best = Math.min(best, table[i - 1][j - 1] + substitutionCost(a, b));    // keep or substitute
                if (i > 1 && j > 1 && a == target.charAt(j - 2) && source.charAt(i - 2) == b) {
                    best = Math.min(best, table[i - 2][j - 2] + 1);                     // swap
                }
                table[i][j] = best;
            }
        }
        return table[m][n];
    }

    /** 0 for the same letter, 0.5 for neighbouring keys, 1 otherwise. */
    static double substitutionCost(char a, char b) {
        if (a == b) {
            return 0;
        }
        return areNeighbours(a, b) ? NEIGHBOUR_COST : 1;
    }

    /**
     * True if the two letters touch on a QWERTY keyboard. Each row is shifted a little to the right of
     * the one above, so key c of a row touches keys c and c+1 of the row above, and the same
     * keys of the row below shifted the other way (c-1 and c).
     */
    static boolean areNeighbours(char a, char b) {
        int rowA = rowOf(a);
        int rowB = rowOf(b);
        if (rowA < 0 || rowB < 0 || a == b) {
            return false;
        }
        int colA = ROWS[rowA].indexOf(Character.toLowerCase(a));
        int colB = ROWS[rowB].indexOf(Character.toLowerCase(b));
        if (rowA == rowB) {
            return Math.abs(colA - colB) == 1;
        }
        if (rowB == rowA - 1) { // b is on the row above a
            return colB == colA || colB == colA + 1;
        }
        if (rowB == rowA + 1) { // b is on the row below a
            return colB == colA || colB == colA - 1;
        }
        return false;
    }

    private static int rowOf(char letter) {
        char lower = Character.toLowerCase(letter);
        for (int row = 0; row < ROWS.length; row++) {
            if (ROWS[row].indexOf(lower) >= 0) {
                return row;
            }
        }
        return -1;
    }
}
