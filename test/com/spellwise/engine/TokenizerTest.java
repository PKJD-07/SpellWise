package com.spellwise.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Checks how text is split into words: positions, apostrophes, and what gets skipped. */
class TokenizerTest {

    private final Tokenizer tokenizer = new Tokenizer();

    private List<String> words(String text) {
        return tokenizer.tokenize(text).stream().map(Token::getWord).collect(Collectors.toList());
    }

    @Test
    void recordsStartAndEnd() {
        List<Token> tokens = tokenizer.tokenize("Hello, world!");
        assertEquals(new Token("Hello", 0, 5), tokens.get(0));
        assertEquals(new Token("world", 7, 12), tokens.get(1));
    }

    @Test
    void keepsApostrophesInsideWords() {
        assertEquals(List.of("don't", "John's", "dogs"), words("don't John's 'dogs'"));
    }

    @Test
    void skipsWordsWithDigits() {
        assertEquals(List.of("test", "ok"), words("abc123 test 3rd ok"));
    }

    @Test
    void skipsEmailsAndUrls() {
        assertEquals(List.of("see", "and", "mail"),
                words("see https://example.com/a?b=c and (www.example.org) mail me@site.com"));
    }

    @Test
    void emptyTextHasNoTokens() {
        assertEquals(List.of(), words(""));
        assertEquals(List.of(), words("  ... !!! "));
    }
}
