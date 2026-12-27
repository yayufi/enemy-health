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
 * The visible bar. RuneLite moves, saves and resets it like any other overlay. Dynamic keeps it out
 * of the snap corners, where something this wide would push the other overlays aside.
 */
final class BarOverlay extends Overlay
{
    /** Made-up enemies for trying out the settings. The longest name comes first, so it always shows. */
    private static final TargetTracker.Entry[] PREVIEW = {
        new TargetTracker.Entry("Corrupted Scorpion", 38, 38, 100, false),
        new TargetTracker.Entry("Giant spider", 5, 5, 100, false),
        new TargetTracker.Entry("Goblin", 5, 5, 100, false)
    };
    private final Client client;
    private final TargetTracker targets;
    private BarStyle style;
    // The bar is only drawn again when a reading or a setting changes.
    private BufferedImage image;
    private TargetTracker.Entry[] painted;
    private Point[] filled;

    BarOverlay(EnemyHealthPlugin plugin, Client client, TargetTracker targets, BarStyle style)
    {
        super(plugin);
        this.client = client;
        this.targets = targets;
        setPosition(OverlayPosition.DYNAMIC);
        setMovable(true);
        // A snap corner would move the current target whenever the bar changes size.
        setSnappable(false);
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
        getBounds().setSize(scaled());
    }

    /** The bottom-left corner of the current target's name, from the top-left corner of the overlay. */
    Point name()
    {
        Point full = TargetStrip.name(style);
        return new Point((int) Math.round(full.x * style.scale), (int) Math.round(full.y * style.scale));
    }

    private TargetTracker.Entry[] entries()
    {
        TargetTracker.Entry[] now = new TargetTracker.Entry[style.enemies];
        for (int i = 0; i < now.length; i++) now[i] = targets.get(i);
        return now;
    }

    private Dimension scaled()
    {
        Dimension full = TargetStrip.size(style);
        return new Dimension((int) Math.round(full.width * style.scale), (int) Math.round(full.height * style.scale));
    }

    /** Set the default spot before RuneLite reads our bounds. A saved position always wins. */
    void place()
    {
        if (getPreferredLocation() != null) return;
        Dimension size = scaled();
        Point spot = BarPlacement.find(client, size.width, size.height);
        if (spot != null) getBounds().setBounds(spot.x, spot.y, size.width, size.height);
    }

    @Override
    public Dimension render(Graphics2D g)
    {
        TargetTracker.Entry[] now = entries();
        // Real enemies always come first, so the preview can't be mistaken for one in a fight.
        if (style.preview && Arrays.stream(now).allMatch(Objects::isNull)) now = Arrays.copyOf(PREVIEW, now.length);
        Point[] fills = fills(now, style, client.getGameCycle());
        Dimension size = scaled();
        // Entries never change, so the same objects and fills mean the same picture.
        if (image == null || !Arrays.equals(painted, now) || !Arrays.equals(filled, fills))
        {
            image = enlarge(paint(now, fills, style), size);
            painted = now;
            filled = fills;
        }
        g.drawImage(image, 0, 0, null);
        // Keep our size without an enemy, so the bar can still be moved.
        return size;
    }

    static Point[] fills(TargetTracker.Entry[] now, BarStyle style, int cycle)
    {
        Point[] fills = new Point[now.length];
        for (int i = 0; i < now.length; i++) if (now[i] != null) fills[i] = TargetStrip.fill(now[i], style, cycle);
        return fills;
    }

    /** The whole bar at its original size. */
    static BufferedImage paint(TargetTracker.Entry[] now, Point[] fills, BarStyle style)
    {
        Dimension size = TargetStrip.size(style);
        BufferedImage bar = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = bar.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            TargetStrip.paint(g, now, fills, style);
        }
        finally
        {
            g.dispose();
        }
        return bar;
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
