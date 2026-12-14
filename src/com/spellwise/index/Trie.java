package com.spellwise.index;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Prefix tree storing dictionary words so shared starting letters reuse the same
 * dynamic programming edit-distance rows, and branches exceeding maxDistance are pruned early.
 */
public class Trie {

    /** Internal prefix node storing outgoing character edges and whether a word ends here. */
    private static final class TrieNode {
        private final Map<Character, TrieNode> children = new HashMap<>();
        private boolean isWord;
        private String word;
    }

    private final TrieNode root = new TrieNode();
    private int wordCount;
    private int nodeCount = 1;

    /** Inserts a dictionary word (stored in lowercase) into the prefix tree. */
    public void insert(String word) {
        if (word == null || word.isEmpty()) {
            return;
        }
        String clean = word.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return;
        }
        TrieNode current = root;
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            TrieNode next = current.children.get(ch);
            if (next == null) {
                next = new TrieNode();
                current.children.put(ch, next);
                nodeCount++;
            }
            current = next;
        }
        if (!current.isWord) {
            wordCount++;
        }
        current.isWord = true;
        current.word = clean;
    }

    /** Removes a word: its end marker is cleared (the letter nodes stay, they are harmless). */
    public void remove(String word) {
        if (word == null) {
            return;
        }
        String clean = word.trim().toLowerCase(Locale.ROOT);
        TrieNode current = root;
        for (int i = 0; i < clean.length() && current != null; i++) {
            current = current.children.get(clean.charAt(i));
        }
        if (current != null && current.isWord) {
            current.isWord = false;
            current.word = null;
            wordCount--;
        }
    }

    /** True if the exact word exists in the trie. */
    public boolean contains(String word) {
        if (word == null) {
            return false;
        }
        String clean = word.trim().toLowerCase(Locale.ROOT);
        TrieNode current = root;
        for (int i = 0; i < clean.length(); i++) {
            current = current.children.get(clean.charAt(i));
            if (current == null) {
                return false;
            }
        }
        return current.isWord;
    }

    /** Finds all words within maxDistance using Levenshtein DP row passing and subtree pruning. */
    public SearchResult searchFuzzy(String target, int maxDistance) {
        return searchFuzzy(target, maxDistance, false);
    }

    /**
     * Finds all words within maxDistance using shared-prefix DP rows and branch pruning.
     * When allowTransposition is true, adjacent swaps cost 1 edit (Damerau-Levenshtein).
     */
    public SearchResult searchFuzzy(String target, int maxDistance, boolean allowTransposition) {
        long startNano = System.nanoTime();
        String cleanTarget = target == null ? "" : target.trim().toLowerCase(Locale.ROOT);
        if (maxDistance < 0) {
            return new SearchResult(cleanTarget, maxDistance, Collections.emptyList(), 0, 0, 0L, 0.0);
        }

        int n = cleanTarget.length();
        int[] initialRow = new int[n + 1];
        for (int j = 0; j <= n; j++) {
            initialRow[j] = j;
        }

        List<Candidate> matches = new ArrayList<>();
        long[] stats = new long[3]; // [nodesVisited, subtreesPruned, dpCellsFilled]

        for (Map.Entry<Character, TrieNode> entry : root.children.entrySet()) {
            searchRecursive(
                    entry.getValue(),
                    entry.getKey(),
                    '\0',
                    initialRow,
                    null,
                    cleanTarget,
                    maxDistance,
                    allowTransposition,
                    matches,
                    stats);
        }

        long elapsedNano = System.nanoTime() - startNano;
        matches.sort((a, b) -> {
            int byDist = Integer.compare(a.getDistance(), b.getDistance());
            return byDist != 0 ? byDist : a.getWord().compareTo(b.getWord());
        });

        return new SearchResult(
                cleanTarget,
                maxDistance,
                Collections.unmodifiableList(matches),
                (int) stats[0],
                (int) stats[1],
                stats[2],
                elapsedNano / 1000.0);
    }

    private void searchRecursive(
            TrieNode node,
            char letter,
            char previousChar,
            int[] previousRow,
            int[] twoRowsAgo,
            String target,
            int maxDistance,
            boolean allowTransposition,
            List<Candidate> results,
            long[] stats) {
        stats[0]++; // node visited
        int n = target.length();
        int[] currentRow = new int[n + 1];
        currentRow[0] = previousRow[0] + 1;
        int minRowVal = currentRow[0];

        for (int j = 1; j <= n; j++) {
            int cost = (letter == target.charAt(j - 1)) ? 0 : 1;
            int best = Math.min(
                    currentRow[j - 1] + 1,
                    Math.min(previousRow[j] + 1, previousRow[j - 1] + cost));

            if (allowTransposition && twoRowsAgo != null && j >= 2
                    && letter == target.charAt(j - 2)
                    && previousChar == target.charAt(j - 1)) {
                best = Math.min(best, twoRowsAgo[j - 2] + 1);
            }

            currentRow[j] = best;
            if (best < minRowVal) {
                minRowVal = best;
            }
        }
        stats[2] += n; // DP cells computed for this prefix node

        if (node.isWord && currentRow[n] <= maxDistance) {
            results.add(new Candidate(node.word, currentRow[n]));
        }

        // Pruning invariant: if every entry in currentRow exceeds maxDistance,
        // no descendant word in this subtree can reach distance <= maxDistance.
        if (minRowVal > maxDistance) {
            stats[1]++; // subtree pruned
            return;
        }

        for (Map.Entry<Character, TrieNode> childEntry : node.children.entrySet()) {
            searchRecursive(
                    childEntry.getValue(),
                    childEntry.getKey(),
                    letter,
                    currentRow,
                    previousRow,
                    target,
                    maxDistance,
                    allowTransposition,
                    results,
                    stats);
        }
    }

    public int getNodeCount() {
        return nodeCount;
    }

    public int getWordCount() {
        return wordCount;
    }

    /** Holds fuzzy search candidates together with traversal and DP-work metrics. */
    public static final class SearchResult {
        private final String target;
        private final int maxDistance;
        private final List<Candidate> candidates;
        private final int nodesVisited;
        private final int subtreesPruned;
        private final long dpCellsFilled;
        private final double elapsedMicros;

        public SearchResult(
                String target,
                int maxDistance,
                List<Candidate> candidates,
                int nodesVisited,
                int subtreesPruned,
                long dpCellsFilled,
                double elapsedMicros) {
            this.target = target;
            this.maxDistance = maxDistance;
            this.candidates = candidates;
            this.nodesVisited = nodesVisited;
            this.subtreesPruned = subtreesPruned;
            this.dpCellsFilled = dpCellsFilled;
            this.elapsedMicros = elapsedMicros;
        }

        public String getTarget() { return target; }
        public int getMaxDistance() { return maxDistance; }
        public List<Candidate> getCandidates() { return candidates; }
        public int getNodesVisited() { return nodesVisited; }
        public int getSubtreesPruned() { return subtreesPruned; }
        public long getDpCellsFilled() { return dpCellsFilled; }
        public double getElapsedMicros() { return elapsedMicros; }
    }
}