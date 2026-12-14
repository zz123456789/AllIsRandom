package com.allisrandom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

// Configuration for All Is Random (Fabric has no config API, so a plain JSON
// file in the config folder is used; values are read live via the fields).
public class Config
{
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Cooldowns in ticks (20 ticks = 1 second).
    public static int RANDOM_GIVER_COOLDOWN = 20;
    public static int RANDOM_WAND_COOLDOWN = 20;
    public static int RANDOM_EGG_COOLDOWN = 20;
    public static int WATCH_TIMEOUT_SECONDS = 60;

    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("all_is_random.json");

    public static void load()
    {
        if (Files.exists(PATH))
        {
            try (Reader reader = Files.newBufferedReader(PATH))
            {
                Data data = GSON.fromJson(reader, Data.class);
                if (data != null)
                {
                    RANDOM_GIVER_COOLDOWN = Math.max(0, Math.min(200, data.randomGiverCooldown));
                    RANDOM_WAND_COOLDOWN = Math.max(0, Math.min(200, data.randomWandCooldown));
                    RANDOM_EGG_COOLDOWN = Math.max(0, Math.min(200, data.randomEggCooldown));
                    WATCH_TIMEOUT_SECONDS = Math.max(1, Math.min(3600, data.watchTimeoutSeconds));
                }
            }
            catch (IOException | JsonParseException e)
            {
                AllIsRandom.LOGGER.warn("All Is Random: failed to read config, using defaults", e);
                return; // Preserve the original file so the user can repair it.
            }
        }
        save();
    }

    public static void save()
    {
        Data data = new Data();
        data.randomGiverCooldown = RANDOM_GIVER_COOLDOWN;
        data.randomWandCooldown = RANDOM_WAND_COOLDOWN;
        data.randomEggCooldown = RANDOM_EGG_COOLDOWN;
        data.watchTimeoutSeconds = WATCH_TIMEOUT_SECONDS;
        try
        {
            Files.createDirectories(PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(PATH))
            {
                GSON.toJson(data, writer);
            }
        }
        catch (IOException e)
        {
            AllIsRandom.LOGGER.warn("All Is Random: failed to write config", e);
        }
    }

    private static class Data
    {
        public int randomGiverCooldown = 20;
        public int randomWandCooldown = 20;
        public int randomEggCooldown = 20;
        public int watchTimeoutSeconds = 60;
    }
}
