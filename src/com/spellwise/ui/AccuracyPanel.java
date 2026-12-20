package com.spellwise.ui;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.eval.AccuracyEvaluator;
import com.spellwise.eval.AccuracyResult;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * The "Accuracy" tab: the Run button checks every pair in data/common_misspellings.txt with six
 * configurations (Levenshtein / Damerau-Levenshtein, basic / smart ranking) on a background thread,
 * then shows a results table and a Java 2D bar chart of the top-1 accuracy.
 */
final class AccuracyPanel extends JPanel {

    private final JButton runButton = Theme.primaryButton("Run accuracy test");
    private final JLabel statusLabel = new JLabel("Click Run to measure how often the right word is suggested first.");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[] {"Configuration", "Top-1", "Top-3", "Auto-corrected", "Auto-correct right", "Time / word (ms)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final BarChartPanel chart = new BarChartPanel();
    private final JLabel contextLabel = new JLabel(" "); // "Context check: found 28 of 41 ..."

    AccuracyPanel() {
        super(new BorderLayout(0, Theme.PADDING));
        setBorder(Theme.padding(Theme.PADDING));
        runButton.addActionListener(e -> runEvaluation());
        add(buildControls(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
    }

    private JPanel buildControls() {
        statusLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD));
        statusLabel.setForeground(Theme.ACCENT);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        bar.add(runButton);
        bar.add(statusLabel);
        return bar;
    }

    private JPanel buildContent() {
        JTable table = new JTable(tableModel);
        Theme.styleTable(table);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        DefaultTableCellRenderer rightAlign = new DefaultTableCellRenderer();
        rightAlign.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c = 1; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(rightAlign);
        }
        table.getColumnModel().getColumn(0).setPreferredWidth(220);

        JScrollPane tableScroll = Theme.styleScrollPane(new JScrollPane(table));
        tableScroll.setPreferredSize(new Dimension(600, 296)); // header + 6 rows without a scrollbar
        tableScroll.setBorder(Theme.section("Results"));

        JPanel chartBox = new JPanel(new BorderLayout());
        chartBox.setBorder(Theme.section("Top-1 accuracy (the right word is the first suggestion)"));
        chartBox.add(chart, BorderLayout.CENTER);

        contextLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD));
        contextLabel.setBorder(Theme.padding(4));
        JPanel tableArea = new JPanel(new BorderLayout());
        tableArea.add(tableScroll, BorderLayout.CENTER);
        tableArea.add(contextLabel, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, Theme.PADDING));
        content.add(tableArea, BorderLayout.NORTH);
        content.add(chartBox, BorderLayout.CENTER);
        return content;
    }

    /** Runs the evaluation off the Swing thread; the button is locked until it is done. */
    private void runEvaluation() {
        runButton.setEnabled(false);
        statusLabel.setText("Running... (a few seconds)");
        contextLabel.setText(" ");
        new SwingWorker<List<AccuracyResult>, Void>() {
            private volatile String contextText = " ";

            @Override
            protected List<AccuracyResult> doInBackground() throws Exception {
                try {
                    contextText = AccuracyEvaluator.runContextDefault().summary();
                } catch (IOException | DictionaryLoadException e) {
                    contextText = "Context check not measured: " + e.getMessage();
                }
                return AccuracyEvaluator.runDefault();
            }

            @Override
            protected void done() {
                try {
                    showResults(get());
                    contextLabel.setText(contextText);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    statusLabel.setText("The accuracy test was interrupted.");
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    // getMessage() can be null, so fall back to the exception name
                    String reason = cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
                    statusLabel.setText("The accuracy test failed: " + reason);
                } finally {
                    runButton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void showResults(List<AccuracyResult> results) {
        tableModel.setRowCount(0);
        for (AccuracyResult r : results) {
            tableModel.addRow(new Object[] {
                r.getName(),
                String.format(Locale.ROOT, "%.1f%%", r.getTop1Percent()),
                String.format(Locale.ROOT, "%.1f%%", r.getTop3Percent()),
                r.getAutoActed(),
                String.format(Locale.ROOT, "%.1f%%", r.getAutoRightPercent()),
                String.format(Locale.ROOT, "%.3f", r.getAvgMillisPerWord())
            });
        }
        chart.setData(results);
        statusLabel.setText(results.isEmpty() ? "No misspellings were found in the test file."
                : "Tested " + results.get(0).getWords() + " misspellings.");
    }

    /** Custom Java 2D bar chart: one bar per configuration, height = top-1 accuracy (0 to 100 %). */
    private static final class BarChartPanel extends JPanel {

        private static final Color[] COLORS = {Theme.CHART_GREY, Theme.CHART_DARK_GREY, Theme.CHART_LIGHT_BLUE, Theme.ACCENT,
            Theme.CHART_AMBER, Theme.WARNING};

        private List<AccuracyResult> data = Collections.emptyList();

        private BarChartPanel() {
            setBackground(Theme.SURFACE);
            setPreferredSize(new Dimension(600, 280));
        }

        private void setData(List<AccuracyResult> data) {
            this.data = data == null ? Collections.emptyList() : data;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (data.isEmpty()) {
                    g2.setColor(Theme.MUTED_TEXT);
                    g2.setFont(Theme.TEXT_FONT);
                    String message = "No data yet - click Run accuracy test";
                    g2.drawString(message, Math.max(12, (getWidth() - g2.getFontMetrics().stringWidth(message)) / 2),
                            getHeight() / 2);
                    return;
                }
                drawChart(g2);
            } finally {
                g2.dispose();
            }
        }

        private void drawChart(Graphics2D g2) {
            int leftPad = 48;
            int rightPad = 24;
            int topPad = 24;
            int bottomPad = 52;
            int plotWidth = Math.max(60, getWidth() - leftPad - rightPad);
            int plotHeight = Math.max(60, getHeight() - topPad - bottomPad);
            int baseY = topPad + plotHeight;

            // horizontal grid lines at 0, 25, 50, 75 and 100 %
            g2.setFont(Theme.TEXT_FONT.deriveFont(Font.PLAIN, 12f));
            FontMetrics small = g2.getFontMetrics();
            for (int percent = 0; percent <= 100; percent += 25) {
                int y = baseY - plotHeight * percent / 100;
                g2.setColor(Theme.LINE);
                g2.drawLine(leftPad, y, leftPad + plotWidth, y);
                g2.setColor(Theme.MUTED_TEXT);
                String label = percent + "%";
                g2.drawString(label, leftPad - 8 - small.stringWidth(label), y + small.getAscent() / 2 - 1);
            }

            int count = data.size();
            int slot = plotWidth / count;
            int barWidth = Math.min(90, Math.max(30, slot / 2));
            for (int i = 0; i < count; i++) {
                AccuracyResult r = data.get(i);
                int barHeight = (int) Math.round(plotHeight * r.getTop1Percent() / 100.0);
                int barX = leftPad + i * slot + (slot - barWidth) / 2;
                int barY = baseY - barHeight;

                g2.setColor(COLORS[i % COLORS.length]);
                g2.fillRoundRect(barX, barY, barWidth, barHeight, 6, 6);

                // the value above the bar
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 13f));
                String value = String.format("%.1f%%", r.getTop1Percent());
                g2.drawString(value, barX + (barWidth - g2.getFontMetrics().stringWidth(value)) / 2, barY - 6);

                // the name below the bar, split into two lines ("Damerau-Levenshtein" / "smart")
                g2.setFont(Theme.TEXT_FONT.deriveFont(Font.PLAIN, 12f));
                String[] lines = r.getName().split(" \\+ ", 2);
                for (int line = 0; line < lines.length; line++) {
                    int width = g2.getFontMetrics().stringWidth(lines[line]);
                    g2.drawString(lines[line], leftPad + i * slot + (slot - width) / 2, baseY + 18 + line * 16);
                }
            }
        }
    }
}
