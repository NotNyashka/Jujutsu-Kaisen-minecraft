package com.cursedtech.config;

import com.cursedtech.CursedTech;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/cursedtech.json - created with defaults on first launch. */
public final class ModConfig {
    /** Logging out while locked in a domain counts as death. */
    public boolean logoutKills = true;
    /** Losing connection (timeout) while locked in also counts as death. */
    public boolean timeoutKills = true;
    /** Barrier durability against attacks from outside. */
    public float barrierHp = 60f;
    /** Owner burnout after the domain ends (techniques locked), ticks. */
    public int burnoutTicks = 300;
    /** Malevolent Shrine damage per second to an unarmored target. */
    public float shrineDps = 3.5f;
    /** Cooldown put on every technique after switching character, ticks. */
    public int switchPenaltyTicks = 200;
    /** Minimum time between character switches, ticks. */
    public int switchCooldownTicks = 1200;
    /** Operators (permission level 2+) pass through barriers like creative players. */
    public boolean opsIgnoreBarrier = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance = new ModConfig();

    public static ModConfig get() {
        return instance;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("cursedtech.json");
        try {
            if (Files.exists(path)) {
                try (Reader r = Files.newBufferedReader(path)) {
                    ModConfig c = GSON.fromJson(r, ModConfig.class);
                    if (c != null) instance = c;
                }
            }
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path)) {
                GSON.toJson(instance, w);
            }
        } catch (Exception e) {
            CursedTech.LOGGER.warn("Could not read {}, using defaults", path, e);
        }
    }
}
