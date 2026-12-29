package com.enemyhealth;

import com.google.inject.Provides;
import java.awt.Point;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Hitsplat;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.InteractingChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.NPCManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
    name = "Enemy Health",
    internalName = "enemy-health",
    description = "Enemy health, the way it should look",
    tags = {
        "enemy", "health", "hp", "hitpoints", "target", "opponent", "npc", "monster", "boss", "combat", "damage",
        "barrage", "bar", "overlay"
    }
)
public class EnemyHealthPlugin extends Plugin
{
    private static final String NAME_KEY = "nameSpot", OLD_NAME_KEY = "namePosition", LOOK_KEY = "keptLook", HEALTH_KEY = "keptHealth";
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private NPCManager npcs;
    @Inject private EnemyHealthConfig config;
    @Inject private OverlayManager overlays;
    @Inject private ConfigManager configs;
    private TargetTracker tracker;
    private BarOverlay overlay;

    @Provides
    EnemyHealthConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(EnemyHealthConfig.class);
    }

    @Override
    protected void startUp()
    {
        tracker = new TargetTracker(client, npcs);
        overlay = new BarOverlay(this, client, tracker, new BarStyle(config));
        overlays.add(overlay);
        loadSettings();
    }

    @Override
    protected void shutDown()
    {
        overlays.remove(overlay);
    }

    // Targets belong to the client thread, so settings are applied there too.
    private void loadSettings()
    {
        TargetTracker targets = tracker;
        BarOverlay bar = overlay;
        clientThread.invokeLater(() -> {
            keepLook();
            keepHealth();
            targets.setSeconds(config.fadeTimer());
            bar.setStyle(new BarStyle(config));
            keepPlace(bar);
        });
    }

    // Up to 1.0.1 there was only a thinBars checkbox. Players who used it keep the bars they had, and
    // everyone else starts with the default.
    private void keepLook()
    {
        String thin = saved("thinBars");
        if (alreadyKept(LOOK_KEY) || thin == null) return;
        configs.setConfiguration(EnemyHealthConfig.GROUP, "barStyle", "true".equals(thin) ? BarLook.THIN : BarLook.THICK);
        configs.unsetConfiguration(EnemyHealthConfig.GROUP, "thinBars");
    }

    // There were three checkboxes for the numbers too. The current and the max health now go together.
    private void keepHealth()
    {
        String current = saved("showCurrentHealth"), max = saved("showMaxHealth"), percent = saved("showPercentage");
        if (alreadyKept(HEALTH_KEY) || current == null && max == null && percent == null) return;
        // The first two were on by default.
        boolean hitpoints = !"false".equals(current) || !"false".equals(max), percentage = "true".equals(percent);
        configs.setConfiguration(EnemyHealthConfig.GROUP, "healthDisplay", hitpoints
            ? percentage ? HealthDisplay.BOTH : HealthDisplay.HITPOINTS
            : percentage ? HealthDisplay.PERCENT : HealthDisplay.NONE);
        for (String key : new String[]{"showCurrentHealth", "showMaxHealth", "showPercentage"})
        {
            configs.unsetConfiguration(EnemyHealthConfig.GROUP, key);
        }
    }

    // Old settings are only looked at once in every profile, so they never undo a newer choice.
    private boolean alreadyKept(String key)
    {
        if (saved(key) != null) return true;
        configs.setConfiguration(EnemyHealthConfig.GROUP, key, "yes");
        return false;
    }

    private String saved(String key)
    {
        return configs.getConfiguration(EnemyHealthConfig.GROUP, key);
    }

    /**
     * RuneLite saves the top-left corner of a moved overlay. Players place the current target's name,
     * so shift that corner when a setting would move the name. What the corner was saved for is
     * stored with it, so this also holds for changes made while the plugin was off.
     */
    private void keepPlace(BarOverlay bar)
    {
        Point now = bar.name(), before = configs.getConfiguration(EnemyHealthConfig.GROUP, NAME_KEY, Point.class);
        Point old = configs.getConfiguration(EnemyHealthConfig.GROUP, OLD_NAME_KEY, Point.class);
        if (old != null)
        {
            configs.unsetConfiguration(EnemyHealthConfig.GROUP, OLD_NAME_KEY);
            if (before == null)
            {
                // Up to 1.0.1 a sword of 20 pixels came before the name. Without it, the bar itself stays put.
                before = new Point(old.x - (int) Math.round(20 * bar.scale()), old.y);
                configs.setConfiguration(EnemyHealthConfig.GROUP, NAME_KEY, before);
            }
        }
        if (now.equals(before)) return;
        configs.setConfiguration(EnemyHealthConfig.GROUP, NAME_KEY, now);
        Point corner = bar.getPreferredLocation();
        if (before == null || corner == null) return;
        bar.setPreferredLocation(new Point(corner.x + before.x - now.x, corner.y + before.y - now.y));
        overlays.saveOverlay(bar);
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (EnemyHealthConfig.GROUP.equals(event.getGroup())) loadSettings();
    }

    /** Other plugins can send "currentOnly" to use the room of the previous enemies for a moment. */
    @Subscribe
    public void onPluginMessage(PluginMessage message)
    {
        if (!EnemyHealthConfig.GROUP.equals(message.getNamespace())) return;
        if ("currentOnly".equals(message.getName())) overlay.showCurrentOnly();
    }

    // After RuneLite has loaded the new profile's overlay positions.
    @Subscribe(priority = -1)
    public void onProfileChanged(ProfileChanged event)
    {
        loadSettings();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        // Walking far enough loads a new part of the map. That is no reason to forget the targets.
        GameState state = event.getGameState();
        if (state != GameState.LOGGED_IN && state != GameState.LOADING) tracker.clear();
    }

    @Subscribe
    public void onInteractingChanged(InteractingChanged event)
    {
        if (event.getTarget() != null && event.getSource() == client.getLocalPlayer())
        {
            tracker.onInteraction(event.getTarget());
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event)
    {
        // Every other kind, like healing, belongs to nobody.
        Hitsplat hit = event.getHitsplat();
        if (hit.isMine() || hit.isOthers()) tracker.onHit(event.getActor(), hit.getAmount(), hit.isMine());
    }

    @Subscribe
    public void onActorDeath(ActorDeath event)
    {
        tracker.onDeath(event.getActor());
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        tracker.update();
    }
}
