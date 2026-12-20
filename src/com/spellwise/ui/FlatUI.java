package com.spellwise.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.UIResource;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicCheckBoxUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.BasicGraphicsUtils;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.text.JTextComponent;

/**
 * Flat replacements for the Nimbus buttons, text fields, combo boxes and check boxes: no gloss or
 * gradients, rounded corners, a one-pixel border (accent blue while focused), a hover colour and a hand
 * cursor. Theme.install() registers them, so every such component in the app gets the look automatically.
 * The classes are public only because Swing creates them by name.
 */
public final class FlatUI {

    /** Client property: a button with this set to TRUE is a primary button (accent background, white text). */
    static final String PRIMARY = "spellwise.primary";

    private FlatUI() {
    }

    static void install() {
        register("ButtonUI", FlatButtonUI.class);
        register("ToggleButtonUI", FlatButtonUI.class); // e.g. the List / Details buttons of the file chooser
        register("ScrollBarUI", ModernScrollBarUI.class);
        register("TextFieldUI", FlatTextFieldUI.class);
        register("ComboBoxUI", FlatComboBoxUI.class);
        register("CheckBoxUI", FlatCheckBoxUI.class);
    }

    private static void register(String key, Class<?> ui) {
        UIManager.put(key, ui.getName());
        UIManager.put(ui.getName(), ui); // so Swing finds the class without a class-loader lookup
    }

    private static Color mix(Color from, Color to, double amount) {
        return new Color((int) (from.getRed() + (to.getRed() - from.getRed()) * amount),
                (int) (from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                (int) (from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
    }

    private static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }

    // ---------- buttons ----------

    public static final class FlatButtonUI extends BasicButtonUI {

        public static ComponentUI createUI(JComponent c) {
            return new FlatButtonUI();
        }

        @Override
        protected void installDefaults(AbstractButton b) {
            super.installDefaults(b);
            b.setOpaque(false);
            b.setRolloverEnabled(true);
            b.setFocusPainted(false);
            b.setBorder(new BorderUIResource.EmptyBorderUIResource(6, 16, 6, 16));
            if (!b.isCursorSet()) {
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        }

        private static boolean isPrimary(AbstractButton b) {
            return Boolean.TRUE.equals(b.getClientProperty(PRIMARY));
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            AbstractButton b = (AbstractButton) c;
            ButtonModel model = b.getModel();
            boolean enabled = b.isEnabled();
            Graphics2D g2 = smooth(g);
            int w = c.getWidth() - 1;
            int h = c.getHeight() - 1;
            if (isPrimary(b)) {
                Color fill = !enabled ? mix(Theme.ACCENT, Theme.SURFACE, 0.55)
                        : model.isPressed() ? Theme.ACCENT_HOVER.darker()
                        : model.isRollover() ? Theme.ACCENT_HOVER : Theme.ACCENT;
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, w, h, Theme.ARC, Theme.ARC);
            } else {
                Color fill = !enabled ? Theme.HEADER_CELL_BACKGROUND
                        : model.isPressed() || model.isSelected() ? Theme.SELECTION // selected = a toggle button that is on
                        : model.isRollover() ? Theme.HOVER : Theme.SURFACE;
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, w, h, Theme.ARC, Theme.ARC);
                g2.setColor(enabled && model.isRollover() ? Theme.ACCENT : Theme.LINE);
                g2.drawRoundRect(0, 0, w, h, Theme.ARC, Theme.ARC);
            }
            g2.dispose();
            super.paint(g, c); // the text and the icon
        }

        @Override
        protected void paintText(Graphics g, JComponent c, Rectangle textRect, String text) {
            AbstractButton b = (AbstractButton) c;
            g.setColor(isPrimary(b) ? Theme.SURFACE : b.isEnabled() ? Theme.TEXT : Theme.MUTED_TEXT);
            g.setFont(b.getFont());
            int y = textRect.y + c.getFontMetrics(b.getFont()).getAscent();
            BasicGraphicsUtils.drawStringUnderlineCharAt(g, text, b.getDisplayedMnemonicIndex(), textRect.x, y);
        }
    }

    // ---------- text fields and combo boxes ----------

    /** A rounded one-pixel border that turns accent blue while its component has the keyboard focus. */
    private static final class FieldBorder implements Border {
        private final Insets insets;

        private FieldBorder(Insets insets) {
            this.insets = insets;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = smooth(g);
            boolean focused = c.hasFocus() || (c instanceof JComboBox && ((JComboBox<?>) c).isPopupVisible());
            g2.setColor(focused ? Theme.ACCENT : Theme.LINE);
            g2.drawRoundRect(x, y, width - 1, height - 1, 6, 6);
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

    public static final class FlatTextFieldUI extends BasicTextFieldUI {

        private final FocusListener repaintOnFocus = new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                getComponent().repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                getComponent().repaint();
            }
        };

        public static ComponentUI createUI(JComponent c) {
            return new FlatTextFieldUI();
        }

        @Override
        protected void installDefaults() {
            super.installDefaults();
            JTextComponent field = getComponent();
            field.setBorder(new BorderUIResource(new FieldBorder(new Insets(6, 9, 6, 9))));
            if (field.getBackground() instanceof UIResource) {
                field.setBackground(new ColorUIResource(Theme.SURFACE));
            }
            if (field.getForeground() instanceof UIResource) {
                field.setForeground(new ColorUIResource(Theme.TEXT));
            }
            field.setCaretColor(Theme.TEXT);
            field.setSelectionColor(Theme.SELECTED_WORD_BACKGROUND);
            field.setSelectedTextColor(Theme.TEXT);
        }

        @Override
        protected void installListeners() {
            super.installListeners();
            getComponent().addFocusListener(repaintOnFocus);
        }

        @Override
        protected void uninstallListeners() {
            getComponent().removeFocusListener(repaintOnFocus);
            super.uninstallListeners();
        }
    }

    /** The small chevron button at the right of a combo box. */
    private static final class ChevronButton extends JButton {

        private ChevronButton() {
            setBorder(BorderFactory.createEmptyBorder());
            setContentAreaFilled(false);
            setFocusable(false);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            g2.setColor(isEnabled() ? Theme.MUTED_TEXT : Theme.LINE);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = getWidth() / 2;
            int cy = getHeight() / 2;
            g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
            g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
            g2.dispose();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(26, 26);
        }
    }

    public static final class FlatComboBoxUI extends BasicComboBoxUI {

        public static ComponentUI createUI(JComponent c) {
            return new FlatComboBoxUI();
        }

        @Override
        protected void installDefaults() {
            super.installDefaults();
            comboBox.setBorder(new BorderUIResource(new FieldBorder(new Insets(4, 6, 4, 2))));
            comboBox.setOpaque(false);
            if (comboBox.getBackground() instanceof UIResource) {
                comboBox.setBackground(new ColorUIResource(Theme.SURFACE)); // the list and the shown value use this
            }
            comboBox.setFont(Theme.UI_FONT);
            if (!comboBox.isCursorSet()) {
                comboBox.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        }

        @Override
        protected JButton createArrowButton() {
            return new ChevronButton();
        }

        @Override
        protected javax.swing.plaf.basic.ComboPopup createPopup() {
            return new BasicComboPopup(comboBox) {
                @Override
                protected void configurePopup() {
                    super.configurePopup();
                    setBorder(BorderFactory.createLineBorder(Theme.LINE));
                }
            };
        }

        @Override
        public void paint(Graphics g, JComponent c) {
            Graphics2D g2 = smooth(g);
            g2.setColor(comboBox.isEnabled() ? Theme.SURFACE : Theme.HEADER_CELL_BACKGROUND);
            g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, 6, 6);
            g2.dispose();
            super.paint(g, c);
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            // the rounded background is painted in paint()
        }

        @Override
        public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
            // Paint the shown value without its own (grey) background and without the blue "selected" box,
            // so the white rounded background from paint() shows through.
            Component c = comboBox.getRenderer().getListCellRendererComponent(
                    listBox, comboBox.getSelectedItem(), -1, false, false);
            c.setFont(comboBox.getFont());
            c.setForeground(comboBox.isEnabled() ? Theme.TEXT : Theme.MUTED_TEXT);
            boolean wasOpaque = c.isOpaque();
            if (c instanceof JComponent) {
                ((JComponent) c).setOpaque(false);
            }
            currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
            if (c instanceof JComponent) {
                ((JComponent) c).setOpaque(wasOpaque); // the same renderer also draws the popup rows
            }
        }
    }

    // ---------- check boxes ----------

    private static final class CheckIcon implements Icon {
        private static final int SIZE = 18;

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            AbstractButton b = (AbstractButton) c;
            ButtonModel model = b.getModel();
            Graphics2D g2 = smooth(g);
            boolean enabled = b.isEnabled();
            Color accent = enabled ? Theme.ACCENT : mix(Theme.ACCENT, Theme.SURFACE, 0.55);
            if (model.isSelected()) {
                g2.setColor(accent);
                g2.fillRoundRect(x, y, SIZE - 1, SIZE - 1, 5, 5);
                g2.setColor(Theme.SURFACE);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 4, y + 9, x + 7, y + 12);
                g2.drawLine(x + 7, y + 12, x + 13, y + 5);
            } else {
                g2.setColor(Theme.SURFACE);
                g2.fillRoundRect(x, y, SIZE - 1, SIZE - 1, 5, 5);
                g2.setColor(enabled && model.isRollover() ? Theme.ACCENT : Theme.CHART_GREY);
                g2.drawRoundRect(x, y, SIZE - 1, SIZE - 1, 5, 5);
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE + 2;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }

    public static final class FlatCheckBoxUI extends BasicCheckBoxUI {

        private static final Icon ICON = new CheckIcon();

        public static ComponentUI createUI(JComponent c) {
            return new FlatCheckBoxUI();
        }

        @Override
        protected void installDefaults(AbstractButton b) {
            super.installDefaults(b);
            b.setOpaque(false);
            b.setRolloverEnabled(true);
            b.setFocusPainted(false);
            b.setIconTextGap(8);
            if (!b.isCursorSet()) {
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
            if (b.getForeground() instanceof UIResource) {
                b.setForeground(new ColorUIResource(Theme.TEXT));
            }
        }

        @Override
        public Icon getDefaultIcon() {
            return ICON;
        }
    }
}
