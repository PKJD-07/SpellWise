package com.spellwise.dictionary;

/**
 * Thrown when the word list cannot be loaded: the file is missing or unreadable,
 * or one of its lines is not in the "word frequency" format.
 */
public class DictionaryLoadException extends Exception {

    private final int lineNumber;

    /** @param lineNumber 1-based line that caused the problem, or 0 if it is not tied to a line */
    public DictionaryLoadException(String message, int lineNumber) {
        super(describe(message, lineNumber));
        this.lineNumber = lineNumber;
    }

    public DictionaryLoadException(String message, int lineNumber, Throwable cause) {
        super(describe(message, lineNumber), cause);
        this.lineNumber = lineNumber;
    }

    /** The line number of the bad line, or 0 when the problem is not about a line (e.g. missing file). */
    public int getLineNumber() {
        return lineNumber;
    }

    private static String describe(String message, int lineNumber) {
        return lineNumber > 0 ? message + " (line " + lineNumber + ")" : message;
    }
}
