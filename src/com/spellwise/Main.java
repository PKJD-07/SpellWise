package com.spellwise;

import com.spellwise.context.BigramBuilder;
import com.spellwise.dictionary.DictionaryLoadException;
import com.spellwise.dictionary.WordDictionary;
import com.spellwise.engine.Misspelling;
import com.spellwise.engine.SpellChecker;
import com.spellwise.engine.Suggestion;
import com.spellwise.eval.AccuracyEvaluator;
import com.spellwise.ui.MainFrame;
import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Program entry point. With --cli it runs a console spell checker, with --eval it prints the
 * accuracy table, with --build-bigrams it builds data/bigrams.txt; otherwise it opens the Swing window.
 */
public class Main {

    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--cli")) {
            runConsole();
        } else if (args.length > 0 && args[0].equals("--eval")) {
            runEvaluation();
        } else if (args.length > 0 && args[0].equals("--build-bigrams")) {
            BigramBuilder.run();
        } else {
            System.out.println("SpellWise starting");
            if (GraphicsEnvironment.isHeadless()) {
                System.out.println("No display found. Use --cli for the console version.");
                return;
            }
            MainFrame.open();
        }
    }

    /** Measures the accuracy of the four ranking configurations and prints the results as a table. */
    private static void runEvaluation() {
        try {
            System.out.println("Evaluating (this takes a few seconds)...");
            System.out.println(AccuracyEvaluator.formatTable(AccuracyEvaluator.runDefault()));
        } catch (DictionaryLoadException | IOException e) {
            System.err.println("Cannot run the evaluation: " + e.getMessage());
            System.exit(1);
        }
        try {
            System.out.println(AccuracyEvaluator.runContextDefault().summary());
        } catch (DictionaryLoadException | IOException e) {
            System.err.println("Cannot run the context evaluation: " + e.getMessage());
        }
    }

    /** Loads the dictionary, then reads lines until an empty line or end of input. */
    private static void runConsole() {
        WordDictionary dictionary;
        try {
            dictionary = WordDictionary.load();
        } catch (DictionaryLoadException e) {
            System.err.println("Cannot load the dictionary: " + e.getMessage());
            System.exit(1);
            return;
        }
        SpellChecker checker = new SpellChecker(dictionary);
        System.out.println("SpellWise console: " + dictionary.size() + " words loaded.");
        System.out.println("Type a line to check it. Empty line to quit.");

        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            while (true) {
                System.out.print("> ");
                System.out.flush();
                String line = input.readLine();
                if (line == null || line.isBlank()) {
                    break;
                }
                printResult(checker.check(line));
            }
        } catch (IOException e) {
            System.err.println("Cannot read input: " + e.getMessage());
        }
    }

    private static void printResult(List<Misspelling> misspellings) {
        if (misspellings.isEmpty()) {
            System.out.println("  No misspellings found.");
            return;
        }
        for (Misspelling m : misspellings) {
            String words = m.getSuggestions().stream()
                    .map(Suggestion::getWord)
                    .collect(Collectors.joining(", "));
            System.out.println("  " + m.getToken().getWord() + " -> " + (words.isEmpty() ? "(no suggestions)" : words));
        }
    }
}
