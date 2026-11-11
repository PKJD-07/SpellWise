package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.spellwise.distance.LevenshteinDistance;
import org.junit.jupiter.api.Test;

/** Checks what the DP table shows: its size, the letter headers and the numbers (no window needed). */
class DPTableModelTest {

    private final DPTableModel model =
            new DPTableModel(new LevenshteinDistance().computeMatrix("kitten", "sitting"));

    @Test
    void hasOneMoreRowAndColumnThanLetters() {
        assertEquals(7, model.getRowCount());
        assertEquals(8, model.getColumnCount());
    }

    @Test
    void columnHeadersAreTheLettersOfTheCorrectWordAfterAnEmptyFirstOne() {
        assertEquals("", model.getColumnName(0));
        String[] expected = {"s", "i", "t", "t", "i", "n", "g"};
        for (int j = 0; j < expected.length; j++) {
            assertEquals(expected[j], model.getColumnName(j + 1));
        }
    }

    @Test
    void rowLabelsAreTheLettersOfTheMisspelledWordAfterAnEmptyFirstOne() {
        assertEquals("", model.getRowLabel(0));
        String[] expected = {"k", "i", "t", "t", "e", "n"};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], model.getRowLabel(i + 1));
        }
    }

    @Test
    void cellsHoldTheTableNumbers() {
        assertEquals(3, model.getValueAt(0, 3)); // "" -> "sit": 3 inserts
        assertEquals(3, model.getValueAt(3, 0)); // "kit" -> "": 3 deletes
        assertEquals(1, model.getValueAt(1, 1)); // k -> s: 1 substitution
        assertEquals(3, model.getValueAt(6, 7)); // kitten -> sitting: the answer
    }
}
