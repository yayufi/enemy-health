package com.enemyhealth;

import java.awt.Point;
import java.awt.Rectangle;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InterfaceID.Toplevel;
import net.runelite.api.gameval.InterfaceID.ToplevelOsrsStretch;
import net.runelite.api.gameval.InterfaceID.ToplevelPreEoc;
import net.runelite.api.widgets.Widget;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class BarPlacementTest
{
    private static final int ONE = 172, THREE = 516;

    private static Point place(Rectangle frame, Rectangle map, int width)
    {
        return BarPlacement.place(frame, map, width, 36);
    }

    @Test public void sitsOverTheMinimapWhenThereIsRoomAboveTheGame()
    {
        Rectangle frame = new Rectangle(441, 252, 765, 503), map = new Rectangle(957, 256, 249, 163);
        assertEquals(new Point(1206 - ONE, 216), place(frame, map, ONE));
        assertEquals(new Point(1206 - THREE, 216), place(frame, map, THREE));
    }

    @Test public void staysBesideTheMinimapWithoutRoomAbove()
    {
        Rectangle screen = new Rectangle(1920, 1009), map = new Rectangle(1709, 0, 211, 173);
        assertEquals(new Point(1709 - ONE, 0), place(screen, map, ONE));
        assertEquals(new Point(1709 - THREE, 0), place(screen, map, THREE));
    }

    @Test public void fitsBesideTheMinimapInFixedMode()
    {
        Rectangle frame = new Rectangle(765, 503), map = new Rectangle(516, 4, 249, 163);
        assertEquals(new Point(516 - ONE, 4), place(frame, map, ONE));
        // Three reach the left side, so they go under the game's action text.
        assertEquals(new Point(0, 20), place(frame, map, THREE));
    }

    @Test public void readsTheLayoutInUseAndWaitsForItToLoad()
    {
        Client client = mock(Client.class);
        assertNull(BarPlacement.find(client, THREE, 36));
        int[][] ids = {{Toplevel.GAMEFRAME, Toplevel.MAPCONTAINER},
            {ToplevelOsrsStretch.GAMEFRAME, ToplevelOsrsStretch.MAP_CONTAINER},
            {ToplevelPreEoc.GAMEFRAME, ToplevelPreEoc.MAP_CONTAINER}};
        for (int i = 0; i < ids.length; i++)
        {
            Widget frame = mock(Widget.class), map = mock(Widget.class);
            when(frame.getBounds()).thenReturn(new Rectangle(100 * i, 100, 765, 503));
            when(map.getBounds()).thenReturn(new Rectangle(100 * i + 516, 104, 249, 163));
            when(client.getWidget(ids[i][0])).thenReturn(frame);
            when(client.getWidget(ids[i][1])).thenReturn(map);
        }
        assertEquals(new Point(249, 64), BarPlacement.find(client, THREE, 36));
        when(client.isResized()).thenReturn(true);
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
        assertEquals(new Point(349, 64), BarPlacement.find(client, THREE, 36));
        when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
        assertEquals(new Point(449, 64), BarPlacement.find(client, THREE, 36));
    }
}
