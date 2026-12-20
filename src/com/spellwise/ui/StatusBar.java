package com.spellwise.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;

/**
 * The strip at the bottom of the window: what the app is doing now (with a spinner
 * while it is busy) on the left, the dictionary size and algorithm on the right.
 */
final class StatusBar extends JPanel {

    private final JLabel message = new JLabel("Starting...");
    private final JProgressBar spinner = new JProgressBar();
    private final JLabel info = new JLabel();
    private String wordCount = "loading...";
    private String bigramCount = "loading...";
    private String algorithm = "";

    StatusBar() {
        super(new BorderLayout(12, 0));
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(6, Theme.PADDING, 6, Theme.PADDING)));

        spinner.setIndeterminate(true);
        spinner.setVisible(false);
        spinner.setPreferredSize(new Dimension(110, 14));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(spinner);
        left.add(message);

        info.setForeground(Theme.MUTED_TEXT);
        add(left, BorderLayout.WEST);
        add(info, BorderLayout.EAST);
        refreshInfo();
    }

    /** Shows a message; while busy a moving bar is shown next to it. */
    void setBusy(boolean busy, String text) {
        spinner.setVisible(busy);
        message.setText(text);
    }

    void setWordCount(int words) {
        wordCount = String.format("%,d words", words);
        refreshInfo();
    }

    /** How many word pairs the context check knows; a negative number means the pair file could not be loaded. */
    void setBigramCount(int pairs) {
        bigramCount = pairs < 0 ? "not loaded" : String.format("%,d", pairs);
        refreshInfo();
    }

    void setAlgorithm(String name) {
        algorithm = name;
        refreshInfo();
    }

    private void refreshInfo() {
        info.setText("Dictionary: " + wordCount + "   |   Bigrams: " + bigramCount + "   |   Algorithm: " + algorithm);
    }
}
