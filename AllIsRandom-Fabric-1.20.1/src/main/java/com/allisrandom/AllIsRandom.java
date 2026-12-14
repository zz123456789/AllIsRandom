package com.allisrandom;

import com.allisrandom.event.ModEvents;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;

// Fabric entrypoint. The class name matches the other ports so shared code
// can reference AllIsRandom.MODID unchanged.
public class AllIsRandom implements ModInitializer
{
    // Define mod id in a common place for everything to reference
    public static final String MODID = "all_is_random";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize()
    {
        // Simple JSON config (Fabric has no config API).
        Config.load();

        // Register block first: the Random BlockItem needs it.
        ModBlocks.register();
        ModItems.register();
        ModCreativeTabs.register();
        ModAttributes.register();

        // Random Boots walk effect and player cleanup hooks (Fabric events).
        ModEvents.register();
        com.allisrandom.watch.WatchSessions.register();

        LOGGER.info("All Is Random mod initialized.");
    }
}
