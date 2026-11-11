package com.spellwise.distance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Result of an edit-distance run: the full DP table plus the list of edit steps
 * (Keep / Substitute / Insert / Delete / Swap) found by walking back through it.
 */
public class DistanceMatrix {

    private final String source;
    private final String target;
    private final int[][] table;
    private final boolean transposition;
    private final boolean[][] onPath;
    private final List<String> steps;

    /**
     * @param table         D[i][j] = distance between the first i chars of source and first j chars of target
     * @param transposition true if the table was built with the swap rule (so backtracking may use it)
     */
    public DistanceMatrix(String source, String target, int[][] table, boolean transposition) {
        this.source = source;
        this.target = target;
        this.table = table;
        this.transposition = transposition;
        this.onPath = new boolean[source.length() + 1][target.length() + 1];
        this.steps = Collections.unmodifiableList(backtrack());
    }

    public String getSource() {
        return source;
    }

    public String getTarget() {
        return target;
    }

    /** The full table, size (source.length() + 1) x (target.length() + 1). */
    public int[][] getTable() {
        return table;
    }

    /** The edit distance is the bottom-right cell. */
    public int getDistance() {
        return table[source.length()][target.length()];
    }

    /** Edit steps in order, from the start of the word to the end. */
    public List<String> getSteps() {
        return steps;
    }

    /**
     * True if the backtracking passed through cell (i, j), i.e. the cell is on the optimal path
     * from (0,0) to the bottom-right cell. A swap spans two cells diagonally; the cell in
     * between is marked too, so the path stays in one piece.
     */
    public boolean isOnPath(int i, int j) {
        return onPath[i][j];
    }

    /**
     * Walk from the bottom-right cell back to (0,0). At each cell we pick a move whose
     * previous cell explains the current value, then reverse the list at the end.
     * Every cell we stand on is remembered in onPath.
     */
    private List<String> backtrack() {
        List<String> result = new ArrayList<>();
        int i = source.length();
        int j = target.length();
        while (i > 0 || j > 0) {
            onPath[i][j] = true;
            int here = table[i][j];
            if (i > 0 && j > 0 && source.charAt(i - 1) == target.charAt(j - 1)
                    && here == table[i - 1][j - 1]) {
                result.add("Keep '" + source.charAt(i - 1) + "'");
                i--;
                j--;
            } else if (transposition && i > 1 && j > 1
                    && source.charAt(i - 1) == target.charAt(j - 2)
                    && source.charAt(i - 2) == target.charAt(j - 1)
                    && here == table[i - 2][j - 2] + 1) {
                result.add("Swap '" + source.substring(i - 2, i) + "' to '" + target.substring(j - 2, j) + "'");
                onPath[i - 1][j - 1] = true; // the diagonal cell we jump over, so the path stays connected
                i -= 2;
                j -= 2;
            } else if (i > 0 && j > 0 && here == table[i - 1][j - 1] + 1) {
                result.add("Substitute '" + source.charAt(i - 1) + "' with '" + target.charAt(j - 1) + "'");
                i--;
                j--;
            } else if (i > 0 && here == table[i - 1][j] + 1) {
                result.add("Delete '" + source.charAt(i - 1) + "'");
                i--;
            } else {
                result.add("Insert '" + target.charAt(j - 1) + "'");
                j--;
            }
        }
        onPath[0][0] = true; // the walk always ends in the top-left cell
        Collections.reverse(result);
        return result;
    }

    /** The table as text: target letters across the top, source letters down the side. */
    public String toTable() {
        int width = 1;
        for (int[] row : table) {
            for (int value : row) {
                width = Math.max(width, String.valueOf(value).length());
            }
        }
        String cell = "%" + (width + 1) + "s";
        StringBuilder sb = new StringBuilder();
        sb.append("  ").append(String.format(cell, ""));
        for (int j = 0; j < target.length(); j++) {
            sb.append(String.format(cell, target.charAt(j)));
        }
        sb.append('\n');
        for (int i = 0; i <= source.length(); i++) {
            sb.append(i == 0 ? "  " : " " + source.charAt(i - 1));
            for (int j = 0; j <= target.length(); j++) {
                sb.append(String.format(cell, table[i][j]));
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return toTable();
    }
}
