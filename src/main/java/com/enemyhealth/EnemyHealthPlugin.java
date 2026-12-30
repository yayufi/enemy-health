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
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.NPCManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
    name = "Enemy Health",
    internalName = "enemy-health",
    description = "Improved health overlay for enemies",
    tags = {
        "enemy", "health", "hp", "hitpoints", "target", "opponent", "npc", "monster", "boss", "combat", "damage",
        "bar", "overlay"
    }
)
public class EnemyHealthPlugin extends Plugin
{
    private static final String NAME_KEY = "namePosition";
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
        keepChoices();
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

    /** Up to 1.0.2, the look and each number had their own checkbox. Take those choices over once. */
    private void keepChoices()
    {
        String current = take("showCurrentHealth"), max = take("showMaxHealth"), percent = take("showPercentage");
        if ("false".equals(take("thinStyle"))) save("barStyle", Look.THICK);
        if (current == null) return;
        boolean hitpoints = current.equals("true") || "true".equals(max);
        save("healthDisplay", "true".equals(percent) ? hitpoints ? HealthDisplay.BOTH : HealthDisplay.PERCENT
            : hitpoints ? HealthDisplay.HITPOINTS : HealthDisplay.NONE);
    }

    private String take(String key)
    {
        String value = configs.getConfiguration(EnemyHealthConfig.GROUP, key);
        if (value != null) configs.unsetConfiguration(EnemyHealthConfig.GROUP, key);
        return value;
    }

    private <T> void save(String key, T value)
    {
        configs.setConfiguration(EnemyHealthConfig.GROUP, key, value);
    }

    // The target belongs to the client thread, so settings are applied there too.
    private void loadSettings()
    {
        TargetTracker targets = tracker;
        BarOverlay bar = overlay;
        clientThread.invokeLater(() -> {
            targets.setSeconds(config.fadeTimer());
            bar.setStyle(new BarStyle(config));
            keepPlace(bar);
        });
    }

    /**
     * RuneLite saves the top-left corner of a moved overlay. Players place the current target's name,
     * so shift that corner when a setting would move the name. What the corner was saved for is
     * stored with it, so this also holds for changes made while the plugin was off.
     */
    private void keepPlace(BarOverlay bar)
    {
        Point now = bar.name(), before = configs.getConfiguration(EnemyHealthConfig.GROUP, NAME_KEY, Point.class);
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

    // After RuneLite has loaded the new profile's overlay positions.
    @Subscribe(priority = -1)
    public void onProfileChanged(ProfileChanged event)
    {
        keepChoices();
        loadSettings();
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        // Walking far enough loads a new part of the map. That is no reason to forget the target.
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
