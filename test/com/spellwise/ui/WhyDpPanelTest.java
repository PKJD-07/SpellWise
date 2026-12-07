package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.distance.EditDistanceComparison;
import org.junit.jupiter.api.Test;

/** Checks the summary line and time text of the "Why DP?" section (no window needed). */
class WhyDpPanelTest {

    @Test
    void summaryComparesCellsWithCalls() {
        EditDistanceComparison.Result recursion = EditDistanceComparison.recursion("intention", "execution");
        EditDistanceComparison.Result memo = EditDistanceComparison.memoization("intention", "execution");
        EditDistanceComparison.Result table = EditDistanceComparison.table("intention", "execution");

        String line = WhyDpPanel.summaryLine(recursion, memo, table);

        assertEquals(String.format("DP did %,d cells instead of %,d calls.", 100L, recursion.getWork()), line);
        assertTrue(line.startsWith("DP did 100 cells instead of "));
    }

    @Test
    void summaryWhenRecursionWasRefused() {
        EditDistanceComparison.Result memo = EditDistanceComparison.memoization("abcdefghijkl", "abcdefghijkm");
        EditDistanceComparison.Result table = EditDistanceComparison.table("abcdefghijkl", "abcdefghijkm");

        String line = WhyDpPanel.summaryLine(null, memo, table);

        assertTrue(line.startsWith("Recursion skipped."));
        assertTrue(line.contains(String.format("%,d", table.getWork()))); // 13 x 13 = 169 cells
    }

    @Test
    void timeIsShownInMilliseconds() {
        assertEquals(String.format("%.3f", 1.5), WhyDpPanel.formatTime(1_500_000L));
        assertEquals(String.format("%.3f", 0.0), WhyDpPanel.formatTime(0L));
    }
}
