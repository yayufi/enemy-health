package com.enemyhealth;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.runelite.client.config.ConfigManager;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Reads the settings through RuneLite's own config manager, with only the settings file replaced. */
public class SettingsTest
{
    private static final String PACKAGE = "net.runelite.client.config.";
    /** The saved settings of this plugin, without "enemyhealth." in front. */
    private final Map<String, String> file = new HashMap<>();

    /** What RuneLite does when it starts: every setting without a saved value gets its default saved. */
    private EnemyHealthConfig start() throws Exception
    {
        ConfigManager manager = mock(ConfigManager.class, CALLS_REAL_METHODS);
        Constructor<?> reader = Class.forName(PACKAGE + "ConfigInvocationHandler").getDeclaredConstructor(ConfigManager.class);
        reader.setAccessible(true);
        set(manager, "handler", reader.newInstance(manager));
        set(manager, "configProfile", mock(Class.forName(PACKAGE + "ConfigData"),
            i -> i.getMethod().getName().equals("getProperty") ? file.get(((String) i.getArgument(0)).substring(12)) : null));
        doAnswer(i -> file.put(i.getArgument(1), i.getArgument(2)))
            .when(manager).setConfiguration(eq("enemyhealth"), anyString(), anyString());
        doAnswer(i -> file.remove((String) i.getArgument(1))).when(manager).unsetConfiguration(eq("enemyhealth"), anyString());
        EnemyHealthConfig config = manager.getConfig(EnemyHealthConfig.class);
        manager.setDefaultConfiguration(config, false);
        return config;
    }

    private static void set(ConfigManager manager, String name, Object value) throws Exception
    {
        Field field = ConfigManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(manager, value);
    }

    /** What the checkboxes of 1.0.2 become, by thin style, current health, max health and percentage. */
    @Test public void choicesFromOldVersionsCarryOver() throws Exception
    {
        String[] keys = {"thinStyle", "showCurrentHealth", "showMaxHealth", "showPercentage"};
        Object[][] all = {
            {"true true true false", Look.THIN, HealthDisplay.HITPOINTS},
            {"false true true false", Look.THICK, HealthDisplay.HITPOINTS},
            {"true true true true", Look.THIN, HealthDisplay.BOTH},
            {"true true false false", Look.THIN, HealthDisplay.HITPOINTS},
            {"true false true false", Look.THIN, HealthDisplay.HITPOINTS},
            {"false false false true", Look.THICK, HealthDisplay.PERCENT},
            {"true false false false", Look.THIN, HealthDisplay.NONE},
            // 1.0.1 had no such style setting, and new players have nothing saved.
            {"- true true true", Look.THIN, HealthDisplay.BOTH},
            {"- - - -", Look.THIN, HealthDisplay.HITPOINTS},
        };
        for (Object[] one : all)
        {
            file.clear();
            String[] values = ((String) one[0]).split(" ");
            for (int i = 0; i < 4; i++) if (!values[i].equals("-")) file.put(keys[i], values[i]);
            EnemyHealthConfig config = start();
            assertEquals(one[0] + "", one[1], config.barStyle());
            assertEquals(one[0] + "", one[2], config.healthDisplay());
            for (int i = 0; i < 4; i++) if (!values[i].equals("-")) assertEquals(values[i], file.get(keys[i]));

            // A later choice stays.
            file.put("barStyle", one[1] == Look.THIN ? "THICK" : "THIN");
            file.put("healthDisplay", one[2] == HealthDisplay.PERCENT ? "BOTH" : "PERCENT");
            config = start();
            assertNotEquals(one[1], config.barStyle());
            assertNotEquals(one[2], config.healthDisplay());
        }
    }

    /** A test build had a third style. */
    @Test public void anUnknownStyleBecomesTheDefault() throws Exception
    {
        file.put("barStyle", "NATIVE");
        assertEquals(Look.THIN, start().barStyle());
        assertEquals("THIN", file.get("barStyle"));
    }
}
