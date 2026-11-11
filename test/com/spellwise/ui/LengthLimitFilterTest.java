package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javax.swing.text.BadLocationException;
import javax.swing.text.PlainDocument;
import org.junit.jupiter.api.Test;

/** Checks that a text box with a length limit cuts typed and pasted text at the limit and says so. */
class LengthLimitFilterTest {

    private int truncations;
    private final PlainDocument document = new PlainDocument();

    LengthLimitFilterTest() {
        document.setDocumentFilter(new LengthLimitFilter(5, () -> truncations++));
    }

    private String text() throws BadLocationException {
        return document.getText(0, document.getLength());
    }

    @Test
    void textWithinTheLimitIsKept() throws BadLocationException {
        document.insertString(0, "abc", null);
        assertEquals("abc", text());
        assertEquals(0, truncations);
    }

    @Test
    void pastingTooMuchKeepsOnlyWhatFits() throws BadLocationException {
        document.insertString(0, "abc", null);
        document.insertString(3, "defgh", null);
        assertEquals("abcde", text());
        assertEquals(1, truncations);
    }

    @Test
    void typingPastTheLimitDoesNothing() throws BadLocationException {
        document.insertString(0, "abcde", null);
        document.insertString(5, "x", null);
        assertEquals("abcde", text());
        assertEquals(1, truncations);
    }

    @Test
    void deletingIsAlwaysAllowedAndFreesRoom() throws BadLocationException {
        document.insertString(0, "abcde", null);
        document.remove(0, 2);
        assertEquals("cde", text());
        document.insertString(3, "xy", null);
        assertEquals("cdexy", text());
        assertEquals(0, truncations);
    }

    @Test
    void replacingEverythingWithALongTextKeepsTheFirstPart() throws BadLocationException {
        document.insertString(0, "abc", null);
        document.replace(0, 3, "123456789", null);
        assertEquals("12345", text());
        assertEquals(1, truncations);
    }
}
