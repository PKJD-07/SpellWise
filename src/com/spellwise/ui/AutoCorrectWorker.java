package com.spellwise.ui;

import com.spellwise.engine.AutoCorrectResult;
import com.spellwise.engine.SpellChecker;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

/**
 * Runs SpellChecker.autoCorrect() on a background thread so the window never freezes, then
 * hands the result (or the error) back on the Swing thread. Only one worker may use the
 * checker at a time (the checker is not thread-safe); SpellCheckPanel makes sure of that.
 */
final class AutoCorrectWorker extends SwingWorker<AutoCorrectResult, Void> {

    private final SpellChecker checker;
    private final String text;
    private final Consumer<AutoCorrectResult> onSuccess;
    private final Consumer<Throwable> onFailure;

    AutoCorrectWorker(SpellChecker checker, String text,
                      Consumer<AutoCorrectResult> onSuccess, Consumer<Throwable> onFailure) {
        this.checker = checker;
        this.text = text;
        this.onSuccess = onSuccess;
        this.onFailure = onFailure;
    }

    @Override
    protected AutoCorrectResult doInBackground() {
        return checker.autoCorrect(text);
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
