package com.spellwise.engine;

import java.util.Locale;

/**
 * American Soundex: turns a word into a 4-character code (a letter plus 3 digits) so words that
 * sound alike get the same code. Robert and Rupert are both R163.
 */
public final class Soundex {

    /** Digit for each letter A..Z. 0 means "ignored" (vowels, H, W, Y). */
    private static final String CODES = "01230120022455012623010202";

    private Soundex() {
    }

    /** Returns the Soundex code of the word, or "" if the word has no letters. */
    public static String encode(String word) {
        if (word == null) {
            return "";
        }
        String upper = word.toUpperCase(Locale.ROOT);
        StringBuilder code = new StringBuilder();
        char previous = '0'; // digit of the last letter we looked at
        for (int i = 0; i < upper.length() && code.length() < 4; i++) {
            char c = upper.charAt(i);
            if (c < 'A' || c > 'Z') {
                continue; // skip apostrophes, hyphens, accents...
            }
            char digit = CODES.charAt(c - 'A');
            if (code.length() == 0) {
                code.append(c); // the first letter is kept as it is
            } else if (digit != '0' && digit != previous) {
                code.append(digit);
            }
            // H and W do not break a run of equal digits (Ashcraft -> A261); vowels do
            if (c != 'H' && c != 'W') {
                previous = digit;
            }
        }
        if (code.length() == 0) {
            return "";
        }
        while (code.length() < 4) {
            code.append('0');
        }
        return code.toString();
    }
}
