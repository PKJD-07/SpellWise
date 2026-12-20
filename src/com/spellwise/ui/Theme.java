package com.spellwise.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.io.File;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.TitledBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.filechooser.FileSystemView;
import javax.swing.filechooser.FileView;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;

/**
 * The one palette, font and look shared by every screen, so the whole app looks consistent.
 * Colours: a light grey background, white cards, a thin grey border, dark text, muted grey text and
 * one accent blue; red marks spelling errors, blue marks context errors, green marks success.
 * Nothing else in the app should contain a hard-coded colour.
 */
final class Theme {

    // ---------- palette ----------
    static final Color BACKGROUND = new Color(0xF3F4F6);   // behind the cards
    static final Color SURFACE = Color.WHITE;               // cards, fields, tables
    static final Color LINE = new Color(0xE5E7EB);          // thin borders and grid lines
    static final Color TEXT = new Color(0x111827);
    static final Color MUTED_TEXT = new Color(0x6B7280);
    static final Color ACCENT = new Color(0x2563EB);        // buttons, links, focus
    static final Color ACCENT_HOVER = new Color(0x1D4ED8);
    static final Color HOVER = new Color(0xF3F4F6);         // hovered flat surfaces
    static final Color SELECTION = new Color(0xDBEAFE);     // light selected row
    static final Color SELECTED_WORD_BACKGROUND = new Color(0xBFD4FF); // light accent behind a selected word
    static final Color MISSPELLED_UNDERLINE = new Color(0xDC2626);     // red: spelling errors
    static final Color ERROR_TEXT = new Color(0xB91C1C);
    static final Color CONTEXT_UNDERLINE = new Color(0x2563EB);        // blue: context errors
    static final Color SUCCESS = new Color(0x16A34A);       // green: success
    static final Color WARNING = new Color(0xD97706);       // amber: second chart series
    static final Color HEADER_CELL_BACKGROUND = new Color(0xF9FAFB); // table headers and DP table labels
    static final Color PATH_BACKGROUND = new Color(0xFFF176);         // yellow: cells on the backtracking path
    static final Color CURRENT_CELL_BACKGROUND = new Color(0x60A5FA); // blue: the cell being filled now
    static final Color READ_CELL_BACKGROUND = new Color(0xFDBA74);    // orange: cells it reads from
    static final Color SCROLL_THUMB = new Color(0xC1C7D0);
    static final Color SCROLL_THUMB_HOVER = new Color(0x9AA3B0);
    static final Color SCROLL_THUMB_DRAG = new Color(0x7A8494);
    static final Color CHART_AMBER = new Color(0xFBBF24);
    static final Color CHART_GREY = new Color(0x9CA3AF);
    static final Color CHART_DARK_GREY = new Color(0x6B7280);
    static final Color CHART_LIGHT_BLUE = new Color(0x60A5FA);

    // ---------- sizes and font ----------
    static final int PADDING = 12;
    static final int BUTTON_HEIGHT = 34;
    static final int ROW_HEIGHT = 32;
    static final int ARC = 8; // rounded corners of buttons, fields and cards

    /** Segoe UI where it exists (Windows), otherwise the Java sans-serif font. */
    private static final String FONT_FAMILY = chooseFamily();
    static final Font TEXT_FONT = new Font(FONT_FAMILY, Font.PLAIN, 15);
    static final Font UI_FONT = new Font(FONT_FAMILY, Font.PLAIN, 14);

    private Theme() {
    }

    private static String chooseFamily() {
        String[] families = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        return Arrays.asList(families).contains("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF;
    }

    /** Switches to Nimbus as a base, then replaces its buttons, fields, combo boxes and check boxes with flat ones. */
    static void install() {
        UIManager.put("nimbusSelectionBackground", ACCENT);
        UIManager.put("nimbusFocus", ACCENT);
        UIManager.put("nimbusOrange", ACCENT); // Nimbus draws progress bars in this colour; keep it to one accent
        UIManager.put("nimbusLightBackground", SURFACE);
        UIManager.put("control", BACKGROUND);
        UIManager.put("text", TEXT);
        UIManager.put("defaultFont", UI_FONT);
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Nimbus is optional: if it cannot start, the default look still works.
        }
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", BACKGROUND);
        FlatUI.install();
    }

    static Border padding(int pixels) {
        return BorderFactory.createEmptyBorder(pixels, pixels, pixels, pixels);
    }

    /** A rounded one-pixel border. */
    static final class RoundedBorder implements Border {
        private final Color color;
        private final Insets insets;

        RoundedBorder(Color color, Insets insets) {
            this.color = color;
            this.insets = insets;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.drawRoundRect(x, y, width - 1, height - 1, ARC, ARC);
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return insets;
        }

        @Override
        public boolean isBorderOpaque() {
            return false;
        }
    }

    /**
     * A card: a light rounded border with a bold title, plus some space inside. Panels with this border
     * are made white by finishCards().
     */
    static Border section(String title) {
        TitledBorder titled = BorderFactory.createTitledBorder(new RoundedBorder(LINE, new Insets(1, 1, 1, 1)), title);
        titled.setTitleFont(TEXT_FONT.deriveFont(Font.BOLD, 14f));
        titled.setTitleColor(TEXT);
        return BorderFactory.createCompoundBorder(titled, padding(8));
    }

    private static boolean isCard(Component component) {
        if (!(component instanceof JComponent)) {
            return false;
        }
        Border border = ((JComponent) component).getBorder();
        return border instanceof CompoundBorder && ((CompoundBorder) border).getOutsideBorder() instanceof TitledBorder;
    }

    /**
     * Call once after the screens are built: every card becomes white, and the plain panels inside a
     * card become see-through, so they show the card's white instead of the grey background.
     */
    static void finishCards(Container container) {
        finishCards(container, false);
    }

    private static void finishCards(Container container, boolean insideCard) {
        for (Component child : container.getComponents()) {
            boolean card = isCard(child);
            if (card) {
                ((JComponent) child).setOpaque(true);
                child.setBackground(SURFACE);
            } else if (insideCard && child.getClass() == JPanel.class) {
                ((JComponent) child).setOpaque(false);
            }
            if (child instanceof Container) {
                finishCards((Container) child, insideCard || card);
            }
        }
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
        pane.getViewport().setBackground(SURFACE); // empty space below a short table or list is white too
        return pane;
    }

    /** Gives the main tab pane flat tabs (see ModernTabbedPaneUI) in the normal 14 pt font. */
    static void styleTabs(JTabbedPane tabs) {
        tabs.setUI(new ModernTabbedPaneUI());
        tabs.setFont(UI_FONT);
    }

    /**
     * A modern table: taller rows, light horizontal grid lines, a bold header with a line under it and a
     * light selection. The first column is left-aligned in the header, the others right-aligned (numbers).
     */
    static void styleTable(JTable table) {
        table.setRowHeight(ROW_HEIGHT);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(LINE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(SELECTION);
        table.setSelectionForeground(TEXT);
        table.setBackground(SURFACE);
        table.setForeground(TEXT);
        table.setFont(TEXT_FONT);
        styleTableHeader(table.getTableHeader(), false);
    }

    /** Bold header text on a light background with a line below; centered for the DP table. */
    static void styleTableHeader(JTableHeader header, boolean centered) {
        header.setReorderingAllowed(false);
        header.setFont(TEXT_FONT.deriveFont(Font.BOLD, 14f));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, false, false, row, column);
                setFont(header.getFont());
                setForeground(TEXT);
                setBackground(HEADER_CELL_BACKGROUND);
                setHorizontalAlignment(centered ? SwingConstants.CENTER
                        : column == 0 ? SwingConstants.LEFT : SwingConstants.RIGHT);
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), BorderFactory.createEmptyBorder(0, 10, 0, 10)));
                return this;
            }
        });
    }

    /** Gives all the buttons one size (the widest width, a fixed height), so a row of buttons looks tidy. */
    static void matchSizes(JButton... buttons) {
        int width = 0;
        for (JButton button : buttons) {
            width = Math.max(width, button.getPreferredSize().width);
        }
        for (JButton button : buttons) {
            button.setPreferredSize(new Dimension(width + 8, BUTTON_HEIGHT)); // a little spare room so no text is cut
        }
    }

    /**
     * A file chooser that matches the app: the same file and folder icons as Windows Explorer, a light
     * selection, a roomier size and only text files listed at first. (The flat buttons, fields and slim
     * scroll bars come from FlatUI, which Swing uses for every component.)
     */
    static JFileChooser fileChooser(String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("Text files (*.txt)", "txt"));
        FileSystemView system = FileSystemView.getFileSystemView();
        chooser.setFileView(new FileView() {
            @Override
            public Icon getIcon(File file) {
                try {
                    return system.getSystemIcon(file);
                } catch (RuntimeException e) {
                    return null; // e.g. a broken shortcut or an offline network drive: use the default icon
                }
            }
        });
        chooser.setPreferredSize(new Dimension(760, 480));
        styleFileLists(chooser);
        return chooser;
    }

    /** Gives the file list inside a chooser the app's font, row height and light selection. */
    private static void styleFileLists(Container container) {
        for (Component child : container.getComponents()) {
            if (child instanceof JList) {
                JList<?> list = (JList<?>) child;
                list.setFont(UI_FONT);
                list.setFixedCellHeight(26);
                list.setSelectionBackground(SELECTION);
                list.setSelectionForeground(TEXT);
            }
            if (child instanceof Container) {
                styleFileLists((Container) child);
            }
        }
    }

    /** The main action button: accent background, white bold text (see FlatUI). */
    static JButton primaryButton(String text) {
        JButton button = new JButton(text);
        button.putClientProperty(FlatUI.PRIMARY, Boolean.TRUE);
        button.setFont(UI_FONT.deriveFont(Font.BOLD));
        return button;
    }
}
