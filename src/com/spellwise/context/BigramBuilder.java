package com.spellwise.context;

import com.spellwise.engine.Token;
import com.spellwise.engine.Tokenizer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One-time tool that builds data/bigrams.txt (word pairs and how often they occur) from the
 * books in data/corpus/. Run it with: run.bat --build-bigrams
 *
 * Each output line is "word1 word2 count". A sentence start is written as "&lt;s&gt; word".
 * Pairs never cross a sentence end, and pairs seen fewer than MIN_COUNT times are dropped.
 */
public final class BigramBuilder {

    static final String SENTENCE_START = "<s>";
    static final int MIN_COUNT = 2;

    private static final Path CORPUS_DIR = Paths.get("data", "corpus");
    private static final Path OUTPUT = Paths.get("data", "bigrams.txt");

    /** A sentence ends after . ! ? (plus closing quotes) and a space, or at a blank line. */
    private static final String SENTENCE_BREAK = "(?<=[.!?][\"'”’)]{0,3})\\s+|\\s*\\n\\s*\\n\\s*";

    private final Tokenizer tokenizer = new Tokenizer();

    private BigramBuilder() {
    }

    /** Entry point used by Main for --build-bigrams. */
    public static void run() {
        try {
            BigramBuilder builder = new BigramBuilder();
            Map<String, Integer> counts = builder.countCorpus(CORPUS_DIR);
            int written = builder.write(counts, OUTPUT);
            System.out.println("Wrote " + written + " bigrams (seen at least " + MIN_COUNT + " times) to " + OUTPUT);
            System.out.println("File size: " + Files.size(OUTPUT) / 1024 + " KB");
        } catch (IOException | UncheckedIOException e) {
            System.err.println("Cannot build the bigrams: " + e.getMessage());
            System.exit(1);
        }
    }

    /** Counts the pairs in every .txt file of the folder. Key is "word1 word2". */
    Map<String, Integer> countCorpus(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            throw new IOException("Folder not found: " + folder + " (put the Gutenberg .txt books there)");
        }
        List<Path> books;
        try (Stream<Path> files = Files.list(folder)) {
            books = files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt"))
                    .sorted().collect(Collectors.toList());
        }
        if (books.isEmpty()) {
            throw new IOException("No .txt files in " + folder);
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Path book : books) {
            String text = new String(Files.readAllBytes(book), StandardCharsets.UTF_8);
            countText(stripGutenberg(text), counts);
            System.out.println("Read " + book.getFileName());
        }
        return counts;
    }

    /** Keeps only the text between the "*** START OF" and "*** END OF" lines of a Gutenberg book. */
    static String stripGutenberg(String text) {
        int start = text.indexOf("*** START OF");
        if (start >= 0) {
            int lineEnd = text.indexOf('\n', start);
            text = lineEnd < 0 ? "" : text.substring(lineEnd + 1);
        }
        int end = text.indexOf("*** END OF");
        if (end >= 0) {
            text = text.substring(0, end);
        }
        return text;
    }

    /** Adds the pairs of one text to the counts. */
    void countText(String text, Map<String, Integer> counts) {
        String clean = text.replace('’', '\'').toLowerCase(Locale.ROOT);
        for (String sentence : clean.split(SENTENCE_BREAK)) {
            String previous = SENTENCE_START;
            for (Token token : tokenizer.tokenize(sentence)) {
                counts.merge(previous + " " + token.getWord(), 1, Integer::sum);
                previous = token.getWord();
            }
        }
    }

    /** Writes the frequent pairs, most common first. Returns how many lines were written. */
    int write(Map<String, Integer> counts, Path output) throws IOException {
        List<Map.Entry<String, Integer>> kept = counts.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_COUNT)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .collect(Collectors.toList());
        List<String> lines = new ArrayList<>(kept.size());
        for (Map.Entry<String, Integer> e : kept) {
            lines.add(e.getKey() + " " + e.getValue());
        }
        Files.write(output, lines, StandardCharsets.UTF_8);
        return lines.size();
    }
}
