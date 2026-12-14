package com.allisrandom;

import net.minecraftforge.common.ForgeConfigSpec;

// Configuration for All Is Random.
// Values are read live via .get(), so no reload handling is needed.
public class Config
{
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.IntValue RANDOM_GIVER_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Giver uses.")
            .defineInRange("randomGiverCooldown", 20, 0, 200);

    public static final ForgeConfigSpec.IntValue RANDOM_WAND_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Shell uses.")
            .defineInRange("randomWandCooldown", 20, 0, 200);

    public static final ForgeConfigSpec.IntValue RANDOM_EGG_COOLDOWN = BUILDER
            .comment("Cooldown in ticks (20 ticks = 1 second) between Random Spawn Egg uses.")
            .defineInRange("randomEggCooldown", 20, 0, 200);

    public static final ForgeConfigSpec.IntValue WATCH_TIMEOUT_SECONDS = BUILDER
            .comment("Maximum real-time seconds for a shared pocket-watch freeze on LAN and dedicated servers.")
            .defineInRange("watchTimeoutSeconds", 60, 5, 600);

    public static final ForgeConfigSpec SPEC = BUILDER.build();
}
