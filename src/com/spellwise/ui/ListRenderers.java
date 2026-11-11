package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.Suggestion;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;

/** Decides how one row of each list looks (text and spacing only). */
final class ListRenderers {

    private ListRenderers() {
    }

    /** "recieved -> received": the wrong word and its best suggestion. */
    static final class MisspellingRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            Misspelling misspelling = (Misspelling) value;
            String best = misspelling.getSuggestions().isEmpty()
                    ? "(no suggestions)" : misspelling.getSuggestions().get(0).getWord();
            setText(misspelling.getToken().getWord() + "  ->  " + best);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return this;
        }
    }

    /** "received   (distance 1)": a suggestion and how many edits away it is. */
    static final class SuggestionRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            Suggestion suggestion = (Suggestion) value;
            setText(String.format("%s   (distance %d)", suggestion.getWord(), suggestion.getDistance()));
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return this;
        }
    }
}
