package com.spellwise.distance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks the keyboard-aware costs, and that they reach the suggestions. */
class KeyboardAwareDistanceTest {

    private final KeyboardAwareDistance keyboard = new KeyboardAwareDistance();

    @Test
    void neighbouringKeyCostsHalf() {
        assertEquals(0.5, keyboard.weightedDistance("thw", "the"), 1e-9); // w is next to e
        assertEquals(0.5, keyboard.weightedDistance("cst", "cat"), 1e-9); // s is next to a
        assertEquals(0.5, keyboard.weightedDistance("bat", "nat"), 1e-9); // b is next to n (same row)
    }

    @Test
    void farAwayKeyCostsOne() {
        assertEquals(1.0, keyboard.weightedDistance("tha", "the"), 1e-9); // a and e are not neighbours
    }

    @Test
    void otherEditsCostTheSameAsInDamerau() {
        assertEquals(1.0, keyboard.weightedDistance("teh", "the"), 1e-9); // swap
        assertEquals(1.0, keyboard.weightedDistance("cat", "cats"), 1e-9); // insert
        assertEquals(1.0, keyboard.weightedDistance("cats", "cat"), 1e-9); // delete
        assertEquals(0.0, keyboard.weightedDistance("same", "same"), 1e-9);
        assertEquals(3.0, keyboard.weightedDistance("kitten", "sitting"), 1e-9); // no neighbouring keys involved
    }

    @Test
    void neverMoreThanDamerauAndSymmetric() {
        DamerauLevenshteinDistance damerau = new DamerauLevenshteinDistance();
        String[] words = {"thw", "the", "receive", "recieve", "wprd", "word", "qwerty", "asdf", ""};
        for (String a : words) {
            for (String b : words) {
                double weighted = keyboard.weightedDistance(a, b);
                assertTrue(weighted <= damerau.distance(a, b) + 1e-9, a + " / " + b);
                assertEquals(weighted, keyboard.weightedDistance(b, a), 1e-9, a + " / " + b);
            }
        }
    }

    @Test
    void wholeNumberDistanceStaysTheDamerauOne() {
        assertEquals(1, keyboard.distance("thw", "the"));
        assertEquals(1, keyboard.distance("teh", "the"));
        assertEquals("Keyboard-aware", keyboard.name());
    }

    @Test
    void otherAlgorithmsWeightedDistanceIsTheirWholeNumber() {
        assertEquals(2.0, new LevenshteinDistance().weightedDistance("teh", "the"), 1e-9);
        assertEquals(1.0, new DamerauLevenshteinDistance().weightedDistance("teh", "the"), 1e-9);
    }

    @Test
    void keyboardNeighboursFollowTheQwertyLayout() {
        assertTrue(KeyboardAwareDistance.areNeighbours('w', 'e'));
        assertTrue(KeyboardAwareDistance.areNeighbours('w', 's')); // row below
        assertTrue(KeyboardAwareDistance.areNeighbours('s', 'w')); // row above, same pair the other way round
        assertTrue(KeyboardAwareDistance.areNeighbours('E', 'r')); // capitals count too
        assertFalse(KeyboardAwareDistance.areNeighbours('a', 'e'));
        assertFalse(KeyboardAwareDistance.areNeighbours('q', 'z')); // two rows apart
        assertFalse(KeyboardAwareDistance.areNeighbours('a', 'a'));
        assertFalse(KeyboardAwareDistance.areNeighbours('a', '1')); // not a letter key
    }

    @Test
    void suggestionsShowTheHalfDistance(@TempDir Path folder) throws Exception {
        Path words = folder.resolve("words.txt");
        Files.write(words, List.of("the 1000", "that 500", "then 400"), StandardCharsets.UTF_8);
        SpellChecker checker = new SpellChecker(WordDictionary.load(words), keyboard);

        Suggestion best = checker.suggest("thw").get(0);

        assertEquals("the", best.getWord());
        assertEquals(0.5, best.getDistance(), 1e-9);
        assertEquals("0.5", best.distanceText());
        assertEquals(-3.0 * 0.5, best.getDistancePart(), 1e-9);
    }
}
