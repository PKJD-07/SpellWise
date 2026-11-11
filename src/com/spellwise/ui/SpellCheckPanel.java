package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import com.spellwise.engine.Token;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The "Spell Check" tab. Left: the text and its buttons. Right: the list of misspellings
 * and, for the selected one, its suggestions. Results are cleared whenever the text
 * changes, so a highlight can never point at the wrong word.
 */
final class SpellCheckPanel extends JPanel {

    private static final String SAMPLE_TEXT = "I recieved a leter from my freind yesterday. "
            + "He definately wants to seperate the old books from the new ones, "
            + "but teh shelf is too small. We will meet tommorow at the libary.";
    private static final String HINT_PICK = "Select a misspelling to see its suggestions.";
    private static final String HINT_REPLACE = "Double-click a suggestion to replace the word.";
    private static final String HINT_NONE = "No suggestions found for this word.";

    private final JTextArea textArea = new JTextArea(SAMPLE_TEXT, 10, 40);
    private final MisspellingHighlighter highlighter = new MisspellingHighlighter(textArea);
    private final JButton checkButton = Theme.primaryButton("Check");
    private final JButton clearButton = new JButton("Clear");
    private final JButton sampleButton = new JButton("Load sample");
    private final JButton showTableButton = new JButton("Show DP table");
    private final DefaultListModel<Misspelling> misspellingModel = new DefaultListModel<>();
    private final JList<Misspelling> misspellingList = new JList<>(misspellingModel);
    private final DefaultListModel<Suggestion> suggestionModel = new DefaultListModel<>();
    private final JList<Suggestion> suggestionList = new JList<>(suggestionModel);
    private final JLabel hintLabel = new JLabel(HINT_PICK);
    private final JLabel countsLabel = new JLabel(" ");

    private SpellChecker checker;
    private boolean busy;
    private Consumer<Boolean> busyListener = isBusy -> { };
    private BiConsumer<String, String> dpTableListener = (misspelled, correct) -> { };

    SpellCheckPanel() {
        super(new BorderLayout(0, 8));
        setBorder(Theme.padding(Theme.PADDING));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildTextSide(), buildResultSide());
        split.setResizeWeight(0.6);
        split.setContinuousLayout(true);
        split.setBorder(null);
        countsLabel.setBorder(Theme.padding(4));
        add(split, BorderLayout.CENTER);
        add(countsLabel, BorderLayout.SOUTH);

        wireEvents();
        updateControls();
        countsLabel.setText("Waiting for the dictionary...");
    }

    /** The main window uses this to disable the algorithm dropdown while a check is running. */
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

    /** Checks the text on a background thread, then highlights and lists the misspellings. */
    void runCheck() {
        if (checker == null || busy) {
            return;
        }
        String text = textArea.getText();
        clearResults();
        setBusy(true);
        countsLabel.setText("Checking...");
        new CheckWorker(checker, text, result -> showResult(text, result), this::showFailure).execute();
    }

    // ---------- building the screen ----------

    private JPanel buildTextSide() {
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        textArea.setFont(Theme.TEXT_FONT);
        textArea.setMargin(new Insets(6, 6, 6, 6));
        textArea.setSelectionColor(Theme.SELECTED_WORD_BACKGROUND);
        textArea.setSelectedTextColor(Color.BLACK);

        checkButton.setToolTipText("Find misspelled words in the text");
        clearButton.setToolTipText("Remove all text");
        sampleButton.setToolTipText("Put the sample text with a few mistakes back");
        showTableButton.setToolTipText("Select a misspelling first, then see how its edit distance is calculated");
        showTableButton.setEnabled(false);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(checkButton);
        buttons.add(clearButton);
        buttons.add(sampleButton);
        buttons.add(showTableButton);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBorder(Theme.section("Your text"));
        side.add(new JScrollPane(textArea), BorderLayout.CENTER);
        side.add(buttons, BorderLayout.SOUTH);
        return side;
    }

    private JPanel buildResultSide() {
        misspellingList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        misspellingList.setCellRenderer(new ListRenderers.MisspellingRenderer());
        misspellingList.setFont(Theme.TEXT_FONT);
        suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        suggestionList.setCellRenderer(new ListRenderers.SuggestionRenderer());
        suggestionList.setFont(Theme.TEXT_FONT);
        for (JList<?> list : java.util.List.of(misspellingList, suggestionList)) {
            list.setSelectionBackground(Theme.ACCENT);
            list.setSelectionForeground(Color.WHITE);
        }
        hintLabel.setForeground(Theme.MUTED_TEXT);

        JPanel misspellings = new JPanel(new BorderLayout());
        misspellings.setBorder(Theme.section("Misspellings"));
        misspellings.add(new JScrollPane(misspellingList), BorderLayout.CENTER);

        JPanel suggestions = new JPanel(new BorderLayout(0, 6));
        suggestions.setBorder(Theme.section("Suggestions"));
        suggestions.add(new JScrollPane(suggestionList), BorderLayout.CENTER);
        suggestions.add(hintLabel, BorderLayout.SOUTH);

        JPanel side = new JPanel(new GridLayout(2, 1, 0, 8));
        side.add(misspellings);
        side.add(suggestions);
        return side;
    }

    private void wireEvents() {
        checkButton.addActionListener(e -> runCheck());
        clearButton.addActionListener(e -> {
            textArea.setText("");
            textArea.requestFocusInWindow();
        });
        sampleButton.addActionListener(e -> {
            textArea.setText(SAMPLE_TEXT);
            runCheck();
        });
        showTableButton.addActionListener(e -> showDpTable());

        textArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                textChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                textChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                textChanged();
            }
        });

        misspellingList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedMisspelling();
            }
        });

        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && isOverItem(e)) {
                    replaceWithSelectedSuggestion();
                }
            }
        });
        suggestionList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "replace");
        suggestionList.getActionMap().put("replace", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                replaceWithSelectedSuggestion();
            }
        });
    }

    // ---------- reacting to the user ----------

    /** Any edit makes the old highlights wrong, so they are removed. */
    private void textChanged() {
        clearResults();
        if (busy) {
            countsLabel.setText("Checking...");
        } else if (textArea.getText().isBlank()) {
            countsLabel.setText("Type or paste some text, then click Check.");
        } else {
            countsLabel.setText("Text changed. Click Check to update.");
        }
    }

    private void showSelectedMisspelling() {
        suggestionModel.clear();
        showTableButton.setEnabled(false);
        Misspelling misspelling = misspellingList.getSelectedValue();
        paintHighlights(misspellingList.getSelectedIndex());
        if (misspelling == null) {
            hintLabel.setText(HINT_PICK);
            return;
        }
        // The word is selected in the text; the blue box comes from paintHighlights, because
        // a normal text selection is hidden while the list has the keyboard focus.
        Token token = misspelling.getToken();
        textArea.select(token.getStart(), token.getEnd());

        for (Suggestion suggestion : misspelling.getSuggestions()) {
            suggestionModel.addElement(suggestion);
        }
        if (suggestionModel.isEmpty()) {
            hintLabel.setText(HINT_NONE);
        } else {
            hintLabel.setText(HINT_REPLACE);
            suggestionList.setSelectedIndex(0);
            showTableButton.setEnabled(true);
        }
    }

    /**
     * Swaps the misspelled word for the chosen suggestion, then checks again. The lists are
     * cleared on every edit, so the selected misspelling always matches the current text.
     */
    private void replaceWithSelectedSuggestion() {
        Misspelling misspelling = misspellingList.getSelectedValue();
        Suggestion suggestion = suggestionList.getSelectedValue();
        if (busy || misspelling == null || suggestion == null) {
            return;
        }
        Token token = misspelling.getToken();
        textArea.replaceRange(suggestion.getWord(), token.getStart(), token.getEnd());
        runCheck();
    }

    /** Opens the DP Table tab for the selected misspelling and the selected suggestion (the top one unless you picked another). */
    private void showDpTable() {
        Misspelling misspelling = misspellingList.getSelectedValue();
        Suggestion suggestion = suggestionList.getSelectedValue();
        if (misspelling != null && suggestion != null) {
            dpTableListener.accept(misspelling.getToken().getWord(), suggestion.getWord());
        }
    }

    private boolean isOverItem(MouseEvent e) {
        int index = suggestionList.locationToIndex(e.getPoint());
        Rectangle cell = index < 0 ? null : suggestionList.getCellBounds(index, index);
        return cell != null && cell.contains(e.getPoint());
    }

    // ---------- showing results ----------

    private void showResult(String checkedText, CheckWorker.Result result) {
        setBusy(false);
        if (!textArea.getText().equals(checkedText)) {
            textChanged(); // the user typed while we were checking; the result no longer fits
            return;
        }
        for (Misspelling misspelling : result.getMisspellings()) {
            misspellingModel.addElement(misspelling);
        }
        paintHighlights(-1);
        countsLabel.setText(String.format("Words checked: %d   |   Misspellings: %d   |   Time: %d ms",
                result.getWordCount(), result.getMisspellings().size(), result.getMillis()));
    }

    private void showFailure(Throwable error) {
        setBusy(false);
        countsLabel.setText("The check failed.");
        JOptionPane.showMessageDialog(this, "The spell check failed:\n" + error,
                "Spell check error", JOptionPane.ERROR_MESSAGE);
    }

    private void clearResults() {
        highlighter.clear();
        misspellingModel.clear();
        suggestionModel.clear();
        hintLabel.setText(HINT_PICK);
    }

    /** Red box for every misspelling, blue for the selected one (-1 = none). */
    private void paintHighlights(int selectedIndex) {
        highlighter.paint(Collections.list(misspellingModel.elements()), selectedIndex);
    }

    private void setBusy(boolean isBusy) {
        busy = isBusy;
        updateControls();
        busyListener.accept(isBusy);
    }

    private void updateControls() {
        boolean canCheck = checker != null && !busy;
        checkButton.setEnabled(canCheck);
        sampleButton.setEnabled(canCheck);
    }
}
