package com.spellwise.ui;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.index.IndexSpeedComparison;
import com.spellwise.index.IndexSpeedComparison.MethodStats;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.util.Collections;
import java.util.List;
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
 * The "Speed" tab comparing Brute force, BK-tree, and Trie over 100 misspellings
 * with a metrics table and a custom Java 2D bar chart showing time and DP cells filled.
 */
final class SpeedPanel extends JPanel {

    private final JButton runButton = Theme.primaryButton("Run 100-Word Benchmark");
    private final JLabel statusLabel = new JLabel("Waiting for dictionary...");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[] {"Method", "Time / word (ms)", "DP cells / word", "Total DP cells (100 words)"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final BarChartPanel timeChart = new BarChartPanel("Time per word (ms)", true);
    private final BarChartPanel cellsChart = new BarChartPanel("DP cells filled per word", false);

    private WordDictionary dictionary;
    private IndexSpeedComparison runner;
    private boolean hasRunOnce;

    SpeedPanel() {
        super(new BorderLayout(0, Theme.PADDING));
        setBorder(Theme.padding(Theme.PADDING));
        runButton.setEnabled(false);
        runButton.addActionListener(e -> runBenchmark());

        add(buildControls(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
    }

    void setDictionary(WordDictionary dictionary) {
        this.dictionary = dictionary;
        this.runner = null;
        this.hasRunOnce = false;
        runButton.setEnabled(dictionary != null);
        statusLabel.setText(dictionary != null
                ? "Ready to benchmark 100 misspellings against " + String.format("%,d", dictionary.size()) + " words."
                : "Waiting for dictionary...");
    }

    void runIfFirstOpen() {
        if (dictionary != null && !hasRunOnce && runButton.isEnabled()) {
            runBenchmark();
        }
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
        table.setRowHeight(28);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.setGridColor(Theme.LINE);
        table.getTableHeader().setReorderingAllowed(false);

        DefaultTableCellRenderer rightAlign = new DefaultTableCellRenderer();
        rightAlign.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c = 1; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(rightAlign);
        }

        JScrollPane tableScroll = Theme.styleScrollPane(new JScrollPane(table));
        tableScroll.setPreferredSize(new Dimension(600, 155));
        tableScroll.setBorder(Theme.section("100-Misspelling Benchmark Results"));

        JPanel charts = new JPanel(new GridLayout(1, 2, Theme.PADDING, 0));
        charts.setBorder(Theme.section("Java 2D Comparison Charts"));
        charts.add(timeChart);
        charts.add(cellsChart);

        JPanel content = new JPanel(new BorderLayout(0, Theme.PADDING));
        content.add(tableScroll, BorderLayout.NORTH);
        content.add(charts, BorderLayout.CENTER);
        return content;
    }

    private void runBenchmark() {
        if (dictionary == null || !runButton.isEnabled()) {
            return;
        }
        hasRunOnce = true;
        runButton.setEnabled(false);
        statusLabel.setText("Running 100 misspellings across Brute force, BK-tree, and Trie...");

        new SwingWorker<List<MethodStats>, Void>() {
            @Override
            protected List<MethodStats> doInBackground() {
                if (runner == null) {
                    runner = new IndexSpeedComparison(dictionary);
                }
                return runner.run100Words();
            }

            @Override
            protected void done() {
                try {
                    showResults(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    statusLabel.setText("Benchmark failed: " + e.getCause().getMessage());
                } finally {
                    runButton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void showResults(List<MethodStats> stats) {
        tableModel.setRowCount(0);
        for (MethodStats s : stats) {
            tableModel.addRow(new Object[] {
                s.getMethod(),
                String.format("%.3f ms", s.getAvgMillisPerWord()),
                String.format("%,d", s.getAvgDpCellsPerWord()),
                String.format("%,d", s.getTotalDpCells())
            });
        }
        timeChart.setData(stats);
        cellsChart.setData(stats);

        MethodStats brute = stats.get(0);
        MethodStats trie = stats.get(2);
        double speedup = trie.getAvgMillisPerWord() > 0
                ? brute.getAvgMillisPerWord() / trie.getAvgMillisPerWord()
                : 0.0;
        statusLabel.setText(String.format(
                "Trie is %.1fx faster per word than Brute force (%.3f ms vs %.3f ms).",
                speedup, trie.getAvgMillisPerWord(), brute.getAvgMillisPerWord()));
    }

    /** Custom Java 2D vertical bar chart drawing one bar per search method. */
    private static final class BarChartPanel extends JPanel {

        private static final Color BRUTE_COLOR = new Color(0xDC2626);
        private static final Color BK_COLOR = new Color(0xD97706);
        private static final Color TRIE_COLOR = Theme.ACCENT;

        private final String chartTitle;
        private final boolean showTime;
        private List<MethodStats> data = Collections.emptyList();

        private BarChartPanel(String chartTitle, boolean showTime) {
            this.chartTitle = chartTitle;
            this.showTime = showTime;
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(360, 280));
        }

        private void setData(List<MethodStats> data) {
            this.data = data == null ? Collections.emptyList() : data;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int width = getWidth();
                int height = getHeight();

                g2.setColor(Theme.HEADER_BACKGROUND);
                g2.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 14f));
                FontMetrics titleMetrics = g2.getFontMetrics();
                g2.drawString(chartTitle, (width - titleMetrics.stringWidth(chartTitle)) / 2, 24);

                if (data.isEmpty()) {
                    g2.setColor(Theme.MUTED_TEXT);
                    g2.setFont(Theme.TEXT_FONT);
                    String msg = "No data yet - click Run 100-Word Benchmark";
                    int msgW = g2.getFontMetrics().stringWidth(msg);
                    g2.drawString(msg, Math.max(12, (width - msgW) / 2), height / 2);
                    return;
                }

                int leftPad = 36;
                int rightPad = 24;
                int topPad = 46;
                int bottomPad = 46;
                int plotWidth = Math.max(60, width - leftPad - rightPad);
                int plotHeight = Math.max(60, height - topPad - bottomPad);
                int baseLineY = topPad + plotHeight;

                g2.setColor(Theme.LINE);
                g2.drawLine(leftPad, topPad, leftPad, baseLineY);
                g2.drawLine(leftPad, baseLineY, leftPad + plotWidth, baseLineY);

                double maxVal = 0.0;
                for (MethodStats s : data) {
                    double v = showTime ? s.getAvgMillisPerWord() : (double) s.getAvgDpCellsPerWord();
                    maxVal = Math.max(maxVal, v);
                }
                if (maxVal <= 0.0) {
                    maxVal = 1.0;
                }

                int count = data.size();
                int slotWidth = plotWidth / count;
                int barWidth = Math.min(72, Math.max(24, slotWidth / 2));
                Color[] palette = {BRUTE_COLOR, BK_COLOR, TRIE_COLOR};

                for (int i = 0; i < count; i++) {
                    MethodStats s = data.get(i);
                    double val = showTime ? s.getAvgMillisPerWord() : (double) s.getAvgDpCellsPerWord();
                    int barH = (int) Math.round((val / maxVal) * (plotHeight - 18));
                    if (val > 0 && barH < 4) {
                        barH = 4;
                    }
                    int barX = leftPad + i * slotWidth + (slotWidth - barWidth) / 2;
                    int barY = baseLineY - barH;

                    g2.setColor(palette[i % palette.length]);
                    g2.fillRoundRect(barX, barY, barWidth, barH, 6, 6);

                    String valueText = showTime
                            ? String.format("%.3f ms", val)
                            : String.format("%,d", Math.round(val));
                    g2.setColor(Theme.HEADER_BACKGROUND);
                    g2.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 12f));
                    int valW = g2.getFontMetrics().stringWidth(valueText);
                    g2.drawString(valueText, barX + (barWidth - valW) / 2, barY - 6);

                    g2.setFont(Theme.TEXT_FONT.deriveFont(Font.PLAIN, 12f));
                    int lblW = g2.getFontMetrics().stringWidth(s.getMethod());
                    g2.drawString(s.getMethod(), barX + (barWidth - lblW) / 2, baseLineY + 20);
                }
            } finally {
                g2.dispose();
            }
        }
    }
}