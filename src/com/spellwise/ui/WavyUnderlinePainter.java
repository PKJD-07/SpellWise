package com.spellwise.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import javax.swing.text.LayeredHighlighter;
import javax.swing.text.Position;
import javax.swing.text.View;

/**
 * Draws a wavy line (red by default, blue for context errors) under a word (like the spell check in a word processor).
 * It is a LayerPainter, so the text area's highlighter calls paintLayer() for every
 * highlight that uses it, and we draw the zigzag just below the letters.
 */
final class WavyUnderlinePainter extends LayeredHighlighter.LayerPainter {

    private static final int STEP = 3;   // pixels between the peaks of the wave
    private static final int HEIGHT = 2; // how high the wave goes

    private final Color color;

    /** A red wave (spelling errors). */
    WavyUnderlinePainter() {
        this(Theme.MISSPELLED_UNDERLINE);
    }

    WavyUnderlinePainter(Color color) {
        this.color = color;
    }

    /** Called by the highlighter while it paints the text (the normal path). */
    @Override
    public Shape paintLayer(Graphics g, int start, int end, Shape bounds, JTextComponent component, View view) {
        Rectangle area;
        if (start == view.getStartOffset() && end == view.getEndOffset()) {
            area = bounds.getBounds(); // the highlight covers the whole view
        } else {
            try {
                Shape part = view.modelToView(start, Position.Bias.Forward, end, Position.Bias.Backward, bounds);
                area = part.getBounds();
            } catch (BadLocationException e) {
                return null; // the text changed under us; nothing to draw
            }
        }
        drawWave(g, area);
        return area; // the part of the screen we painted (the highlighter uses it to repaint)
    }

    /** Fallback used when the highlighter has no view to ask. */
    @Override
    public void paint(Graphics g, int start, int end, Shape bounds, JTextComponent component) {
        try {
            Rectangle2D from = component.modelToView2D(start);
            Rectangle2D to = component.modelToView2D(end);
            Rectangle area = new Rectangle((int) from.getX(), (int) from.getY(),
                    (int) (to.getX() - from.getX()), (int) from.getHeight());
            drawWave(g, area);
        } catch (BadLocationException e) {
            // the text changed under us; nothing to draw
        }
    }

    /** Draws the zigzag along the bottom edge of the area. */
    private void drawWave(Graphics g, Rectangle area) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            int baseY = area.y + area.height - HEIGHT - 1;
            int right = area.x + area.width;
            int points = Math.max(area.width, 0) / STEP + 2; // a negative width (word wrapped onto two lines) draws a short line
            int[] xs = new int[points];
            int[] ys = new int[points];
            for (int i = 0; i < points; i++) {
                xs[i] = Math.min(area.x + i * STEP, right); // never draw past the end of the word
                ys[i] = baseY + (i % 2 == 0 ? 0 : HEIGHT); // up, down, up, down...
            }
            g2.drawPolyline(xs, ys, points);
        } finally {
            g2.dispose();
        }
    }
}
