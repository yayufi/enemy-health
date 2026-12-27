package com.enemyhealth;

import com.google.inject.Guice;
import com.google.inject.Injector;
import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.InteractingChanged;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InterfaceID.ToplevelOsrsStretch;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.FontType;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.NPCManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.ui.ClientUI;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayRenderer;
import net.runelite.client.ui.overlay.tooltip.TooltipOverlay;
import net.runelite.client.ui.overlay.worldmap.WorldMapOverlay;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Runs the whole plugin inside RuneLite's own overlay manager, renderer and input managers. */
public class PluginTest
{
    private static final int W = 1200, H = 800;
    private final Client client = mock(Client.class);
    private final ClientThread clientThread = mock(ClientThread.class);
    private final ConfigManager configs = mock(ConfigManager.class);
    private final RuneLiteConfig runeLite = mock(RuneLiteConfig.class);
    private final EnemyHealthConfig config = mock(EnemyHealthConfig.class);
    private final Map<String, Object> saved = new HashMap<>();
    private final Canvas canvas = new Canvas();
    private final Player player = mock(Player.class);
    private Injector rl;
    private EnemyHealthPlugin plugin;
    private BarOverlay overlay;

    @Before public void setup() throws Exception
    {
        doAnswer(i -> {((Runnable) i.getArgument(0)).run(); return null;})
            .when(clientThread).invokeLater(any(Runnable.class));
        when(runeLite.dragHotkey()).thenReturn(Keybind.ALT);
        when(runeLite.dynamicOverlayFont()).thenReturn(FontType.SMALL);
        when(runeLite.tooltipFont()).thenReturn(FontType.SMALL);
        when(runeLite.interfaceFont()).thenReturn(FontType.REGULAR);
        when(config.enemiesShown()).thenReturn(3);
        when(config.previousEnemies()).thenReturn(PreviousEnemies.LEFT);
        when(config.showCurrentHealth()).thenReturn(true);
        when(config.showMaxHealth()).thenReturn(true);
        when(config.showRecentDamage()).thenReturn(true);
        when(config.barWidth()).thenReturn(155);
        when(config.thinBars()).thenReturn(true);
        when(config.scale()).thenReturn(100);
        when(config.fadeTimer()).thenReturn(TargetTracker.DEFAULT_SECONDS);

        // Config values survive a client restart.
        doAnswer(i -> saved.put(i.getArgument(0) + "." + i.getArgument(1), i.getArgument(2)))
            .when(configs).setConfiguration(anyString(), anyString(), any(Object.class));
        doAnswer(i -> saved.put(i.getArgument(0) + "." + i.getArgument(1), i.getArgument(2)))
            .when(configs).setConfiguration(anyString(), anyString(), anyString());
        doAnswer(i -> saved.remove(i.getArgument(0) + "." + i.getArgument(1)))
            .when(configs).unsetConfiguration(anyString(), anyString());
        when(configs.getConfiguration(anyString(), anyString(), any(java.lang.reflect.Type.class))).thenAnswer(
            i -> saved.get(i.getArgument(0) + "." + i.getArgument(1)));
        when(configs.getConfiguration(anyString(), anyString())).thenAnswer(
            i -> saved.get(i.getArgument(0) + "." + i.getArgument(1)));

        when(client.getLocalPlayer()).thenReturn(player);
        when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
        when(client.isResized()).thenReturn(true);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
        when(client.getCanvasWidth()).thenReturn(W);
        when(client.getCanvasHeight()).thenReturn(H);
        when(client.getRealDimensions()).thenReturn(new Dimension(W, H));
        widget(ToplevelOsrsStretch.GAMEFRAME, new Rectangle(200, 150, 800, 550));
        widget(ToplevelOsrsStretch.MAP_CONTAINER, new Rectangle(789, 150, 211, 173));
        launch();
    }

    private void widget(int id, Rectangle bounds)
    {
        Widget widget = mock(Widget.class);
        when(widget.getBounds()).thenReturn(bounds);
        when(client.getWidget(id)).thenReturn(widget);
    }

    private void launch() throws Exception
    {
        rl = Guice.createInjector(binder -> {
            binder.bind(Client.class).toInstance(client);
            binder.bind(ClientThread.class).toInstance(clientThread);
            binder.bind(ConfigManager.class).toInstance(configs);
            binder.bind(RuneLiteConfig.class).toInstance(runeLite);
            binder.bind(EnemyHealthConfig.class).toInstance(config);
            binder.bind(EventBus.class).toInstance(new EventBus());
            binder.bind(ClientUI.class).toInstance(mock(ClientUI.class));
            binder.bind(ChatMessageManager.class).toInstance(mock(ChatMessageManager.class));
            binder.bind(NPCManager.class).toInstance(mock(NPCManager.class));
            binder.bind(TooltipOverlay.class).toInstance(mock(TooltipOverlay.class));
            binder.bind(WorldMapOverlay.class).toInstance(mock(WorldMapOverlay.class));
            binder.bind(EnemyHealthPlugin.class).asEagerSingleton();
        });
        rl.getInstance(OverlayRenderer.class);
        plugin = rl.getInstance(EnemyHealthPlugin.class);
        plugin.startUp();
        rl.getInstance(EventBus.class).register(plugin);
        findOverlay();
    }

    private void findOverlay()
    {
        rl.getInstance(OverlayManager.class).anyMatch(o -> {
            if (o instanceof BarOverlay) overlay = (BarOverlay) o;
            return false;
        });
    }

    private void fight(int index, int hp)
    {
        NPC npc = mock(NPC.class);
        when(npc.getIndex()).thenReturn(index);
        when(npc.getName()).thenReturn("Cow");
        when(npc.getHealthScale()).thenReturn(30);
        when(npc.getHealthRatio()).thenReturn(hp);
        when(player.getInteracting()).thenReturn(npc);
        post(new GameTick());
    }

    private void post(Object event)
    {
        rl.getInstance(EventBus.class).post(event);
    }

    /** The passes of one RuneLite frame, in order. */
    private BufferedImage frame()
    {
        BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        OverlayRenderer renderer = rl.getInstance(OverlayRenderer.class);
        post(new BeforeRender());
        renderer.renderOverlayLayer(g, OverlayLayer.UNDER_WIDGETS);
        renderer.renderAfterInterface(g, client.getTopLevelInterfaceId(), Collections.emptyList());
        renderer.renderOverlayLayer(g, OverlayLayer.ALWAYS_ON_TOP);
        post(new PostMenuSort());
        g.dispose();
        return image;
    }

    private void alt(boolean down)
    {
        KeyEvent e = new KeyEvent(canvas, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, 1,
            down ? InputEvent.ALT_DOWN_MASK : 0, KeyEvent.VK_ALT, KeyEvent.CHAR_UNDEFINED)
        {
            // Only events from a real keyboard fill this in.
            @Override public int getExtendedKeyCode() { return getKeyCode(); }
        };
        KeyManager keys = rl.getInstance(KeyManager.class);
        if (down) keys.processKeyPressed(e);
        else keys.processKeyReleased(e);
    }

    private MouseEvent mouse(int id, int x, int y, int button, boolean alt)
    {
        return new MouseEvent(canvas, id, 1, alt ? InputEvent.ALT_DOWN_MASK : 0, x, y, 1, false, button);
    }

    private void drag(int x, int y, int toX, int toY)
    {
        MouseManager mice = rl.getInstance(MouseManager.class);
        alt(true);
        mice.processMouseMoved(mouse(MouseEvent.MOUSE_MOVED, x, y, 0, true));
        frame();
        mice.processMousePressed(mouse(MouseEvent.MOUSE_PRESSED, x, y, MouseEvent.BUTTON1, true));
        mice.processMouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, toX, toY, MouseEvent.BUTTON1, true));
        frame();
        mice.processMouseReleased(mouse(MouseEvent.MOUSE_RELEASED, toX, toY, MouseEvent.BUTTON1, true));
        alt(false);
        frame();
    }

    private static Rectangle painted(BufferedImage image)
    {
        Rectangle all = null;
        for (int y = 0; y < image.getHeight(); y++)
        {
            for (int x = 0; x < image.getWidth(); x++)
            {
                if (image.getRGB(x, y) >>> 24 == 0) continue;
                Rectangle pixel = new Rectangle(x, y, 1, 1);
                all = all == null ? pixel : all.union(pixel);
            }
        }
        return all;
    }

    @Test public void paintsOverTheMinimapInTheFirstFrameAndFillsUpToTheLeft()
    {
        assertNull(painted(frame()));
        fight(1, 20);
        Rectangle shown = painted(frame());
        assertEquals(new Rectangle(484, 114, 516, 36), overlay.getBounds());
        Rectangle right = new Rectangle(1000 - 172, 114, 172, 36);
        assertTrue(right.contains(shown));
        fight(2, 10);
        shown = painted(frame());
        assertTrue(shown.x < right.x);
        fight(3, 30);
        assertTrue(painted(frame()).x < shown.x);
        assertTrue(overlay.getBounds().contains(painted(frame())));
    }

    @Test public void movingItLastsAndRightClickBringsItBack() throws Exception
    {
        when(config.enemiesShown()).thenReturn(1);
        changed();
        frame();
        // It can be moved without an enemy, and only takes the space of one.
        Rectangle home = new Rectangle(1000 - 172, 114, 172, 36);
        assertEquals(home, overlay.getBounds());
        drag(900, 120, 300, 620);
        Rectangle moved = new Rectangle(home.x - 600, 614, 172, 36);
        assertEquals(moved, overlay.getBounds());

        launch();
        fight(1, 20);
        assertTrue(moved.contains(painted(frame())));
        assertEquals(moved, overlay.getBounds());

        alt(true);
        MouseManager mice = rl.getInstance(MouseManager.class);
        mice.processMouseMoved(mouse(MouseEvent.MOUSE_MOVED, 300, 620, 0, true));
        frame();
        mice.processMousePressed(mouse(MouseEvent.MOUSE_PRESSED, 300, 620, MouseEvent.BUTTON3, true));
        alt(false);
        frame();
        assertTrue(home.contains(painted(frame())));
    }

    @Test public void theNumberOfEnemiesChangesRightAway()
    {
        assertEquals(1, new EnemyHealthConfig() {}.enemiesShown());
        fight(1, 20);
        fight(2, 20);
        fight(3, 20);
        for (int shown = 1; shown <= 3; shown++)
        {
            when(config.enemiesShown()).thenReturn(shown);
            changed();
            Rectangle drawn = painted(frame());
            assertEquals(new Rectangle(1000 - 172 * shown, 114, 172 * shown, 36), overlay.getBounds());
            assertTrue(overlay.getBounds().contains(drawn));
            assertTrue(drawn.width > 172 * (shown - 1));
        }
        for (int[] edited : new int[][]{{0, 172}, {-5, 172}, {99, 516}})
        {
            when(config.enemiesShown()).thenReturn(edited[0]);
            changed();
            frame();
            assertEquals(edited[1], overlay.getBounds().width);
        }
    }

    @Test public void widthAndLayoutChangeRightAwayAndStillMove()
    {
        assertEquals(220, new EnemyHealthConfig() {}.barWidth());
        assertEquals(PreviousEnemies.LEFT, new EnemyHealthConfig() {}.previousEnemies());
        fight(1, 20);
        for (int[] width : new int[][]{{200, 217}, {120, 137}, {1, 137}, {9_999, 417}})
        {
            when(config.barWidth()).thenReturn(width[0]);
            changed();
            Rectangle drawn = painted(frame());
            int w = 3 * width[1];
            assertEquals(new Rectangle(Math.max(0, 1000 - w), 114, w, 36), overlay.getBounds());
            assertTrue(overlay.getBounds().contains(drawn));
        }
        when(config.barWidth()).thenReturn(155);
        for (PreviousEnemies layout : new PreviousEnemies[]{PreviousEnemies.ABOVE, PreviousEnemies.BELOW})
        {
            when(config.previousEnemies()).thenReturn(layout);
            changed();
            Rectangle current = new Rectangle(828, layout == PreviousEnemies.ABOVE ? 114 : 42, 172, 36);
            assertTrue(current.contains(painted(frame())));
            assertEquals(new Rectangle(828, 42, 172, 108), overlay.getBounds());
        }
        drag(900, 60, 400, 360);
        assertEquals(new Rectangle(328, 342, 172, 108), overlay.getBounds());
    }

    @Test public void biggerSizesKeepTheirSpotAndStillMove()
    {
        fight(1, 20);
        for (int percent : new int[]{100, 125, 150, 200})
        {
            when(config.scale()).thenReturn(percent);
            changed();
            // Ends level with the minimap and touches the game, unless the window is too narrow.
            int w = 516 * percent / 100, h = 36 * percent / 100, x = Math.max(0, 1000 - w);
            assertTrue(new Rectangle(x + 2 * w / 3 - 1, 150 - h, w / 3 + 1, h).contains(painted(frame())));
            assertEquals(new Rectangle(x, 150 - h, w, h), overlay.getBounds());
        }
        drag(900, 100, 800, 500);
        assertEquals(new Rectangle(0, 478, 1032, 72), overlay.getBounds());
        // Numbers outside the range can only come from an edited settings file.
        when(config.scale()).thenReturn(5_000);
        changed();
        frame();
        assertEquals(1548, overlay.getBounds().width);
    }

    @Test public void aNewTimerAppliesRightAwayAndLoadingKeepsTheTargets()
    {
        fight(1, 20);
        when(player.getInteracting()).thenReturn(null);
        when(config.fadeTimer()).thenReturn(60);
        changed();
        GameStateChanged loading = new GameStateChanged();
        loading.setGameState(GameState.LOADING);
        post(loading);
        for (int i = 0; i < 90; i++) post(new GameTick());
        assertNotNull(painted(frame()));
        when(config.fadeTimer()).thenReturn(8);
        changed();
        assertNull(painted(frame()));

        fight(2, 20);
        assertNotNull(painted(frame()));
        GameStateChanged hop = new GameStateChanged();
        hop.setGameState(GameState.HOPPING);
        post(hop);
        assertNull(painted(frame()));
    }

    /** The bottom-left corner of the current enemy's name. */
    private Point redName()
    {
        return name(0xffff0000);
    }

    private Point name(int color)
    {
        BufferedImage image = frame();
        int left = W, bottom = -1;
        for (int y = 0; y < H; y++)
        {
            for (int x = 0; x < W; x++)
            {
                if (image.getRGB(x, y) != color) continue;
                left = Math.min(left, x);
                bottom = y;
            }
        }
        assertTrue("no name on screen", bottom >= 0);
        return new Point(left, bottom);
    }

    @Test public void theCurrentNameStaysWhereThePlayerPutIt() throws Exception
    {
        fight(1, 20);
        fight(2, 20);
        fight(3, 20);
        // Leaves room for three wide bars on both sides.
        drag(900, 120, 541, 420);
        Point name = redName();
        for (int shown = 1; shown <= 3; shown++)
        {
            for (PreviousEnemies layout : PreviousEnemies.values())
            {
                for (int width : new int[]{120, 155, 200})
                {
                    when(config.enemiesShown()).thenReturn(shown);
                    when(config.previousEnemies()).thenReturn(layout);
                    when(config.barWidth()).thenReturn(width);
                    changed();
                    assertEquals(shown + " " + layout + " " + width, name, redName());
                }
            }
        }
        when(config.enemiesShown()).thenReturn(1);
        changed();
        when(config.scale()).thenReturn(200);
        changed();
        assertEquals(name, redName());
        when(config.scale()).thenReturn(100);
        changed();
        assertEquals(name, redName());

        // A thick bar's name is white, so follow the pinned spot itself, and then the red name again.
        when(config.enemiesShown()).thenReturn(3);
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            when(config.previousEnemies()).thenReturn(layout);
            changed();
            assertEquals(name, redName());
            Point pinned = overlay.name();
            pinned.translate(overlay.getBounds().x, overlay.getBounds().y);
            when(config.thinBars()).thenReturn(false);
            changed();
            assertTrue(overlay.getBounds().contains(painted(frame())));
            Point now = overlay.name();
            now.translate(overlay.getBounds().x, overlay.getBounds().y);
            assertEquals(pinned, now);
            when(config.thinBars()).thenReturn(true);
        }
        changed();
        assertEquals(name, redName());

        // Settings changed while the plugin is off, and then a restart.
        plugin.shutDown();
        when(config.enemiesShown()).thenReturn(3);
        when(config.previousEnemies()).thenReturn(PreviousEnemies.ABOVE);
        launch();
        fight(1, 20);
        assertEquals(name, redName());
        launch();
        fight(1, 20);
        assertEquals(name, redName());
    }

    /** Version 1.0.0 only had thin bars, so the update makes every moved bar thick. */
    @Test public void updatingToThickBarsKeepsAMovedBarInPlace() throws Exception
    {
        for (int percent : new int[]{100, 150, 200})
        {
            for (PreviousEnemies layout : PreviousEnemies.values())
            {
                saved.clear();
                when(config.scale()).thenReturn(percent);
                when(config.previousEnemies()).thenReturn(layout);
                when(config.thinBars()).thenReturn(true);
                plugin.shutDown();
                launch();
                fight(1, 20);
                frame();
                Rectangle at = new Rectangle(overlay.getBounds());
                drag(at.x + 160, at.y + 20, 240, 320);
                assertNotEquals(at, overlay.getBounds());
                BufferedImage before = frame();
                Rectangle bounds = overlay.getBounds();
                Point thin = overlay.name();
                thin.translate(bounds.x, bounds.y);
                Point seen = percent == 150 ? null : name(0xffff0000);

                plugin.shutDown();
                when(config.thinBars()).thenReturn(false);
                launch();
                fight(1, 20);
                Point thick = overlay.name();
                BufferedImage after = frame();
                thick.translate(overlay.getBounds().x, overlay.getBounds().y);
                assertEquals(percent + " " + layout, thin, thick);
                assertFalse(same(before, after));
                // Halfway sizes soften the letters, so only full ones have their exact color.
                if (seen != null) assertEquals(seen, name(0xfffffef7));
            }
        }
    }

    @Test public void everyProfileKeepsItsOwnPlace()
    {
        rl.getInstance(EventBus.class).register(rl.getInstance(OverlayManager.class));
        fight(1, 20);
        drag(900, 120, 700, 420);
        Point first = redName();
        Map<String, Object> firstProfile = new HashMap<>(saved);

        saved.clear();
        when(config.enemiesShown()).thenReturn(1);
        post(new ProfileChanged());
        Point second = redName();
        assertEquals(new Rectangle(828, 114, 172, 36), overlay.getBounds());
        drag(900, 120, 500, 620);
        second.translate(-400, 500);
        assertEquals(second, redName());
        Map<String, Object> secondProfile = new HashMap<>(saved);

        saved.clear();
        saved.putAll(firstProfile);
        when(config.enemiesShown()).thenReturn(3);
        post(new ProfileChanged());
        assertEquals(first, redName());

        saved.clear();
        saved.putAll(secondProfile);
        when(config.enemiesShown()).thenReturn(1);
        post(new ProfileChanged());
        assertEquals(second, redName());
    }

    private void changed()
    {
        ConfigChanged event = new ConfigChanged();
        event.setGroup(EnemyHealthConfig.GROUP);
        event.setKey("any");
        post(event);
    }

    @Test public void turningItOffLeavesNothingBehind()
    {
        fight(1, 20);
        assertNotNull(painted(frame()));
        plugin.shutDown();
        assertNull(painted(frame()));
        assertFalse(rl.getInstance(OverlayManager.class).anyMatch(o -> o == overlay));
    }

    @Test public void thePreviewShowsUntilARealEnemyDoes()
    {
        assertFalse(new EnemyHealthConfig() {}.showPreview());
        assertNull(painted(frame()));
        for (int shown = 1; shown <= 3; shown++)
        {
            when(config.enemiesShown()).thenReturn(shown);
            when(config.showPreview()).thenReturn(true);
            changed();
            // Full bars for exactly as many enemies as the player wants to see.
            Rectangle preview = painted(frame());
            assertEquals(shown * 172, overlay.getBounds().width);
            assertTrue(preview.width > (shown - 1) * 172 + 150 && preview.width <= shown * 172);
            assertEquals(0, yellow(frame()));
            int name = redName().x;

            BufferedImage before = frame();
            fight(shown, 20);
            BufferedImage real = frame();
            assertEquals(name, redName().x);
            when(config.showPreview()).thenReturn(false);
            changed();
            assertTrue(same(real, frame()));
            assertFalse(same(real, before));

            // It comes back once the real one is gone.
            when(config.showPreview()).thenReturn(true);
            changed();
            when(player.getInteracting()).thenReturn(null);
            for (int i = 0; i < 20; i++) post(new GameTick());
            assertTrue(same(before, frame()));
            when(config.showPreview()).thenReturn(false);
            changed();
            assertNull(painted(frame()));
        }
    }

    private static boolean same(BufferedImage a, BufferedImage b)
    {
        for (int y = 0; y < H; y++)
        {
            for (int x = 0; x < W; x++) if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        }
        return true;
    }

    private static int yellow(BufferedImage image)
    {
        int count = 0;
        for (int x = 0; x < W; x++) if (image.getRGB(x, 114 + 25) == 0xffc79a1c) count++;
        return count;
    }

    @Test public void theFirstHitTurnsYellowAndRunsOutBetweenTicks()
    {
        NPCManager npcs = rl.getInstance(NPCManager.class);
        when(npcs.getHealth(anyInt())).thenReturn(100);
        NPC cow = mock(NPC.class);
        when(cow.getName()).thenReturn("Cow");
        when(player.getInteracting()).thenReturn(cow);
        post(new InteractingChanged(player, cow));
        Hitsplat mine = mock(Hitsplat.class), heal = mock(Hitsplat.class);
        when(mine.isMine()).thenReturn(true);
        when(mine.getAmount()).thenReturn(20);
        when(heal.getAmount()).thenReturn(20);
        for (Hitsplat hit : new Hitsplat[]{mine, heal})
        {
            HitsplatApplied event = new HitsplatApplied();
            event.setActor(cow);
            event.setHitsplat(hit);
            post(event);
        }
        when(cow.getHealthScale()).thenReturn(101);
        when(cow.getHealthRatio()).thenReturn(61);
        when(client.getGameCycle()).thenReturn(5000);
        post(new GameTick());
        // 60 left of 80, on a bar of 155 pixels.
        assertEquals(31, yellow(frame()));
        when(client.getGameCycle()).thenReturn(5070);
        int left = yellow(frame());
        assertTrue(left > 10 && left < 20);
        when(client.getGameCycle()).thenReturn(5080);
        assertEquals(0, yellow(frame()));
        when(client.getGameCycle()).thenReturn(5000);
        assertEquals(31, yellow(frame()));
        when(config.showRecentDamage()).thenReturn(false);
        changed();
        assertEquals(0, yellow(frame()));
    }

    @Test public void onlyMyOwnHitsBringInMoreEnemies()
    {
        fight(1, 20);
        Rectangle alone = painted(frame());
        for (boolean mine : new boolean[]{false, true})
        {
            NPC other = mock(NPC.class);
            when(other.getIndex()).thenReturn(2);
            when(other.getName()).thenReturn("Cow");
            when(other.getHealthScale()).thenReturn(30);
            when(other.getHealthRatio()).thenReturn(12);
            Hitsplat hit = mock(Hitsplat.class);
            when(hit.isMine()).thenReturn(mine);
            when(hit.isOthers()).thenReturn(!mine);
            when(hit.getAmount()).thenReturn(3);
            HitsplatApplied event = new HitsplatApplied();
            event.setActor(other);
            event.setHitsplat(hit);
            post(event);
            post(new GameTick());
            assertEquals(mine, painted(frame()).x < alone.x);
        }
    }
}
