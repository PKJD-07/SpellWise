package com.spellwise.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;

/**
 * Colours, fonts and look-and-feel setup shared by every screen, so the whole app
 * looks consistent. There is one accent colour (blue); everything else is grey or white.
 */
final class Theme {

    static final Color ACCENT = new Color(0x2563EB);
    static final Color HEADER_BACKGROUND = new Color(0x1F2937);
    static final Color HEADER_SUBTLE_TEXT = new Color(0x9CA3AF);
    static final Color MISSPELLED_UNDERLINE = new Color(0xDC2626); // red wavy line under a misspelling
    static final Color SELECTED_WORD_BACKGROUND = new Color(0xBFD4FF); // light accent
    static final Color PATH_BACKGROUND = new Color(0xFFF176); // yellow: cells on the backtracking path
    static final Color CURRENT_CELL_BACKGROUND = new Color(0x60A5FA); // blue: the cell being filled now
    static final Color READ_CELL_BACKGROUND = new Color(0xFDBA74); // orange: cells it reads from
    static final Color HEADER_CELL_BACKGROUND = new Color(0xE5E7EB);
    static final Color ERROR_TEXT = new Color(0xB91C1C);
    static final Color LINE = new Color(0xD1D5DB);
    static final Color MUTED_TEXT = new Color(0x6B7280);

    static final int PADDING = 12;
    static final int BUTTON_HEIGHT = 34;
    static final Font TEXT_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 15);

    private Theme() {
    }

    /** Switches to the Nimbus look and feel and gives it the accent colour. Call before creating any window. */
    static void install() {
        UIManager.put("nimbusSelectionBackground", ACCENT);
        UIManager.put("nimbusFocus", ACCENT);
        UIManager.put("nimbusOrange", ACCENT); // Nimbus draws progress bars in this colour; keep it to one accent
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14)); // one font size for all labels and buttons
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Nimbus is optional: if it cannot start, the default look still works.
        }
    }

    static Border padding(int pixels) {
        return BorderFactory.createEmptyBorder(pixels, pixels, pixels, pixels);
    }

    /** A thin grey frame with a title, plus some space inside. */
    static Border section(String title) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(BorderFactory.createLineBorder(LINE), title),
                padding(8));
    }

    /**
     * Gives a scroll pane the slim modern scroll bars, a faster scroll speed and a thin light border
     * instead of the 3D one. Every scroll pane in the app goes through here. Returns the same pane.
     */
    static JScrollPane styleScrollPane(JScrollPane pane) {
        pane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        pane.getHorizontalScrollBar().setUI(new ModernScrollBarUI());
        pane.getVerticalScrollBar().setUnitIncrement(16);
        pane.getHorizontalScrollBar().setUnitIncrement(16);
        pane.setBorder(BorderFactory.createLineBorder(LINE));
        return pane;
    }

    /** Gives the main tab pane flat tabs (see ModernTabbedPaneUI) in the normal 14 pt font. */
    static void styleTabs(JTabbedPane tabs) {
        tabs.setUI(new ModernTabbedPaneUI());
        tabs.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
    }

    /** Gives all the buttons one size (the widest width, a fixed height), so a row of buttons looks tidy. */
    static void matchSizes(JButton... buttons) {
        int width = 0;
        for (JButton button : buttons) {
            width = Math.max(width, button.getPreferredSize().width);
        }
        for (JButton button : buttons) {
            button.setPreferredSize(new Dimension(width, BUTTON_HEIGHT));
        }
    }

    /** The main action button: accent background, white bold text. */
    static JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(ACCENT);
        button.setForeground(Color.WHITE);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        return button;
    }
}
