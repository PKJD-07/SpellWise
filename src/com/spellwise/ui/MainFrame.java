package com.spellwise.ui;

import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.EditDistance;
import com.spellwise.engine.LearningModel;
import com.spellwise.engine.SpellChecker;
import com.spellwise.index.BruteForceSearcher;
import com.spellwise.index.CandidateSearcher;
import com.spellwise.index.TrieSearcher;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.UncheckedIOException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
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
 * The application window: a dark header with the Search and Algorithm dropdowns,
 * tabs in the middle (Spell Check, DP Table, Speed, Accuracy) and a status bar at the bottom.
 * It loads the dictionary and builds the Trie index in the background.
 */
public final class MainFrame extends JFrame {

    private final StatusBar statusBar = new StatusBar();
    private final SpellCheckPanel spellCheckPanel = new SpellCheckPanel();
    private final DPTablePanel dpTablePanel = new DPTablePanel();
    private final SpeedPanel speedPanel = new SpeedPanel();
    private final AccuracyPanel accuracyPanel = new AccuracyPanel();
    private final AlgorithmBox algorithmBox = new AlgorithmBox();
    private final JComboBox<CandidateSearcher> searchBox = new JComboBox<>();
    private final JButton aboutButton = new JButton("About");
    private SpellChecker checker;

    private static boolean errorDialogOpen;

    /** Holds the loaded dictionary and prebuilt TrieSearcher from the background thread. */
    private static final class LoadedResources {
        private final WordDictionary dictionary;
        private final TrieSearcher trieSearcher;

        private LoadedResources(WordDictionary dictionary, TrieSearcher trieSearcher) {
            this.dictionary = dictionary;
            this.trieSearcher = trieSearcher;
        }
    }

    /** Opens the window on the Swing thread. */
    public static void open() {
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
        setMinimumSize(new Dimension(980, 560));
        setLocationRelativeTo(null);
        algorithmBox.setEnabled(false);
        searchBox.setEnabled(false);
        configureSearchBox();

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 14f));
        tabs.addTab("Spell Check", spellCheckPanel);
        tabs.addTab("DP Table", dpTablePanel);
        tabs.addTab("Speed", speedPanel);
        tabs.addTab("Accuracy", accuracyPanel);

        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() == speedPanel) {
                speedPanel.runIfFirstOpen();
            }
        });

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
        searchBox.addActionListener(e -> onSearchChosen());
        aboutButton.addActionListener(e -> AboutDialog.open(this));
        loadDictionary();
    }

    private void configureSearchBox() {
        searchBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof CandidateSearcher) {
                    setText(((CandidateSearcher) value).name());
                }
                return this;
            }
        });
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

        JLabel searchLabel = new JLabel("Search");
        searchLabel.setForeground(Color.WHITE);
        JLabel algorithmLabel = new JLabel("Algorithm");
        algorithmLabel.setForeground(Color.WHITE);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        controls.setOpaque(false);
        controls.add(searchLabel);
        controls.add(searchBox);
        controls.add(algorithmLabel);
        controls.add(algorithmBox);
        controls.add(aboutButton);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.HEADER_BACKGROUND);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, Theme.ACCENT),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));
        header.add(name, BorderLayout.WEST);
        header.add(controls, BorderLayout.EAST);
        return header;
    }

    // ---------- dictionary loading ----------

    /** Reads the word list and builds the Trie index on a background thread. */
    private void loadDictionary() {
        statusBar.setBusy(true, "Loading dictionary...");
        EditDistance selectedAlg = algorithmBox.selected();
        new SwingWorker<LoadedResources, Void>() {
            @Override
            protected LoadedResources doInBackground() throws DictionaryLoadException {
                WordDictionary dictionary = WordDictionary.load();
                TrieSearcher trieSearcher = new TrieSearcher(dictionary, selectedAlg);
                return new LoadedResources(dictionary, trieSearcher);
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

    private void dictionaryLoaded(LoadedResources resources) {
        WordDictionary dictionary = resources.dictionary;
        if (dictionary.size() == 0) {
            dictionaryFailed(new DictionaryLoadException("The word list has no words: " + WordDictionary.DEFAULT_FILE, 0));
            return;
        }
        EditDistance selectedAlg = algorithmBox.selected();
        BruteForceSearcher bruteSearcher = new BruteForceSearcher(dictionary, selectedAlg);
        TrieSearcher trieSearcher = resources.trieSearcher;

        searchBox.removeAllItems();
        searchBox.addItem(bruteSearcher);
        searchBox.addItem(trieSearcher);
        searchBox.setSelectedItem(trieSearcher); // TrieSearcher by default

        LearningModel learning;
        String readyMessage = "Ready";
        try {
            learning = LearningModel.load();
        } catch (UncheckedIOException e) {
            learning = new LearningModel(); // start without old learning instead of staying disabled
            readyMessage = "Ready (could not read data/learning.txt)";
        }
        checker = new SpellChecker(dictionary, selectedAlg, trieSearcher, learning);
        statusBar.setBusy(false, readyMessage);
        statusBar.setWordCount(dictionary.size());
        algorithmBox.setEnabled(true);
        searchBox.setEnabled(true);
        spellCheckPanel.setChecker(checker);
        speedPanel.setDictionary(dictionary);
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

    /** Switch between Brute force and Trie at runtime, then re-check the text. */
    private void onSearchChosen() {
        if (checker == null) {
            return;
        }
        CandidateSearcher chosen = (CandidateSearcher) searchBox.getSelectedItem();
        if (chosen != null) {
            checker.setSearcher(chosen);
            spellCheckPanel.runCheck();
        }
    }

    /** While a check runs the dropdowns are locked, so search/algorithm never change mid-check. */
    private void onCheckBusy(boolean busy) {
        algorithmBox.setEnabled(checker != null && !busy);
        searchBox.setEnabled(checker != null && !busy);
        statusBar.setBusy(busy, busy ? "Checking text..." : "Ready");
    }
}