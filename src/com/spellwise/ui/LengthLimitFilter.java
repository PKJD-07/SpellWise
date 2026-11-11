package com.spellwise.ui;

import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;

/**
 * Stops a text box from growing beyond a maximum length. Typing past the limit does nothing;
 * pasting too much keeps only what fits. Either way a message callback is run, so the user knows why.
 */
final class LengthLimitFilter extends DocumentFilter {

    private final int maxLength;
    private final Runnable onTruncated;

    LengthLimitFilter(int maxLength, Runnable onTruncated) {
        this.maxLength = maxLength;
        this.onTruncated = onTruncated;
    }

    /** Puts a filter with this limit on a text field or text area. */
    static void install(JTextComponent component, int maxLength, Runnable onTruncated) {
        ((AbstractDocument) component.getDocument()).setDocumentFilter(new LengthLimitFilter(maxLength, onTruncated));
    }

    @Override
    public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
            throws BadLocationException {
        replace(bypass, offset, 0, text, attributes);
    }

    @Override
    public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet attributes)
            throws BadLocationException {
        String incoming = text == null ? "" : text;
        int room = maxLength - (bypass.getDocument().getLength() - length); // space left after the replaced part is gone
        boolean tooLong = incoming.length() > room;
        if (tooLong) {
            incoming = incoming.substring(0, Math.max(0, room));
        }
        super.replace(bypass, offset, length, incoming, attributes);
        if (tooLong) {
            onTruncated.run(); // after the edit, so the message is not overwritten by the edit's own listeners
        }
    }
}
