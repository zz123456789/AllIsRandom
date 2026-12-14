package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientSetup
{
    private ClientSetup() {}

    @SubscribeEvent
    public static void registerBowProperties(FMLClientSetupEvent event)
    {
        // BowItem subclasses do not inherit the vanilla bow's model predicates.
        event.enqueueWork(() -> {
            ItemStack vanillaBow = new ItemStack(Items.BOW);
            for (String name : new String[] { "pulling", "pull" })
            {
                ResourceLocation id = new ResourceLocation(name);
                ItemProperties.register(ModItems.RANDOM_BOW.get(), id, ItemProperties.getProperty(vanillaBow, id));
            }
        });
    }
}
