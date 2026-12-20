package com.spellwise.ui;

import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.EditDistance;
import com.spellwise.distance.KeyboardAwareDistance;
import com.spellwise.distance.LevenshteinDistance;
import java.awt.Component;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;

/** The dropdown in the window header for choosing Levenshtein, Damerau-Levenshtein or Keyboard-aware. */
final class AlgorithmBox extends JComboBox<EditDistance> {

    AlgorithmBox() {
        super(new EditDistance[] {new LevenshteinDistance(), new DamerauLevenshteinDistance(),
            new KeyboardAwareDistance()});
        setSelectedIndex(1); // Damerau-Levenshtein, the SpellChecker default
        setRenderer(new DefaultListCellRenderer() {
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
    }

    EditDistance selected() {
        return (EditDistance) getSelectedItem();
    }
}
