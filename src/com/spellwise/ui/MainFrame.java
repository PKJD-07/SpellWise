package com.spellwise.ui;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.EditDistance;
import com.spellwise.engine.SpellChecker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * The application window: a dark header with the algorithm dropdown, a tab area in the
 * middle (Spell Check and DP Table) and a status bar at the bottom. It loads the
 * dictionary in the background.
 */
public final class MainFrame extends JFrame {

    private final StatusBar statusBar = new StatusBar();
    private final SpellCheckPanel spellCheckPanel = new SpellCheckPanel();
    private final DPTablePanel dpTablePanel = new DPTablePanel();
    private final AlgorithmBox algorithmBox = new AlgorithmBox();
    private final JButton aboutButton = new JButton("About");
    private SpellChecker checker;

    private static boolean errorDialogOpen;

    /** Opens the window on the Swing thread. */
    public static void open() {
        // Safety net: an unexpected error shows a dialog instead of failing silently in the console.
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            SwingUtilities.invokeLater(() -> showUnexpectedError(error));
        });
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new MainFrame().setVisible(true);
        });
    }

    /** One dialog at a time, so a repeating error cannot bury the screen in windows. */
    private static void showUnexpectedError(Throwable error) {
        if (errorDialogOpen) {
            return;
        }
        errorDialogOpen = true;
        JOptionPane.showMessageDialog(null,
                "Something unexpected went wrong:\n" + error
                        + "\n\nYou can keep using SpellWise; restart it if it misbehaves.",
                "Unexpected error", JOptionPane.ERROR_MESSAGE);
        errorDialogOpen = false;
    }

    private MainFrame() {
        super("SpellWise - Intelligent Spelling Correction");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1200, 750);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);
        algorithmBox.setEnabled(false); // until the dictionary is loaded

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 14f));
        tabs.addTab("Spell Check", spellCheckPanel);
        tabs.addTab("DP Table", dpTablePanel);

        add(buildHeader(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        statusBar.setAlgorithm(algorithmBox.selected().name());
        spellCheckPanel.setBusyListener(this::onCheckBusy);
        spellCheckPanel.setShowDpTableListener((misspelled, correct) -> {
            dpTablePanel.show(misspelled, correct, algorithmBox.selected());
            tabs.setSelectedComponent(dpTablePanel);
        });
        algorithmBox.addActionListener(e -> onAlgorithmChosen());
        aboutButton.addActionListener(e -> AboutDialog.open(this));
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
        JPanel algorithm = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        algorithm.setOpaque(false);
        algorithm.add(algorithmLabel);
        algorithm.add(algorithmBox);
        algorithm.add(aboutButton);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.HEADER_BACKGROUND);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, Theme.ACCENT),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        header.add(name, BorderLayout.WEST);
        header.add(algorithm, BorderLayout.EAST);
        return header;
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
        if (dictionary.size() == 0) {
            dictionaryFailed(new DictionaryLoadException("The word list has no words: " + WordDictionary.DEFAULT_FILE, 0));
            return;
        }
        checker = new SpellChecker(dictionary, algorithmBox.selected());
        statusBar.setBusy(false, "Ready");
        statusBar.setWordCount(dictionary.size());
        algorithmBox.setEnabled(true);
        spellCheckPanel.setChecker(checker);
    }

    private void dictionaryFailed(Throwable cause) {
        statusBar.setBusy(false, "Dictionary not loaded");
        String detail = cause instanceof DictionaryLoadException ? cause.getMessage() : String.valueOf(cause);
        Object[] options = {"Try again", "Exit"};
        int choice = JOptionPane.showOptionDialog(this,
                "SpellWise could not load its word list.\n\n" + detail
                        + "\n\nExpected file: " + WordDictionary.DEFAULT_FILE.toAbsolutePath()
                        + "\nMake sure data/en_words.txt exists and start SpellWise from the project folder (run.bat)."
                        + "\nFix the problem, then click Try again.",
                "Dictionary error", JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            loadDictionary();
        } else if (choice == 1) {
            System.exit(0);
        }
    }

    // ---------- reacting to the user ----------

    /** Switch the algorithm, then check the text again with it. */
    private void onAlgorithmChosen() {
        if (checker == null) {
            return;
        }
        EditDistance chosen = algorithmBox.selected();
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
