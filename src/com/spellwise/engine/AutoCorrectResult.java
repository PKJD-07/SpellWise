package com.spellwise.engine;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** What autoCorrect() produced: the new text, the changes it made ("recieve -> receive") and how many words it left alone. */
public class AutoCorrectResult {

    private final String correctedText;
    private final List<String> changes;
    private final int skippedCount;

    public AutoCorrectResult(String correctedText, List<String> changes, int skippedCount) {
        this.correctedText = Objects.requireNonNull(correctedText, "correctedText");
        this.changes = Collections.unmodifiableList(Objects.requireNonNull(changes, "changes"));
        this.skippedCount = skippedCount;
    }

    public String getCorrectedText() {
        return correctedText;
    }

    public List<String> getChanges() {
        return changes;
    }

    /** Misspelled words left unchanged because no suggestion was clearly the best. */
    public int getSkippedCount() {
        return skippedCount;
    }
}
