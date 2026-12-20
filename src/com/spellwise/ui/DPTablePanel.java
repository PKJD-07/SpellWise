package com.spellwise.ui;

import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.DistanceMatrix;
import com.spellwise.distance.EditDistance;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.Timer;

/**
 * The "DP Table" tab: type two words (the algorithm is the one chosen in the window header) and see the whole edit-distance
 * table, the path that backtracking takes through it, and the resulting edit steps.
 * Each word is limited to 30 letters, so the table is tiny (at most 31 x 31) and is computed
 * right on the Swing thread without any delay.
 *
 * The table can also be animated: a Swing Timer fills one cell per tick, row by row, so the
 * event thread is never blocked. Clicking a filled cell explains how its number was computed.
 */
final class DPTablePanel extends JPanel {

    private static final int MAX_LENGTH = 30;
    private static final int CELL_WIDTH = 46;
    private static final int CELL_HEIGHT = 30;
    private static final int MAX_VISIBLE_COLUMNS = 12;
    private static final Font BIG_FONT = Theme.TEXT_FONT.deriveFont(Font.BOLD, 16f);
    private static final String HINT = "Click any filled cell to see how its number was computed.";

    private final JTextField misspelledField = new JTextField("recieve", 16);
    private final JTextField correctField = new JTextField("receive", 16);
    // the algorithm comes from the dropdown in the window header (see setAlgorithm)
    private EditDistance algorithm = new DamerauLevenshteinDistance();
    private final JLabel algorithmNote = new JLabel();
    private final JButton computeButton = Theme.primaryButton("Compute");
    private final JLabel messageLabel = new JLabel(" ");
    private final JTable table = new JTable();
    private final JPanel tableHolder = new JPanel(new BorderLayout()); // keeps the table pane only as wide as needed
    private final DefaultListModel<String> rowLabels = new DefaultListModel<>();
    private final JList<String> rowHeader = new JList<>(rowLabels);
    private final JLabel distanceLabel = new JLabel(" ");
    private final DefaultListModel<String> stepModel = new DefaultListModel<>();
    private final JList<String> stepList = new JList<>(stepModel);

    // animation controls
    private final JButton animateButton = Theme.primaryButton("Animate");
    private final JButton pauseButton = new JButton("Pause");
    private final JButton stepButton = new JButton("Step");
    private final JButton showAllButton = new JButton("Show all");
    private final JSlider speedSlider = new JSlider(1, 10, 5);
    private final JLabel progressLabel = new JLabel(" ");
    private final JTextArea explanationArea = new JTextArea(HINT);
    private final Timer timer; // one tick = one cell

    DPTablePanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.padding(Theme.PADDING));
        configureTable();
        timer = new Timer(delayForSpeed(speedSlider.getValue()), e -> timerTick());
        timer.setInitialDelay(0); // the first cell appears at once; the slider only sets the pause between cells

        // the table takes all spare height; the result keeps its natural size
        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.add(buildTableArea(), BorderLayout.CENTER);
        body.add(buildResultSection(), BorderLayout.SOUTH);
        // the "Why DP?" section goes below; the tab scrolls if the window is too small for everything
        ScrollableColumn column = new ScrollableColumn();
        column.add(body, BorderLayout.CENTER);
        column.add(new WhyDpPanel(), BorderLayout.SOUTH);
        JScrollPane scrollArea = Theme.styleScrollPane(new JScrollPane(column));
        scrollArea.setBorder(BorderFactory.createEmptyBorder());
        scrollArea.getVerticalScrollBar().setUnitIncrement(16);
        add(buildControls(), BorderLayout.NORTH);
        add(scrollArea, BorderLayout.CENTER);

        computeButton.addActionListener(e -> compute());
        misspelledField.addActionListener(e -> compute()); // Enter key
        correctField.addActionListener(e -> compute());
        for (JTextField field : List.of(misspelledField, correctField)) {
            field.getDocument().addDocumentListener(new DocumentChangeListener(() -> messageLabel.setText(" ")));
            LengthLimitFilter.install(field, MAX_LENGTH,
                    () -> messageLabel.setText("Words are limited to " + MAX_LENGTH + " letters."));
        }
        animateButton.addActionListener(e -> animate());
        pauseButton.addActionListener(e -> pause());
        stepButton.addActionListener(e -> step());
        showAllButton.addActionListener(e -> showAll());
        speedSlider.addChangeListener(e -> timer.setDelay(delayForSpeed(speedSlider.getValue())));
        compute();
    }

    /** Fills in the two words and the algorithm, then computes. Used by the "Show DP table" button. */
    void show(String misspelled, String correct, EditDistance algorithm) {
        misspelledField.setText(misspelled);
        correctField.setText(correct);
        setAlgorithm(algorithm);
    }

    /** Called when the header's Algorithm dropdown changes: shows the table again with that algorithm. */
    void setAlgorithm(EditDistance algorithm) {
        this.algorithm = algorithm;
        algorithmNote.setText("Algorithm: " + algorithm.name() + "  (change it at the top)");
        compute();
    }

    // ---------- building the screen ----------

    private JPanel buildControls() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.add(label("Misspelled", misspelledField));
        row.add(misspelledField);
        row.add(label("Correct", correctField));
        row.add(correctField);
        row.add(computeButton);
        row.add(algorithmNote);
        row.add(messageLabel); // only shows text when the input is refused
        misspelledField.setFont(Theme.TEXT_FONT);
        correctField.setFont(Theme.TEXT_FONT);
        messageLabel.setForeground(Theme.ERROR_TEXT);
        algorithmNote.setForeground(Theme.MUTED_TEXT);
        algorithmNote.setText("Algorithm: " + algorithm.name() + "  (change it at the top)");

        JPanel controls = new JPanel(new BorderLayout());
        controls.setBorder(Theme.section("Words"));
        controls.add(row, BorderLayout.CENTER);
        return controls;
    }

    /** The table with its buttons on the left and the cell explanation on the right. */
    private JPanel buildTableArea() {
        JPanel area = new JPanel(new BorderLayout(8, 0));
        area.add(buildTableSection(), BorderLayout.CENTER);
        area.add(buildExplanationSection(), BorderLayout.EAST);
        return area;
    }

    private JPanel buildTableSection() {
        JPanel corner = new JPanel() { }; // a subclass, so Theme.finishCards keeps its header colour
        corner.setBackground(Theme.HEADER_CELL_BACKGROUND);
        JScrollPane scroll = Theme.styleScrollPane(new JScrollPane(table));
        scroll.setRowHeaderView(rowHeader);
        scroll.setCorner(JScrollPane.UPPER_LEFT_CORNER, corner);
        scroll.getViewport().setBackground(Theme.SURFACE);

        JLabel legend = new JLabel("<html>Blue = the cell being filled.  Orange = the cells it reads from.  "
                + "Yellow = the optimal path (shown when the table is complete).<br>"
                + "Bold blue number = the final answer (the edit distance).</html>");
        legend.setForeground(Theme.MUTED_TEXT);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.add(buildAnimationBar(), BorderLayout.NORTH);
        south.add(legend, BorderLayout.SOUTH);

        JPanel section = new JPanel(new BorderLayout(0, 6));
        section.setBorder(Theme.section("DP table"));
        // the scroll pane sits at the left and is only as wide as the table needs (no leftover width)
        tableHolder.setOpaque(false);
        tableHolder.add(scroll, BorderLayout.WEST);
        section.add(tableHolder, BorderLayout.CENTER);
        section.add(south, BorderLayout.SOUTH);
        return section;
    }

    private JPanel buildAnimationBar() {
        Theme.matchSizes(animateButton, pauseButton, stepButton, showAllButton);
        speedSlider.setPreferredSize(new Dimension(120, 24));
        speedSlider.setToolTipText("Animation speed");
        progressLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.add(animateButton);
        bar.add(pauseButton);
        bar.add(stepButton);
        bar.add(showAllButton);
        bar.add(new JLabel("Slow"));
        bar.add(speedSlider);
        bar.add(new JLabel("Fast"));
        bar.add(progressLabel);
        return bar;
    }

    private JPanel buildExplanationSection() {
        explanationArea.setEditable(false);
        explanationArea.setLineWrap(true);
        explanationArea.setWrapStyleWord(true);
        explanationArea.setFont(Theme.TEXT_FONT);
        JScrollPane scroll = Theme.styleScrollPane(new JScrollPane(explanationArea));
        scroll.setPreferredSize(new Dimension(300, 100));

        JPanel section = new JPanel(new BorderLayout());
        section.setBorder(Theme.section("How was this cell computed?"));
        section.add(scroll, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildResultSection() {
        distanceLabel.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 30f));
        distanceLabel.setForeground(Theme.ACCENT);
        stepList.setFont(Theme.TEXT_FONT);
        stepList.setLayoutOrientation(JList.VERTICAL_WRAP); // fill 3 rows, then start a new column
        stepList.setVisibleRowCount(3);
        stepList.setFixedCellWidth(260);

        JScrollPane steps = Theme.styleScrollPane(new JScrollPane(stepList));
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
        Theme.styleTableHeader(table.getTableHeader(), true);
        table.getTableHeader().setResizingAllowed(false);
        table.getTableHeader().setFont(BIG_FONT);
        // clicking a cell explains how it was computed
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                int column = table.columnAtPoint(e.getPoint());
                if (row >= 0 && column >= 0) {
                    showExplanation(row, column);
                }
            }
        });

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
        timer.stop(); // new words: any running animation is out of date
        String misspelled = misspelledField.getText().trim();
        String correct = correctField.getText().trim();
        showMatrix(algorithm.computeMatrix(misspelled, correct));
    }

    private void showMatrix(DistanceMatrix matrix) {
        DPTableModel model = new DPTableModel(matrix);
        table.setModel(model);
        for (int c = 0; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setPreferredWidth(CELL_WIDTH);
        }
        // viewport fits the data columns exactly (up to 12, then it scrolls sideways)
        int visibleColumns = Math.min(table.getColumnCount(), MAX_VISIBLE_COLUMNS);
        table.setPreferredScrollableViewportSize(new Dimension(CELL_WIDTH * visibleColumns, CELL_HEIGHT * 7));
        tableHolder.revalidate(); // the scroll pane is a validate root, so refresh its holder directly
        tableHolder.repaint();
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
        explanationArea.setText(HINT);
        refreshAnimationState();
    }

    // ---------- the animation ----------

    private DPTableModel model() {
        return (DPTableModel) table.getModel();
    }

    /** Speed 1 (slowest) to 10 (fastest) as a delay between two cells, in milliseconds. */
    private static int delayForSpeed(int speed) {
        return 1060 - speed * 100;
    }

    /** Starts (or continues) filling the table; a complete table starts again from empty. */
    private void animate() {
        if (model().isComplete()) {
            model().setFilledCount(0);
            explanationArea.setText(HINT);
        }
        timer.start();
        refreshAnimationState();
    }

    private void pause() {
        timer.stop();
        refreshAnimationState();
    }

    /** Fills exactly one more cell; from a complete table it starts again at the first cell. */
    private void step() {
        timer.stop();
        if (model().isComplete()) {
            model().setFilledCount(0);
        }
        fillNextCell();
    }

    private void showAll() {
        timer.stop();
        model().setFilledCount(model().getTotalCells());
        refreshAnimationState();
    }

    /** One timer tick (runs on the Swing thread). */
    private void timerTick() {
        if (model().isComplete()) {
            timer.stop();
            refreshAnimationState();
            return;
        }
        fillNextCell();
    }

    private void fillNextCell() {
        DPTableModel model = model();
        model.setFilledCount(model.getFilledCount() + 1);
        int index = model.getFilledCount() - 1; // the cell just filled
        showExplanation(index / model.getColumnCount(), index % model.getColumnCount());
        if (model.isComplete()) {
            timer.stop();
        }
        refreshAnimationState();
    }

    private void showExplanation(int row, int column) {
        model().setSelectedCell(row, column);
        explanationArea.setText(model().explain(row, column));
        explanationArea.setCaretPosition(0);
    }

    /** Updates the "Cell 23 of 56" label and which buttons can be used. */
    private void refreshAnimationState() {
        DPTableModel model = model();
        progressLabel.setText(model.isComplete()
                ? "All " + model.getTotalCells() + " cells filled"
                : "Cell " + model.getFilledCount() + " of " + model.getTotalCells());
        animateButton.setEnabled(!timer.isRunning());
        pauseButton.setEnabled(timer.isRunning());
        showAllButton.setEnabled(!model.isComplete());
    }

    /** A panel that is as wide as the window but may be taller, so the tab scrolls up and down only. */
    private static final class ScrollableColumn extends JPanel implements Scrollable {
        ScrollableColumn() {
            super(new BorderLayout(0, 8));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return visibleRect.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        /** When the window is taller than the content, stretch to fill it (like before). */
        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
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
