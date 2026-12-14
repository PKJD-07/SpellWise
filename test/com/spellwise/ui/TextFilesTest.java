package com.spellwise.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Checks that text goes to a file and back unchanged (including non-English letters), and that errors are reported. */
class TextFilesTest {

    @Test
    void savedTextReadsBackTheSame(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("note.txt");
        String text = "Teh café — naïve façade\nsecond line";

        TextFiles.write(file, text);

        assertEquals(text, TextFiles.read(file, 1000));
    }

    @Test
    void readStopsAfterTheLimit(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("long.txt");
        TextFiles.write(file, "x".repeat(10_000));

        String text = TextFiles.read(file, 100);

        assertTrue(text.length() >= 100 && text.length() < 10_000);
    }

    @Test
    void missingFileThrowsIoException(@TempDir Path folder) {
        assertThrows(IOException.class, () -> TextFiles.read(folder.resolve("nope.txt"), 100));
    }

    @Test
    void writingIntoAMissingFolderThrowsIoException(@TempDir Path folder) {
        Path file = folder.resolve("missing").resolve("a.txt");
        assertThrows(IOException.class, () -> TextFiles.write(file, "hello"));
        assertFalse(Files.exists(file));
    }
}
