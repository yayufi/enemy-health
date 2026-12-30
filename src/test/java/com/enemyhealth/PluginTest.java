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
import java.util.Set;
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
import net.runelite.client.config.ConfigItem;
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
        when(config.healthDisplay()).thenReturn(HealthDisplay.HITPOINTS);
        when(config.showRecentDamage()).thenReturn(true);
        when(config.barWidth()).thenReturn(155);
        when(config.barStyle()).thenReturn(Look.THIN);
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

    @Test public void everyStyleStartsRightAboveTheChat()
    {
        when(config.barWidth()).thenReturn(BarStyle.STANDARD_WIDTH);
        fight(1, 20);
        for (Look look : Look.values())
        {
            when(config.barStyle()).thenReturn(look);
            changed();
            Rectangle home = home(197, look == Look.NATIVE ? 50 : look == Look.THICK ? 32 : 36);
            assertTrue(home.contains(painted(frame())));
            assertEquals(home, overlay.getBounds());
        }
    }

    @Test public void startsAboveTheChatInTheFirstFrameAndStaysThere()
    {
        assertNull(painted(frame()));
        for (int enemy = 1; enemy <= 3; enemy++)
        {
            fight(enemy, 10 * enemy);
            assertTrue(home(172, 36).contains(painted(frame())));
            assertEquals(home(172, 36), overlay.getBounds());
        }
    }

    @Test public void movingItLastsAndRightClickBringsItBack() throws Exception
    {
        frame();
        // It can be moved without an enemy.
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
        // RuneLite places everything under the game's interfaces first. After that, the priority decides.
        Overlay under = other(OverlayLayer.UNDER_WIDGETS), above = other(OverlayLayer.ABOVE_WIDGETS);
        Overlay first = other(OverlayLayer.ABOVE_WIDGETS);
        first.setPriority(Overlay.PRIORITY_HIGHEST);
        for (Overlay one : new Overlay[]{above, under, first}) rl.getInstance(OverlayManager.class).add(one);
        frame();
        frame();
        assertEquals(new Rectangle(614, 510, 100, 20), under.getBounds());
        assertEquals(new Rectangle(614, 488, 100, 20), first.getBounds());
        assertEquals(new Rectangle(542, 450, 172, 36), overlay.getBounds());
        assertEquals(new Rectangle(614, 428, 100, 20), above.getBounds());
    }

    @Test public void fixedModeUsesTheCornerAboveTheChatToo()
    {
        when(client.isResized()).thenReturn(false);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
        widget(Toplevel.OVERLAY_HUD, new Rectangle(4, 4, 512, 334));
        widget(Toplevel.CHAT_CONTAINER, new Rectangle(0, 338, 519, 165));
        fight(1, 20);
        Rectangle home = new Rectangle(511 - 172, 333 - 36, 172, 36);
        assertTrue(home.contains(painted(frame())));
        assertEquals(home, overlay.getBounds());
    }

    @Test public void widthChangesRightAwayAndStillMoves()
    {
        assertEquals(180, new EnemyHealthConfig() {}.barWidth());
        fight(1, 20);
        for (int[] width : new int[][]{{200, 217}, {120, 137}, {1, 137}, {9_999, 417}})
        {
            when(config.barWidth()).thenReturn(width[0]);
            changed();
            Rectangle drawn = painted(frame());
            assertEquals(home(width[1], 36), overlay.getBounds());
            assertTrue(overlay.getBounds().contains(drawn));
        }
        drag(600, 510, 400, 360);
        assertEquals(new Rectangle(97, 344, 417, 36), overlay.getBounds());
    }

    @Test public void biggerSizesKeepTheirSpotAndStillMove()
    {
        fight(1, 20);
        for (int percent : new int[]{100, 125, 150, 200})
        {
            when(config.scale()).thenReturn(percent);
            changed();
            int w = 172 * percent / 100, h = 36 * percent / 100;
            Rectangle home = home(w, h);
            assertTrue(home.contains(painted(frame())));
            assertEquals(home, overlay.getBounds());
        }
        drag(600, 500, 500, 300);
        assertEquals(new Rectangle(270, 258, 344, 72), overlay.getBounds());
        // Numbers outside the range can only come from an edited settings file.
        when(config.scale()).thenReturn(5_000);
        changed();
        frame();
        assertEquals(516, overlay.getBounds().width);
    }

    @Test public void aNewTimerAppliesRightAwayAndLoadingKeepsTheTarget()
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
        Point name = lowest(0xfffffef7);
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

    @Test public void theNameStaysWhereThePlayerPutIt() throws Exception
    {
        fight(1, 20);
        drag(614, 500, 541, 420);
        Point name = currentName();
        for (int width : new int[]{120, 200, 400, 155})
        {
            when(config.barWidth()).thenReturn(width);
            changed();
            assertEquals(name, currentName());
        }
        for (int percent : new int[]{200, 100})
        {
            when(config.scale()).thenReturn(percent);
            changed();
            assertEquals(name, currentName());
        }
        // The native name stands in the middle, but its line stays, and so does the name after it.
        Point spot = overlay.name();
        spot.translate(overlay.getBounds().x, overlay.getBounds().y);
        for (Look look : new Look[]{Look.THICK, Look.THIN, Look.NATIVE, Look.THICK, Look.NATIVE, Look.THIN})
        {
            when(config.barStyle()).thenReturn(look);
            changed();
            Point at = overlay.name();
            at.translate(overlay.getBounds().x, overlay.getBounds().y);
            assertEquals(spot, at);
            if (look != Look.NATIVE) assertEquals(name, currentName());
        }

        // Settings changed while the plugin is off, and then a restart.
        plugin.shutDown();
        when(config.barStyle()).thenReturn(Look.THICK);
        for (int start = 0; start < 2; start++)
        {
            launch();
            fight(1, 20);
            assertEquals(name, currentName());
        }
    }

    /** Version 1.0.0 only had thin bars, so the update makes every moved bar thick. */
    @Test public void updatingToThickBarsKeepsAMovedBarInPlace() throws Exception
    {
        for (int percent : new int[]{100, 150, 200})
        {
            saved.clear();
            when(config.scale()).thenReturn(percent);
            when(config.barStyle()).thenReturn(Look.THIN);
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
            when(config.barStyle()).thenReturn(Look.THICK);
            launch();
            fight(1, 20);
            Point thick = overlay.name();
            BufferedImage after = frame();
            thick.translate(overlay.getBounds().x, overlay.getBounds().y);
            assertEquals(percent + "", thin, thick);
            assertFalse(same(before, after));
            // Halfway sizes soften the letters, so only full ones have their exact color.
            if (seen != null) assertEquals(seen, currentName());
        }
    }

    /** RuneLite saves every default, so a setting with a new default needs a key that 1.0.1 never saved. */
    @Test public void newDefaultsReachPlayersWhoUpdate() throws Exception
    {
        Set<String> old = Set.of("thinBars", "thinStyle", "barWidth", "showCurrentHealth", "showMaxHealth", "showPercentage");
        for (String name : new String[]{"barStyle", "barWidth", "healthDisplay"})
        {
            assertFalse(old.contains(EnemyHealthConfig.class.getMethod(name).getAnnotation(ConfigItem.class).keyName()));
        }
        EnemyHealthConfig defaults = new EnemyHealthConfig() {};
        assertEquals(Look.THIN, defaults.barStyle());
        assertEquals(HealthDisplay.HITPOINTS, defaults.healthDisplay());
        assertEquals(180, defaults.barWidth());
    }

    /** What the checkboxes of 1.0.2 become, by thin style, current health, max health and percentage. */
    @Test public void choicesFromOldVersionsCarryOverOnce() throws Exception
    {
        String[] keys = {"thinStyle", "showCurrentHealth", "showMaxHealth", "showPercentage"};
        Object[][] all = {
            {"true true true false", null, HealthDisplay.HITPOINTS},
            {"false true true false", Look.THICK, HealthDisplay.HITPOINTS},
            {"true true true true", null, HealthDisplay.BOTH},
            {"true true false false", null, HealthDisplay.HITPOINTS},
            {"true false true false", null, HealthDisplay.HITPOINTS},
            {"false false false true", Look.THICK, HealthDisplay.PERCENT},
            {"true false false false", null, HealthDisplay.NONE},
            // 1.0.1 had no such style setting.
            {"- true true true", null, HealthDisplay.BOTH},
        };
        for (boolean profile : new boolean[]{false, true})
        {
            for (Object[] one : all)
            {
                plugin.shutDown();
                saved.clear();
                if (profile) launch();
                String[] values = ((String) one[0]).split(" ");
                for (int i = 0; i < 4; i++) if (!values[i].equals("-")) saved.put("enemyhealth." + keys[i], values[i]);
                if (profile) post(new ProfileChanged());
                else launch();
                assertEquals(one[1], saved.get("enemyhealth.barStyle"));
                assertEquals(one[2], saved.get("enemyhealth.healthDisplay"));
                for (String key : keys) assertFalse(saved.containsKey("enemyhealth." + key));

                // A later choice stays.
                saved.put("enemyhealth.barStyle", Look.NATIVE);
                saved.put("enemyhealth.healthDisplay", HealthDisplay.PERCENT);
                plugin.shutDown();
                launch();
                post(new ProfileChanged());
                assertEquals(Look.NATIVE, saved.get("enemyhealth.barStyle"));
                assertEquals(HealthDisplay.PERCENT, saved.get("enemyhealth.healthDisplay"));
            }
        }
    }

    /** Up to 1.0.1, a sword of 20 pixels came before the name, and the bar started thick and 220 wide. */
    @Test public void aMovedNameStaysPutWhenTheUpdateRemovesTheSword() throws Exception
    {
        // The last one had two more enemies on the left of the current one.
        for (int[] old : new int[][]{{100, 31}, {125, 31}, {200, 31}, {100, 505}})
        {
            int percent = old[0];
            plugin.shutDown();
            saved.clear();
            when(config.scale()).thenReturn(percent);
            when(config.barWidth()).thenReturn(BarStyle.STANDARD_WIDTH);
            launch();
            frame();
            drag(600, 510, 300, 300);
            Rectangle at = new Rectangle(overlay.getBounds());
            // The same corner, saved by 1.0.1 for a name that stood further right and lower.
            Point before = new Point(old[1] * percent / 100, 18 * percent / 100), now = overlay.name();
            saved.put("enemyhealth.namePosition", before);
            for (int start = 0; start < 2; start++)
            {
                plugin.shutDown();
                launch();
                frame();
                assertEquals(new Point(at.x + before.x - now.x, at.y + before.y - now.y), overlay.getBounds().getLocation());
                assertEquals(now, saved.get("enemyhealth.namePosition"));
            }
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
        when(config.barWidth()).thenReturn(200);
        post(new ProfileChanged());
        Point second = currentName();
        assertEquals(home(217, 36), overlay.getBounds());
        drag(614, 500, 500, 300);
        second.translate(-114, -200);
        assertEquals(second, currentName());
        Map<String, Object> secondProfile = new HashMap<>(saved);

        saved.clear();
        saved.putAll(firstProfile);
        when(config.barWidth()).thenReturn(155);
        post(new ProfileChanged());
        assertEquals(first, currentName());

        saved.clear();
        saved.putAll(secondProfile);
        when(config.barWidth()).thenReturn(200);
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
        when(config.showPreview()).thenReturn(true);
        changed();
        Rectangle preview = painted(frame());
        assertEquals(172, overlay.getBounds().width);
        assertTrue(preview.width > 150 && overlay.getBounds().contains(preview));
        assertEquals(0, yellow(frame()));
        int name = currentName().x;

        BufferedImage before = frame();
        fight(1, 20);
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

    @Test public void aCannonBringsUpWhatItHits()
    {
        for (boolean mine : new boolean[]{false, true})
        {
            NPC cow = mock(NPC.class);
            when(cow.getIndex()).thenReturn(2);
            when(cow.getName()).thenReturn("Cow");
            when(cow.getHealthScale()).thenReturn(30);
            when(cow.getHealthRatio()).thenReturn(12);
            Hitsplat hit = mock(Hitsplat.class);
            when(hit.isMine()).thenReturn(mine);
            when(hit.isOthers()).thenReturn(!mine);
            when(hit.getAmount()).thenReturn(3);
            HitsplatApplied event = new HitsplatApplied();
            event.setActor(cow);
            event.setHitsplat(hit);
            post(event);
            post(new GameTick());
            assertEquals(mine, painted(frame()) != null);
        }
    }

    @Test public void hitsOnOtherEnemiesChangeNothing()
    {
        fight(1, 20);
        BufferedImage alone = frame();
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
            assertTrue(same(alone, frame()));
        }
    }
}
