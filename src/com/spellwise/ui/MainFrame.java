package com.spellwise.ui;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import com.spellwise.distance.LevenshteinDistance;
import com.spellwise.engine.SpellChecker;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Color;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * The application window: a dark header with the algorithm dropdown, a tab area in the
 * middle and a status bar at the bottom. It loads the dictionary in the background.
 */
public final class MainFrame extends JFrame {

    private final StatusBar statusBar = new StatusBar();
    private final SpellCheckPanel spellCheckPanel = new SpellCheckPanel();
    private final JComboBox<EditDistance> algorithmBox = new JComboBox<>(
            new EditDistance[] {new LevenshteinDistance(), new DamerauLevenshteinDistance()});
    private SpellChecker checker;

    /** Opens the window on the Swing thread. */
    public static void open() {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new MainFrame().setVisible(true);
        });
    }

    private MainFrame() {
        super("SpellWise - Intelligent Spelling Correction");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1200, 750);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);

        algorithmBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof EditDistance) {
                    setText(((EditDistance) value).name());
                }
                return this;
            }
        });
        algorithmBox.setSelectedIndex(1); // Damerau-Levenshtein, the SpellChecker default
        algorithmBox.setEnabled(false); // until the dictionary is loaded

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 14f));
        tabs.addTab("Spell Check", spellCheckPanel);

        add(buildHeader(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        statusBar.setAlgorithm(selectedAlgorithm().name());
        spellCheckPanel.setBusyListener(this::onCheckBusy);
        algorithmBox.addActionListener(e -> onAlgorithmChosen());
        loadDictionary();
    }

    private JPanel buildHeader() {
        JLabel title = new JLabel("SpellWise");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));
        title.setForeground(Color.WHITE);
        JLabel subtitle = new JLabel("Intelligent spelling correction");
        subtitle.setForeground(Theme.HEADER_SUBTLE_TEXT);

        JPanel name = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        name.setOpaque(false);
        name.add(title);
        name.add(subtitle);

        JLabel algorithmLabel = new JLabel("Algorithm");
        algorithmLabel.setForeground(Color.WHITE);
        JPanel algorithm = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        algorithm.setOpaque(false);
        algorithm.add(algorithmLabel);
        algorithm.add(algorithmBox);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.HEADER_BACKGROUND);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, Theme.ACCENT),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        header.add(name, BorderLayout.WEST);
        header.add(algorithm, BorderLayout.EAST);
        return header;
    }

    private EditDistance selectedAlgorithm() {
        return (EditDistance) algorithmBox.getSelectedItem();
    }

    // ---------- dictionary loading ----------

    /** Reads the word list on a background thread so the window stays responsive. */
    private void loadDictionary() {
        statusBar.setBusy(true, "Loading dictionary...");
        new SwingWorker<WordDictionary, Void>() {
            @Override
            protected WordDictionary doInBackground() throws DictionaryLoadException {
                return WordDictionary.load();
            }

            @Override
            protected void done() {
                try {
                    dictionaryLoaded(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    dictionaryFailed(e.getCause());
                }
            }
        }.execute();
    }

    private void dictionaryLoaded(WordDictionary dictionary) {
        checker = new SpellChecker(dictionary, selectedAlgorithm());
        statusBar.setBusy(false, "Ready");
        statusBar.setWordCount(dictionary.size());
        algorithmBox.setEnabled(true);
        spellCheckPanel.setChecker(checker);
    }

    private void dictionaryFailed(Throwable cause) {
        statusBar.setBusy(false, "Dictionary not loaded");
        String detail = cause instanceof DictionaryLoadException ? cause.getMessage() : String.valueOf(cause);
        JOptionPane.showMessageDialog(this,
                "SpellWise could not load its word list.\n\n" + detail
                        + "\n\nExpected file: " + WordDictionary.DEFAULT_FILE.toAbsolutePath()
                        + "\nMake sure data/en_words.txt exists and start SpellWise from the project folder (run.bat).",
                "Dictionary error", JOptionPane.ERROR_MESSAGE);
    }

    // ---------- reacting to the user ----------

    /** Switch the algorithm, then check the text again with it. */
    private void onAlgorithmChosen() {
        if (checker == null) {
            return;
        }
        EditDistance chosen = selectedAlgorithm();
        checker.setAlgorithm(chosen);
        statusBar.setAlgorithm(chosen.name());
        spellCheckPanel.runCheck();
    }

    /** While a check runs the dropdown is locked, so the algorithm never changes mid-check. */
    private void onCheckBusy(boolean busy) {
        algorithmBox.setEnabled(checker != null && !busy);
        statusBar.setBusy(busy, busy ? "Checking text..." : "Ready");
    }
}
