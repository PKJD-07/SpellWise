package com.spellwise.ui;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and writes the text of the Spell Check tab as UTF-8 files (used by the Open and Save buttons). */
final class TextFiles {

    private TextFiles() {
    }

    /** Reads the file as UTF-8, but stops after maxChars characters so a huge file cannot fill the memory. */
    static String read(Path file, int maxChars) throws IOException {
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            char[] buffer = new char[4096];
            int count;
            while (text.length() < maxChars && (count = reader.read(buffer)) != -1) {
                text.append(buffer, 0, count);
            }
        }
        return text.toString();
    }

    /** Writes the text to the file as UTF-8 (an existing file is replaced). */
    static void write(Path file, String text) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write(text);
        }
    }
}
