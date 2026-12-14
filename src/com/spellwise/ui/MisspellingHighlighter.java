package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.Token;
import java.util.List;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;

/** Marks words in a text area: a red wavy underline for each misspelling, plus a light blue box behind the selected one. */
final class MisspellingHighlighter {

    private static final Highlighter.HighlightPainter MISSPELLED_PAINTER = new WavyUnderlinePainter();
    private static final Highlighter.HighlightPainter SELECTED_PAINTER =
            new DefaultHighlighter.DefaultHighlightPainter(Theme.SELECTED_WORD_BACKGROUND);

    private final Highlighter highlighter;

    MisspellingHighlighter(JTextArea textArea) {
        this.highlighter = textArea.getHighlighter();
    }

    void clear() {
        highlighter.removeAllHighlights();
    }

    /**
     * Redraws every highlight; selectedIndex is the misspelling to show in blue (-1 = none).
     * Redrawing all of them is simplest, because the highlighter paints overlapping ones in a fixed order.
     */
    void paint(List<Misspelling> misspellings, int selectedIndex) {
        clear();
        for (int i = 0; i < misspellings.size(); i++) {
            Token token = misspellings.get(i).getToken();
            try {
                if (i == selectedIndex) { // the blue box goes first so the underline is drawn on top of it
                    highlighter.addHighlight(token.getStart(), token.getEnd(), SELECTED_PAINTER);
                }
                highlighter.addHighlight(token.getStart(), token.getEnd(), MISSPELLED_PAINTER);
            } catch (BadLocationException e) {
                throw new IllegalStateException("Token is outside the text: " + token, e);
            }
        }
    }
}
