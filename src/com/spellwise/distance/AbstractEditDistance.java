package com.spellwise.distance;

import java.util.Objects;

/**
 * Holds the one and only edit-distance DP (Template Method pattern). Subclasses only
 * choose a name and whether swapping two neighbouring letters counts as a single edit.
 *
 * The recurrence, with D[i][j] = distance between the first i letters of source
 * and the first j letters of target:
 *
 *   D[i][0] = i                      (delete i letters)
 *   D[0][j] = j                      (insert j letters)
 *   D[i][j] = min( D[i-1][j]   + 1,                    delete
 *                  D[i][j-1]   + 1,                    insert
 *                  D[i-1][j-1] + (same letter ? 0 : 1) substitute / keep )
 *   and, only if allowsTransposition():
 *   D[i][j] = min( D[i][j], D[i-2][j-2] + 1 )  when s[i-1]==t[j-2] and s[i-2]==t[j-1]   swap
 */
public abstract class AbstractEditDistance implements EditDistance {

    /** Hook for subclasses: true if "ab" -> "ba" should cost 1 (OSA variant). Off by default. */
    protected boolean allowsTransposition() {
        return false;
    }

    /**
     * Distance only. Each row of the table needs just the row above it (and the one
     * above that, for swaps), so we keep 3 rows: O(m) memory instead of O(n*m).
     */
    @Override
    public int distance(String source, String target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        int m = source.length();
        int n = target.length();

        int[] twoBack = new int[n + 1]; // row i-2
        int[] previous = new int[n + 1]; // row i-1
        int[] current = new int[n + 1]; // row i

        for (int j = 0; j <= n; j++) {
            previous[j] = j; // row 0: D[0][j] = j
        }
        for (int i = 1; i <= m; i++) {
            current[0] = i; // D[i][0] = i
            for (int j = 1; j <= n; j++) {
                int swapBase = (i > 1 && j > 1) ? twoBack[j - 2] : 0;
                current[j] = cell(source, target, i, j, previous[j - 1], previous[j], current[j - 1], swapBase);
            }
            // Slide the window down one row: reuse the oldest array as the next "current".
            int[] oldest = twoBack;
            twoBack = previous;
            previous = current;
            current = oldest;
        }
        return previous[n];
    }

    /** Distance plus the whole table, so the UI can show it and walk back through it. */
    @Override
    public DistanceMatrix computeMatrix(String source, String target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        int m = source.length();
        int n = target.length();

        int[][] table = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) {
            table[i][0] = i;
        }
        for (int j = 0; j <= n; j++) {
            table[0][j] = j;
        }
        for (int i = 1; i <= m; i++) {
            for (int j = 1; j <= n; j++) {
                int swapBase = (i > 1 && j > 1) ? table[i - 2][j - 2] : 0;
                table[i][j] = cell(source, target, i, j, table[i - 1][j - 1], table[i - 1][j], table[i][j - 1], swapBase);
            }
        }
        return new DistanceMatrix(source, target, table, allowsTransposition());
    }

    /**
     * The recurrence for one cell D[i][j]. Both distance() and computeMatrix() call this,
     * so the formula exists in exactly one place.
     *
     * @param diagonal D[i-1][j-1]
     * @param above    D[i-1][j]
     * @param left     D[i][j-1]
     * @param swapBase D[i-2][j-2] (ignored unless i > 1, j > 1 and swaps are allowed)
     */
    private int cell(String source, String target, int i, int j,
                     int diagonal, int above, int left, int swapBase) {
        int substituteCost = source.charAt(i - 1) == target.charAt(j - 1) ? 0 : 1;
        int best = Math.min(above + 1,                 // delete source[i-1]
                   Math.min(left + 1,                  // insert target[j-1]
                            diagonal + substituteCost)); // keep or substitute
        if (allowsTransposition() && i > 1 && j > 1
                && source.charAt(i - 1) == target.charAt(j - 2)
                && source.charAt(i - 2) == target.charAt(j - 1)) {
            best = Math.min(best, swapBase + 1); // swap the last two letters
        }
        return best;
    }
}
