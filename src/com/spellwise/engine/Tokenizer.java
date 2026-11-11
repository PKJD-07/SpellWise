package com.spellwise.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits text into words and remembers where each one is. Apostrophes inside a word are
 * kept (don't, John's). Words with digits, email addresses and URLs are skipped.
 */
public class Tokenizer {

    /** A piece of text between spaces. */
    private static final Pattern CHUNK = Pattern.compile("\\S+");

    /** Letters/digits, optionally joined by single apostrophes (straight or curly). */
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+(?:['’][\\p{L}\\p{N}]+)*");

    private static final Pattern DIGIT = Pattern.compile("\\p{N}");

    public List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        Matcher chunk = CHUNK.matcher(text);
        while (chunk.find()) {
            String piece = chunk.group();
            if (looksLikeUrlOrEmail(piece)) {
                continue; // skip the whole piece, e.g. "(www.example.com)," or "me@site.org"
            }
            Matcher word = WORD.matcher(piece);
            while (word.find()) {
                String found = word.group();
                if (DIGIT.matcher(found).find()) {
                    continue; // "abc123", "3rd"
                }
                tokens.add(new Token(found, chunk.start() + word.start(), chunk.start() + word.end()));
            }
        }
        return tokens;
    }

    private static boolean looksLikeUrlOrEmail(String piece) {
        String lower = piece.toLowerCase();
        return lower.contains("://") || lower.contains("www.") || lower.contains("@");
    }
}
