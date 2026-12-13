package com.spellwise.dictionary;

/** Thrown when a word added to the dictionary is not made only of letters (e.g. "abc123"). */
public class InvalidWordException extends RuntimeException {

    public InvalidWordException(String message) {
        super(message);
    }
}
