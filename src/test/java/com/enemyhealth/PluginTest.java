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
import net.runelite.api.gameval.InterfaceID.Toplevel;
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
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.NPCManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.ui.ClientUI;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPosition;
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
        when(config.healthDisplay()).thenReturn(HealthDisplay.HITPOINTS);
        when(config.showRecentDamage()).thenReturn(true);
        when(config.barWidth()).thenReturn(155);
        when(config.barStyle()).thenReturn(BarLook.THIN);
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
        widget(ToplevelOsrsStretch.HUD_CONTAINER_FRONT, new Rectangle(200, 150, 800, 550));
        widget(ToplevelOsrsStretch.CHAT_CONTAINER, new Rectangle(200, 535, 519, 165));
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

    /** RuneLite's anchor above the right side of the chat. It moves a bar that is too wide onto the screen. */
    private static Rectangle home(int width, int height)
    {
        return new Rectangle(width <= 704 ? 714 - width : Math.max(0, Math.min(10, W - width)), 530 - height, width, height);
    }

    @Test public void everyLookStartsRightAboveTheChat()
    {
        when(config.barWidth()).thenReturn(BarStyle.STANDARD_WIDTH);
        fight(1, 20);
        for (int shown = 1; shown <= 3; shown++)
        {
            for (BarLook look : BarLook.values())
            {
                when(config.enemiesShown()).thenReturn(shown);
                when(config.barStyle()).thenReturn(look);
                changed();
                int height = look == BarLook.NATIVE ? 50 : look == BarLook.THICK ? 32 : 36;
                assertTrue(home(197 * shown, height).contains(painted(frame())));
                assertEquals(home(197 * shown, height), overlay.getBounds());
            }
        }
    }

    @Test public void startsAboveTheChatInTheFirstFrameAndFillsUpToTheLeft()
    {
        assertEquals(PreviousEnemies.LEFT, new EnemyHealthConfig() {}.previousEnemies());
        assertNull(painted(frame()));
        fight(1, 20);
        Rectangle first = painted(frame());
        assertEquals(home(516, 36), overlay.getBounds());
        assertTrue(home(172, 36).contains(first));
        fight(2, 10);
        Rectangle two = painted(frame());
        // The current enemy stays at the right edge.
        assertTrue(two.x < first.x && two.getMaxX() == first.getMaxX());
        fight(3, 30);
        Rectangle three = painted(frame());
        assertTrue(three.x < two.x && three.getMaxX() == first.getMaxX());
        assertTrue(overlay.getBounds().contains(three));
    }

    @Test public void movingItLastsAndRightClickBringsItBack() throws Exception
    {
        when(config.enemiesShown()).thenReturn(1);
        changed();
        frame();
        // It can be moved without an enemy, and only takes the space of one.
        Rectangle home = home(172, 36);
        assertEquals(home, overlay.getBounds());
        drag(600, 510, 300, 620);
        Rectangle moved = new Rectangle(home.x - 300, home.y + 110, 172, 36);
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

        // Dropping it on its green anchor does the same.
        drag(600, 510, 300, 620);
        assertEquals(moved, overlay.getBounds());
        drag(300, 620, 700, 500);
        assertEquals(home, overlay.getBounds());
        launch();
        frame();
        assertEquals(home, overlay.getBounds());
    }

    /** An overlay of 100 by 20 pixels, as another plugin would add it to the same anchor. */
    private static Overlay other(OverlayLayer layer)
    {
        Overlay other = new Overlay()
        {
            @Override public Dimension render(Graphics2D g) { return new Dimension(100, 20); }
        };
        other.setPosition(OverlayPosition.ABOVE_CHATBOX_RIGHT);
        other.setLayer(layer);
        return other;
    }

    @Test public void sharesTheAnchorWithOtherOverlays()
    {
        when(config.enemiesShown()).thenReturn(1);
        changed();
        // RuneLite places everything under the game's interfaces first. After that, the priority decides.
        Overlay under = other(OverlayLayer.UNDER_WIDGETS), above = other(OverlayLayer.ABOVE_WIDGETS);
        Overlay boss = other(OverlayLayer.ABOVE_WIDGETS);
        boss.setPriority(Overlay.PRIORITY_HIGHEST);
        for (Overlay one : new Overlay[]{above, under, boss}) rl.getInstance(OverlayManager.class).add(one);
        frame();
        frame();
        assertEquals(new Rectangle(614, 510, 100, 20), under.getBounds());
        assertEquals(new Rectangle(614, 488, 100, 20), boss.getBounds());
        assertEquals(new Rectangle(542, 450, 172, 36), overlay.getBounds());
        assertEquals(new Rectangle(614, 428, 100, 20), above.getBounds());
    }

    @Test public void fixedModeUsesTheCornerAboveTheChatToo()
    {
        when(client.isResized()).thenReturn(false);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
        widget(Toplevel.OVERLAY_HUD, new Rectangle(4, 4, 512, 334));
        widget(Toplevel.CHAT_CONTAINER, new Rectangle(0, 338, 519, 165));
        when(config.enemiesShown()).thenReturn(1);
        changed();
        fight(1, 20);
        Rectangle home = new Rectangle(511 - 172, 333 - 36, 172, 36);
        assertTrue(home.contains(painted(frame())));
        assertEquals(home, overlay.getBounds());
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
            assertEquals(home(172 * shown, 36), overlay.getBounds());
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

    @Test public void anotherPluginCanUseTheRoomOfThePreviousEnemiesForAMoment()
    {
        for (int i = 1; i <= 3; i++) fight(i, 20);
        int cycle = 1000;
        for (boolean preview : new boolean[]{false, true})
        {
            if (preview)
            {
                when(player.getInteracting()).thenReturn(null);
                for (int i = 0; i < 20; i++) post(new GameTick());
                when(config.showPreview()).thenReturn(true);
            }
            for (PreviousEnemies layout : PreviousEnemies.values())
            {
                for (BarLook look : BarLook.values())
                {
                    when(config.previousEnemies()).thenReturn(layout);
                    when(config.barStyle()).thenReturn(look);
                    when(client.getGameCycle()).thenReturn(cycle += 1000);
                    changed();
                    BufferedImage all = frame();
                    Rectangle bounds = new Rectangle(overlay.getBounds());
                    Point name = overlay.name();
                    // Messages for other plugins, or with another name, do nothing.
                    post(new PluginMessage("bosshealth", "currentOnly"));
                    post(new PluginMessage("enemyhealth", "somethingElse"));
                    assertTrue(same(all, frame()));

                    post(new PluginMessage("enemyhealth", "currentOnly"));
                    for (int later : new int[]{0, 50, 74})
                    {
                        when(client.getGameCycle()).thenReturn(cycle + later);
                        BufferedImage one = frame();
                        assertEquals(bounds, overlay.getBounds());
                        assertEquals(name, overlay.name());
                        Rectangle drawn = painted(one);
                        assertTrue(drawn.width <= 172 && drawn.height <= (look == BarLook.NATIVE ? 50 : 36));
                        assertTrue(drawn.contains(bounds.x + name.x, bounds.y + name.y));
                        // A single enemy needs no red name, red line or sword.
                        for (int mark : new int[]{0xffff0000, 0xffdd941d}) assertEquals(-1, lowest(one, mark).y);
                    }
                    // Asking again keeps it going, and it ends by itself.
                    post(new PluginMessage("enemyhealth", "currentOnly"));
                    when(client.getGameCycle()).thenReturn(cycle + 74 + 74);
                    assertFalse(same(all, frame()));
                    when(client.getGameCycle()).thenReturn(cycle + 74 + 75);
                    assertTrue(same(all, frame()));
                }
            }
        }
    }

    /** Only a thin bar has this green. */
    private static boolean thin(BufferedImage image)
    {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (image.getRGB(x, y) == 0xff259334) return true;
        return false;
    }

    @Test public void widthAndLayoutChangeRightAwayAndStillMove()
    {
        assertEquals(180, new EnemyHealthConfig() {}.barWidth());
        fight(1, 20);
        for (int[] width : new int[][]{{200, 217}, {120, 137}, {1, 137}, {9_999, 417}})
        {
            when(config.barWidth()).thenReturn(width[0]);
            changed();
            Rectangle drawn = painted(frame());
            int w = 3 * width[1];
            assertEquals(home(w, 36), overlay.getBounds());
            assertTrue(overlay.getBounds().contains(drawn));
        }
        when(config.barWidth()).thenReturn(155);
        for (PreviousEnemies layout : new PreviousEnemies[]{PreviousEnemies.ABOVE, PreviousEnemies.BELOW})
        {
            when(config.previousEnemies()).thenReturn(layout);
            changed();
            Rectangle current = new Rectangle(542, layout == PreviousEnemies.ABOVE ? 494 : 422, 172, 36);
            assertTrue(current.contains(painted(frame())));
            assertEquals(home(172, 108), overlay.getBounds());
        }
        drag(600, 440, 400, 360);
        assertEquals(new Rectangle(342, 342, 172, 108), overlay.getBounds());
    }

    @Test public void biggerSizesKeepTheirSpotAndStillMove()
    {
        fight(1, 20);
        for (int percent : new int[]{100, 125, 150, 200})
        {
            when(config.scale()).thenReturn(percent);
            changed();
            int w = 516 * percent / 100, h = 36 * percent / 100;
            Rectangle home = home(w, h);
            assertTrue(new Rectangle(home.x + 2 * w / 3 - 1, home.y, w / 3 + 1, h).contains(painted(frame())));
            assertEquals(home, overlay.getBounds());
        }
        drag(900, 500, 800, 300);
        assertEquals(new Rectangle(0, 258, 1032, 72), overlay.getBounds());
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
    private Point currentName()
    {
        // A single enemy's name is white.
        Point red = lowest(0xffff0000), name = red.y < 0 ? lowest(0xfffffef7) : red;
        assertTrue("no name on screen", name.y >= 0);
        return name;
    }

    private Point lowest(int color)
    {
        return lowest(frame(), color);
    }

    private static Point lowest(BufferedImage image, int color)
    {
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
        return new Point(left, bottom);
    }

    @Test public void theCurrentNameStaysWhereThePlayerPutIt() throws Exception
    {
        fight(1, 20);
        fight(2, 20);
        fight(3, 20);
        // Leaves room for three wide bars on both sides.
        drag(614, 500, 541, 420);
        Point name = currentName();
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
                    assertEquals(shown + " " + layout + " " + width, name, currentName());
                }
            }
        }
        when(config.enemiesShown()).thenReturn(1);
        changed();
        when(config.scale()).thenReturn(200);
        changed();
        assertEquals(name, currentName());
        when(config.scale()).thenReturn(100);
        changed();
        assertEquals(name, currentName());

        // A thick bar's name is white, so follow the pinned spot itself, and then the thin bar's name again.
        when(config.enemiesShown()).thenReturn(3);
        for (PreviousEnemies layout : PreviousEnemies.values())
        {
            when(config.previousEnemies()).thenReturn(layout);
            changed();
            assertEquals(name, currentName());
            Point pinned = overlay.name();
            pinned.translate(overlay.getBounds().x, overlay.getBounds().y);
            when(config.barStyle()).thenReturn(BarLook.THICK);
            changed();
            assertTrue(overlay.getBounds().contains(painted(frame())));
            Point now = overlay.name();
            now.translate(overlay.getBounds().x, overlay.getBounds().y);
            assertEquals(pinned, now);
            when(config.barStyle()).thenReturn(BarLook.NATIVE);
            changed();
            assertTrue(overlay.getBounds().contains(painted(frame())));
            now = overlay.name();
            now.translate(overlay.getBounds().x, overlay.getBounds().y);
            assertEquals(pinned, now);
            when(config.barStyle()).thenReturn(BarLook.THIN);
        }
        changed();
        assertEquals(name, currentName());

        // Settings changed while the plugin is off, and then a restart.
        plugin.shutDown();
        when(config.enemiesShown()).thenReturn(3);
        when(config.previousEnemies()).thenReturn(PreviousEnemies.ABOVE);
        launch();
        fight(1, 20);
        assertEquals(name, currentName());
        launch();
        fight(1, 20);
        assertEquals(name, currentName());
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
                when(config.barStyle()).thenReturn(BarLook.THIN);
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
                Point seen = percent == 150 ? null : currentName();

                plugin.shutDown();
                when(config.barStyle()).thenReturn(BarLook.THICK);
                launch();
                fight(1, 20);
                Point thick = overlay.name();
                BufferedImage after = frame();
                thick.translate(overlay.getBounds().x, overlay.getBounds().y);
                assertEquals(percent + " " + layout, thin, thick);
                assertFalse(same(before, after));
                // Halfway sizes soften the letters, so only full ones have their exact color.
                if (seen != null) assertEquals(seen, currentName());
            }
        }
    }

    /** Up to 1.0.1, the sword took 20 pixels before the name in both looks. */
    @Test public void aMovedBarStaysPutWhenTheUpdateRemovesTheSword() throws Exception
    {
        for (int percent : new int[]{100, 125, 200}) for (BarLook look : new BarLook[]{BarLook.THIN, BarLook.THICK})
        {
            plugin.shutDown();
            saved.clear();
            when(config.enemiesShown()).thenReturn(1);
            when(config.scale()).thenReturn(percent);
            when(config.barStyle()).thenReturn(look);
            launch();
            frame();
            drag(600, 510, 300, 300);
            Rectangle moved = new Rectangle(overlay.getBounds());
            Point spot = (Point) saved.remove("enemyhealth.nameSpot");
            saved.put("enemyhealth.namePosition", new Point(spot.x + 20 * percent / 100, spot.y));
            for (int start = 0; start < 2; start++)
            {
                plugin.shutDown();
                launch();
                frame();
                assertEquals(moved, overlay.getBounds());
                assertEquals(spot, saved.get("enemyhealth.nameSpot"));
                assertFalse(saved.containsKey("enemyhealth.namePosition"));
            }
        }
    }

    /** Up to 1.0.1, thin bars were a checkbox and the others were thick. */
    @Test public void playersKeepTheBarsTheyHad() throws Exception
    {
        when(config.barStyle()).thenAnswer(i -> saved.get("enemyhealth.barStyle"));
        for (String old : new String[]{"true", "false", null})
        {
            BarLook expected = "false".equals(old) ? BarLook.THICK : BarLook.THIN;
            for (boolean profile : new boolean[]{false, true})
            {
                plugin.shutDown();
                saved.clear();
                if (profile) launch();
                saved.clear();
                // RuneLite saves the default of a new setting before the plugin starts.
                saved.put("enemyhealth.barStyle", BarLook.THIN);
                if (old != null) saved.put("enemyhealth.thinBars", old);
                if (profile) post(new ProfileChanged());
                else launch();
                assertEquals(expected, saved.get("enemyhealth.barStyle"));
                assertFalse(saved.containsKey("enemyhealth.thinBars"));
                fight(1, 20);
                assertEquals(expected == BarLook.THIN, thin(frame()));

                // It only happens once, so a later choice stays, even after using an older version again.
                for (BarLook choice : BarLook.values())
                {
                    saved.put("enemyhealth.barStyle", choice);
                    saved.put("enemyhealth.thinBars", "" + (choice != BarLook.THIN));
                    changed();
                    plugin.shutDown();
                    launch();
                    assertEquals(choice, saved.get("enemyhealth.barStyle"));
                }
            }
        }
    }

    /** Up to 1.0.1, the current health, the max health and the percentage were checkboxes. */
    @Test public void playersKeepTheNumbersTheyHad() throws Exception
    {
        String[] keys = {"enemyhealth.showCurrentHealth", "enemyhealth.showMaxHealth", "enemyhealth.showPercentage"};
        // Seven is every checkbox off, and -1 is a new player.
        HealthDisplay[] expected = {HealthDisplay.BOTH, HealthDisplay.BOTH, HealthDisplay.BOTH, HealthDisplay.PERCENT,
            HealthDisplay.HITPOINTS, HealthDisplay.HITPOINTS, HealthDisplay.HITPOINTS, HealthDisplay.NONE};
        for (int off = -1; off < 8; off++)
        {
            plugin.shutDown();
            saved.clear();
            // Someone who tried an earlier 1.0.2 already has the other marker.
            saved.put("enemyhealth.keptLook", "yes");
            saved.put("enemyhealth.healthDisplay", HealthDisplay.HITPOINTS);
            for (int i = 0; i < 3 && off >= 0; i++) saved.put(keys[i], "" + ((off >> i & 1) == 0));
            launch();
            assertEquals(off < 0 ? HealthDisplay.HITPOINTS : expected[off], saved.get("enemyhealth.healthDisplay"));
            for (String key : keys) assertFalse(saved.containsKey(key));

            // It only happens once, so a later choice stays, even after using an older version again.
            saved.put("enemyhealth.healthDisplay", HealthDisplay.PERCENT);
            for (String key : keys) saved.put(key, "true");
            changed();
            plugin.shutDown();
            launch();
            assertEquals(HealthDisplay.PERCENT, saved.get("enemyhealth.healthDisplay"));
        }
    }

    @Test public void everyProfileKeepsItsOwnPlace()
    {
        rl.getInstance(EventBus.class).register(rl.getInstance(OverlayManager.class));
        fight(1, 20);
        drag(614, 500, 414, 420);
        Point first = currentName();
        Map<String, Object> firstProfile = new HashMap<>(saved);

        saved.clear();
        when(config.enemiesShown()).thenReturn(1);
        post(new ProfileChanged());
        Point second = currentName();
        assertEquals(home(172, 36), overlay.getBounds());
        drag(614, 500, 500, 300);
        second.translate(-114, -200);
        assertEquals(second, currentName());
        Map<String, Object> secondProfile = new HashMap<>(saved);

        saved.clear();
        saved.putAll(firstProfile);
        when(config.enemiesShown()).thenReturn(3);
        post(new ProfileChanged());
        assertEquals(first, currentName());

        saved.clear();
        saved.putAll(secondProfile);
        when(config.enemiesShown()).thenReturn(1);
        post(new ProfileChanged());
        assertEquals(second, currentName());
    }

    private void changed()
    {
        ConfigChanged event = new ConfigChanged();
        event.setGroup(EnemyHealthConfig.GROUP);
        event.setKey("any");
        post(event);
        // RuneLite needs two more frames to move an anchor that is or was too wide for the screen.
        frame();
        frame();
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
            int name = currentName().x;

            BufferedImage before = frame();
            fight(shown, 20);
            BufferedImage real = frame();
            assertEquals(name, currentName().x);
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
        for (int x = 0; x < W; x++) if (image.getRGB(x, 494 + 25) == 0xffc79a1c) count++;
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
