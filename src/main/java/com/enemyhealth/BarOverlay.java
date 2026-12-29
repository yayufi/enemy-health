package com.enemyhealth;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Objects;
import net.runelite.api.Client;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import static net.runelite.api.MenuAction.RUNELITE_OVERLAY_CONFIG;
import static net.runelite.client.ui.overlay.OverlayManager.OPTION_CONFIGURE;

/**
 * The visible bar. It starts in RuneLite's anchor above the right side of the chat, and RuneLite
 * moves, saves and resets it like any other overlay.
 */
final class BarOverlay extends Overlay
{
    /** Made-up enemies for trying out the settings. The longest name comes first, so it always shows. */
    private static final TargetTracker.Entry[] PREVIEW = {
        new TargetTracker.Entry("Corrupted Scorpion", 38, 38, 100),
        new TargetTracker.Entry("Giant spider", 5, 5, 100),
        new TargetTracker.Entry("Goblin", 5, 5, 100)
    };
    /** Right above the chat, with a spot left before it for a boss bar. */
    private static final float PRIORITY = 0.9f;
    /** How long a request to show only the current enemy lasts. The game counts 50 cycles a second. */
    private static final int CURRENT_ONLY = 75;
    private final Client client;
    private final TargetTracker targets;
    private BarStyle style;
    /** The cycle after which the previous enemies show again. */
    private volatile int currentOnlyUntil;
    // The bar is only drawn again when a reading or a setting changes.
    private BufferedImage image;
    private TargetTracker.Entry[] painted;
    private Point[] filled;

    BarOverlay(EnemyHealthPlugin plugin, Client client, TargetTracker targets, BarStyle style)
    {
        super(plugin);
        this.client = client;
        this.targets = targets;
        setPosition(OverlayPosition.ABOVE_CHATBOX_RIGHT);
        setPriority(PRIORITY);
        // RuneLite draws moved overlays here too, so the bar behaves the same before and after a drag.
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        addMenuEntry(RUNELITE_OVERLAY_CONFIG, OPTION_CONFIGURE, "Enemy Health");
        setStyle(style);
    }

    @Override
    public String getName()
    {
        return "enemyHealth";
    }

    void setStyle(BarStyle style)
    {
        this.style = style;
        image = null;
        getBounds().setSize(scaled(TargetStrip.size(style), style.scale));
    }

    /**
     * Leaves out the previous enemies for a moment. The one who asks has to repeat it, so they
     * always come back, and the overlay keeps its size, so nothing moves.
     */
    void showCurrentOnly()
    {
        currentOnlyUntil = client.getGameCycle() + CURRENT_ONLY;
    }

    double scale()
    {
        return style.scale;
    }

    /** The bottom-left corner of the current target's name, from the top-left corner of the overlay. */
    Point name()
    {
        return TargetStrip.name(style);
    }

    private TargetTracker.Entry[] entries()
    {
        TargetTracker.Entry[] now = new TargetTracker.Entry[style.enemies];
        for (int i = 0; i < now.length; i++) now[i] = targets.get(i);
        return now;
    }

    private static Dimension scaled(Dimension full, double scale)
    {
        return new Dimension((int) Math.round(full.width * scale), (int) Math.round(full.height * scale));
    }

    @Override
    public Dimension render(Graphics2D g)
    {
        TargetTracker.Entry[] now = entries();
        // Real enemies always come first, so the preview can't be mistaken for one in a fight.
        if (style.preview && Arrays.stream(now).allMatch(Objects::isNull)) now = Arrays.copyOf(PREVIEW, now.length);
        int cycle = client.getGameCycle();
        if (cycle < currentOnlyUntil) Arrays.fill(now, 1, now.length, null);
        Point[] fills = fills(now, style, cycle);
        // Entries never change, so the same objects and fills mean the same picture.
        if (image == null || !Arrays.equals(painted, now) || !Arrays.equals(filled, fills))
        {
            image = paint(now, fills, style);
            painted = now;
            filled = fills;
        }
        g.drawImage(image, 0, 0, null);
        // Keep our size without an enemy, so the bar can still be moved.
        return scaled(TargetStrip.size(style), style.scale);
    }

    static Point[] fills(TargetTracker.Entry[] now, BarStyle style, int cycle)
    {
        Point[] fills = new Point[now.length];
        for (int i = 0; i < now.length; i++) if (now[i] != null) fills[i] = TargetStrip.fill(now[i], style, cycle);
        return fills;
    }

    /** The whole overlay. Text goes on after the bars are scaled, so it can sit exactly in the middle. */
    static BufferedImage paint(TargetTracker.Entry[] now, Point[] fills, BarStyle style)
    {
        Dimension size = TargetStrip.size(style);
        BufferedImage bars = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = bars.createGraphics();
        TargetStrip.paintBars(g, now, fills, style);
        g.dispose();
        bars = enlarge(bars, scaled(size, style.scale));
        g = bars.createGraphics();
        TargetStrip.paintText(g, now, style);
        g.dispose();
        return bars;
    }

    /** Draws a small picture this many times as big. */
    static void draw(Graphics2D g, BufferedImage picture, long x, long y, double times)
    {
        Dimension size = scaled(new Dimension(picture.getWidth(), picture.getHeight()), times);
        g.drawImage(enlarge(picture, size), (int) x, (int) y, null);
    }

    /**
     * Repeat whole pixels up to the next full size, then shrink that to fit. Full sizes stay exact,
     * and the ones between keep even letters with only slightly soft edges.
     */
    static BufferedImage enlarge(BufferedImage bar, Dimension size)
    {
        if (size.width == bar.getWidth()) return bar;
        int times = (size.width + bar.getWidth() - 1) / bar.getWidth();
        BufferedImage full = resize(bar, bar.getWidth() * times, bar.getHeight() * times,
            RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (full.getWidth() == size.width) return full;
        return resize(full, size.width, size.height, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    private static BufferedImage resize(BufferedImage from, int width, int height, Object method)
    {
        BufferedImage to = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, method);
        g.drawImage(from, 0, 0, width, height, null);
        g.dispose();
        return to;
    }
}
