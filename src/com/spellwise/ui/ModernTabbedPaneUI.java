package com.spellwise.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/**
 * Flat tabs: plain text with padding, no borders or 3D shading. The selected tab is bold with an
 * accent-coloured underline, a hovered tab gets darker text and a very light background, and one thin
 * line runs under the whole tab row. The tab row has no background of its own, so it matches the panel.
 */
final class ModernTabbedPaneUI extends BasicTabbedPaneUI {

    private static final Color TEXT = new Color(0x667085);
    private static final Color TEXT_ACTIVE = new Color(0x1C2333); // selected or hovered
    private static final Color HOVER_BACKGROUND = new Color(0xEEF1F7);
    private static final Color ROW_LINE = new Color(0xDDE1EA);
    private static final int UNDERLINE = 3;

    private int hoverTab = -1;

    /** Watches the mouse to know which tab is hovered, and shows a hand cursor over the tabs. */
    private final MouseAdapter hoverWatcher = new MouseAdapter() {
        @Override
        public void mouseMoved(MouseEvent e) {
            setHover(tabForCoordinate(tabPane, e.getX(), e.getY()));
        }

        @Override
        public void mouseExited(MouseEvent e) {
            setHover(-1);
        }
    };

    private void setHover(int tab) {
        if (tab == hoverTab) {
            return;
        }
        hoverTab = tab;
        tabPane.setCursor(tab >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
        tabPane.repaint();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        tabInsets = new Insets(10, 18, 10, 18);
        selectedTabPadInsets = new Insets(0, 0, 0, 0);
        tabAreaInsets = new Insets(0, 0, 0, 0);
        contentBorderInsets = new Insets(0, 0, 0, 0);
        tabPane.setOpaque(false); // the panel behind shows through
    }

    @Override
    protected void installListeners() {
        super.installListeners();
        tabPane.addMouseListener(hoverWatcher);
        tabPane.addMouseMotionListener(hoverWatcher);
    }

    @Override
    protected void uninstallListeners() {
        tabPane.removeMouseListener(hoverWatcher);
        tabPane.removeMouseMotionListener(hoverWatcher);
        super.uninstallListeners();
    }

    /** Tabs are measured with the bold font, so a tab does not change size when it gets selected. */
    @Override
    protected FontMetrics getFontMetrics() {
        return tabPane.getFontMetrics(tabPane.getFont().deriveFont(Font.BOLD));
    }

    /** The text does not move down-right when a tab is selected. */
    @Override
    protected int getTabLabelShiftX(int tabPlacement, int tabIndex, boolean isSelected) {
        return 0;
    }

    @Override
    protected int getTabLabelShiftY(int tabPlacement, int tabIndex, boolean isSelected) {
        return 0;
    }

    /** The thin line under the whole row is drawn first, so the selected tab's underline sits on top of it. */
    @Override
    protected void paintTabArea(Graphics g, int tabPlacement, int selectedIndex) {
        int rowHeight = calculateTabAreaHeight(tabPlacement, runCount, maxTabHeight);
        Insets insets = tabPane.getInsets();
        g.setColor(ROW_LINE);
        g.fillRect(insets.left, insets.top + rowHeight - 1, tabPane.getWidth() - insets.left - insets.right, 1);
        super.paintTabArea(g, tabPlacement, selectedIndex);
    }

    /** The base class paints tab backgrounds only for an opaque pane, and ours is not, so paint it here. */
    @Override
    protected void paintTab(Graphics g, int tabPlacement, Rectangle[] rects, int tabIndex,
                            Rectangle iconRect, Rectangle textRect) {
        Rectangle tab = rects[tabIndex];
        paintTabBackground(g, tabPlacement, tabIndex, tab.x, tab.y, tab.width, tab.height,
                tabIndex == tabPane.getSelectedIndex());
        super.paintTab(g, tabPlacement, rects, tabIndex, iconRect, textRect);
    }

    @Override
    protected void paintTabBackground(Graphics g, int tabPlacement, int tabIndex,
                                      int x, int y, int w, int h, boolean isSelected) {
        if (isSelected) {
            g.setColor(Theme.ACCENT);
            g.fillRect(x, y + h - UNDERLINE, w, UNDERLINE);
        } else if (tabIndex == hoverTab) {
            g.setColor(HOVER_BACKGROUND);
            g.fillRect(x, y, w, h - 1);
        }
    }

    @Override
    protected void paintText(Graphics g, int tabPlacement, Font font, FontMetrics metrics,
                             int tabIndex, String title, Rectangle textRect, boolean isSelected) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Font drawFont = tabPane.getFont().deriveFont(isSelected ? Font.BOLD : Font.PLAIN);
            FontMetrics drawMetrics = g2.getFontMetrics(drawFont);
            g2.setFont(drawFont);
            g2.setColor(isSelected || tabIndex == hoverTab ? TEXT_ACTIVE : TEXT);
            // centred in the space reserved for the (wider) bold text
            int x = textRect.x + (textRect.width - drawMetrics.stringWidth(title)) / 2;
            g2.drawString(title, x, textRect.y + drawMetrics.getAscent());
        } finally {
            g2.dispose();
        }
    }

    @Override
    protected void paintTabBorder(Graphics g, int tabPlacement, int tabIndex,
                                  int x, int y, int w, int h, boolean isSelected) {
        // no tab borders
    }

    @Override
    protected void paintContentBorder(Graphics g, int tabPlacement, int selectedIndex) {
        // no content border
    }

    @Override
    protected void paintFocusIndicator(Graphics g, int tabPlacement, Rectangle[] rects, int tabIndex,
                                       Rectangle iconRect, Rectangle textRect, boolean isSelected) {
        // no focus rectangle
    }
}
