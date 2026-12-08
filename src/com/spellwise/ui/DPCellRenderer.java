package com.spellwise.ui;

import com.spellwise.distance.DistanceMatrix;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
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
        DPTableModel model = (DPTableModel) table.getModel();
        DistanceMatrix matrix = model.getMatrix();
        boolean isAnswer = row == matrix.getSource().length() && column == matrix.getTarget().length();
        // blue = being filled now, orange = what it reads from, yellow path only when the table is complete
        if (model.isCurrent(row, column)) {
            setBackground(Theme.CURRENT_CELL_BACKGROUND);
        } else if (model.isReadFrom(row, column)) {
            setBackground(Theme.READ_CELL_BACKGROUND);
        } else if (model.isComplete() && matrix.isOnPath(row, column)) {
            setBackground(Theme.PATH_BACKGROUND);
        } else {
            setBackground(Color.WHITE);
        }
        setForeground(isAnswer && model.isFilled(row, column) ? Theme.ACCENT : Color.BLACK);
        setFont(isAnswer ? BOLD : NORMAL);
        // the cell the user clicked (to see its explanation) gets a blue outline
        setBorder(model.isSelected(row, column) ? BorderFactory.createLineBorder(Theme.ACCENT, 2) : null);
        return this;
    }
}
