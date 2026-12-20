package com.spellwise.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;

/**
 * A slim, flat scroll bar: no arrow buttons, no track background, and a rounded grey thumb that
 * gets darker when the mouse is over it or while it is dragged. The thumb is hidden when the
 * content fits and there is nothing to scroll.
 * Theme.install() registers it for every scroll bar (also those in dialogs such as the file chooser);
 * the class is public only because Swing creates it by name.
 */
public final class ModernScrollBarUI extends BasicScrollBarUI {

    public static ComponentUI createUI(JComponent c) {
        return new ModernScrollBarUI();
    }

    private static final int THICKNESS = 10;
    private static final int INSET = 2; // the thumb floats 2 px inside the track
    private static final int ARC = 16; // diameter of the rounded corners (radius about 8)
    private static final Color THUMB = Theme.SCROLL_THUMB;
    private static final Color THUMB_HOVER = Theme.SCROLL_THUMB_HOVER;
    private static final Color THUMB_DRAG = Theme.SCROLL_THUMB_DRAG;

    @Override
    protected void installDefaults() {
        super.installDefaults();
        scrollbar.setOpaque(false); // the panel behind shows through, so the track matches it
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return scrollbar.getOrientation() == JScrollBar.VERTICAL
                ? new Dimension(THICKNESS, 48) : new Dimension(48, THICKNESS);
    }

    @Override
    protected Dimension getMinimumThumbSize() {
        return new Dimension(24, 24);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroSizeButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroSizeButton();
    }

    private static JButton zeroSizeButton() {
        JButton button = new JButton();
        Dimension none = new Dimension(0, 0);
        button.setPreferredSize(none);
        button.setMinimumSize(none);
        button.setMaximumSize(none);
        button.setFocusable(false);
        return button;
    }

    /** The track is not painted at all. */
    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        boolean nothingToScroll = scrollbar.getVisibleAmount() >= scrollbar.getMaximum() - scrollbar.getMinimum();
        if (nothingToScroll || !scrollbar.isEnabled() || thumbBounds.isEmpty()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isDragging ? THUMB_DRAG : isThumbRollover() ? THUMB_HOVER : THUMB);
            g2.fillRoundRect(thumbBounds.x + INSET, thumbBounds.y + INSET,
                    thumbBounds.width - 2 * INSET, thumbBounds.height - 2 * INSET, ARC, ARC);
        } finally {
            g2.dispose();
        }
    }
}
