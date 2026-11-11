package com.spellwise.engine;

import java.util.Objects;

/** One word found in a text, together with where it sits (start inclusive, end exclusive). */
public class Token {

    private final String word;
    private final int start;
    private final int end;

    public Token(String word, int start, int end) {
        this.word = Objects.requireNonNull(word, "word");
        this.start = start;
        this.end = end;
    }

    public String getWord() {
        return word;
    }

    /** Index of the first character of the word in the original text. */
    public int getStart() {
        return start;
    }

    /** Index just after the last character of the word in the original text. */
    public int getEnd() {
        return end;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Token)) {
            return false;
        }
        Token t = (Token) other;
        return start == t.start && end == t.end && word.equals(t.word);
    }

    @Override
    public int hashCode() {
        return Objects.hash(word, start, end);
    }

    @Override
    public String toString() {
        return word + "[" + start + "," + end + ")";
    }
}
