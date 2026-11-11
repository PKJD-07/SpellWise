package com.spellwise.ui;

import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Token;
import com.spellwise.engine.Tokenizer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.SwingWorker;

/**
 * Checks a text on a background thread so the window never freezes. It goes word by word
 * (the same steps as SpellChecker.check()) so it can report its progress and be cancelled,
 * then hands the result (or the error) back on the Swing thread.
 */
final class CheckWorker extends SwingWorker<CheckWorker.Result, Void> {

    /** What a finished (or cancelled) check produced. */
    static final class Result {
        private final List<Misspelling> misspellings;
        private final int wordCount;
        private final long millis;
        private final boolean cancelled;

        Result(List<Misspelling> misspellings, int wordCount, long millis, boolean cancelled) {
            this.misspellings = misspellings;
            this.wordCount = wordCount;
            this.millis = millis;
            this.cancelled = cancelled;
        }

        List<Misspelling> getMisspellings() {
            return misspellings;
        }

        /** How many words were looked at (fewer than the whole text if the check was cancelled). */
        int getWordCount() {
            return wordCount;
        }

        /** How long the check took, in milliseconds. */
        long getMillis() {
            return millis;
        }

        boolean isCancelled() {
            return cancelled;
        }
    }

    private final AtomicBoolean cancelRequested = new AtomicBoolean();
    private final SpellChecker checker;
    private final String text;
    private final Consumer<Result> onSuccess;
    private final Consumer<Throwable> onFailure;

    /** onProgress gets 0..100 and, like the other callbacks, runs on the Swing thread. */
    CheckWorker(SpellChecker checker, String text, IntConsumer onProgress,
                Consumer<Result> onSuccess, Consumer<Throwable> onFailure) {
        this.checker = checker;
        this.text = text;
        this.onSuccess = onSuccess;
        this.onFailure = onFailure;
        addPropertyChangeListener(event -> {
            if ("progress".equals(event.getPropertyName())) {
                onProgress.accept((Integer) event.getNewValue());
            }
        });
    }

    /**
     * Asks the worker to stop. It finishes the word it is on and then ends with a cancelled
     * result, so nothing keeps running in the background (the checker is not thread-safe).
     */
    void requestCancel() {
        cancelRequested.set(true);
    }

    @Override
    protected Result doInBackground() {
        long start = System.nanoTime();
        List<Token> tokens = new Tokenizer().tokenize(text);
        List<Misspelling> found = new ArrayList<>();
        int checked = 0;
        for (Token token : tokens) {
            if (cancelRequested.get()) {
                return new Result(found, checked, millisSince(start), true);
            }
            if (!checker.isCorrect(token.getWord())) {
                found.add(new Misspelling(token, checker.suggest(token.getWord())));
            }
            checked++;
            setProgress(100 * checked / tokens.size());
        }
        return new Result(found, checked, millisSince(start), false);
    }

    private static long millisSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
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
