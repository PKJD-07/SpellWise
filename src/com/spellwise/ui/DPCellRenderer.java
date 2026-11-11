package com.spellwise.ui;

import com.spellwise.distance.DistanceMatrix;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * Draws one cell of the DP table: yellow if it is on the optimal path, and the final answer
 * cell (bottom-right) in bold blue. Selection colours are ignored on purpose.
 */
final class DPCellRenderer extends DefaultTableCellRenderer {

    private static final Font NORMAL = Theme.TEXT_FONT.deriveFont(Font.PLAIN, 16f);
    private static final Font BOLD = Theme.TEXT_FONT.deriveFont(Font.BOLD, 16f);

    DPCellRenderer() {
        setHorizontalAlignment(CENTER);
    }

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                   boolean hasFocus, int row, int column) {
        super.getTableCellRendererComponent(table, value, false, false, row, column);
        DistanceMatrix matrix = ((DPTableModel) table.getModel()).getMatrix();
        boolean isAnswer = row == matrix.getSource().length() && column == matrix.getTarget().length();
        setBackground(matrix.isOnPath(row, column) ? Theme.PATH_BACKGROUND : Color.WHITE);
        setForeground(isAnswer ? Theme.ACCENT : Color.BLACK);
        setFont(isAnswer ? BOLD : NORMAL);
        return this;
    }
}
