package com.spellwise.engine;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** A word the checker thinks is wrong: where it is in the text, plus the suggested fixes. */
public class Misspelling {

    private final Token token;
    private final List<Suggestion> suggestions;

    public Misspelling(Token token, List<Suggestion> suggestions) {
        this.token = Objects.requireNonNull(token, "token");
        this.suggestions = Collections.unmodifiableList(Objects.requireNonNull(suggestions, "suggestions"));
    }

    public Token getToken() {
        return token;
    }

    /** Best suggestion first; may be empty if nothing is close enough. */
    public List<Suggestion> getSuggestions() {
        return suggestions;
    }

    @Override
    public String toString() {
        return token + " -> " + suggestions;
    }
}
