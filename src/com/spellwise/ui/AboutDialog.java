package com.spellwise.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Frame;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;

/**
 * The "About" window: project title, course and department, and the team members read from
 * data/team.txt. The file is read on a background thread, so a slow disk can never freeze the window.
 */
final class AboutDialog extends JDialog {

    private static final String COURSE_LINE = "OOP with Java (BCD306), Dept. of CSE (Data Science), DSATM";
    private static final Path TEAM_FILE = Paths.get("data", "team.txt");

    /** Reads the team file in the background, then shows the dialog. */
    static void open(Frame owner) {
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() throws IOException {
                return parseTeam(Files.readAllLines(TEAM_FILE, StandardCharsets.UTF_8));
            }

            @Override
            protected void done() {
                try {
                    new AboutDialog(owner, get(), null).setVisible(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    new AboutDialog(owner, List.of(), problemWith(e.getCause())).setVisible(true);
                }
            }
        }.execute();
    }

    /** One name per line; blank lines and lines starting with # are skipped. */
    static List<String> parseTeam(List<String> lines) {
        List<String> names = new ArrayList<>();
        for (String line : lines) {
            String name = line.trim();
            if (!name.isEmpty() && !name.startsWith("#")) {
                names.add(name);
            }
        }
        return names;
    }

    private static String problemWith(Throwable cause) {
        if (cause instanceof NoSuchFileException) {
            return "Team list not found. Create " + TEAM_FILE + " with one name per line.";
        }
        return "Could not read " + TEAM_FILE + ": " + cause.getMessage();
    }

    private AboutDialog(Frame owner, List<String> team, String problem) {
        super(owner, "About SpellWise", true);
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(Theme.padding(28));

        content.add(label("SpellWise", Theme.TEXT_FONT.deriveFont(Font.BOLD, 32f), Theme.ACCENT));
        content.add(label("Intelligent Spelling Correction", Theme.TEXT_FONT.deriveFont(Font.PLAIN, 17f), Color.BLACK));
        content.add(label("Edit-distance dynamic programming (Levenshtein and Damerau-Levenshtein)",
                Theme.TEXT_FONT.deriveFont(Font.PLAIN, 13f), Theme.MUTED_TEXT));
        content.add(Box.createVerticalStrut(18));
        content.add(label(COURSE_LINE, Theme.TEXT_FONT.deriveFont(Font.BOLD, 14f), Color.BLACK));
        content.add(Box.createVerticalStrut(18));
        content.add(label("Team", Theme.TEXT_FONT.deriveFont(Font.BOLD, 16f), Theme.ACCENT));
        content.add(Box.createVerticalStrut(4));
        if (problem != null) {
            content.add(label(problem, Theme.TEXT_FONT, Theme.ERROR_TEXT));
        } else if (team.isEmpty()) {
            content.add(label("No team members listed yet. Add names to " + TEAM_FILE + ".", Theme.TEXT_FONT, Theme.MUTED_TEXT));
        }
        for (String name : team) {
            content.add(label(name, Theme.TEXT_FONT, Color.BLACK));
        }
        content.add(Box.createVerticalStrut(18));
        content.add(label("Word list credits: see data/NOTICE.txt", Theme.TEXT_FONT.deriveFont(Font.PLAIN, 12f), Theme.MUTED_TEXT));
        content.add(Box.createVerticalStrut(14));

        JButton close = Theme.primaryButton("Close");
        close.setAlignmentX(Component.CENTER_ALIGNMENT);
        close.addActionListener(e -> dispose());
        content.add(close);

        setContentPane(content);
        getRootPane().setDefaultButton(close);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setResizable(false);
        pack();
        setLocationRelativeTo(owner);
    }

    private static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        label.setAlignmentX(Component.CENTER_ALIGNMENT);
        return label;
    }
}
