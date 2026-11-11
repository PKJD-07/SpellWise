package com.spellwise.ui;

import com.spellwise.distance.DistanceMatrix;
import com.spellwise.distance.EditDistance;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

/**
 * The "DP Table" tab: type two words, pick an algorithm and see the whole edit-distance
 * table, the path that backtracking takes through it, and the resulting edit steps.
 * Each word is limited to 30 letters, so the table is tiny (at most 31 x 31) and is computed
 * right on the Swing thread without any delay.
 */
final class DPTablePanel extends JPanel {

    private static final int MAX_LENGTH = 30;
    private static final int CELL_WIDTH = 46;
    private static final int CELL_HEIGHT = 30;
    private static final Font BIG_FONT = Theme.TEXT_FONT.deriveFont(Font.BOLD, 16f);

    private final JTextField misspelledField = new JTextField("recieve", 16);
    private final JTextField correctField = new JTextField("receive", 16);
    private final AlgorithmBox algorithmBox = new AlgorithmBox();
    private final JButton computeButton = Theme.primaryButton("Compute");
    private final JLabel messageLabel = new JLabel(" ");
    private final JTable table = new JTable();
    private final DefaultListModel<String> rowLabels = new DefaultListModel<>();
    private final JList<String> rowHeader = new JList<>(rowLabels);
    private final JLabel distanceLabel = new JLabel(" ");
    private final DefaultListModel<String> stepModel = new DefaultListModel<>();
    private final JList<String> stepList = new JList<>(stepModel);

    DPTablePanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.padding(Theme.PADDING));
        configureTable();

        // the table takes all spare height; the result keeps its natural size
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.add(buildTableSection(), BorderLayout.CENTER);
        body.add(buildResultSection(), BorderLayout.SOUTH);
        add(buildControls(), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);

        computeButton.addActionListener(e -> compute());
        misspelledField.addActionListener(e -> compute()); // Enter key
        correctField.addActionListener(e -> compute());
        algorithmBox.addActionListener(e -> compute());
        for (JTextField field : List.of(misspelledField, correctField)) {
            field.getDocument().addDocumentListener(new DocumentChangeListener(() -> messageLabel.setText(" ")));
            LengthLimitFilter.install(field, MAX_LENGTH,
                    () -> messageLabel.setText("Words are limited to " + MAX_LENGTH + " letters."));
        }
        compute();
    }

    /** Fills in the two words and the algorithm, then computes. Used by the "Show DP table" button. */
    void show(String misspelled, String correct, EditDistance algorithm) {
        misspelledField.setText(misspelled);
        correctField.setText(correct);
        algorithmBox.select(algorithm.name());
        compute();
    }

    // ---------- building the screen ----------

    private JPanel buildControls() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.add(label("Misspelled", misspelledField));
        row.add(misspelledField);
        row.add(label("Correct", correctField));
        row.add(correctField);
        row.add(label("Algorithm", algorithmBox));
        row.add(algorithmBox);
        row.add(computeButton);
        row.add(messageLabel); // only shows text when the input is refused
        misspelledField.setFont(Theme.TEXT_FONT);
        correctField.setFont(Theme.TEXT_FONT);
        messageLabel.setForeground(Theme.ERROR_TEXT);

        JPanel controls = new JPanel(new BorderLayout());
        controls.setBorder(Theme.section("Words"));
        controls.add(row, BorderLayout.CENTER);
        return controls;
    }

    private JPanel buildTableSection() {
        JPanel corner = new JPanel();
        corner.setBackground(Theme.HEADER_CELL_BACKGROUND);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setRowHeaderView(rowHeader);
        scroll.setCorner(JScrollPane.UPPER_LEFT_CORNER, corner);
        scroll.getViewport().setBackground(Color.WHITE);

        JLabel legend = new JLabel("Yellow cells = the optimal path found by backtracking.   "
                + "Bold blue = the final answer (the edit distance).");
        legend.setForeground(Theme.MUTED_TEXT);

        JPanel section = new JPanel(new BorderLayout(0, 6));
        section.setBorder(Theme.section("DP table"));
        section.add(scroll, BorderLayout.CENTER);
        section.add(legend, BorderLayout.SOUTH);
        return section;
    }

    private JPanel buildResultSection() {
        distanceLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 30f));
        distanceLabel.setForeground(Theme.ACCENT);
        stepList.setFont(Theme.TEXT_FONT);
        stepList.setLayoutOrientation(JList.VERTICAL_WRAP); // fill 3 rows, then start a new column
        stepList.setVisibleRowCount(3);
        stepList.setFixedCellWidth(260);

        JScrollPane steps = new JScrollPane(stepList);
        steps.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Theme.LINE),
                "Edit steps, from the start of the word to the end"));

        JPanel section = new JPanel(new BorderLayout(20, 0));
        section.setBorder(Theme.section("Result"));
        section.add(distanceLabel, BorderLayout.WEST);
        section.add(steps, BorderLayout.CENTER);
        return section;
    }

    private void configureTable() {
        table.setRowHeight(CELL_HEIGHT);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setGridColor(Theme.LINE);
        table.setDefaultRenderer(Integer.class, new DPCellRenderer());
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.setPreferredScrollableViewportSize(new Dimension(CELL_WIDTH * 10, CELL_HEIGHT * 7));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setResizingAllowed(false);
        table.getTableHeader().setFont(BIG_FONT);
        if (table.getTableHeader().getDefaultRenderer() instanceof DefaultTableCellRenderer) {
            ((DefaultTableCellRenderer) table.getTableHeader().getDefaultRenderer())
                    .setHorizontalAlignment(SwingConstants.CENTER);
        }

        rowHeader.setFixedCellWidth(CELL_WIDTH);
        rowHeader.setFixedCellHeight(CELL_HEIGHT);
        rowHeader.setCellRenderer(new RowHeaderRenderer());
        rowHeader.setFocusable(false);
    }

    private static JLabel label(String text, JComponent labelFor) {
        JLabel label = new JLabel(text);
        label.setLabelFor(labelFor);
        return label;
    }

    // ---------- computing and showing ----------

    private void compute() {
        String misspelled = misspelledField.getText().trim();
        String correct = correctField.getText().trim();
        showMatrix(algorithmBox.selected().computeMatrix(misspelled, correct));
    }

    private void showMatrix(DistanceMatrix matrix) {
        DPTableModel model = new DPTableModel(matrix);
        table.setModel(model);
        for (int c = 0; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setPreferredWidth(CELL_WIDTH);
        }
        rowLabels.clear();
        for (int r = 0; r < model.getRowCount(); r++) {
            rowLabels.addElement(model.getRowLabel(r));
        }

        distanceLabel.setText("Edit distance = " + matrix.getDistance());
        stepModel.clear();
        List<String> steps = matrix.getSteps();
        if (steps.isEmpty()) {
            stepModel.addElement("Nothing to do: both words are empty.");
        }
        for (int i = 0; i < steps.size(); i++) {
            stepModel.addElement((i + 1) + ". " + steps.get(i));
        }
    }

    /** Grey cell with the misspelled word's letter at the left of each row. */
    private static final class RowHeaderRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, false, false);
            setHorizontalAlignment(CENTER);
            setFont(BIG_FONT);
            setBackground(Theme.HEADER_CELL_BACKGROUND);
            setBorder(BorderFactory.createMatteBorder(0, 0, 1, 1, Theme.LINE));
            return this;
        }
    }
}
