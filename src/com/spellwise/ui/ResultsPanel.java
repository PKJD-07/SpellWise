package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.Suggestion;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;

/**
 * The right-hand side of the Spell Check tab: the list of misspellings on top and, for the
 * selected one, its suggestions below. Both lists show a message when they are empty.
 */
final class ResultsPanel extends JPanel {

    private static final String PICK_MESSAGE = "Select a misspelling to see its suggestions.";
    private static final String NO_SUGGESTIONS_MESSAGE = "No suggestions found for this word.";
    private static final String REPLACE_HINT = "Double-click a suggestion to replace the word.";

    private final DefaultListModel<Misspelling> misspellingModel = new DefaultListModel<>();
    private final PlaceholderList<Misspelling> misspellingList = new PlaceholderList<>(misspellingModel);
    private final DefaultListModel<Suggestion> suggestionModel = new DefaultListModel<>();
    private final PlaceholderList<Suggestion> suggestionList = new PlaceholderList<>(suggestionModel);

    private Consumer<Integer> selectionListener = index -> { };
    private Runnable replaceListener = () -> { };
    private Runnable addWordListener = () -> { };
    private final JButton addWordButton = new JButton("Add word to dictionary");

    ResultsPanel() {
        super(new GridLayout(2, 1, 0, 8));
        configureList(misspellingList, new ListRenderers.MisspellingRenderer());
        configureList(suggestionList, new ListRenderers.SuggestionRenderer());

        JPanel misspellings = new JPanel(new BorderLayout());
        misspellings.setBorder(Theme.section("Misspellings"));
        misspellings.add(Theme.styleScrollPane(new JScrollPane(misspellingList)), BorderLayout.CENTER);

        JLabel hint = new JLabel(REPLACE_HINT);
        hint.setForeground(Theme.MUTED_TEXT);
        JPanel suggestions = new JPanel(new BorderLayout(0, 6));
        suggestions.setBorder(Theme.section("Suggestions"));
        suggestions.add(Theme.styleScrollPane(new JScrollPane(suggestionList)), BorderLayout.CENTER);

        addWordButton.setToolTipText("Teach SpellWise this word, so it is no longer reported as a misspelling");
        addWordButton.setEnabled(false);
        addWordButton.addActionListener(e -> addWordListener.run());
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        addRow.add(addWordButton);
        JPanel bottom = new JPanel(new BorderLayout(0, 6));
        bottom.add(hint, BorderLayout.NORTH);
        bottom.add(addRow, BorderLayout.SOUTH);
        suggestions.add(bottom, BorderLayout.SOUTH);

        add(misspellings);
        add(suggestions);
        wireEvents();
        suggestionList.setPlaceholder(PICK_MESSAGE);
    }

    /** Called with the index of the selected misspelling, or -1 when nothing is selected. */
    void onSelection(Consumer<Integer> listener) {
        this.selectionListener = listener;
    }

    /** Called when the user double-clicks a suggestion or presses Enter on it. */
    void onReplace(Runnable listener) {
        this.replaceListener = listener;
    }

    /** Called when the user clicks "Add word to dictionary" for the selected misspelling. */
    void onAddWord(Runnable listener) {
        this.addWordListener = listener;
    }

    /** Fills the misspelling list; emptyMessage is what the list says when there is nothing to show. */
    void showMisspellings(List<Misspelling> misspellings, String emptyMessage) {
        misspellingModel.clear();
        for (Misspelling misspelling : misspellings) {
            misspellingModel.addElement(misspelling);
        }
        misspellingList.setPlaceholder(emptyMessage);
    }

    /** Empties both lists and shows the message in the misspelling list. */
    void clear(String message) {
        showMisspellings(Collections.emptyList(), message);
    }

    List<Misspelling> getMisspellings() {
        return Collections.list(misspellingModel.elements());
    }

    Misspelling getSelectedMisspelling() {
        return misspellingList.getSelectedValue();
    }

    /** The highlighted suggestion (the best one unless the user picked another), or null. */
    Suggestion getSelectedSuggestion() {
        return suggestionList.getSelectedValue();
    }

    private static void configureList(JList<?> list, ListCellRenderer<Object> renderer) {
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(renderer);
        list.setFont(Theme.TEXT_FONT);
        list.setSelectionBackground(Theme.SELECTION); // light tint, same as the tables
        list.setSelectionForeground(Theme.TEXT);
    }

    private void wireEvents() {
        misspellingList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSuggestionsOfSelection();
            }
        });
        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && isOverItem(e)) {
                    replaceListener.run();
                }
            }
        });
        suggestionList.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "replace");
        suggestionList.getActionMap().put("replace", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                replaceListener.run();
            }
        });
    }

    private void showSuggestionsOfSelection() {
        suggestionModel.clear();
        Misspelling selected = misspellingList.getSelectedValue();
        addWordButton.setEnabled(selected != null);
        if (selected == null) {
            suggestionList.setPlaceholder(PICK_MESSAGE);
        } else {
            suggestionList.setPlaceholder(NO_SUGGESTIONS_MESSAGE);
            for (Suggestion suggestion : selected.getSuggestions()) {
                suggestionModel.addElement(suggestion);
            }
            if (!suggestionModel.isEmpty()) {
                suggestionList.setSelectedIndex(0);
            }
        }
        selectionListener.accept(misspellingList.getSelectedIndex());
    }

    private boolean isOverItem(MouseEvent e) {
        int index = suggestionList.locationToIndex(e.getPoint());
        Rectangle cell = index < 0 ? null : suggestionList.getCellBounds(index, index);
        return cell != null && cell.contains(e.getPoint());
    }
}
