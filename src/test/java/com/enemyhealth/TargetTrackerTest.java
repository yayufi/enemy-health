package com.enemyhealth;

import java.awt.Point;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ParamID;
import net.runelite.api.Player;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.NPCManager;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

public class TargetTrackerTest
{
    private static final int HOLD = 13;
    private final Client client = mock(Client.class);
    private final NPCManager npcs = mock(NPCManager.class);
    private final Player player = mock(Player.class);
    private final TargetTracker tracker = new TargetTracker(client, npcs);
    private int spawn;

    @Before public void setup()
    {
        when(client.getLocalPlayer()).thenReturn(player);
        when(npcs.getHealth(anyInt())).thenReturn(30);
    }

    /** An NPC with 30 HP whose bar shows every point, so the ratio is its HP. */
    private NPC npc(String name)
    {
        NPC npc = mock(NPC.class);
        when(npc.getIndex()).thenReturn(++spawn);
        when(npc.getId()).thenReturn(5);
        when(npc.getName()).thenReturn(name);
        hp(npc, -1);
        return npc;
    }

    private static void hp(Actor actor, int hp)
    {
        when(actor.getHealthScale()).thenReturn(hp < 0 ? -1 : 31);
        when(actor.getHealthRatio()).thenReturn(hp < 0 ? -1 : hp == 0 ? 0 : hp + 1);
    }

    private void on(Actor actor)
    {
        when(player.getInteracting()).thenReturn(actor);
        tracker.onInteraction(actor);
    }

    private void fight(Actor actor, int hp)
    {
        on(actor);
        hp(actor, hp);
        tracker.update();
    }

    private void kill(Actor actor)
    {
        when(actor.isDead()).thenReturn(true);
        hp(actor, 0);
        tracker.onDeath(actor);
    }

    private void ticks(int count)
    {
        for (int i = 0; i < count; i++) tracker.update();
    }

    private void shows(String expected)
    {
        TargetTracker.Entry entry = tracker.get();
        assertEquals(expected, entry == null ? "-" : entry.name + " " + entry.hp);
    }

    @Test public void everySwitchShowsOnlyTheNewEnemy()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp"), elf = npc("Elf");
        fight(cow, 21);
        shows("Cow 21");
        fight(rat, 14);
        shows("Rat 14");
        fight(imp, 9);
        shows("Imp 9");
        fight(elf, 30);
        shows("Elf 30");
    }

    @Test public void goingBackShowsTheFirstEnemyAgain()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        fight(rat, 14);
        // Its overhead bar is gone by now, so its health is unknown until the next hit.
        hp(cow, -1);
        on(cow);
        tracker.update();
        shows("Rat 14");
        fight(cow, 17);
        shows("Cow 17");
    }

    @Test public void clickingANewMonsterKeepsTheOldOneUntilTheFirstHit()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        on(rat);
        ticks(3);
        shows("Cow 21");
        fight(rat, 28);
        shows("Rat 28");
    }

    @Test public void aHitAlreadyInTheAirStillCountsButLaterHealthDoesNot()
    {
        NPC cow = npc("Cow");
        fight(cow, 21);
        on(null);
        hp(cow, 12);
        tracker.update();
        shows("Cow 12");
        ticks(5);
        hp(cow, 30);
        tracker.update();
        shows("Cow 12");
    }

    @Test public void theTimerStartsWhenThePlayerLeavesATarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        // A long chase without a health bar is still the same fight.
        hp(cow, -1);
        ticks(40);
        shows("Cow 21");
        fight(rat, 14);
        ticks(HOLD - 2);
        shows("Rat 14");
        tracker.update();
        shows("Rat 14");
        on(null);
        ticks(HOLD - 1);
        shows("Rat 14");
        tracker.update();
        shows("-");
    }

    @Test public void theTimerCanBeLongerShorterOrOff()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        tracker.setSeconds(60);
        fight(cow, 21);
        fight(rat, 14);
        on(null);
        ticks(98);
        shows("Rat 14");
        // A shorter timer also ends targets that are already older than that.
        tracker.setSeconds(1);
        shows("-");
        tracker.setSeconds(0);
        ticks(5);
        fight(cow, 21);
        fight(rat, 14);
        on(null);
        ticks(10_000);
        shows("Rat 14");
        tracker.setSeconds(Integer.MAX_VALUE);
        shows("Rat 14");
        tracker.setSeconds(-1);
        shows("-");
    }

    @Test public void aKillInOneHitShowsZeroAndRunsOut()
    {
        for (NPC cow : new NPC[]{npc("Cow"), npc("Cow"), npc("Cow")})
        {
            // Dies before any health bar was seen.
            on(cow);
            kill(cow);
            ticks(3);
            shows("Cow 0");
        }
        on(null);
        ticks(HOLD - 4);
        shows("Cow 0");
        tracker.update();
        shows("-");
    }

    @Test public void aCorpseNeitherRestartsItsTimerNorReturnsAsANewTarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 5);
        kill(cow);
        ticks(HOLD + 5);
        shows("-");
        fight(rat, 14);
        // The old corpse can show its last health again for a moment.
        when(cow.isDead()).thenReturn(false);
        shows("Rat 14");
        kill(rat);
        hp(rat, 14);
        when(rat.isDead()).thenReturn(false);
        ticks(3);
        shows("Rat 0");
        tracker.onDeath(rat);
        on(null);
        ticks(HOLD - 4);
        shows("Rat 0");
        tracker.update();
        shows("-");
    }

    @Test public void anEnemyThatDiesAfterThePlayerLeftShowsZero()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 2);
        on(null);
        ticks(8);
        kill(cow);
        shows("Cow 0");
        ticks(HOLD - 1);
        shows("Cow 0");
        tracker.update();
        shows("-");
        // Once the player is on another enemy, it no longer matters.
        NPC imp = npc("Imp");
        fight(imp, 2);
        fight(rat, 14);
        kill(imp);
        tracker.update();
        shows("Rat 14");
    }

    @Test public void someoneElsesKillIsIgnored()
    {
        NPC cow = npc("Cow"), other = npc("Rat");
        fight(cow, 21);
        kill(other);
        tracker.update();
        shows("Cow 21");
    }

    @Test public void killedJustBeforeTheNextTargetWasPicked()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        on(cow);
        tracker.update();
        on(rat);
        kill(cow);
        tracker.update();
        shows("Cow 0");
        fight(rat, 14);
        shows("Rat 14");
    }

    @Test public void aNewFormCanGetUpAgain()
    {
        NPC boss = npc("Boss");
        fight(boss, 3);
        kill(boss);
        tracker.update();
        shows("Boss 0");
        NPCComposition form = mock(NPCComposition.class);
        when(form.getId()).thenReturn(6);
        when(form.getStringValue(ParamID.NPC_HP_NAME)).thenReturn("<col=ff0000>Angry\u00a0boss</col>");
        when(boss.getTransformedComposition()).thenReturn(form);
        when(boss.isDead()).thenReturn(false);
        fight(boss, 30);
        shows("Angry boss 30");
    }

    @Test public void theSameFormCanGetUpOnceACorpseWouldBeGone()
    {
        NPC boss = npc("Boss");
        fight(boss, 3);
        kill(boss);
        tracker.update();
        when(boss.isDead()).thenReturn(false);
        hp(boss, 30);
        ticks(9);
        shows("Boss 0");
        ticks(2);
        shows("Boss 30");
    }

    @Test public void aMonsterThatLeavesAndComesBackIsTheSameTarget()
    {
        NPC cow = npc("Cow"), back = npc("Cow");
        tickTo(cow, 21);
        when(back.getIndex()).thenReturn(1);
        tickTo(back, 20);
        shows("Cow 20");
        hitFrom(21);
        // A respawn takes the same index too, but that is a new fight.
        kill(back);
        tracker.update();
        NPC respawn = npc("Cow");
        when(respawn.getIndex()).thenReturn(1);
        fight(respawn, 29);
        shows("Cow 29");
    }

    @Test public void anotherPlayerIsShownToo()
    {
        Player rival = mock(Player.class);
        when(rival.getName()).thenReturn("Rival");
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        fight(rival, 10);
        shows("Rival -1");
        assertEquals(35, tracker.get().percent);
        fight(rat, 14);
        shows("Rat 14");
    }

    private NPC boss(int id)
    {
        NPC boss = npc("Boss");
        NPCComposition type = mock(NPCComposition.class);
        when(type.getId()).thenReturn(id);
        when(boss.getComposition()).thenReturn(type);
        return boss;
    }

    @Test public void theGamesOwnBossBarReplacesOurs()
    {
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(-1);
        NPC cow = npc("Cow"), boss = boss(77);
        fight(cow, 21);
        fight(boss, 30);
        shows("Boss 30");
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        tracker.update();
        shows("-");
        fight(cow, 20);
        shows("Cow 20");
        fight(boss, 25);
        kill(boss);
        shows("Cow 20");
        // Another boss's bar changes nothing.
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(78);
        fight(boss(77), 24);
        shows("Boss 24");
    }

    @Test public void bossesShowHereWhenTheGamesBarIsTurnedOff()
    {
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        when(client.getVarbitValue(VarbitID.HPBAR_HUD_BOSS_DISABLED)).thenReturn(1);
        fight(boss(77), 24);
        shows("Boss 24");
    }

    @Test public void vanguardsAreLeftToTheGame()
    {
        NPC cow = npc("Cow");
        fight(cow, 21);
        for (int id : new int[]{NpcID.RAIDS_VANGUARD_DORMANT, NpcID.RAIDS_VANGUARD_WALKING,
            NpcID.RAIDS_VANGUARD_MELEE, NpcID.RAIDS_VANGUARD_RANGED, NpcID.RAIDS_VANGUARD_MAGIC, -1})
        {
            NPC vanguard = npc("Vanguard");
            when(vanguard.getId()).thenReturn(id);
            fight(vanguard, 20);
            shows("Cow 21");
            kill(vanguard);
            tracker.update();
            shows("Cow 21");
        }
    }

    @Test public void unknownMaximumShowsAPercentageUntilRuneLiteKnowsIt()
    {
        NPC cow = npc("Cow");
        when(npcs.getHealth(5)).thenReturn(null);
        fight(cow, 14);
        assertEquals(-1, tracker.get().max);
        assertEquals(48, tracker.get().percent);
        when(npcs.getHealth(5)).thenReturn(600);
        tracker.update();
        assertEquals(600, tracker.get().max);
        assertEquals(290, tracker.get().hp);
    }

    /** New enemies after a game update, and ones that are only half there while they appear or vanish. */
    @Test public void enemiesWithMissingOrWrongInformationNeverBreakAnything()
    {
        NPCComposition unnamed = mock(NPCComposition.class);
        when(unnamed.getId()).thenReturn(-1);
        String[] unnameable = {null, "null", "", "<col=ff0000></col>", "\u00a0"};
        String[] names = {"New enemy", "\u2603 A name far too long for any health bar at any width"};
        for (String name : unnameable) odd(name, unnamed, false);
        for (String name : names) for (NPCComposition form : new NPCComposition[]{null, unnamed}) odd(name, form, true);
        // The next normal enemy works as always.
        tracker.clear();
        when(npcs.getHealth(anyInt())).thenReturn(30);
        fight(npc("Cow"), 21);
        shows("Cow 21");
    }

    /** A boat's health is on a hidden NPC. The game gives NPCs without a name the text "null" instead. */
    @Test public void aBoatIsNoEnemy()
    {
        NPC cow = npc("Cow"), boat = npc("null");
        when(boat.getId()).thenReturn(NpcID.BOAT_HP_NPC_SMALL);
        when(npcs.getHealth(anyInt())).thenReturn(30);
        fight(boat, 30);
        shows("-");
        fight(cow, 21);
        on(boat);
        tracker.onHit(boat, 5, true);
        tracker.update();
        tracker.onDeath(boat);
        tracker.update();
        shows("Cow 21");
        // Players can have any name.
        Player other = mock(Player.class);
        when(other.getName()).thenReturn("null");
        fight(other, 21);
        assertEquals("null", tracker.get().name);
    }

    /** Fights and kills an enemy without an ID, with every kind of maximum health and health bar. */
    private void odd(String name, NPCComposition form, boolean named)
    {
        NPC odd = npc(name);
        when(odd.getId()).thenReturn(-1);
        when(odd.getComposition()).thenReturn(form);
        when(odd.getTransformedComposition()).thenReturn(form);
        int[][] bars = {{-1, -1}, {0, 0}, {0, 30}, {1, 1}, {15, 30}, {30, 30}, {31, 30}, {-5, 30}, {5, 0}, {254, 255}};
        for (Integer max : new Integer[]{null, 0, -1, 1, 30, 100_000})
        {
            when(npcs.getHealth(anyInt())).thenReturn(max);
            for (int[] bar : bars)
            {
                tracker.clear();
                when(odd.getHealthRatio()).thenReturn(bar[0]);
                when(odd.getHealthScale()).thenReturn(bar[1]);
                on(odd);
                tracker.onHit(odd, 5, true);
                tracker.update();
                TargetTracker.Entry entry = tracker.get();
                assertEquals(named && bar[1] > 0 && bar[0] >= 0 && bar[0] <= bar[1], entry != null);
                draw(entry);
                if (entry != null)
                {
                    assertTrue(entry.percent >= 0 && entry.percent <= 100);
                    assertTrue(entry.health() >= 0 && entry.health() <= 1);
                }
                tracker.onDeath(odd);
                tracker.update();
                draw(tracker.get());
            }
        }
    }

    private static void draw(TargetTracker.Entry entry)
    {
        for (Look look : Look.values())
        {
            BarStyle style = new BarStyle(new EnemyHealthConfig()
            {
                @Override public Look barStyle() { return look; }
                @Override public HealthDisplay healthDisplay() { return HealthDisplay.BOTH; }
            });
            Point fill = entry == null ? null : TargetStrip.fill(entry, style, 0);
            assertNotNull(BarOverlay.paint(entry, fill, style));
        }
    }

    @Test public void talkingToSomeoneShowsNothingAndLoggingOutForgets()
    {
        NPC banker = npc("Banker"), cow = npc("Cow");
        on(banker);
        ticks(3);
        shows("-");
        fight(cow, 21);
        when(client.getLocalPlayer()).thenReturn(null);
        tracker.update();
        shows("-");
    }

    /** One game tick is 30 game cycles. */
    private int cycle = 1000;

    private void tickTo(Actor actor, int hp)
    {
        cycle += 30;
        when(client.getGameCycle()).thenReturn(cycle);
        fight(actor, hp);
    }

    /** What an enemy had before the hit that is still shown, out of 30. The same as its health without one. */
    private void hitFrom(int expected)
    {
        assertEquals(expected, tracker.get().damage(cycle) * 30, 0.001);
    }

    @Test public void aHitIsShownFromTheHealthBeforeItUntilItRunsOut()
    {
        NPC cow = npc("Cow");
        tickTo(cow, 28);
        hitFrom(28);
        tickTo(cow, 20);
        hitFrom(28);
        // The next readings are the same, and the damage still waits and then goes.
        tickTo(cow, 20);
        hitFrom(28);
        tickTo(cow, 20);
        hitFrom(28);
        tickTo(cow, 20);
        hitFrom(20);
        tickTo(cow, 12);
        hitFrom(20);
        // Two ticks later is a hit of its own, and one tick later belongs to the same hit.
        tickTo(cow, 12);
        tickTo(cow, 9);
        hitFrom(12);
        tickTo(cow, 7);
        hitFrom(12);
        // Healing covers the damage again.
        tickTo(cow, 10);
        hitFrom(12);
        tickTo(cow, 30);
        hitFrom(30);
        tickTo(cow, 25);
        hitFrom(30);
    }

    @Test public void theFirstHitAndAKillInOneHitCountToo()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp");
        on(cow);
        tracker.onHit(cow, 6, true);
        // Someone else's target.
        tracker.onHit(rat, 9, false);
        tickTo(cow, 24);
        hitFrom(30);
        on(rat);
        tracker.onHit(rat, 30, true);
        kill(rat);
        shows("Rat 0");
        hitFrom(30);
        // Damaged by somebody else before the player got there. Only this tick's hit counts.
        on(imp);
        tickTo(imp, -1);
        tracker.onHit(imp, 4, true);
        tickTo(imp, 15);
        hitFrom(19);
        // A hit on the enemy before it says nothing about the new one.
        on(cow);
        tickTo(cow, -1);
        NPC elf = npc("Elf");
        tracker.onHit(cow, 5, true);
        on(elf);
        tickTo(elf, 15);
        hitFrom(15);
    }

    private void idle()
    {
        cycle += 30;
        when(client.getGameCycle()).thenReturn(cycle);
        on(null);
        tracker.update();
    }

    @Test public void onlyFreshHealthMakesAHit()
    {
        NPC cow = npc("Cow");
        tracker.setSeconds(0);
        tickTo(cow, 28);
        // Still in the air when the player turned away.
        hp(cow, 21);
        idle();
        hitFrom(28);
        for (int i = 0; i < 10; i++) idle();
        // Lost while nobody looked.
        tickTo(cow, 9);
        hitFrom(9);
        tickTo(cow, 5);
        hitFrom(9);
    }

    @Test public void anotherMaximumIsNoHit()
    {
        NPC cow = npc("Cow");
        when(npcs.getHealth(5)).thenReturn(600);
        tickTo(cow, 14);
        double before = tracker.get().health();
        // The same bar as a rounded percentage is a little lower.
        when(npcs.getHealth(5)).thenReturn(null);
        tickTo(cow, 14);
        TargetTracker.Entry now = tracker.get();
        assertTrue(before > now.health());
        assertEquals(now.health(), now.damage(cycle), 0);
        // Without a known maximum, the percentage does the same job.
        tickTo(cow, 7);
        assertEquals(0.48, tracker.get().damage(cycle), 0.001);
    }

    @Test public void otherEnemiesThatGetHitWaitForTheTarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        // An area attack hits both.
        for (int hp = 20; hp > 0; hp -= 5)
        {
            hp(rat, hp);
            tracker.onHit(rat, 5, true);
            tracker.onHit(cow, 1, true);
            tracker.update();
            shows("Cow 21");
        }
        kill(rat);
        tracker.update();
        shows("Cow 21");
    }

    /** One hit, and the health it leaves. */
    private void hit(NPC npc, int amount, int hp, boolean mine)
    {
        hp(npc, hp);
        tracker.onHit(npc, amount, mine);
    }

    @Test public void withoutATargetTheLastEnemyHitIsShown()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp");
        when(client.getGameCycle()).thenReturn(cycle);
        on(null);
        // Somebody else's cannon.
        hit(cow, 5, 25, false);
        tracker.update();
        shows("-");
        hit(cow, 5, 20, true);
        tracker.update();
        shows("Cow 20");
        hitFrom(25);
        hit(rat, 3, 27, true);
        tracker.update();
        shows("Rat 27");
        // Without more hits it keeps its health until the time is up, counted from the last hit.
        ticks(HOLD - 1);
        shows("Rat 27");
        hit(rat, 3, 24, true);
        tracker.update();
        ticks(HOLD - 1);
        shows("Rat 24");
        tracker.update();
        shows("-");
        // Killed in one hit.
        hit(imp, 30, 0, true);
        kill(imp);
        tracker.update();
        shows("Imp 0");
        hitFrom(30);
        ticks(HOLD);
        shows("-");
    }

    @Test public void anAttackOnAGroupStaysWithTheSameEnemy()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp");
        on(null);
        hit(rat, 1, 29, true);
        tracker.update();
        for (NPC[] order : new NPC[][]{{cow, rat, imp}, {rat, imp, cow}, {imp, cow, rat}})
        {
            for (NPC npc : order) hit(npc, 1, 20, true);
            tracker.update();
            shows("Rat 20");
        }
        // Once it isn't hit anymore, the others get their turn.
        hit(cow, 1, 19, true);
        tracker.update();
        shows("Cow 19");
    }

    @Test public void theTargetComesFirstOnceTheFightStarts()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), banker = npc("Banker");
        // Clicked, but not hit yet. The same goes for talking to someone.
        for (NPC other : new NPC[]{cow, banker})
        {
            tracker.clear();
            on(other);
            hit(rat, 5, 25, true);
            tracker.update();
            shows("Rat 25");
        }
        fight(cow, 28);
        shows("Cow 28");
        hit(rat, 5, 20, true);
        tracker.update();
        shows("Cow 28");
        // A dead target gives way when the player is no longer on it.
        kill(cow);
        hit(rat, 5, 15, true);
        tracker.update();
        shows("Cow 0");
        on(null);
        hit(rat, 5, 10, true);
        tracker.update();
        shows("Rat 10");
    }

    @Test public void hitsNeverBringUpPlayersVanguardsBoatsOrBossesWithTheGamesBar()
    {
        Player other = mock(Player.class);
        when(other.getName()).thenReturn("Rival");
        hp(other, 20);
        NPC vanguard = npc("Vanguard"), boat = npc("null"), boss = boss(77);
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        on(null);
        for (Actor actor : new Actor[]{other, vanguard, boat, boss})
        {
            hp(actor, 20);
            tracker.onHit(actor, 5, true);
            tracker.update();
            shows("-");
        }
        // They don't hide an enemy that was hit along with them.
        NPC cow = npc("Cow");
        hit(cow, 5, 25, true);
        for (Actor actor : new Actor[]{other, vanguard, boss}) tracker.onHit(actor, 5, true);
        tracker.update();
        shows("Cow 25");
        // The game's bar can come a moment later.
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(-1);
        hit(boss, 5, 20, true);
        tracker.update();
        shows("Boss 20");
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        tracker.update();
        shows("-");
    }
}
