package com.allisrandom;

import com.allisrandom.event.ModEvents;
import com.allisrandom.watch.WatchNetwork;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModEntities;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotTypePreset;
import top.theillusivec4.curios.api.SlotTypeMessage;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(AllIsRandom.MODID)
public class AllIsRandom
{
    // Define mod id in a common place for everything to reference
    public static final String MODID = "all_is_random";
    // Directly reference a slf4j logger
    private static final Logger LOGGER = LogUtils.getLogger();

    public AllIsRandom()
    {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the Deferred Registers to the mod event bus so blocks, items and entities get registered
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModAttributes.ATTRIBUTES.register(modEventBus);

        // Register ourselves for server and other game events we are interested in
        WatchNetwork.register();

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerCuriosSlots);

        // Register our mod's ForgeConfigSpec so that Forge can create and load the config file for us
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        LOGGER.info("All Is Random mod initialized.");
    }

    // Curios on 1.19.2 registers slots through IMC, before the data-driven slot API.
    private void registerCuriosSlots(InterModEnqueueEvent event)
    {
        for (SlotTypePreset preset : new SlotTypePreset[]{SlotTypePreset.HEAD, SlotTypePreset.NECKLACE,
                SlotTypePreset.BACK, SlotTypePreset.BRACELET, SlotTypePreset.RING,
                SlotTypePreset.BELT, SlotTypePreset.CHARM})
        {
            InterModComms.sendTo(CuriosApi.MODID, SlotTypeMessage.REGISTER_TYPE,
                    () -> preset.getMessageBuilder().size(1).cosmetic().build());
        }
        InterModComms.sendTo(CuriosApi.MODID, SlotTypeMessage.REGISTER_TYPE,
                () -> new SlotTypeMessage.Builder("feet").priority(220).size(1).cosmetic().build());
    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        // Register our combat / block event handlers only after every mod has loaded.
        // The Random Sword's LivingDamageEvent handler uses EventPriority.LOWEST so it
        // runs after L2DamageTracker's own handler (which would otherwise overwrite
        // our random damage with its own computed value).
        MinecraftForge.EVENT_BUS.register(ModEvents.class);
    }
}
