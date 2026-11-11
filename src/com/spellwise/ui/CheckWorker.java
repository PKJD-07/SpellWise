package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Tokenizer;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

/**
 * Runs SpellChecker.check() on a background thread so the window never freezes, then
 * hands the result (or the error) back on the Swing thread.
 */
final class CheckWorker extends SwingWorker<CheckWorker.Result, Void> {

    /** What a finished check produced. */
    static final class Result {
        private final List<Misspelling> misspellings;
        private final int wordCount;
        private final long millis;

        Result(List<Misspelling> misspellings, int wordCount, long millis) {
            this.misspellings = misspellings;
            this.wordCount = wordCount;
            this.millis = millis;
        }

        List<Misspelling> getMisspellings() {
            return misspellings;
        }

        /** How many words were looked at. */
        int getWordCount() {
            return wordCount;
        }

        /** How long check() took, in milliseconds. */
        long getMillis() {
            return millis;
        }
    }

    private final SpellChecker checker;
    private final String text;
    private final Consumer<Result> onSuccess;
    private final Consumer<Throwable> onFailure;

    CheckWorker(SpellChecker checker, String text, Consumer<Result> onSuccess, Consumer<Throwable> onFailure) {
        this.checker = checker;
        this.text = text;
        this.onSuccess = onSuccess;
        this.onFailure = onFailure;
    }

    @Override
    protected Result doInBackground() {
        int words = new Tokenizer().tokenize(text).size();
        long start = System.nanoTime();
        List<Misspelling> found = checker.check(text);
        long millis = (System.nanoTime() - start) / 1_000_000;
        return new Result(found, words, millis);
    }

    /** Runs on the Swing thread after doInBackground() ends. */
    @Override
    protected void done() {
        try {
            onSuccess.accept(get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            onFailure.accept(e);
        } catch (ExecutionException e) {
            onFailure.accept(e.getCause());
        }
    }
}
