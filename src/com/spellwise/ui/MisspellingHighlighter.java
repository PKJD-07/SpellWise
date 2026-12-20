package com.spellwise.ui;

import com.spellwise.context.ContextError;
import com.spellwise.engine.Misspelling;
import com.spellwise.engine.Token;
import java.util.Collections;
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

    private static final Highlighter.HighlightPainter CONTEXT_PAINTER = new WavyUnderlinePainter(Theme.CONTEXT_UNDERLINE);

    private final Highlighter highlighter;
    private List<ContextError> contextErrors = Collections.emptyList(); // drawn with a blue wave by paint()

    MisspellingHighlighter(JTextArea textArea) {
        this.highlighter = textArea.getHighlighter();
    }

    /** Removes every highlight, including the context errors. */
    void clear() {
        highlighter.removeAllHighlights();
        contextErrors = Collections.emptyList();
    }

    /** The context errors to draw (blue wave) the next time paint() runs. */
    void setContextErrors(List<ContextError> errors) {
        contextErrors = errors;
    }

    /**
     * Redraws every highlight; selectedIndex is the misspelling to show in blue (-1 = none).
     * Redrawing all of them is simplest, because the highlighter paints overlapping ones in a fixed order.
     */
    void paint(List<Misspelling> misspellings, int selectedIndex) {
        highlighter.removeAllHighlights();
        for (ContextError error : contextErrors) {
            try {
                highlighter.addHighlight(error.getToken().getStart(), error.getToken().getEnd(), CONTEXT_PAINTER);
            } catch (BadLocationException e) {
                throw new IllegalStateException("Token is outside the text: " + error.getToken(), e);
            }
        }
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
