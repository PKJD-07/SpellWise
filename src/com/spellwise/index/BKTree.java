package com.spellwise.index;

import java.util.*;

/**
 * Member 2: Data Structures (Stretch Goal)
 * Owns package: com.spellwise.index
 *
 * BK-Tree (Burkhard-Keller Tree)
 * Exploits the Triangle Inequality of edit distance:
 * |d(query, node) - edgeDistance| <= maxDistance
 * Any child branch whose edge distance lies outside [d - k, d + k] is pruned!
 */
public class BKTree {

    @FunctionalInterface
    public interface DistanceMetric {
        int compute(String a, String b);
    }

    /**
     * Built-in Levenshtein metric so Member 2 compiles independently without waiting for Member 1.
     */
    public static final DistanceMetric DEFAULT_METRIC = (s1, s2) -> {
        if (s1 == null || s2 == null) return -1;
        int m = s1.length();
        int n = s2.length();
        int[] dp = new int[n + 1];
        for (int j = 0; j <= n; j++) dp[j] = j;
        for (int i = 1; i <= m; i++) {
            int[] next = new int[n + 1];
            next[0] = i;
            char c1 = s1.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                int cost = (c1 == s2.charAt(j - 1)) ? 0 : 1;
                next[j] = Math.min(next[j - 1] + 1, Math.min(dp[j] + 1, dp[j - 1] + cost));
            }
            dp = next;
        }
        return dp[n];
    };

    private BKTreeNode root;
    private int size;
    private final DistanceMetric distanceMetric;

    public BKTree() {
        this(DEFAULT_METRIC);
    }

    public BKTree(DistanceMetric distanceMetric) {
        this.root = null;
        this.size = 0;
        this.distanceMetric = distanceMetric != null ? distanceMetric : DEFAULT_METRIC;
    }

    public void insert(String word, int frequency) {
        if (word == null || word.isEmpty()) return;
        String clean = word.trim().toLowerCase();

        if (root == null) {
            root = new BKTreeNode(clean, frequency);
            size++;
            return;
        }

        BKTreeNode current = root;
        while (true) {
            int d = distanceMetric.compute(clean, current.word);
            if (d == 0) {
                current.frequency = Math.max(current.frequency, frequency);
                return; // already present
            }

            if (current.children.containsKey(d)) {
                current = current.children.get(d);
            } else {
                current.children.put(d, new BKTreeNode(clean, frequency));
                size++;
                return;
            }
        }
    }

    public SearchResult search(String target, int maxDistance) {
        long startNano = System.nanoTime();
        String cleanTarget = target.trim().toLowerCase();
        List<Suggestion> matches = new ArrayList<>();
        int nodesVisited = 0;
        int branchesPruned = 0;

        if (root == null) {
            return new SearchResult(cleanTarget, maxDistance, matches, 0, 0, 0);
        }

        Queue<BKTreeNode> queue = new ArrayDeque<>();
        queue.add(root);

        while (!queue.isEmpty()) {
            BKTreeNode node = queue.poll();
            nodesVisited++;

            int d = distanceMetric.compute(cleanTarget, node.word);
            if (d <= maxDistance) {
                matches.add(new Suggestion(node.word, d, node.frequency));
            }

            int minEdge = Math.max(1, d - maxDistance);
            int maxEdge = d + maxDistance;

            for (Map.Entry<Integer, BKTreeNode> entry : node.children.entrySet()) {
                int edgeDist = entry.getKey();
                if (edgeDist >= minEdge && edgeDist <= maxEdge) {
                    queue.add(entry.getValue());
                } else {
                    branchesPruned++;
                }
            }
        }

        long elapsedNano = System.nanoTime() - startNano;

        matches.sort((a, b) -> {
            if (a.getDistance() != b.getDistance()) {
                return Integer.compare(a.getDistance(), b.getDistance());
            }
            return Integer.compare(b.getFrequency(), a.getFrequency());
        });

        return new SearchResult(cleanTarget, maxDistance, matches, nodesVisited, branchesPruned, elapsedNano / 1000.0);
    }

    public int getSize() { return size; }

    public static class SearchResult {
        public final String target;
        public final int maxDistance;
        public final List<Suggestion> suggestions;
        public final int nodesVisited;
        public final int branchesPruned;
        public final double elapsedMicros;

        public SearchResult(String target, int maxDistance, List<Suggestion> suggestions,
                            int nodesVisited, int branchesPruned, double elapsedMicros) {
            this.target = target;
            this.maxDistance = maxDistance;
            this.suggestions = suggestions;
            this.nodesVisited = nodesVisited;
            this.branchesPruned = branchesPruned;
            this.elapsedMicros = elapsedMicros;
        }
    }
}