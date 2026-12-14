package com.spellwise.ui;

import com.spellwise.distance.EditDistanceComparison;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * The "Why DP?" section of the DP Table tab. Type two words and press Compare: plain recursion,
 * recursion with memoization and the DP table all compute the distance, and a small table shows
 * how much work each one did. The comparison runs on a background thread, so the window never
 * freezes. A short text next to it explains the idea in simple words.
 */
final class WhyDpPanel extends JPanel {

    private static final int MAX_LENGTH = 30;
    private static final String EXPLANATION =
            "Why dynamic programming?\n\n"
            + "1. Optimal substructure: the best way to turn the first i letters into the first j letters "
            + "is built from the best answers for shorter prefixes.\n\n"
            + "2. Overlapping subproblems: plain recursion asks the same small question again and again, "
            + "so the number of calls explodes as the words grow.\n\n"
            + "3. Memoization (top-down) is recursion that saves each answer the first time it is found. "
            + "Tabulation (bottom-up) is the DP table: fill it row by row, no recursion needed.\n\n"
            + "4. Time is O(n*m), one step per cell. Space is O(n*m) for the whole table, "
            + "but only O(m) if you just want the distance, because a row needs only the row above it.";

    private final JTextField sourceField = new JTextField("intention", 12);
    private final JTextField targetField = new JTextField("execution", 12);
    private final JButton compareButton = Theme.primaryButton("Compare");
    private final JLabel messageLabel = new JLabel(" ");
    private final DefaultTableModel resultModel = new DefaultTableModel(
            new Object[] {"Method", "Calls / cells", "Cache hits", "Distance", "Avg time (ms, 5 runs)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JLabel summaryLabel = new JLabel("Press Compare to run the three methods.");

    WhyDpPanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.section("Why DP? Recursion vs memoization vs DP"));

        sourceField.setFont(Theme.TEXT_FONT);
        targetField.setFont(Theme.TEXT_FONT);
        messageLabel.setForeground(Theme.ERROR_TEXT);
        for (JTextField field : new JTextField[] {sourceField, targetField}) {
            LengthLimitFilter.install(field, MAX_LENGTH,
                    () -> messageLabel.setText("Words are limited to " + MAX_LENGTH + " letters."));
            field.addActionListener(e -> compare()); // Enter key
            field.getDocument().addDocumentListener(new DocumentChangeListener(() -> messageLabel.setText(" ")));
        }
        compareButton.addActionListener(e -> compare());

        add(buildInputRow(), BorderLayout.NORTH);
        add(buildCenter(), BorderLayout.CENTER);
    }

    private JPanel buildInputRow() {
        JLabel sourceLabel = new JLabel("Word 1");
        sourceLabel.setLabelFor(sourceField);
        JLabel targetLabel = new JLabel("Word 2");
        targetLabel.setLabelFor(targetField);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.add(sourceLabel);
        row.add(sourceField);
        row.add(targetLabel);
        row.add(targetField);
        row.add(compareButton);
        row.add(messageLabel);
        return row;
    }

    private JPanel buildCenter() {
        JTable resultTable = new JTable(resultModel);
        resultTable.setRowHeight(24);
        resultTable.setFocusable(false);
        resultTable.setRowSelectionAllowed(false);
        resultTable.setGridColor(Theme.LINE);
        resultTable.getTableHeader().setReorderingAllowed(false);
        resultTable.setPreferredScrollableViewportSize(new Dimension(440, 3 * 24));
        // the work counts are the main result, so that column is bold and larger
        DefaultTableCellRenderer countRenderer = new DefaultTableCellRenderer();
        countRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        countRenderer.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 16f));
        resultTable.getColumnModel().getColumn(1).setCellRenderer(countRenderer);
        JScrollPane tableScroll = Theme.styleScrollPane(new JScrollPane(resultTable));

        summaryLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD));
        summaryLabel.setForeground(Theme.ACCENT);
        JLabel noteLabel = new JLabel("Counts are exact; times vary by machine.");
        noteLabel.setForeground(Theme.MUTED_TEXT);
        JPanel notes = new JPanel(new BorderLayout(0, 4));
        notes.add(noteLabel, BorderLayout.NORTH);
        notes.add(summaryLabel, BorderLayout.CENTER);
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.add(tableScroll, BorderLayout.NORTH);
        left.add(notes, BorderLayout.CENTER);

        JTextArea explanation = new JTextArea(EXPLANATION);
        explanation.setEditable(false);
        explanation.setLineWrap(true);
        explanation.setWrapStyleWord(true);
        explanation.setFont(Theme.TEXT_FONT);
        explanation.setCaretPosition(0);
        JScrollPane explanationScroll = Theme.styleScrollPane(new JScrollPane(explanation));
        explanationScroll.setPreferredSize(new Dimension(380, 170));

        JPanel center = new JPanel(new GridLayout(1, 2, 12, 0));
        center.add(left);
        center.add(explanationScroll);
        return center;
    }

    // ---------- running the comparison ----------

    /** Runs the three methods on a background thread; the table and summary are filled in when it ends. */
    private void compare() {
        if (!compareButton.isEnabled()) {
            return; // a comparison is already running
        }
        String source = sourceField.getText().trim();
        String target = targetField.getText().trim();
        compareButton.setEnabled(false);
        summaryLabel.setText("Working...");

        new SwingWorker<EditDistanceComparison.Result[], Void>() {
            @Override
            protected EditDistanceComparison.Result[] doInBackground() {
                boolean tooLong = source.length() > EditDistanceComparison.MAX_RECURSION_LENGTH
                        || target.length() > EditDistanceComparison.MAX_RECURSION_LENGTH;
                return new EditDistanceComparison.Result[] {
                    tooLong ? null : EditDistanceComparison.recursion(source, target), // null = refused
                    EditDistanceComparison.memoization(source, target),
                    EditDistanceComparison.table(source, target)
                };
            }

            @Override
            protected void done() {
                try {
                    show(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    summaryLabel.setText("Could not compare: " + e.getCause().getMessage());
                } finally {
                    compareButton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void show(EditDistanceComparison.Result[] results) {
        EditDistanceComparison.Result recursion = results[0];
        EditDistanceComparison.Result memoization = results[1];
        EditDistanceComparison.Result table = results[2];
        resultModel.setRowCount(0);
        if (recursion == null) {
            resultModel.addRow(new Object[] {"Plain recursion", "refused", "-", "-",
                "words over " + EditDistanceComparison.MAX_RECURSION_LENGTH + " letters"});
        } else {
            addRow(recursion);
        }
        addRow(memoization);
        addRow(table);
        summaryLabel.setText(summaryLine(recursion, memoization, table));
    }

    private void addRow(EditDistanceComparison.Result result) {
        resultModel.addRow(new Object[] {result.getMethod(),
            String.format("%,d", result.getWork()),
            result.getCacheHits() == 0 ? "-" : String.format("%,d", result.getCacheHits()),
            result.getDistance(),
            formatTime(result.getNanos())});
    }

    // ---------- text helpers (static, so they can be tested without a window) ----------

    /** One line such as "DP did 100 cells instead of 1,234,567 calls". Recursion may be null (refused). */
    static String summaryLine(EditDistanceComparison.Result recursion,
                              EditDistanceComparison.Result memoization,
                              EditDistanceComparison.Result table) {
        if (recursion == null) {
            return String.format("Recursion skipped. Memoization made %,d calls; DP did only %,d cells.",
                    memoization.getWork(), table.getWork());
        }
        return String.format("DP did %,d cells instead of %,d calls.", table.getWork(), recursion.getWork());
    }

    /** Nanoseconds as milliseconds with three decimals, e.g. "0.042" (the column header says "ms"). */
    static String formatTime(long nanos) {
        return String.format("%.3f", nanos / 1_000_000.0);
    }
}
