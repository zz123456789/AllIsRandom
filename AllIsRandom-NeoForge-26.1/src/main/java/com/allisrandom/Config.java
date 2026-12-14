package com.allisrandom;

import net.neoforged.neoforge.common.ModConfigSpec;

// Configuration for All Is Random.
// Values are read live via .get(), so no reload handling is needed.
public class Config
{
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue RANDOM_GIVER_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Giver uses.")
            .defineInRange("randomGiverCooldown", 20, 0, 200);

    public static final ModConfigSpec.IntValue RANDOM_WAND_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Shell uses.")
            .defineInRange("randomWandCooldown", 20, 0, 200);

    public static final ModConfigSpec.IntValue RANDOM_EGG_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Spawn Egg uses.")
            .defineInRange("randomEggCooldown", 20, 0, 200);

    public static final ModConfigSpec.IntValue WATCH_TIMEOUT_SECONDS = BUILDER
            .comment("Maximum duration in real seconds for a LAN or dedicated-server pocket watch session.")
            .defineInRange("watchTimeoutSeconds", 60, 1, 3600);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
