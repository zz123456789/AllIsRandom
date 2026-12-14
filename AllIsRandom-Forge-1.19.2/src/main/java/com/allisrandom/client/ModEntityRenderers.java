package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModEntities;
import com.allisrandom.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntityRenderers
{
    private ModEntityRenderers()
    {
    }

    @SubscribeEvent
    public static void registerBowProperties(FMLClientSetupEvent event)
    {
        event.enqueueWork(() -> {
            var bow = ModItems.RANDOM_BOW.get();
            ItemProperties.register(bow, new ResourceLocation("pulling"), (stack, level, entity, seed) ->
                    entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F);
            ItemProperties.register(bow, new ResourceLocation("pull"), (stack, level, entity, seed) ->
                    entity != null && entity.getUseItem() == stack ? entity.getTicksUsingItem() / 20.0F : 0.0F);
        });
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event)
    {
        event.registerEntityRenderer(ModEntities.RANDOM_VILLAGER.get(), RandomVillagerRenderer::new);
    }
}
