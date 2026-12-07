package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.spellwise.distance.DamerauLevenshteinDistance;
import com.spellwise.distance.LevenshteinDistance;
import org.junit.jupiter.api.Test;

/** Checks the partly-filled table used by the animation (no window needed). */
class DPTableAnimationTest {

    private final DPTableModel model =
            new DPTableModel(new LevenshteinDistance().computeMatrix("kitten", "sitting")); // 7 x 8 = 56 cells

    @Test
    void aNewModelIsCompleteWithNoBlueOrOrangeCells() {
        assertEquals(56, model.getTotalCells());
        assertTrue(model.isComplete());
        assertFalse(model.isCurrent(6, 7));
        assertFalse(model.isReadFrom(5, 6));
    }

    @Test
    void anEmptyTableShowsNoNumbers() {
        model.setFilledCount(0);
        assertNull(model.getValueAt(0, 0));
        assertFalse(model.isComplete());
        assertEquals(-1, model.getCurrentRow());
    }

    @Test
    void cellsAreFilledRowByRow() {
        model.setFilledCount(10); // the whole first row (8 cells) and two cells of the second
        assertEquals(3, model.getValueAt(0, 3));
        assertEquals(1, model.getValueAt(1, 0));
        assertEquals(1, model.getValueAt(1, 1));
        assertNull(model.getValueAt(1, 2)); // not reached yet
        assertTrue(model.isFilled(1, 1));
        assertFalse(model.isFilled(1, 2));
    }

    @Test
    void currentCellIsBlueAndItsThreeNeighboursAreOrange() {
        model.setFilledCount(10); // the last filled cell is row 1, column 1
        assertTrue(model.isCurrent(1, 1));
        assertTrue(model.isReadFrom(0, 1)); // above
        assertTrue(model.isReadFrom(1, 0)); // left
        assertTrue(model.isReadFrom(0, 0)); // diagonal
        assertFalse(model.isReadFrom(1, 2));
    }

    @Test
    void firstRowAndColumnReadNothing() {
        model.setFilledCount(3); // row 0, column 2
        assertTrue(model.isCurrent(0, 2));
        assertFalse(model.isReadFrom(0, 1));
    }

    @Test
    void aSwapCellAlsoReadsTheCellTwoBackOnTheDiagonal() {
        DPTableModel swapModel = new DPTableModel(new DamerauLevenshteinDistance().computeMatrix("tehx", "thex"));
        swapModel.setFilledCount(19); // 5 x 5 = 25 cells; index 18 is row 3, column 3 ("teh" -> "the")
        assertTrue(swapModel.isCurrent(3, 3));
        assertTrue(swapModel.isReadFrom(1, 1)); // the swap reads D[i-2][j-2]
    }

    @Test
    void completeAgainRemovesTheHighlights() {
        model.setFilledCount(10);
        model.setFilledCount(model.getTotalCells());
        assertTrue(model.isComplete());
        assertFalse(model.isCurrent(1, 1));
        assertFalse(model.isReadFrom(0, 1));
    }

    @Test
    void explanationOnlyForFilledCells() {
        model.setFilledCount(10);
        assertTrue(model.explain(1, 1).contains("D[1][1]"));
        assertEquals("This cell is not filled yet.", model.explain(5, 5));
    }

    @Test
    void filledCountStaysInsideTheTable() {
        model.setFilledCount(-5);
        assertEquals(0, model.getFilledCount());
        model.setFilledCount(1000);
        assertEquals(56, model.getFilledCount());
    }
}
