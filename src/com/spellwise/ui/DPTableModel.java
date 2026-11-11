package com.spellwise.ui;

import com.spellwise.distance.DistanceMatrix;
import javax.swing.table.AbstractTableModel;

/**
 * Feeds a DistanceMatrix to a JTable. Column 0 and row 0 stand for the empty word; the other
 * columns are named after the letters of the correct word, the rows after the misspelled word.
 */
final class DPTableModel extends AbstractTableModel {

    private final DistanceMatrix matrix;

    DPTableModel(DistanceMatrix matrix) {
        this.matrix = matrix;
    }

    DistanceMatrix getMatrix() {
        return matrix;
    }

    /** The letter shown at the left of a row: empty for the first row, then the misspelled word's letters. */
    String getRowLabel(int row) {
        return row == 0 ? "" : String.valueOf(matrix.getSource().charAt(row - 1));
    }

    @Override
    public int getRowCount() {
        return matrix.getSource().length() + 1;
    }

    @Override
    public int getColumnCount() {
        return matrix.getTarget().length() + 1;
    }

    /** Empty for the first column, then the letters of the correct word. */
    @Override
    public String getColumnName(int column) {
        return column == 0 ? "" : String.valueOf(matrix.getTarget().charAt(column - 1));
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return Integer.class;
    }

    @Override
    public Object getValueAt(int row, int column) {
        return matrix.getTable()[row][column];
    }
}
