package com.spellwise.index;

import com.spellwise.distance.EditDistance;
import com.spellwise.distance.LevenshteinDistance;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;

/**
 * Burkhard-Keller metric tree that organizes words by discrete edit distances
 * and uses the triangle inequality to prune branches outside [d - k, d + k].
 */
public class BKTree {

    private BKTreeNode root;
    private int size;
    private final EditDistance distanceMetric;

    public BKTree() {
        this(new LevenshteinDistance());
    }

    public BKTree(EditDistance distanceMetric) {
        this.distanceMetric = Objects.requireNonNull(distanceMetric, "distanceMetric");
    }

    /** Inserts a dictionary word (lowercased) into the metric tree. */
    public void insert(String word) {
        if (word == null || word.isEmpty()) {
            return;
        }
        String clean = word.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return;
        }
        if (root == null) {
            root = new BKTreeNode(clean);
            size++;
            return;
        }
        BKTreeNode current = root;
        while (true) {
            int d = distanceMetric.distance(clean, current.word);
            if (d == 0) {
                return; // already stored
            }
            BKTreeNode child = current.children.get(d);
            if (child == null) {
                current.children.put(d, new BKTreeNode(clean));
                size++;
                return;
            }
            current = child;
        }
    }

    /** Finds all words within maxDistance while pruning edges outside [d - k, d + k]. */
    public SearchResult search(String target, int maxDistance) {
        long startNano = System.nanoTime();
        String cleanTarget = target == null ? "" : target.trim().toLowerCase(Locale.ROOT);
        if (root == null || maxDistance < 0) {
            return new SearchResult(cleanTarget, maxDistance, Collections.emptyList(), 0, 0, 0L, 0.0);
        }

        List<Candidate> matches = new ArrayList<>();
        int nodesVisited = 0;
        int branchesPruned = 0;
        long dpCellsFilled = 0;

        Queue<BKTreeNode> queue = new ArrayDeque<>();
        queue.add(root);

        while (!queue.isEmpty()) {
            BKTreeNode node = queue.poll();
            nodesVisited++;

            int d = distanceMetric.distance(cleanTarget, node.word);
            dpCellsFilled += (long) cleanTarget.length() * node.word.length();
            if (d <= maxDistance) {
                matches.add(new Candidate(node.word, d));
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
            int byDist = Integer.compare(a.getDistance(), b.getDistance());
            return byDist != 0 ? byDist : a.getWord().compareTo(b.getWord());
        });

        return new SearchResult(
                cleanTarget,
                maxDistance,
                Collections.unmodifiableList(matches),
                nodesVisited,
                branchesPruned,
                dpCellsFilled,
                elapsedNano / 1000.0);
    }

    public int getSize() {
        return size;
    }

    /** Holds metric-tree query candidates along with pruning and DP-work statistics. */
    public static final class SearchResult {
        private final String target;
        private final int maxDistance;
        private final List<Candidate> candidates;
        private final int nodesVisited;
        private final int branchesPruned;
        private final long dpCellsFilled;
        private final double elapsedMicros;

        public SearchResult(
                String target,
                int maxDistance,
                List<Candidate> candidates,
                int nodesVisited,
                int branchesPruned,
                long dpCellsFilled,
                double elapsedMicros) {
            this.target = target;
            this.maxDistance = maxDistance;
            this.candidates = candidates;
            this.nodesVisited = nodesVisited;
            this.branchesPruned = branchesPruned;
            this.dpCellsFilled = dpCellsFilled;
            this.elapsedMicros = elapsedMicros;
        }

        public String getTarget() { return target; }
        public int getMaxDistance() { return maxDistance; }
        public List<Candidate> getCandidates() { return candidates; }
        public int getNodesVisited() { return nodesVisited; }
        public int getBranchesPruned() { return branchesPruned; }
        public long getDpCellsFilled() { return dpCellsFilled; }
        public double getElapsedMicros() { return elapsedMicros; }
    }
}