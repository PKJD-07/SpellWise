package com.spellwise.distance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CellExplanationTest {

    private static CellExplanation.Option find(CellExplanation explanation, String namePart) {
        for (CellExplanation.Option option : explanation.getOptions()) {
            if (option.getName().startsWith(namePart)) {
                return option;
            }
        }
        throw new AssertionError("No option starting with " + namePart);
    }

    @Test
    void tehToTheWithSwapTheSwapWins() {
        DistanceMatrix matrix = new DamerauLevenshteinDistance().computeMatrix("teh", "the");
        CellExplanation cell = matrix.explainCell(3, 3);

        assertEquals(1, cell.getValue());
        assertEquals(4, cell.getOptions().size()); // delete, insert, substitute, swap
        assertEquals(2, find(cell, "Delete").getValue());
        assertEquals(2, find(cell, "Insert").getValue());
        assertEquals(2, find(cell, "Substitute").getValue());
        CellExplanation.Option swap = find(cell, "Swap");
        assertEquals(1, swap.getValue());
        assertEquals("D[1][1] + 1", swap.getFormula());
        assertTrue(swap.isMinimum());
        assertFalse(find(cell, "Delete").isMinimum());
    }

    @Test
    void tehToTheWithoutSwapHasNoSwapOption() {
        DistanceMatrix matrix = new LevenshteinDistance().computeMatrix("teh", "the");
        CellExplanation cell = matrix.explainCell(3, 3);

        assertEquals(2, cell.getValue());
        assertEquals(3, cell.getOptions().size());
        assertTrue(cell.getOptions().stream().noneMatch(o -> o.getName().startsWith("Swap")));
    }

    @Test
    void matchingLettersShowAMatchOption() {
        DistanceMatrix matrix = new LevenshteinDistance().computeMatrix("teh", "the");
        CellExplanation cell = matrix.explainCell(1, 1); // t and t
        assertEquals(0, cell.getValue());
        assertEquals(0, find(cell, "Match").getValue());
        assertTrue(find(cell, "Match").isMinimum());
    }

    @Test
    void firstRowAndColumnAreBaseCases() {
        DistanceMatrix matrix = new LevenshteinDistance().computeMatrix("teh", "the");
        assertTrue(matrix.explainCell(0, 2).getOptions().isEmpty());
        assertTrue(matrix.explainCell(2, 0).getOptions().isEmpty());
        assertEquals(2, matrix.explainCell(0, 2).getValue());
    }

    @Test
    void textMentionsTheMinimumAndRejectsBadCells() {
        DistanceMatrix matrix = new DamerauLevenshteinDistance().computeMatrix("teh", "the");
        assertTrue(matrix.explainCell(3, 3).toText().contains("* Swap"));
        assertThrows(IllegalArgumentException.class, () -> matrix.explainCell(4, 0));
    }
}
