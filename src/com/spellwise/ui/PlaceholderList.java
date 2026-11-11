package com.spellwise.ui;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JList;
import javax.swing.ListModel;

/**
 * A list that shows a grey, centred message while it is empty (for example "No misspellings found."),
 * so an empty list never looks like something is broken.
 */
final class PlaceholderList<E> extends JList<E> {

    private String placeholder = "";

    PlaceholderList(ListModel<E> model) {
        super(model);
    }

    /** The message to show while the list has no rows; it is wrapped to fit the width. */
    void setPlaceholder(String text) {
        placeholder = text;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (getModel().getSize() > 0 || placeholder.isEmpty()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(getFont().deriveFont(Font.ITALIC));
        g2.setColor(Theme.MUTED_TEXT);
        FontMetrics metrics = g2.getFontMetrics();
        List<String> lines = wrap(placeholder, metrics, getWidth() - 24);
        int y = (getHeight() - lines.size() * metrics.getHeight()) / 2 + metrics.getAscent();
        for (String line : lines) {
            g2.drawString(line, (getWidth() - metrics.stringWidth(line)) / 2, y);
            y += metrics.getHeight();
        }
        g2.dispose();
    }

    /** Breaks the text into lines that are not wider than maxWidth pixels. */
    private static List<String> wrap(String text, FontMetrics metrics, int maxWidth) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && metrics.stringWidth(candidate) > maxWidth) {
                lines.add(line);
                line = word;
            } else {
                line = candidate;
            }
        }
        lines.add(line);
        return lines;
    }
}
