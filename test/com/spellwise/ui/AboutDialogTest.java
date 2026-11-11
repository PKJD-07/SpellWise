package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Checks how the team list is read from data/team.txt (the dialog window itself needs a screen, so it is not tested here). */
class AboutDialogTest {

    @Test
    void keepsNamesAndSkipsCommentsAndBlankLines() {
        List<String> lines = List.of("# the team", "", "  Asha  ", "Ravi - engine", "   ", "# Ignored Person", "Meera");
        assertEquals(List.of("Asha", "Ravi - engine", "Meera"), AboutDialog.parseTeam(lines));
    }

    @Test
    void anEmptyOrCommentOnlyFileGivesNoNames() {
        assertEquals(List.of(), AboutDialog.parseTeam(List.of()));
        assertEquals(List.of(), AboutDialog.parseTeam(List.of("# only a comment", "")));
    }

    @Test
    void thePlaceholderFileThatShipsWithTheProjectHasNames() throws Exception {
        List<String> lines = java.nio.file.Files.readAllLines(java.nio.file.Paths.get("data", "team.txt"));
        assertEquals(4, AboutDialog.parseTeam(lines).size());
    }
}
