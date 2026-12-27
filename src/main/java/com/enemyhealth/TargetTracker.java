package com.enemyhealth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ParamID;
import net.runelite.api.Player;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.NPCManager;
import net.runelite.client.util.Text;

/** Remembers the player's target and the ones before it. Everything here runs on the client thread. */
final class TargetTracker
{
    static final int SLOTS = 3;
    static final int DEFAULT_SECONDS = 8;
    // The last hit on a target can land shortly after the player turns to another one.
    private static final int TRAVEL_TICKS = 5;
    private static final int CORPSE_TICKS = 10;

    /** One health reading. HP and max are -1 when only the percentage is known. */
    static final class Entry
    {
        // Recent damage waits a moment, then runs out. The game counts 50 cycles a second.
        private static final int WAIT = 60, RUN_OUT = 20;
        // Hits up to one game tick apart count as one.
        private static final int TOGETHER = 40;
        final String name;
        final int hp, max, percent;
        final boolean estimated;
        /** How full the bar was before the latest hit, and when that hit landed. */
        private final double before;
        private final int hitAt;

        Entry(String name, int hp, int max, int percent, boolean estimated)
        {
            this(name, hp, max, percent, estimated, 0, 0);
        }

        private Entry(String name, int hp, int max, int percent, boolean estimated, double before, int hitAt)
        {
            this.name = name;
            this.hp = hp;
            this.max = max;
            this.percent = percent;
            this.estimated = estimated;
            this.before = before;
            this.hitAt = hitAt;
        }

        boolean known()
        {
            return max > 0 && hp >= 0;
        }

        /** How full the bar is, from 0 to 1. */
        double health()
        {
            return known() ? (double) hp / max : percent / 100.0;
        }

        /** Where the recent damage ends on the bar. The same as the health when there is none. */
        double damage(int cycle)
        {
            double left = Math.min(1, (WAIT + RUN_OUT - (cycle - hitAt)) / (double) RUN_OUT);
            return health() + Math.max(0, before - health()) * Math.max(0, left);
        }

        Entry hitFrom(double before, int cycle)
        {
            return new Entry(name, hp, max, percent, estimated, before, cycle);
        }

        /** This reading as the next one after an older reading of the same enemy. */
        Entry after(Entry old, int cycle)
        {
            // A different maximum is another scale, not a hit.
            if (max != old.max) return this;
            boolean together = old.before > old.health() && cycle - old.hitAt <= TOGETHER;
            if (health() >= old.health() || together) return hitFrom(old.before, old.hitAt);
            return hitFrom(old.health(), cycle);
        }
    }

    private static final class Target
    {
        Actor actor;
        int form;
        Entry entry;
        /** The last tick the player was on it or hit it, or the tick it died. The timer counts from here. */
        long since;

        boolean dead()
        {
            return entry.percent == 0;
        }
    }

    private final Client client;
    private final NPCManager npcs;
    /** The current target first, then the others. */
    private final List<Target> targets = new ArrayList<>();
    private long tick;
    private long holdTicks;
    /** Who the player was on at the last tick, and since the latest change. */
    private Actor engaged, latest;
    /** What everyone was hit for since the last tick, and who the player hit. */
    private final Map<Actor, Integer> hits = new HashMap<>();
    private final Set<NPC> struck = new LinkedHashSet<>();

    TargetTracker(Client client, NPCManager npcs)
    {
        this.client = client;
        this.npcs = npcs;
        setSeconds(DEFAULT_SECONDS);
    }

    /** Zero means no timer. A change also applies to the targets already shown. */
    void setSeconds(int seconds)
    {
        if (seconds < 0) seconds = DEFAULT_SECONDS;
        holdTicks = seconds == 0 ? 0 : Math.max(1, Math.round(seconds * 1000.0 / Constants.GAME_TICK_LENGTH));
    }

    /** Zero is the current target, one the target before it, and so on. Null when that place is empty. */
    Entry get(int index)
    {
        if (index >= targets.size()) return null;
        Target target = targets.get(index);
        return expired(target) ? null : target.entry;
    }

    void clear()
    {
        targets.clear();
        engaged = latest = null;
        hits.clear();
        struck.clear();
    }

    /** A target can be picked, killed and dropped again between two game ticks. */
    void onInteraction(Actor actor)
    {
        latest = actor;
    }

    /** An area attack hits enemies that the player never clicked. Other players are left out of that. */
    void onHit(Actor actor, int amount, boolean mine)
    {
        hits.merge(actor, amount, Integer::sum);
        if (mine && actor instanceof NPC) struck.add((NPC) actor);
    }

    void onDeath(Actor actor)
    {
        if (actor == null || hidden(actor)) return;
        Target target = find(actor);
        if (target != null)
        {
            if (target.dead()) return;
            Entry old = target.entry;
            target.entry = next(target, new Entry(old.name, 0, old.max, 0, false));
            // A previous target keeps the time it had left.
            if (target == targets.get(0)) target.since = tick;
        }
        else if (actor == latest || actor == engaged)
        {
            Entry entry = read(actor, true);
            if (entry != null) add(actor, entry);
        }
    }

    void update()
    {
        Player player = client.getLocalPlayer();
        if (player == null)
        {
            clear();
            return;
        }
        tick++;
        Actor actor = player.getInteracting();
        onInteraction(actor);
        engaged = actor;
        // The game's own bar can appear a moment after the fight starts.
        targets.removeIf(target -> hasGameBar(target.actor));
        if (actor != null && hidden(actor)) actor = null;
        Target current = actor == null ? null : find(actor);
        for (NPC npc : struck)
        {
            Target target = find(npc);
            if (target != null) target.actor = npc;
        }
        for (Target target : targets)
        {
            if (target == current) continue;
            // What the player left behind keeps the health it had, once the last hit has landed.
            boolean hit = struck.contains(target.actor);
            if (!target.dead() && (hit || !old(target)))
            {
                Entry entry = read(target.actor, dead(target.actor));
                if (entry != null) target.entry = next(target, entry);
            }
            if (hit) target.since = tick;
        }
        if (actor != null) follow(actor, current);
        // Keep an expired corpse while the player is still on it, or it would count as a new kill.
        Target on = actor == null ? null : find(actor);
        targets.removeIf(target -> target != on && expired(target));
        for (NPC npc : struck) if (npc != actor && !hidden(npc) && find(npc) == null) join(npc);
        hits.clear();
        struck.clear();
    }

    private void follow(Actor actor, Target target)
    {
        boolean dead = dead(actor);
        Entry entry = read(actor, dead);
        if (target == null)
        {
            // Following or talking to someone is no fight. Wait for a health bar before moving anything.
            if (entry != null) add(actor, entry);
            return;
        }
        if (target.dead())
        {
            // The bar over a corpse can still show old health for a moment. It got up again if it
            // changed form, or if it is still there long after a corpse would be gone.
            if (entry == null || dead) return;
            if (formId(actor) == target.form && tick - target.since <= CORPSE_TICKS) return;
        }
        target.actor = actor;
        target.form = formId(actor);
        if (entry != null) target.entry = next(target, entry);
        target.since = tick;
        // Going back to a previous target makes it the current one, even before the next hit.
        if (targets.get(0) != target)
        {
            targets.remove(target);
            push(target);
        }
    }

    private Entry next(Target target, Entry entry)
    {
        // Nobody read this target's health for a while, so what it lost since then is no recent hit.
        return old(target) ? first(target.actor, entry) : entry.after(target.entry, client.getGameCycle());
    }

    /** A reading with nothing recent to compare it to. Only the hit itself tells what the enemy had before. */
    private Entry first(Actor actor, Entry entry)
    {
        int damage = hits.getOrDefault(actor, 0);
        if (damage <= 0 || !entry.known()) return entry;
        return entry.hitFrom(Math.min(1, (double) (entry.hp + damage) / entry.max), client.getGameCycle());
    }

    /** The player has not been on this target or hit it for a while. */
    private boolean old(Target target)
    {
        return tick - target.since > TRAVEL_TICKS;
    }

    private Target create(Actor actor, Entry entry)
    {
        Target target = new Target();
        target.actor = actor;
        target.form = formId(actor);
        target.entry = first(actor, entry);
        target.since = tick;
        return target;
    }

    private void add(Actor actor, Entry entry)
    {
        push(create(actor, entry));
    }

    /**
     * Give an enemy that an area attack hit a free place, or that of one the player stopped hitting.
     * The others stay where they are, so a barrage on a big group doesn't shuffle them around.
     */
    private void join(NPC npc)
    {
        Entry entry = read(npc, dead(npc));
        if (entry == null) return;
        if (targets.size() < SLOTS)
        {
            targets.add(create(npc, entry));
            return;
        }
        for (int i = SLOTS - 1; i > 0 && entry.percent > 0; i--)
        {
            if (!old(targets.get(i))) continue;
            targets.set(i, create(npc, entry));
            return;
        }
    }

    private void push(Target target)
    {
        targets.removeIf(this::expired);
        // Only monsters stay as previous targets. Remembering other players' HP is no job for this plugin.
        if (!targets.isEmpty() && targets.get(0).actor instanceof Player) targets.remove(0);
        targets.add(0, target);
        if (targets.size() > SLOTS) targets.remove(SLOTS);
    }

    private boolean expired(Target target)
    {
        return holdTicks > 0 && tick - target.since >= holdTicks;
    }

    private Target find(Actor actor)
    {
        for (Target target : targets)
        {
            if (target.actor == actor || !target.dead() && sameSpawn(target.actor, actor)) return target;
        }
        return null;
    }

    /** An NPC that leaves the area and comes back is a new object with the same index. */
    private static boolean sameSpawn(Actor a, Actor b)
    {
        return a instanceof NPC && b instanceof NPC
            && ((NPC) a).getIndex() == ((NPC) b).getIndex() && ((NPC) a).getId() == ((NPC) b).getId();
    }

    private boolean hidden(Actor actor)
    {
        return hasGameBar(actor) || isVanguard(actor);
    }

    /** Like Opponent Information, stay out of the way while the game shows its own bar for this enemy. */
    private boolean hasGameBar(Actor actor)
    {
        if (!(actor instanceof NPC) || client.getVarbitValue(VarbitID.HPBAR_HUD_BOSS_DISABLED) != 0) return false;
        int id = client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC);
        NPCComposition type = ((NPC) actor).getComposition();
        return id != -1 && type != null && type.getId() == id;
    }

    /**
     * The Chambers of Xeric Vanguards heal when their health drifts apart, so keeping theirs side by
     * side would solve that fight. Leave them to the game.
     */
    private static boolean isVanguard(Actor actor)
    {
        if (!(actor instanceof NPC)) return false;
        switch (((NPC) actor).getId())
        {
            case NpcID.RAIDS_VANGUARD_DORMANT:
            case NpcID.RAIDS_VANGUARD_WALKING:
            case NpcID.RAIDS_VANGUARD_MELEE:
            case NpcID.RAIDS_VANGUARD_RANGED:
            case NpcID.RAIDS_VANGUARD_MAGIC:
                return true;
            default:
                // A despawning NPC can lose its ID before the player stops interacting with it.
                return "Vanguard".equalsIgnoreCase(clean(actor.getName()));
        }
    }

    private static int formId(Actor actor)
    {
        if (!(actor instanceof NPC)) return -1;
        NPCComposition form = ((NPC) actor).getTransformedComposition();
        return form == null ? ((NPC) actor).getId() : form.getId();
    }

    private static boolean dead(Actor actor)
    {
        return actor.isDead() || actor.getHealthScale() > 0 && actor.getHealthRatio() == 0;
    }

    private Entry read(Actor actor, boolean killed)
    {
        String name = name(actor);
        if (name.isEmpty()) return null;
        int max = maxHp(actor);
        if (killed) return new Entry(name, 0, max, 0, false);
        int scale = actor.getHealthScale(), ratio = actor.getHealthRatio();
        if (scale <= 0 || ratio <= 0 || ratio > scale) return null;
        if (max < 0) return new Entry(name, -1, -1, percent(ratio, scale), true);
        // Like Opponent Information, use the middle of the HP values that can produce this bar.
        long low = 1, high = max;
        if (scale > 1)
        {
            low = Math.max(1, ((long) max * (ratio - 1) + scale - 2) / (scale - 1));
            high = Math.min(max, ((long) max * ratio - 1) / (scale - 1));
        }
        if (low > high) return new Entry(name, -1, -1, percent(ratio, scale), true);
        int hp = (int) ((low + high + 1) / 2);
        return new Entry(name, hp, max, percent(hp, max), low != high);
    }

    private int maxHp(Actor actor)
    {
        if (!(actor instanceof NPC)) return -1;
        Integer max = npcs.getHealth(((NPC) actor).getId());
        if (max == null) max = npcs.getHealth(formId(actor));
        return max == null || max <= 0 ? -1 : max;
    }

    private static String name(Actor actor)
    {
        if (actor instanceof NPC)
        {
            NPCComposition form = ((NPC) actor).getTransformedComposition();
            String full = form == null ? "" : clean(form.getStringValue(ParamID.NPC_HP_NAME));
            if (!full.isEmpty()) return full;
            // The game calls every NPC without a name "null", like the hidden one that holds a boat's health.
            if ("null".equals(actor.getName())) return "";
        }
        return clean(actor.getName());
    }

    private static String clean(String name)
    {
        return name == null ? "" : Text.removeTags(name).replace('\u00a0', ' ').trim();
    }

    // Only an empty bar shows 0% and only a full bar shows 100%.
    private static int percent(int hp, int max)
    {
        if (hp == 0) return 0;
        return hp >= max ? 100 : Math.max(1, (int) (100L * hp / max));
    }
}
