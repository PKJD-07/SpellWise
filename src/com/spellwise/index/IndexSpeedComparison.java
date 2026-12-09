package com.spellwise.index;

import com.spellwise.dictionary.WordDictionary;
import com.spellwise.distance.EditDistance;
import com.spellwise.distance.LevenshteinDistance;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Benchmarks Brute force, BK-tree, and Trie over 100 misspellings using Levenshtein
 * distance and records average search time per word and DP cells filled.
 */
public final class IndexSpeedComparison {

    public static final int QUERY_COUNT = 100;
    private static final int MAX_DISTANCE = 2;

    /** Summary metrics for one search method across all benchmark queries. */
    public static final class MethodStats {
        private final String method;
        private final int wordCount;
        private final long totalNanos;
        private final long totalDpCells;

        public MethodStats(String method, int wordCount, long totalNanos, long totalDpCells) {
            this.method = Objects.requireNonNull(method, "method");
            this.wordCount = wordCount;
            this.totalNanos = totalNanos;
            this.totalDpCells = totalDpCells;
        }

        public String getMethod() {
            return method;
        }

        public int getWordCount() {
            return wordCount;
        }

        public double getAvgMillisPerWord() {
            return wordCount == 0 ? 0.0 : (totalNanos / (double) wordCount) / 1_000_000.0;
        }

        public long getTotalDpCells() {
            return totalDpCells;
        }

        public long getAvgDpCellsPerWord() {
            return wordCount == 0 ? 0L : totalDpCells / wordCount;
        }
    }

    private final WordDictionary dictionary;
    private final BruteForceSearcher bruteForceSearcher;
    private final BKTree bkTree;
    private final Trie trie;

    public IndexSpeedComparison(WordDictionary dictionary) {
        this.dictionary = Objects.requireNonNull(dictionary, "dictionary");
        EditDistance lev = new LevenshteinDistance();
        this.bruteForceSearcher = new BruteForceSearcher(dictionary, lev);
        this.bkTree = new BKTree(lev);
        this.trie = new Trie();
        for (String word : dictionary.allWords()) {
            this.bkTree.insert(word);
            this.trie.insert(word);
        }
    }

    /** Builds 100 real and synthetic misspelled words from common_misspellings.txt + dictionary. */
    public List<String> buildQuerySet(int targetCount) {
        List<String> queries = new ArrayList<>(targetCount);
        Path misspellingsFile = Paths.get("data", "common_misspellings.txt");
        if (Files.isRegularFile(misspellingsFile)) {
            try {
                for (String line : Files.readAllLines(misspellingsFile, StandardCharsets.UTF_8)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    String[] parts = trimmed.split("\\s+");
                    if (parts.length >= 1) {
                        queries.add(parts[0]);
                        if (queries.size() >= targetCount) {
                            return queries;
                        }
                    }
                }
            } catch (IOException ignored) {
                // Fall back to generating deterministic misspellings from the dictionary below.
            }
        }

        List<String> sortedWords = new ArrayList<>(dictionary.allWords());
        Collections.sort(sortedWords);
        for (String w : sortedWords) {
            if (w.length() >= 5) {
                int mid = w.length() / 2;
                queries.add(w.substring(0, mid) + w.substring(mid + 1));
                if (queries.size() >= targetCount) {
                    return queries;
                }
            }
        }

        int idx = 0;
        while (queries.size() < targetCount && !sortedWords.isEmpty()) {
            String base = sortedWords.get(idx % sortedWords.size());
            queries.add(base + "x");
            idx++;
        }
        return queries;
    }

    /** Runs 100 misspellings across Brute force, BK-tree, and Trie and returns their metrics. */
    public List<MethodStats> run100Words() {
        List<String> queries = buildQuerySet(QUERY_COUNT);
        int count = queries.size();

        long bruteCells = 0L;
        long bruteStart = System.nanoTime();
        for (String q : queries) {
            bruteForceSearcher.search(q, MAX_DISTANCE);
            bruteCells += bruteForceSearcher.lastDpCellsFilled();
        }
        long bruteNanos = System.nanoTime() - bruteStart;

        long bkCells = 0L;
        long bkStart = System.nanoTime();
        for (String q : queries) {
            BKTree.SearchResult res = bkTree.search(q, MAX_DISTANCE);
            bkCells += res.getDpCellsFilled();
        }
        long bkNanos = System.nanoTime() - bkStart;

        long trieCells = 0L;
        long trieStart = System.nanoTime();
        for (String q : queries) {
            Trie.SearchResult res = trie.searchFuzzy(q, MAX_DISTANCE, false);
            trieCells += res.getDpCellsFilled();
        }
        long trieNanos = System.nanoTime() - trieStart;

        List<MethodStats> results = new ArrayList<>(3);
        results.add(new MethodStats("Brute force", count, bruteNanos, bruteCells));
        results.add(new MethodStats("BK-tree", count, bkNanos, bkCells));
        results.add(new MethodStats("Trie", count, trieNanos, trieCells));
        return results;
    }
}