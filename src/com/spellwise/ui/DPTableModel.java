package com.spellwise.ui;

import com.spellwise.distance.CellExplanation;
import com.spellwise.distance.DistanceMatrix;
import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;

/**
 * Feeds a DistanceMatrix to a JTable. Column 0 and row 0 stand for the empty word; the other
 * columns are named after the letters of the correct word, the rows after the misspelled word.
 *
 * For the animation the table can be partly filled: cells are filled row by row, and only the
 * first "filled count" cells show their number. A new model starts completely filled.
 */
final class DPTableModel extends AbstractTableModel {

    static final String EMPTY_PREFIX = "ε"; // ε, the empty prefix

    private final DistanceMatrix matrix;
    private int filledCount;
    private List<int[]> readCells = new ArrayList<>(); // cells the current cell reads from
    private int selectedRow = -1; // the cell the user clicked, -1 for none
    private int selectedColumn = -1;

    DPTableModel(DistanceMatrix matrix) {
        this.matrix = matrix;
        this.filledCount = getTotalCells();
    }

    DistanceMatrix getMatrix() {
        return matrix;
    }

    /** The letter shown at the left of a row: ε (empty prefix) for the first row, then the misspelled word's letters. */
    String getRowLabel(int row) {
        return row == 0 ? EMPTY_PREFIX : String.valueOf(matrix.getSource().charAt(row - 1));
    }

    // ---------- animation state ----------

    int getTotalCells() {
        return getRowCount() * getColumnCount();
    }

    int getFilledCount() {
        return filledCount;
    }

    boolean isComplete() {
        return filledCount >= getTotalCells();
    }

    /** Fills the first n cells (row by row) and hides the rest. */
    void setFilledCount(int count) {
        filledCount = Math.max(0, Math.min(count, getTotalCells()));
        readCells = new ArrayList<>();
        if (hasCurrentCell()) {
            readCells = readsFrom(getCurrentRow(), getCurrentColumn());
        }
        fireTableDataChanged();
    }

    /** True while the table is partly filled, so one cell is "the one being filled now". */
    private boolean hasCurrentCell() {
        return filledCount > 0 && !isComplete();
    }

    /** Row of the cell filled last (the blue one), or -1 if there is none. */
    int getCurrentRow() {
        return hasCurrentCell() ? (filledCount - 1) / getColumnCount() : -1;
    }

    int getCurrentColumn() {
        return hasCurrentCell() ? (filledCount - 1) % getColumnCount() : -1;
    }

    boolean isCurrent(int row, int column) {
        return hasCurrentCell() && row == getCurrentRow() && column == getCurrentColumn();
    }

    /** True if the cell is one of the cells the current (blue) cell reads from. */
    boolean isReadFrom(int row, int column) {
        for (int[] cell : readCells) {
            if (cell[0] == row && cell[1] == column) {
                return true;
            }
        }
        return false;
    }

    boolean isFilled(int row, int column) {
        return row * getColumnCount() + column < filledCount;
    }

    /** The neighbours that D[i][j] is computed from: above, left, diagonal, and the swap cell if used. */
    private List<int[]> readsFrom(int i, int j) {
        List<int[]> cells = new ArrayList<>();
        if (i == 0 || j == 0) {
            return cells; // first row and column are base cases
        }
        cells.add(new int[] {i - 1, j});
        cells.add(new int[] {i, j - 1});
        cells.add(new int[] {i - 1, j - 1});
        for (CellExplanation.Option option : matrix.explainCell(i, j).getOptions()) {
            if (option.getName().startsWith("Swap")) {
                cells.add(new int[] {i - 2, j - 2});
            }
        }
        return cells;
    }

    /** Remembers the cell the user clicked, so it can be outlined. */
    void setSelectedCell(int row, int column) {
        selectedRow = row;
        selectedColumn = column;
        fireTableDataChanged();
    }

    boolean isSelected(int row, int column) {
        return row == selectedRow && column == selectedColumn;
    }

    /** Text explaining how a filled cell was computed (from step 2), or a hint if it is still empty. */
    String explain(int row, int column) {
        if (!isFilled(row, column)) {
            return "This cell is not filled yet.";
        }
        return matrix.explainCell(row, column).toText();
    }

    // ---------- the table itself ----------

    @Override
    public int getRowCount() {
        return matrix.getSource().length() + 1;
    }

    @Override
    public int getColumnCount() {
        return matrix.getTarget().length() + 1;
    }

    /** ε (empty prefix) for the first column, then the letters of the correct word. */
    @Override
    public String getColumnName(int column) {
        return column == 0 ? EMPTY_PREFIX : String.valueOf(matrix.getTarget().charAt(column - 1));
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return Integer.class;
    }

    /** The number in the cell, or null (an empty cell) if the animation has not reached it yet. */
    @Override
    public Object getValueAt(int row, int column) {
        return isFilled(row, column) ? matrix.getTable()[row][column] : null;
    }
}
