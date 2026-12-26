package com.enemyhealth;

import java.awt.Point;
import java.awt.Rectangle;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InterfaceID.Toplevel;
import net.runelite.api.gameval.InterfaceID.ToplevelOsrsStretch;
import net.runelite.api.gameval.InterfaceID.ToplevelPreEoc;
import net.runelite.api.widgets.Widget;

/** Where the bar goes until the player moves it. Reads the game's own layout and changes nothing. */
final class BarPlacement
{
    private static final int ACTION_WIDTH = 200, ACTION_HEIGHT = 16;

    private BarPlacement() {}

    /** Top-left corner for an overlay of this size, or null while the interface is loading. */
    static Point find(Client client, int width, int height)
    {
        Widget frame, map;
        if (!client.isResized())
        {
            frame = client.getWidget(Toplevel.GAMEFRAME);
            map = client.getWidget(Toplevel.MAPCONTAINER);
        }
        else if (client.getTopLevelInterfaceId() == InterfaceID.TOPLEVEL_PRE_EOC)
        {
            frame = client.getWidget(ToplevelPreEoc.GAMEFRAME);
            map = client.getWidget(ToplevelPreEoc.MAP_CONTAINER);
        }
        else
        {
            frame = client.getWidget(ToplevelOsrsStretch.GAMEFRAME);
            map = client.getWidget(ToplevelOsrsStretch.MAP_CONTAINER);
        }
        if (frame == null || map == null) return null;
        return place(frame.getBounds(), map.getBounds(), width, height);
    }

    static Point place(Rectangle frame, Rectangle map, int width, int height)
    {
        if (frame.isEmpty()) return null;
        // With room above the game, put the current target over the minimap, ending at its right edge.
        if (frame.y >= height) return new Point(Math.max(0, frame.x + frame.width - width), frame.y - height);
        // Otherwise stay at the top, beside the minimap. Three enemies just fit there in fixed mode.
        int x = Math.max(frame.x, map.x - width), y = Math.max(frame.y, map.y);
        // In a narrow window, leave the game's action text in the top-left corner readable.
        return new Point(x, x < frame.x + ACTION_WIDTH ? y + ACTION_HEIGHT : y);
    }
}
