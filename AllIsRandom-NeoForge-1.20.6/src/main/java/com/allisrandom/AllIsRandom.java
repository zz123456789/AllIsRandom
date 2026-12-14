package com.allisrandom;

import com.allisrandom.event.ModEvents;
import com.allisrandom.watch.WatchNetwork;
import com.allisrandom.watch.WatchSessions;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(AllIsRandom.MODID)
public class AllIsRandom
{
    // Define mod id in a common place for everything to reference
    public static final String MODID = "all_is_random";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();

    public AllIsRandom(IEventBus modEventBus, ModContainer modContainer)
    {
        // Register the Deferred Registers to the mod event bus so blocks, items and tabs get registered
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModAttributes.ATTRIBUTES.register(modEventBus);

        // NOTE: do NOT call NeoForge.EVENT_BUS.register(this) here. This class has no
        // @SubscribeEvent methods (all game-event listeners live in ModEvents, registered
        // in commonSetup below), and the NeoForge event bus throws
        // IllegalArgumentException for listener-less registration instead of ignoring it.

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(WatchNetwork::register);
        NeoForge.EVENT_BUS.register(WatchSessions.class);

        // Register our mod's config so NeoForge can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        LOGGER.info("All Is Random mod initialized.");
    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        // Register our combat / block event handlers only after every mod has loaded.
        // The Random Sword's LivingDamageEvent handler uses EventPriority.LOWEST so it
        // runs after L2DamageTracker's own handler (which would otherwise overwrite
        // our random damage with its own computed value).
        NeoForge.EVENT_BUS.register(ModEvents.class);
    }
}
