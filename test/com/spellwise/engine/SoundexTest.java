package com.spellwise.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Checks the American Soundex codes, including the tricky H/W and repeated-letter cases. */
class SoundexTest {

    @Test
    void robertAndRupertSoundAlike() {
        assertEquals("R163", Soundex.encode("Robert"));
        assertEquals("R163", Soundex.encode("Rupert"));
    }

    @Test
    void hAndWDoNotSeparateEqualCodes() {
        assertEquals("A261", Soundex.encode("Ashcraft"));
    }

    @Test
    void sameCodeNextToEachOtherCountsOnce() {
        assertEquals("T522", Soundex.encode("Tymczak"));
        assertEquals("P236", Soundex.encode("Pfister"));
    }

    @Test
    void shortWordsArePaddedWithZeros() {
        assertEquals("L000", Soundex.encode("Lee"));
        assertEquals("A000", Soundex.encode("a"));
    }

    @Test
    void ignoresCaseAndNonLetters() {
        assertEquals(Soundex.encode("robert"), Soundex.encode("ROBERT"));
        assertEquals(Soundex.encode("OBrien"), Soundex.encode("O'Brien"));
    }

    @Test
    void emptyWordGivesEmptyCode() {
        assertEquals("", Soundex.encode(""));
        assertEquals("", Soundex.encode("123"));
    }
}
