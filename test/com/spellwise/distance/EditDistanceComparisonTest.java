package com.spellwise.distance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class EditDistanceComparisonTest {

    private static void assertAllAgree(String a, String b, int expected) {
        assertEquals(expected, EditDistanceComparison.recursion(a, b).getDistance(), "recursion " + a + "/" + b);
        assertEquals(expected, EditDistanceComparison.memoization(a, b).getDistance(), "memo " + a + "/" + b);
        assertEquals(expected, EditDistanceComparison.table(a, b).getDistance(), "table " + a + "/" + b);
    }

    @Test
    void kittenSitting() {
        assertAllAgree("kitten", "sitting", 3);
    }

    @Test
    void intentionExecution() {
        assertAllAgree("intention", "execution", 5);
    }

    @Test
    void fiftyRandomPairsAgree() {
        Random random = new Random(42); // fixed seed: the same pairs on every run
        for (int n = 0; n < 50; n++) {
            String a = randomWord(random);
            String b = randomWord(random);
            int expected = new LevenshteinDistance().distance(a, b);
            assertAllAgree(a, b, expected);
        }
    }

    @Test
    void recursionRefusesLongWords() {
        assertThrows(IllegalArgumentException.class,
                () -> EditDistanceComparison.recursion("abcdefghijk", "abc")); // 11 letters
        assertThrows(IllegalArgumentException.class,
                () -> EditDistanceComparison.recursion("abc", "abcdefghijk"));
    }

    @Test
    void dpDoesFarLessWorkThanRecursion() {
        EditDistanceComparison.Result recursion = EditDistanceComparison.recursion("intention", "execution");
        EditDistanceComparison.Result memo = EditDistanceComparison.memoization("intention", "execution");
        EditDistanceComparison.Result table = EditDistanceComparison.table("intention", "execution");
        assertEquals(100, table.getWork()); // 10 x 10 cells
        assertTrue(memo.getWork() < recursion.getWork());
        assertTrue(memo.getCacheHits() > 0);
        assertTrue(table.getWork() < memo.getWork());
    }

    private static String randomWord(Random random) {
        int length = random.nextInt(9); // 0 to 8 letters
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < length; k++) {
            sb.append((char) ('a' + random.nextInt(4))); // few letters, so the words overlap a lot
        }
        return sb.toString();
    }
}
