package com.spellwise.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** A small white tile with a big number and a caption under it (words, spelling errors, ...). */
final class StatTile extends JPanel {

    private final JLabel value = new JLabel("-");

    StatTile(String caption, Color valueColor) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(true);
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                new Theme.RoundedBorder(Theme.LINE, new Insets(1, 1, 1, 1)),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));

        value.setFont(Theme.TEXT_FONT.deriveFont(Font.BOLD, 22f));
        value.setForeground(valueColor);
        JLabel captionLabel = new JLabel(caption);
        captionLabel.setFont(Theme.UI_FONT.deriveFont(12f));
        captionLabel.setForeground(Theme.MUTED_TEXT);
        add(value);
        add(captionLabel);
    }

    void setValue(String text) {
        value.setText(text);
    }
}
