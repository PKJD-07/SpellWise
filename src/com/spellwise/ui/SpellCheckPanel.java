package com.spellwise.ui;

import com.spellwise.dictionary.InvalidWordException;
import com.spellwise.engine.AutoCorrectResult;
import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import com.spellwise.engine.Token;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.io.UncheckedIOException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;

/**
 * The "Spell Check" tab. Left: the text and its buttons. Right: the misspellings and their
 * suggestions (ResultsPanel). Results are cleared whenever the text changes, so a highlight can
 * never point at the wrong word. The check runs in a CheckWorker, one at a time.
 */
final class SpellCheckPanel extends JPanel {

    private static final int MAX_TEXT_LENGTH = 20_000;
    private static final String SAMPLE_TEXT = "I recieved a leter from my freind yesterday. "
            + "He definately wants to seperate the old books from the new ones, "
            + "but teh shelf is too small. We will meet tommorow at the libary.";
    private static final String NOTHING_TO_CHECK = "Nothing to check. Type or paste some text first.";
    private static final String BLANK = " "; // keeps the stats line from collapsing when it is empty

    private final JTextArea textArea = new JTextArea(SAMPLE_TEXT, 10, 40);
    private final MisspellingHighlighter highlighter = new MisspellingHighlighter(textArea);
    private final JButton checkButton = Theme.primaryButton("Check");
    private final JButton clearButton = new JButton("Clear");
    private final JButton sampleButton = new JButton("Load sample");
    private final JButton showTableButton = new JButton("Show DP table");
    private final JButton autoCorrectButton = new JButton("Auto-correct");
    private final ResultsPanel results = new ResultsPanel();
    private final JLabel statsLabel = new JLabel(BLANK);

    private SpellChecker checker;
    private CheckWorker worker; // not null while a check is running
    private AutoCorrectWorker autoWorker; // not null while an auto-correct is running
    private Consumer<Boolean> busyListener = isBusy -> { };
    private BiConsumer<String, String> dpTableListener = (misspelled, correct) -> { };

    SpellCheckPanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.padding(Theme.PADDING));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildTextSide(), results);
        split.setResizeWeight(0.6);
        split.setContinuousLayout(true);
        split.setBorder(null);
        statsLabel.setBorder(Theme.padding(4));
        add(split, BorderLayout.CENTER);
        add(statsLabel, BorderLayout.SOUTH);

        wireEvents();
        updateControls();
        results.clear("Waiting for the dictionary...");
    }

    /** The main window uses this to lock the algorithm dropdown while a check is running. */
    void setBusyListener(Consumer<Boolean> listener) {
        this.busyListener = listener;
    }

    /** The main window uses this to open the DP Table tab; it receives the misspelled word and the correction. */
    void setShowDpTableListener(BiConsumer<String, String> listener) {
        this.dpTableListener = listener;
    }

    /** Called once the dictionary is loaded: from now on checking is possible, so check the sample right away. */
    void setChecker(SpellChecker checker) {
        this.checker = checker;
        updateControls();
        runCheck();
    }

    /** Starts a check on a background thread (does nothing if one is already running). */
    void runCheck() {
        if (checker == null || worker != null || autoWorker != null) {
            return;
        }
        String text = textArea.getText();
        if (text.isBlank()) {
            clearResults(NOTHING_TO_CHECK);
            return;
        }
        clearResults("Checking...");
        statsLabel.setText("Checking... 0%");
        worker = new CheckWorker(checker, text, this::showProgress,
                result -> showResult(text, result), this::showFailure);
        updateControls();
        busyListener.accept(true);
        worker.execute();
    }

    // ---------- building the screen ----------

    private JPanel buildTextSide() {
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setFont(Theme.TEXT_FONT);
        textArea.setMargin(new Insets(6, 6, 6, 6));
        textArea.setSelectionColor(Theme.SELECTED_WORD_BACKGROUND);
        textArea.setSelectedTextColor(Color.BLACK);
        LengthLimitFilter.install(textArea, MAX_TEXT_LENGTH, () -> statsLabel.setText(
                String.format("The text is limited to %,d characters; the extra was cut off.", MAX_TEXT_LENGTH)));

        checkButton.setToolTipText("Find misspelled words in the text (click again to cancel)");
        clearButton.setToolTipText("Remove all text");
        sampleButton.setToolTipText("Put the sample text with a few mistakes back");
        showTableButton.setToolTipText("Select a misspelling first, then see how its edit distance is calculated");
        showTableButton.setEnabled(false);
        autoCorrectButton.setToolTipText("Fix every misspelling that has one clearly best suggestion");
        Theme.matchSizes(checkButton, clearButton, sampleButton, showTableButton, autoCorrectButton);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(checkButton);
        buttons.add(clearButton);
        buttons.add(sampleButton);
        buttons.add(showTableButton);
        buttons.add(autoCorrectButton);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBorder(Theme.section("Your text"));
        side.add(new JScrollPane(textArea), BorderLayout.CENTER);
        side.add(buttons, BorderLayout.SOUTH);
        return side;
    }

    private void wireEvents() {
        checkButton.addActionListener(e -> {
            if (worker == null) {
                runCheck();
            } else {
                worker.requestCancel();
                checkButton.setEnabled(false);
                checkButton.setText("Stopping...");
            }
        });
        clearButton.addActionListener(e -> {
            textArea.setText("");
            textArea.requestFocusInWindow();
        });
        sampleButton.addActionListener(e -> {
            textArea.setText(SAMPLE_TEXT);
            runCheck();
        });
        showTableButton.addActionListener(e -> showDpTable());
        autoCorrectButton.addActionListener(e -> runAutoCorrect());

        textArea.getDocument().addDocumentListener(new DocumentChangeListener(this::textChanged));
        results.onSelection(this::misspellingSelected);
        results.onReplace(this::replaceSelected);
        results.onAddWord(this::addSelectedWordToDictionary);
    }

    // ---------- reacting to the user ----------

    /** Any edit makes the old results wrong: stop a running check and clear everything. */
    private void textChanged() {
        if (worker != null) {
            worker.requestCancel();
        }
        clearResults(worker != null ? "Checking..."
                : textArea.getText().isBlank() ? "Type or paste some text, then click Check."
                : "Text changed. Click Check to update.");
    }

    /** Selects the word in the text, colours it blue and enables the DP table button. */
    private void misspellingSelected(int index) {
        highlighter.paint(results.getMisspellings(), index);
        Misspelling misspelling = results.getSelectedMisspelling();
        if (misspelling != null) {
            Token token = misspelling.getToken();
            textArea.select(token.getStart(), token.getEnd());
        }
        showTableButton.setEnabled(results.getSelectedSuggestion() != null);
    }

    /**
     * Swaps the misspelled word for the chosen suggestion, then checks again. The results are
     * cleared on every edit, so the selected misspelling always matches the current text.
     */
    private void replaceSelected() {
        Misspelling misspelling = results.getSelectedMisspelling();
        Suggestion suggestion = results.getSelectedSuggestion();
        if (worker != null || autoWorker != null || misspelling == null || suggestion == null) {
            return;
        }
        Token token = misspelling.getToken();
        try {
            checker.acceptCorrection(token.getWord(), suggestion.getWord()); // the checker learns from this choice
        } catch (UncheckedIOException e) {
            statsLabel.setText("Could not save what was learned: " + e.getMessage()); // still replace the word
        }
        textArea.replaceRange(suggestion.getWord(), token.getStart(), token.getEnd());
        runCheck();
    }

    /** Adds the selected misspelled word to the dictionary (saved in data/user_words.txt), then checks again. */
    private void addSelectedWordToDictionary() {
        Misspelling misspelling = results.getSelectedMisspelling();
        if (checker == null || worker != null || autoWorker != null || misspelling == null) {
            return;
        }
        try {
            checker.getDictionary().addUserWord(misspelling.getToken().getWord());
        } catch (InvalidWordException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Cannot add word", JOptionPane.WARNING_MESSAGE);
            return;
        } catch (UncheckedIOException e) {
            JOptionPane.showMessageDialog(this, "The word could not be saved:\n" + e.getMessage(),
                    "Cannot add word", JOptionPane.ERROR_MESSAGE);
            return;
        }
        runCheck(); // the word is known now, so it disappears from the misspellings
    }

    /** Opens the DP Table tab for the selected misspelling and the selected suggestion (the top one unless you picked another). */
    private void showDpTable() {
        Misspelling misspelling = results.getSelectedMisspelling();
        Suggestion suggestion = results.getSelectedSuggestion();
        if (misspelling != null && suggestion != null) {
            dpTableListener.accept(misspelling.getToken().getWord(), suggestion.getWord());
        }
    }

    // ---------- auto-correct ----------

    /** Fixes every clearly-best misspelling on a background thread (does nothing if another job is running). */
    private void runAutoCorrect() {
        if (checker == null || worker != null || autoWorker != null) {
            return;
        }
        String text = textArea.getText();
        if (text.isBlank()) {
            clearResults(NOTHING_TO_CHECK);
            return;
        }
        statsLabel.setText("Auto-correcting...");
        autoWorker = new AutoCorrectWorker(checker, text,
                result -> showAutoCorrectResult(text, result), this::showAutoCorrectFailure);
        updateControls();
        busyListener.accept(true);
        autoWorker.execute();
    }

    private void showAutoCorrectResult(String originalText, AutoCorrectResult result) {
        finishAutoCorrect();
        if (!textArea.getText().equals(originalText)) {
            statsLabel.setText("The text changed while auto-correcting, so nothing was applied.");
            return;
        }
        if (result.getChanges().isEmpty()) {
            statsLabel.setText("Auto-correct changed nothing.");
        } else {
            textArea.setText(result.getCorrectedText()); // clears the old results
            runCheck();
        }
        JTextArea summary = new JTextArea(autoCorrectSummary(result), 10, 36);
        summary.setEditable(false);
        summary.setFont(Theme.TEXT_FONT);
        JOptionPane.showMessageDialog(this, new JScrollPane(summary), "Auto-correct", JOptionPane.INFORMATION_MESSAGE);
    }

    /** "Changed 3 words:" + one line per change, then how many words were skipped. */
    private static String autoCorrectSummary(AutoCorrectResult result) {
        StringBuilder text = new StringBuilder();
        if (result.getChanges().isEmpty()) {
            text.append("No words were changed.\n");
        } else {
            text.append("Changed ").append(result.getChanges().size()).append(" word(s):\n");
            for (String change : result.getChanges()) {
                text.append("  ").append(change).append('\n');
            }
        }
        text.append('\n').append("Skipped ").append(result.getSkippedCount())
                .append(" word(s): no suggestion, or no clearly best one.");
        return text.toString();
    }

    private void showAutoCorrectFailure(Throwable error) {
        finishAutoCorrect();
        statsLabel.setText(BLANK);
        JOptionPane.showMessageDialog(this, "Auto-correct failed:\n" + error,
                "Auto-correct error", JOptionPane.ERROR_MESSAGE);
    }

    private void finishAutoCorrect() {
        autoWorker = null;
        updateControls();
        busyListener.accept(false);
    }

    // ---------- showing results ----------

    private void showProgress(int percent) {
        if (worker != null) {
            statsLabel.setText("Checking... " + percent + "%");
        }
    }

    private void showResult(String checkedText, CheckWorker.Result result) {
        finishCheck();
        if (!textArea.getText().equals(checkedText)) {
            textChanged(); // the user typed while we were checking; the result no longer fits
            return;
        }
        if (result.isCancelled()) {
            clearResults("Check cancelled. Click Check to start again.");
            return;
        }
        results.showMisspellings(result.getMisspellings(),
                result.getWordCount() == 0 ? NOTHING_TO_CHECK : "No misspellings found.");
        highlighter.paint(results.getMisspellings(), -1);
        statsLabel.setText(String.format("Words checked: %d   |   Misspellings: %d   |   Time: %d ms",
                result.getWordCount(), result.getMisspellings().size(), result.getMillis()));
    }

    private void showFailure(Throwable error) {
        finishCheck();
        clearResults("The check failed.");
        JOptionPane.showMessageDialog(this, "The spell check failed:\n" + error,
                "Spell check error", JOptionPane.ERROR_MESSAGE);
    }

    /** The worker is done (or gone): unlock the buttons and the algorithm dropdown. */
    private void finishCheck() {
        worker = null;
        updateControls();
        busyListener.accept(false);
    }

    private void clearResults(String message) {
        highlighter.clear();
        results.clear(message);
        statsLabel.setText(BLANK);
    }

    private void updateControls() {
        boolean busy = worker != null;
        boolean autoBusy = autoWorker != null;
        checkButton.setText(busy ? "Cancel" : "Check");
        checkButton.setEnabled(checker != null && !autoBusy);
        sampleButton.setEnabled(checker != null && !busy && !autoBusy);
        autoCorrectButton.setEnabled(checker != null && !busy && !autoBusy);
    }
}
