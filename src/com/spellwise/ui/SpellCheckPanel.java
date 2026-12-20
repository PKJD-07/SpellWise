package com.spellwise.ui;

import com.spellwise.context.ContextError;
import com.spellwise.dictionary.InvalidWordException;
import com.spellwise.engine.AutoCorrectResult;
import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import com.spellwise.engine.Token;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoManager;

/**
 * The "Spell Check" tab. Left: the text and its buttons. Right: the misspellings and their
 * suggestions (ResultsPanel). Results are cleared whenever the text changes, so a highlight can
 * never point at the wrong word. The check runs in a CheckWorker, one at a time, and starts by
 * itself 350 ms after the user stops typing. Right-click opens a menu, Ctrl+Z / Ctrl+Y undo and redo.
 */
final class SpellCheckPanel extends JPanel {

    private static final int MAX_TEXT_LENGTH = 20_000;
    private static final int AUTO_CHECK_DELAY_MS = 350; // pause after the last key before checking
    private static final String SAMPLE_TEXT = "I recieved a leter from my freind yesterday. "
            + "He definately wants to seperate the old books from the new ones, "
            + "but teh shelf is too small. We will meet tommorow at the libary.";
    private static final String NOTHING_TO_CHECK = "Nothing to check. Type or paste some text first.";
    private static final String BLANK = " "; // keeps the stats line from collapsing when it is empty

    private final JTextArea textArea = new JTextArea(SAMPLE_TEXT, 10, 40);
    private final MisspellingHighlighter highlighter = new MisspellingHighlighter(textArea);
    private final JButton checkButton = Theme.primaryButton("Check");
    private final JButton openButton = new JButton("Open...");
    private final JButton saveButton = new JButton("Save...");
    private final JButton clearButton = new JButton("Clear");
    private final JButton sampleButton = new JButton("Load sample");
    private final JButton showTableButton = new JButton("Show DP table");
    private final JButton autoCorrectButton = new JButton("Auto-correct");
    private final ResultsPanel results = new ResultsPanel();
    private final JLabel statsLabel = new JLabel(BLANK);
    private final StatTile wordsTile = new StatTile("Words checked", Theme.TEXT);
    private final StatTile spellingTile = new StatTile("Spelling errors", Theme.MISSPELLED_UNDERLINE);
    private final StatTile contextTile = new StatTile("Context errors", Theme.CONTEXT_UNDERLINE);
    private final StatTile timeTile = new StatTile("Time (ms)", Theme.TEXT);
    private final JCheckBox contextBox = new JCheckBox("Context check", true);
    private List<ContextError> contextErrors = Collections.emptyList(); // blue-underlined words of the shown results

    private SpellChecker checker;
    private CheckWorker worker; // not null while a check is running
    private AutoCorrectWorker autoWorker; // not null while an auto-correct is running
    private Consumer<Boolean> busyListener = isBusy -> { };
    private BiConsumer<String, String> dpTableListener = (misspelled, correct) -> { };

    /** Waits until the user stops typing, then starts a check. It runs on the Swing thread, the check does not. */
    private final Timer autoCheckTimer = new Timer(AUTO_CHECK_DELAY_MS, e -> runCheck());
    private final UndoManager undoManager = new UndoManager();
    /** Goes up on every edit and every new check; a result from an older number is out of date and is dropped. */
    private int latestCheck;
    private boolean checkAgain; // a check was asked for while an older one was still stopping
    private CompoundEdit groupedEdit; // not null while several text edits count as one undo step

    SpellCheckPanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.padding(Theme.PADDING));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildTextSide(), results);
        split.setResizeWeight(0.6);
        split.setContinuousLayout(true);
        split.setBorder(null);
        split.setDividerSize(10);
        split.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI() { // a plain divider in the page colour
            @Override
            public javax.swing.plaf.basic.BasicSplitPaneDivider createDefaultDivider() {
                return new javax.swing.plaf.basic.BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        g.setColor(Theme.BACKGROUND);
                        g.fillRect(0, 0, getWidth(), getHeight());
                    }
                };
            }
        });
        split.setBorder(null);
        statsLabel.setBorder(Theme.padding(4));
        contextBox.setEnabled(false); // until the checker (and its word pairs) are ready
        contextBox.setToolTipText("Also look for correctly spelled but wrong words (their / there, then / than ...) "
                + "and rank suggestions using the words around them");
        add(buildStatsHeader(), BorderLayout.NORTH);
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
        boolean hasContext = checker.hasContextModel();
        contextBox.setEnabled(hasContext);
        if (!hasContext) {
            contextBox.setToolTipText("data/bigrams.txt could not be loaded, so the context check is not available");
        }
        checker.setContextEnabled(hasContext && contextBox.isSelected());
        updateControls();
        runCheck();
    }

    /**
     * Starts a check on a background thread. If an older check is still finishing, it is told to
     * stop and the new check starts as soon as it has (the checker is not thread-safe, so two
     * checks never run at the same time).
     */
    void runCheck() {
        autoCheckTimer.stop(); // this check replaces any check that was waiting for the timer
        if (checker == null || autoWorker != null) {
            return;
        }
        if (worker != null) {
            worker.requestCancel();
            checkAgain = true;
            return;
        }
        String text = textArea.getText();
        if (text.isBlank()) {
            clearResults(NOTHING_TO_CHECK);
            return;
        }
        clearResults("Checking...");
        statsLabel.setText("Checking... 0%");
        int checkNumber = ++latestCheck;
        worker = new CheckWorker(checker, text, this::showProgress,
                result -> showResult(checkNumber, result), error -> showFailure(checkNumber, error));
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
        textArea.setSelectedTextColor(Theme.TEXT);
        LengthLimitFilter.install(textArea, MAX_TEXT_LENGTH, () -> statsLabel.setText(
                String.format("The text is limited to %,d characters; the extra was cut off.", MAX_TEXT_LENGTH)));

        checkButton.setToolTipText("Find misspelled words in the text (click again to cancel)");
        clearButton.setToolTipText("Remove all text");
        sampleButton.setToolTipText("Put the sample text with a few mistakes back");
        showTableButton.setToolTipText("Select a misspelling first, then see how its edit distance is calculated");
        showTableButton.setEnabled(false);
        autoCorrectButton.setToolTipText("Fix every misspelling that has one clearly best suggestion");
        openButton.setToolTipText("Load a text file (UTF-8) into the text box");
        saveButton.setToolTipText("Save the text to a file (UTF-8)");
        Theme.matchSizes(checkButton, openButton, saveButton, clearButton, sampleButton, showTableButton,
                autoCorrectButton);

        JPanel buttons = new JPanel(new GridLayout(1, 0, 8, 0)); // equal buttons that share the width, so all stay visible
        buttons.add(checkButton);
        buttons.add(openButton);
        buttons.add(saveButton);
        buttons.add(clearButton);
        buttons.add(sampleButton);
        buttons.add(showTableButton);
        buttons.add(autoCorrectButton);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBorder(Theme.section("Your text"));
        side.add(Theme.styleScrollPane(new JScrollPane(textArea)), BorderLayout.CENTER);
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
        openButton.addActionListener(e -> openFile());
        saveButton.addActionListener(e -> saveFile());
        clearButton.addActionListener(e -> {
            asOneUndoStep(() -> textArea.setText(""));
            textArea.requestFocusInWindow();
        });
        sampleButton.addActionListener(e -> {
            asOneUndoStep(() -> textArea.setText(SAMPLE_TEXT));
            runCheck();
        });
        showTableButton.addActionListener(e -> showDpTable());
        autoCorrectButton.addActionListener(e -> runAutoCorrect());
        contextBox.addActionListener(e -> {
            if (checker != null) {
                checker.setContextEnabled(contextBox.isSelected());
                runCheck(); // the results change when context is turned on or off
            }
        });

        autoCheckTimer.setRepeats(false); // one check per pause, not one every 350 ms
        textArea.getDocument().addDocumentListener(new DocumentChangeListener(this::textChanged));
        installUndoRedo();
        textArea.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                showContextMenu(e); // on some systems the right button opens the menu on press...
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showContextMenu(e); // ...on others (Windows) on release
            }
        });
        results.onSelection(this::misspellingSelected);
        results.onReplace(this::replaceSelected);
        results.onAddWord(this::addSelectedWordToDictionary);
    }

    // ---------- reacting to the user ----------

    /**
     * Any edit makes the old results wrong: stop a running check, clear everything and
     * (re)start the timer, so the text is checked 350 ms after the last key.
     */
    private void textChanged() {
        latestCheck++; // a check that is still running is now out of date
        if (worker != null) {
            worker.requestCancel();
        }
        boolean blank = textArea.getText().isBlank();
        clearResults(blank ? "Type or paste some text, then click Check."
                : checker == null ? "Text changed. Click Check to update."
                : "Text changed. Checking in a moment...");
        if (checker != null && !blank) {
            autoCheckTimer.restart();
        } else {
            autoCheckTimer.stop();
        }
    }

    // ---------- open / save ----------

    /** Asks for a text file and puts its content into the text box (cut to the length limit). */
    private void openFile() {
        JFileChooser chooser = Theme.fileChooser("Open text file");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        try {
            String text = TextFiles.read(file, MAX_TEXT_LENGTH + 1); // one extra character shows it was cut
            asOneUndoStep(() -> textArea.setText(text));
            textArea.setCaretPosition(0);
        } catch (IOException | RuntimeException error) {
            showFileError("open", file, error);
        }
    }

    /** Asks where to save and writes the text there; asks before replacing an existing file. */
    private void saveFile() {
        JFileChooser chooser = Theme.fileChooser("Save text file");
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        if (Files.exists(file) && JOptionPane.showConfirmDialog(this,
                file.getFileName() + " already exists. Replace it?", "Save",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            TextFiles.write(file, textArea.getText());
            statsLabel.setText("Saved " + file.getFileName());
        } catch (IOException | RuntimeException error) {
            showFileError("save", file, error);
        }
    }

    private void showFileError(String action, Path file, Exception error) {
        String reason = error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName();
        JOptionPane.showMessageDialog(this, "Could not " + action + " " + file.getFileName() + ":\n" + reason,
                "File error", JOptionPane.ERROR_MESSAGE);
    }

    // ---------- undo / redo ----------

    /** Ctrl+Z undoes and Ctrl+Y redoes the last edits of the text. */
    private void installUndoRedo() {
        textArea.getDocument().addUndoableEditListener(e -> {
            if (groupedEdit != null) {
                groupedEdit.addEdit(e.getEdit()); // part of one bigger action
            } else {
                undoManager.addEdit(e.getEdit());
            }
        });
        bindKey(KeyEvent.VK_Z, "undo", () -> {
            if (undoManager.canUndo()) {
                undoManager.undo();
            }
        });
        bindKey(KeyEvent.VK_Y, "redo", () -> {
            if (undoManager.canRedo()) {
                undoManager.redo();
            }
        });
    }

    /** Replacing text removes and inserts; grouping those edits makes Ctrl+Z undo the whole replacement at once. */
    private void asOneUndoStep(Runnable edit) {
        groupedEdit = new CompoundEdit();
        try {
            edit.run();
        } finally {
            groupedEdit.end();
            if (groupedEdit.isSignificant()) { // an empty step would only confuse Ctrl+Z
                undoManager.addEdit(groupedEdit);
            }
            groupedEdit = null;
        }
    }

    private void bindKey(int keyCode, String name, Runnable action) {
        textArea.getInputMap().put(KeyStroke.getKeyStroke(keyCode, InputEvent.CTRL_DOWN_MASK), name);
        textArea.getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    // ---------- right-click menu ----------

    /** Right-click: on a misspelled word show its suggestions and actions, anywhere else show Cut / Copy / Paste. */
    private void showContextMenu(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int offset = textArea.viewToModel2D(e.getPoint());
        Misspelling hit = misspellingAt(offset);
        ContextError contextHit = hit == null ? contextErrorAt(offset) : null;
        JPopupMenu menu;
        if (contextHit != null) {
            textArea.select(contextHit.getToken().getStart(), contextHit.getToken().getEnd());
            menu = buildContextErrorMenu(contextHit);
        } else if (hit == null) {
            menu = buildEditMenu();
        } else {
            Token token = hit.getToken();
            textArea.select(token.getStart(), token.getEnd()); // show which word the menu is about
            menu = buildMisspellingMenu(hit);
        }
        menu.show(textArea, e.getX(), e.getY());
    }

    /** The misspelling whose word contains this text position, or null (results exist only while the text is unchanged). */
    private Misspelling misspellingAt(int offset) {
        for (Misspelling misspelling : results.getMisspellings()) {
            Token token = misspelling.getToken();
            if (offset >= token.getStart() && offset < token.getEnd()) {
                return misspelling;
            }
        }
        return null;
    }

    /** The context error (blue wave) whose word contains this text position, or null. */
    private ContextError contextErrorAt(int offset) {
        for (ContextError error : contextErrors) {
            if (offset >= error.getToken().getStart() && offset < error.getToken().getEnd()) {
                return error;
            }
        }
        return null;
    }

    /** The better word (click to use it) and, greyed out, why it is the better one. */
    private JPopupMenu buildContextErrorMenu(ContextError error) {
        JPopupMenu menu = new JPopupMenu();
        int checkNumber = latestCheck;
        JMenuItem better = new JMenuItem(error.getSuggestion());
        better.setFont(better.getFont().deriveFont(Font.BOLD));
        better.addActionListener(e -> {
            if (canChangeText(checkNumber)) {
                Token token = error.getToken();
                asOneUndoStep(() -> textArea.replaceRange(error.getSuggestion(), token.getStart(), token.getEnd()));
                runCheck();
            }
        });
        menu.add(better);
        JMenuItem why = new JMenuItem(error.explain());
        why.setEnabled(false);
        menu.add(why);
        return menu;
    }

    private JPopupMenu buildMisspellingMenu(Misspelling misspelling) {
        JPopupMenu menu = new JPopupMenu();
        int checkNumber = latestCheck; // the menu belongs to the results of this check
        List<Suggestion> suggestions = misspelling.getSuggestions();
        if (suggestions.isEmpty()) {
            JMenuItem none = new JMenuItem("(no suggestions)");
            none.setEnabled(false);
            menu.add(none);
        }
        for (int i = 0; i < suggestions.size(); i++) {
            Suggestion suggestion = suggestions.get(i);
            JMenuItem item = new JMenuItem(suggestion.getWord());
            if (i == 0) {
                item.setFont(item.getFont().deriveFont(Font.BOLD)); // the best suggestion
            }
            item.addActionListener(e -> applySuggestion(misspelling, suggestion, checkNumber));
            menu.add(item);
        }
        menu.addSeparator();

        JMenuItem ignore = new JMenuItem("Ignore");
        ignore.addActionListener(e -> ignoreWord(misspelling, checkNumber));
        menu.add(ignore);

        JMenuItem add = new JMenuItem("Add to dictionary");
        add.addActionListener(e -> addWordToDictionary(misspelling, checkNumber));
        menu.add(add);

        JMenuItem showTable = new JMenuItem("Show DP table");
        showTable.setEnabled(!suggestions.isEmpty());
        showTable.addActionListener(e -> {
            if (!suggestions.isEmpty()) {
                dpTableListener.accept(misspelling.getToken().getWord(), suggestions.get(0).getWord());
            }
        });
        menu.add(showTable);
        return menu;
    }

    private JPopupMenu buildEditMenu() {
        JPopupMenu menu = new JPopupMenu();
        boolean hasSelection = textArea.getSelectionStart() != textArea.getSelectionEnd();
        JMenuItem cut = new JMenuItem("Cut");
        cut.setEnabled(hasSelection);
        cut.addActionListener(e -> textArea.cut());
        JMenuItem copy = new JMenuItem("Copy");
        copy.setEnabled(hasSelection);
        copy.addActionListener(e -> textArea.copy());
        JMenuItem paste = new JMenuItem("Paste");
        paste.addActionListener(e -> textArea.paste());
        menu.add(cut);
        menu.add(copy);
        menu.add(paste);
        return menu;
    }

    private boolean busy() {
        return checker == null || worker != null || autoWorker != null;
    }

    /**
     * Menu actions may run a little after the menu was built. checkNumber is latestCheck from the
     * time the results were shown: if it has changed, the text or the results are different now.
     * Says why in the status line when the action cannot be done.
     */
    private boolean canChangeText(int checkNumber) {
        if (busy()) {
            statsLabel.setText("Wait for the check to finish.");
            return false;
        }
        if (checkNumber != latestCheck) {
            statsLabel.setText("The text changed. Right-click the word again.");
            return false;
        }
        return true;
    }

    private void ignoreWord(Misspelling misspelling, int checkNumber) {
        if (!canChangeText(checkNumber)) {
            return;
        }
        checker.ignoreWord(misspelling.getToken().getWord());
        runCheck(); // every copy of the word loses its underline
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
        if (misspelling != null && suggestion != null) {
            applySuggestion(misspelling, suggestion, latestCheck);
        }
    }

    /** Replaces the misspelled word with the suggestion and tells the checker, so it learns from the choice. */
    private void applySuggestion(Misspelling misspelling, Suggestion suggestion, int checkNumber) {
        Token token = misspelling.getToken();
        if (!canChangeText(checkNumber)) {
            return;
        }
        try {
            checker.acceptCorrection(token.getWord(), suggestion.getWord()); // the checker learns from this choice
        } catch (UncheckedIOException e) {
            statsLabel.setText("Could not save what was learned: " + e.getMessage()); // still replace the word
        }
        asOneUndoStep(() -> textArea.replaceRange(suggestion.getWord(), token.getStart(), token.getEnd()));
        runCheck();
    }

    /** Adds the selected misspelled word to the dictionary (saved in data/user_words.txt), then checks again. */
    private void addSelectedWordToDictionary() {
        Misspelling misspelling = results.getSelectedMisspelling();
        if (misspelling != null) {
            addWordToDictionary(misspelling, latestCheck);
        }
    }

    private void addWordToDictionary(Misspelling misspelling, int checkNumber) {
        if (!canChangeText(checkNumber)) {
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
            if (!autoCheckTimer.isRunning()) {
                runCheck(); // the timer already fired while auto-correct ran, and it only fires once
            }
            return;
        }
        if (result.getChanges().isEmpty()) {
            statsLabel.setText("Auto-correct changed nothing.");
            runCheck(); // a check may have been waiting for the timer while auto-correct ran
        } else {
            asOneUndoStep(() -> textArea.setText(result.getCorrectedText())); // clears the old results
            runCheck();
        }
        JTextArea summary = new JTextArea(autoCorrectSummary(result), 10, 36);
        summary.setEditable(false);
        summary.setFont(Theme.TEXT_FONT);
        JOptionPane.showMessageDialog(this, Theme.styleScrollPane(new JScrollPane(summary)), "Auto-correct", JOptionPane.INFORMATION_MESSAGE);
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

    private void showResult(int checkNumber, CheckWorker.Result result) {
        finishCheck();
        if (checkNumber != latestCheck || checkAgain) {
            // the user typed (or asked for a newer check) while we were checking: this result is out of date
            startQueuedCheck();
            return;
        }
        if (result.isCancelled()) {
            clearResults("Check cancelled. Click Check to start again.");
            return;
        }
        results.showMisspellings(result.getMisspellings(),
                result.getWordCount() == 0 ? NOTHING_TO_CHECK : "No misspellings found.");
        contextErrors = result.getContextErrors();
        highlighter.setContextErrors(contextErrors);
        highlighter.paint(results.getMisspellings(), -1);
        wordsTile.setValue(String.valueOf(result.getWordCount()));
        spellingTile.setValue(String.valueOf(result.getMisspellings().size()));
        contextTile.setValue(checker.isContextEnabled() ? String.valueOf(contextErrors.size()) : "off");
        timeTile.setValue(String.valueOf(result.getMillis()));
        statsLabel.setText(BLANK);
    }

    private void resetTiles() {
        for (StatTile tile : List.of(wordsTile, spellingTile, contextTile, timeTile)) {
            tile.setValue("-");
        }
    }

    /**
     * The four stat tiles and, under them, what the red and the blue wavy underlines mean, with the
     * "Context check" switch at the right of the same line (it turns the blue underlines on or off).
     */
    private JPanel buildStatsHeader() {
        JPanel tiles = new JPanel(new GridLayout(1, 4, 10, 0));
        tiles.add(wordsTile);
        tiles.add(spellingTile);
        tiles.add(contextTile);
        tiles.add(timeTile);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        legend.add(legendItem(Theme.MISSPELLED_UNDERLINE, "Red = spelling error (the word is not in the dictionary)"));
        legend.add(legendItem(Theme.CONTEXT_UNDERLINE, "Blue = context error (a real word, but probably the wrong one)"));

        JPanel legendRow = new JPanel(new BorderLayout());
        legendRow.add(legend, BorderLayout.CENTER);
        legendRow.add(contextBox, BorderLayout.EAST);

        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.add(tiles, BorderLayout.CENTER);
        header.add(legendRow, BorderLayout.SOUTH);
        return header;
    }

    private static JLabel legendItem(Color color, String text) {
        JLabel label = new JLabel(text, new WaveIcon(color), JLabel.LEFT);
        label.setForeground(Theme.MUTED_TEXT);
        label.setIconTextGap(6);
        return label;
    }

    /** A short wavy line in a colour: the sample shown in the legend. */
    private static final class WaveIcon implements Icon {
        private final Color color;

        private WaveIcon(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            int[] xs = new int[9];
            int[] ys = new int[9];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = x + i * 3;
                ys[i] = y + 5 + (i % 2 == 0 ? 0 : 3);
            }
            g2.drawPolyline(xs, ys, xs.length);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 25;
        }

        @Override
        public int getIconHeight() {
            return 14;
        }
    }

    /** If a check was asked for while the last one was stopping, start it now. */
    private void startQueuedCheck() {
        if (checkAgain) {
            checkAgain = false;
            runCheck();
        }
    }

    private void showFailure(int checkNumber, Throwable error) {
        finishCheck();
        if (checkNumber != latestCheck || checkAgain) {
            startQueuedCheck(); // an out-of-date check failed; the newer one will show its own result
            return;
        }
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
        contextErrors = Collections.emptyList();
        resetTiles();
        results.clear(message);
        statsLabel.setText(BLANK);
    }

    private void updateControls() {
        boolean busy = worker != null;
        boolean autoBusy = autoWorker != null;
        checkButton.setText(busy ? "Cancel" : "Check");
        checkButton.setEnabled(checker != null && !autoBusy);
        sampleButton.setEnabled(checker != null && !busy && !autoBusy);
        openButton.setEnabled(!busy && !autoBusy); // do not change the text under a running check
        autoCorrectButton.setEnabled(checker != null && !busy && !autoBusy);
    }
}
