package com.spellwise.ui;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** A DocumentListener that runs one action for every kind of text change (typing, deleting, pasting). */
final class DocumentChangeListener implements DocumentListener {

    private final Runnable action;

    DocumentChangeListener(Runnable action) {
        this.action = action;
    }

    @Override
    public void insertUpdate(DocumentEvent e) {
        action.run();
    }

    @Override
    public void removeUpdate(DocumentEvent e) {
        action.run();
    }

    @Override
    public void changedUpdate(DocumentEvent e) {
        action.run();
    }
}
