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

    /**
     * Explains how cell D[i][j] got its value: the value of every option (delete, insert,
     * substitute or match, and swap if this table allows it) and which gave the minimum.
     * The first row and column are base cases and have no options.
     */
    public CellExplanation explainCell(int i, int j) {
        if (i < 0 || j < 0 || i >= table.length || j >= table[0].length) {
            throw new IllegalArgumentException("No cell (" + i + ", " + j + ")");
        }
        int value = table[i][j];
        if (i == 0 && j == 0) {
            return new CellExplanation(i, j, value, "D[0][0] = 0: nothing to turn into nothing.", new ArrayList<>());
        }
        if (i == 0) {
            return new CellExplanation(i, j, value, "D[0][" + j + "] = " + j + ": insert the first " + j
                    + " letters of the target into an empty word.", new ArrayList<>());
        }
        if (j == 0) {
            return new CellExplanation(i, j, value, "D[" + i + "][0] = " + i + ": delete the first " + i
                    + " letters of the source.", new ArrayList<>());
        }

        char s = source.charAt(i - 1);
        char t = target.charAt(j - 1);
        List<String> names = new ArrayList<>();
        List<String> formulas = new ArrayList<>();
        List<Integer> values = new ArrayList<>();

        names.add("Delete '" + s + "'");
        formulas.add("D[" + (i - 1) + "][" + j + "] + 1");
        values.add(table[i - 1][j] + 1);

        names.add("Insert '" + t + "'");
        formulas.add("D[" + i + "][" + (j - 1) + "] + 1");
        values.add(table[i][j - 1] + 1);

        int cost = s == t ? 0 : 1;
        names.add(cost == 0 ? "Match '" + s + "'" : "Substitute '" + s + "' with '" + t + "'");
        formulas.add("D[" + (i - 1) + "][" + (j - 1) + "] + " + cost);
        values.add(table[i - 1][j - 1] + cost);

        if (transposition && i > 1 && j > 1
                && source.charAt(i - 1) == target.charAt(j - 2)
                && source.charAt(i - 2) == target.charAt(j - 1)) {
            names.add("Swap '" + source.substring(i - 2, i) + "' to '" + target.substring(j - 2, j) + "'");
            formulas.add("D[" + (i - 2) + "][" + (j - 2) + "] + 1");
            values.add(table[i - 2][j - 2] + 1);
        }

        int smallest = Collections.min(values);
        List<CellExplanation.Option> options = new ArrayList<>();
        for (int k = 0; k < names.size(); k++) {
            options.add(new CellExplanation.Option(names.get(k), formulas.get(k), values.get(k),
                    values.get(k) == smallest));
        }
        String headline = "D[" + i + "][" + j + "]: turning \"" + source.substring(0, i) + "\" into \""
                + target.substring(0, j) + "\"";
        return new CellExplanation(i, j, value, headline, options);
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
