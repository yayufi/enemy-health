package com.enemyhealth;

import java.util.Arrays;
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

    /** Reads the bar from left to right, as the player sees it. */
    private void shows(String... expected)
    {
        String[] shown = new String[TargetTracker.SLOTS];
        for (int i = 0; i < shown.length; i++)
        {
            TargetTracker.Entry entry = tracker.get(shown.length - 1 - i);
            shown[i] = entry == null ? "-" : entry.name + " " + entry.hp;
        }
        assertEquals(Arrays.asList(expected), Arrays.asList(shown));
    }

    @Test public void everySwitchMovesThePreviousTargetLeftWithTheHealthItHad()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp"), elf = npc("Elf");
        fight(cow, 21);
        shows("-", "-", "Cow 21");
        fight(rat, 14);
        shows("-", "Cow 21", "Rat 14");
        fight(imp, 9);
        shows("Cow 21", "Rat 14", "Imp 9");
        fight(elf, 30);
        shows("Rat 14", "Imp 9", "Elf 30");
    }

    @Test public void goingBackSwapsTheTwoRightAwayWithoutDuplicates()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp");
        fight(cow, 21);
        fight(rat, 14);
        fight(imp, 9);
        // The overhead bars are gone by now, so this has to work from memory.
        hp(cow, -1);
        hp(rat, -1);
        hp(imp, -1);
        on(rat);
        tracker.update();
        shows("Cow 21", "Imp 9", "Rat 14");
        on(cow);
        tracker.update();
        shows("Imp 9", "Rat 14", "Cow 21");
        fight(cow, 17);
        shows("Imp 9", "Rat 14", "Cow 17");
        on(rat);
        tracker.update();
        shows("Imp 9", "Cow 17", "Rat 14");
    }

    @Test public void clickingANewMonsterKeepsTheOldOneInPlaceUntilTheFirstHit()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        on(rat);
        ticks(3);
        shows("-", "-", "Cow 21");
        fight(rat, 28);
        shows("-", "Cow 21", "Rat 28");
    }

    @Test public void aHitAlreadyInTheAirStillCountsButLaterHealthDoesNot()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        fight(rat, 14);
        hp(cow, 12);
        tracker.update();
        shows("-", "Cow 12", "Rat 14");
        ticks(5);
        hp(cow, 30);
        tracker.update();
        shows("-", "Cow 12", "Rat 14");
    }

    @Test public void theTimerStartsWhenThePlayerLeavesATarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        // A long chase without a health bar is still the same fight.
        hp(cow, -1);
        ticks(40);
        shows("-", "-", "Cow 21");
        fight(rat, 14);
        ticks(HOLD - 2);
        shows("-", "Cow 21", "Rat 14");
        tracker.update();
        shows("-", "-", "Rat 14");
        on(null);
        ticks(HOLD - 1);
        shows("-", "-", "Rat 14");
        tracker.update();
        shows("-", "-", "-");
    }

    @Test public void theTimerCanBeLongerShorterOrOff()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        tracker.setSeconds(60);
        fight(cow, 21);
        fight(rat, 14);
        on(null);
        ticks(98);
        shows("-", "Cow 21", "Rat 14");
        // A shorter timer also ends targets that are already older than that.
        tracker.setSeconds(1);
        shows("-", "-", "-");
        tracker.setSeconds(0);
        ticks(5);
        fight(cow, 21);
        fight(rat, 14);
        on(null);
        ticks(10_000);
        shows("-", "Cow 21", "Rat 14");
        tracker.setSeconds(Integer.MAX_VALUE);
        shows("-", "Cow 21", "Rat 14");
        tracker.setSeconds(-1);
        shows("-", "-", "-");
    }

    @Test public void killsMoveLeftAtZeroAndRunOutOldestFirst()
    {
        NPC[] cows = {npc("Cow"), npc("Cow"), npc("Cow")};
        for (int i = 0; i < 3; i++)
        {
            // Dies in one hit, before any health bar was seen.
            on(cows[i]);
            kill(cows[i]);
            ticks(3);
        }
        on(null);
        shows("Cow 0", "Cow 0", "Cow 0");
        ticks(HOLD - 10 + 1);
        shows("-", "Cow 0", "Cow 0");
        ticks(3);
        shows("-", "-", "Cow 0");
        ticks(3);
        shows("-", "-", "-");
    }

    @Test public void aCorpseNeitherRestartsItsTimerNorReturnsAsANewTarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 5);
        kill(cow);
        ticks(HOLD + 5);
        shows("-", "-", "-");
        fight(rat, 14);
        // The old corpse can show its last health again for a moment.
        when(cow.isDead()).thenReturn(false);
        shows("-", "-", "Rat 14");
        kill(rat);
        hp(rat, 14);
        when(rat.isDead()).thenReturn(false);
        ticks(3);
        shows("-", "-", "Rat 0");
        tracker.onDeath(rat);
        on(null);
        ticks(HOLD - 4);
        shows("-", "-", "Rat 0");
        tracker.update();
        shows("-", "-", "-");
    }

    @Test public void aPreviousTargetThatDiesShowsZeroWithoutExtraTime()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 2);
        fight(rat, 14);
        ticks(8);
        kill(cow);
        shows("-", "Cow 0", "Rat 14");
        ticks(3);
        shows("-", "Cow 0", "Rat 14");
        tracker.update();
        shows("-", "-", "Rat 14");
    }

    @Test public void someoneElsesKillIsIgnored()
    {
        NPC cow = npc("Cow"), other = npc("Rat");
        fight(cow, 21);
        kill(other);
        tracker.update();
        shows("-", "-", "Cow 21");
    }

    @Test public void killedJustBeforeTheNextTargetWasPicked()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        on(cow);
        tracker.update();
        on(rat);
        kill(cow);
        tracker.update();
        shows("-", "-", "Cow 0");
        fight(rat, 14);
        shows("-", "Cow 0", "Rat 14");
    }

    @Test public void aNewFormCanGetUpAgain()
    {
        NPC boss = npc("Boss");
        fight(boss, 3);
        kill(boss);
        tracker.update();
        shows("-", "-", "Boss 0");
        NPCComposition form = mock(NPCComposition.class);
        when(form.getId()).thenReturn(6);
        when(form.getStringValue(ParamID.NPC_HP_NAME)).thenReturn("<col=ff0000>Angry\u00a0boss</col>");
        when(boss.getTransformedComposition()).thenReturn(form);
        when(boss.isDead()).thenReturn(false);
        fight(boss, 30);
        shows("-", "-", "Angry boss 30");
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
        shows("-", "-", "Boss 0");
        ticks(2);
        shows("-", "-", "Boss 30");
    }

    @Test public void aMonsterThatLeavesAndComesBackIsTheSameTarget()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), back = npc("Cow");
        fight(cow, 21);
        fight(rat, 14);
        when(back.getIndex()).thenReturn(1);
        fight(back, 20);
        shows("-", "Rat 14", "Cow 20");
        // A respawn takes the same index too, but that is a new fight.
        kill(back);
        tracker.update();
        NPC respawn = npc("Cow");
        when(respawn.getIndex()).thenReturn(1);
        fight(respawn, 29);
        shows("Rat 14", "Cow 0", "Cow 29");
    }

    @Test public void anotherPlayerIsShownButNotRemembered()
    {
        Player rival = mock(Player.class);
        when(rival.getName()).thenReturn("Rival");
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        fight(rival, 10);
        shows("-", "Cow 21", "Rival -1");
        assertEquals(35, tracker.get(0).percent);
        fight(rat, 14);
        shows("-", "Cow 21", "Rat 14");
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
        shows("-", "Cow 21", "Boss 30");
        // The game's bar comes up, also for a boss that is already a previous enemy.
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        tracker.update();
        shows("-", "-", "Cow 21");
        fight(cow, 20);
        shows("-", "-", "Cow 20");
        fight(boss, 25);
        kill(boss);
        shows("-", "-", "Cow 20");
        // Another boss's bar changes nothing.
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(78);
        fight(boss(77), 24);
        shows("-", "Cow 20", "Boss 24");
    }

    @Test public void bossesShowHereWhenTheGamesBarIsTurnedOff()
    {
        when(client.getVarpValue(VarPlayerID.HPBAR_HUD_NPC)).thenReturn(77);
        when(client.getVarbitValue(VarbitID.HPBAR_HUD_BOSS_DISABLED)).thenReturn(1);
        fight(boss(77), 24);
        shows("-", "-", "Boss 24");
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
            shows("-", "-", "Cow 21");
            kill(vanguard);
            tracker.update();
            shows("-", "-", "Cow 21");
        }
    }

    @Test public void unknownMaximumShowsAPercentageAndRoundedBarsAnEstimate()
    {
        NPC cow = npc("Cow");
        when(npcs.getHealth(5)).thenReturn(null);
        fight(cow, 14);
        assertEquals(-1, tracker.get(0).max);
        assertEquals(48, tracker.get(0).percent);
        assertTrue(tracker.get(0).estimated);
        when(npcs.getHealth(5)).thenReturn(600);
        tracker.update();
        assertEquals(600, tracker.get(0).max);
        assertEquals(290, tracker.get(0).hp);
        assertTrue(tracker.get(0).estimated);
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
        shows("-", "-", "Cow 21");
    }

    /** A boat's health is on a hidden NPC. The game gives NPCs without a name the text "null" instead. */
    @Test public void aBoatIsNoEnemy()
    {
        NPC cow = npc("Cow"), boat = npc("null");
        when(boat.getId()).thenReturn(NpcID.BOAT_HP_NPC_SMALL);
        when(npcs.getHealth(anyInt())).thenReturn(30);
        fight(boat, 30);
        shows("-", "-", "-");
        fight(cow, 21);
        on(boat);
        tracker.onHit(boat, 5, true);
        tracker.update();
        tracker.onDeath(boat);
        tracker.update();
        shows("-", "-", "Cow 21");
        // Players can have any name.
        Player other = mock(Player.class);
        when(other.getName()).thenReturn("null");
        fight(other, 21);
        assertEquals("null", tracker.get(0).name);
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
                TargetTracker.Entry entry = tracker.get(0);
                assertEquals(named && bar[1] > 0 && bar[0] >= 0 && bar[0] <= bar[1], entry != null);
                draw(entry);
                if (entry != null)
                {
                    assertTrue(entry.percent >= 0 && entry.percent <= 100);
                    assertTrue(entry.health() >= 0 && entry.health() <= 1);
                }
                tracker.onDeath(odd);
                tracker.update();
                draw(tracker.get(0));
            }
        }
    }

    private static void draw(TargetTracker.Entry entry)
    {
        for (boolean thick : new boolean[]{false, true})
        {
            BarStyle style = new BarStyle(new EnemyHealthConfig()
            {
                @Override public boolean thinBars() { return !thick; }
                @Override public boolean showPercentage() { return true; }
            });
            TargetTracker.Entry[] one = {entry};
            assertNotNull(BarOverlay.paint(one, BarOverlay.fills(one, style, 0), style));
        }
    }

    @Test public void talkingToSomeoneShowsNothingAndLoggingOutForgets()
    {
        NPC banker = npc("Banker"), cow = npc("Cow");
        on(banker);
        ticks(3);
        shows("-", "-", "-");
        fight(cow, 21);
        when(client.getLocalPlayer()).thenReturn(null);
        tracker.update();
        shows("-", "-", "-");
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
    private void hitFrom(int index, int expected)
    {
        assertEquals(expected, tracker.get(index).damage(cycle) * 30, 0.001);
    }

    @Test public void aHitIsShownFromTheHealthBeforeItUntilItRunsOut()
    {
        NPC cow = npc("Cow");
        tickTo(cow, 28);
        hitFrom(0, 28);
        tickTo(cow, 20);
        hitFrom(0, 28);
        // The next readings are the same, and the damage still waits and then goes.
        tickTo(cow, 20);
        hitFrom(0, 28);
        tickTo(cow, 20);
        hitFrom(0, 28);
        tickTo(cow, 20);
        hitFrom(0, 20);
        tickTo(cow, 12);
        hitFrom(0, 20);
        // Two ticks later is a hit of its own, and one tick later belongs to the same hit.
        tickTo(cow, 12);
        tickTo(cow, 9);
        hitFrom(0, 12);
        tickTo(cow, 7);
        hitFrom(0, 12);
        // Healing covers the damage again.
        tickTo(cow, 10);
        hitFrom(0, 12);
        tickTo(cow, 30);
        hitFrom(0, 30);
        tickTo(cow, 25);
        hitFrom(0, 30);
    }

    @Test public void theFirstHitAndAKillInOneHitCountToo()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), imp = npc("Imp");
        on(cow);
        tracker.onHit(cow, 6, true);
        // Someone else's target.
        tracker.onHit(rat, 9, false);
        tickTo(cow, 24);
        hitFrom(0, 30);
        on(rat);
        tracker.onHit(rat, 30, true);
        kill(rat);
        shows("-", "Cow 24", "Rat 0");
        hitFrom(0, 30);
        // Damaged by somebody else before the player got there. Only this tick's hit counts.
        on(imp);
        tickTo(imp, -1);
        tracker.onHit(imp, 4, true);
        tickTo(imp, 15);
        hitFrom(0, 19);
        // A hit on the enemy before it says nothing about the new one.
        on(cow);
        tickTo(cow, -1);
        NPC elf = npc("Elf");
        tracker.onHit(cow, 5, true);
        on(elf);
        tickTo(elf, 15);
        hitFrom(0, 15);
    }

    @Test public void onlyFreshHealthMakesAHitOnAPreviousEnemy()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        tracker.setSeconds(0);
        tickTo(cow, 28);
        tickTo(rat, 30);
        // Still in the air when the player turned to the rat.
        hp(cow, 21);
        tickTo(rat, 30);
        hitFrom(1, 28);
        for (int i = 0; i < 10; i++) tickTo(rat, 30);
        // Lost while nobody looked.
        tickTo(cow, 9);
        hitFrom(0, 9);
        tickTo(cow, 5);
        hitFrom(0, 9);
        tickTo(rat, 30);
        kill(cow);
        hitFrom(1, 9);
    }

    @Test public void anotherMaximumIsNoHit()
    {
        NPC cow = npc("Cow");
        when(npcs.getHealth(5)).thenReturn(600);
        tickTo(cow, 14);
        double before = tracker.get(0).health();
        // The same bar as a rounded percentage is a little lower.
        when(npcs.getHealth(5)).thenReturn(null);
        tickTo(cow, 14);
        TargetTracker.Entry now = tracker.get(0);
        assertTrue(before > now.health());
        assertEquals(now.health(), now.damage(cycle), 0);
        // Without a known maximum, the percentage does the same job.
        tickTo(cow, 7);
        assertEquals(0.48, tracker.get(0).damage(cycle), 0.001);
    }

    /** One barrage. Every enemy with its health after the hit, 5 ticks after the last cast. */
    private void barrage(Actor clicked, Object... hits)
    {
        on(clicked);
        for (int i = 0; i < 4; i++) tickTo(clicked, clicked.getHealthRatio() - 1);
        for (int i = 0; i < hits.length; i += 2)
        {
            NPC npc = (NPC) hits[i];
            int left = (int) hits[i + 1];
            tracker.onHit(npc, 5, true);
            if (left == 0) kill(npc);
            hp(npc, left);
        }
        cycle += 30;
        when(client.getGameCycle()).thenReturn(cycle);
        tracker.update();
    }

    @Test public void aBarrageFillsTheFreePlacesAndKeepsThem()
    {
        NPC a = npc("A"), b = npc("B"), c = npc("C"), d = npc("D"), e = npc("E");
        barrage(a, d, 20, b, 21, a, 22, c, 23);
        shows("B 21", "D 20", "A 22");
        for (int i = 0; i < 3; i++) hitFrom(i, tracker.get(i).hp + 5);
        // The same ones stay, whatever order the hits come in.
        barrage(a, e, 25, c, 18, b, 16, a, 17, d, 15);
        shows("B 16", "D 15", "A 17");
        for (int i = 0; i < 3; i++) hitFrom(i, tracker.get(i).hp + 5);
        // One splash keeps its place, a second one gives it away.
        barrage(a, c, 13, b, 11, a, 12);
        shows("B 11", "D 15", "A 12");
        barrage(a, c, 8, b, 6, a, 7);
        shows("B 6", "C 8", "A 7");
        // Clicking another one swaps it with the current enemy, like before.
        fight(c, 8);
        shows("B 6", "A 7", "C 8");
    }

    @Test public void barragedEnemiesShowTheirDeathAndMakeRoom()
    {
        NPC a = npc("A"), b = npc("B"), c = npc("C"), d = npc("D"), e = npc("E");
        // C dies to its very first hit.
        barrage(a, a, 20, b, 5, c, 0);
        shows("C 0", "B 5", "A 20");
        barrage(a, a, 15, b, 0, d, 9);
        shows("C 0", "B 0", "A 15");
        // C has been dead for two casts, so a living enemy takes its place. A new kill replaces nothing.
        barrage(a, a, 10, e, 0, d, 4);
        shows("D 4", "B 0", "A 10");
    }

    @Test public void areaAttacksLeavePlayersVanguardsAndOthersHitsAlone()
    {
        NPC cow = npc("Cow"), rat = npc("Rat"), vanguard = npc("Vanguard");
        Player rival = mock(Player.class);
        when(rival.getName()).thenReturn("Rival");
        when(vanguard.getId()).thenReturn(NpcID.RAIDS_VANGUARD_MAGIC);
        fight(cow, 21);
        for (Actor actor : new Actor[]{rat, rival, vanguard}) hp(actor, 10);
        tracker.onHit(rat, 5, false);
        tracker.onHit(rival, 5, true);
        tracker.onHit(vanguard, 5, true);
        tracker.update();
        shows("-", "-", "Cow 21");
        // Without a target, like with a cannon, the enemy that was hit is the current one.
        tracker.clear();
        on(null);
        tracker.onHit(rat, 5, true);
        tracker.update();
        shows("-", "-", "Rat 10");
    }

    @Test public void hittingAPreviousEnemyAgainKeepsItUpToDate()
    {
        NPC cow = npc("Cow"), rat = npc("Rat");
        fight(cow, 21);
        fight(rat, 14);
        when(client.getGameCycle()).thenReturn(cycle);
        ticks(9);
        hp(cow, 12);
        tracker.onHit(cow, 4, true);
        tracker.update();
        shows("-", "Cow 12", "Rat 14");
        hitFrom(1, 16);
        // And its timer starts over.
        ticks(HOLD - 1);
        shows("-", "Cow 12", "Rat 14");
        tracker.update();
        shows("-", "-", "Rat 14");
    }
}
