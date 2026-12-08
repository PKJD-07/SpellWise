package com.spellwise.distance;

import java.util.Collections;
import java.util.List;

/**
 * Explains how one cell D[i][j] of the DP table was computed: each option that was tried
 * (delete, insert, substitute or match, and swap for Damerau-Levenshtein) with its value,
 * and which of them gave the minimum.
 */
public final class CellExplanation {

    /** One way of reaching the cell, e.g. "Delete 'h'" with value D[2][3] + 1 = 2. */
    public static final class Option {
        private final String name;
        private final String formula;
        private final int value;
        private final boolean minimum;

        Option(String name, String formula, int value, boolean minimum) {
            this.name = name;
            this.formula = formula;
            this.value = value;
            this.minimum = minimum;
        }

        public String getName() {
            return name;
        }

        /** The calculation written out, e.g. "D[2][3] + 1". */
        public String getFormula() {
            return formula;
        }

        public int getValue() {
            return value;
        }

        /** True if this option gave the smallest value (ties are all marked). */
        public boolean isMinimum() {
            return minimum;
        }
    }

    private final int row;
    private final int column;
    private final int value;
    private final String headline;
    private final List<Option> options;

    CellExplanation(int row, int column, int value, String headline, List<Option> options) {
        this.row = row;
        this.column = column;
        this.value = value;
        this.headline = headline;
        this.options = Collections.unmodifiableList(options);
    }

    public int getRow() {
        return row;
    }

    public int getColumn() {
        return column;
    }

    /** The value stored in the cell. */
    public int getValue() {
        return value;
    }

    /** One line saying what the cell means. */
    public String getHeadline() {
        return headline;
    }

    /** The options tried, empty for the first row and column (they are base cases). */
    public List<Option> getOptions() {
        return options;
    }

    /** The whole explanation as plain text, ready to show in a text area. */
    public String toText() {
        StringBuilder sb = new StringBuilder(headline).append('\n');
        for (Option option : options) {
            sb.append('\n').append(option.isMinimum() ? "* " : "  ")
              .append(option.getName()).append(": ")
              .append(option.getFormula()).append(" = ").append(option.getValue());
        }
        if (!options.isEmpty()) {
            sb.append("\n\n* = the smallest, so D[").append(row).append("][").append(column)
              .append("] = ").append(value);
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return toText();
    }
}
