package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

// Client-side entrypoint: matrix capture for the time-stop screen, the music
// suppression tick and nothing else - all render swaps live in mixins.
public class AllIsRandomFabricClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        WatchNetworkClient.register();
        // Captures the view/projection matrices once per frame (see TimeStopCapture).
        WorldRenderEvents.END.register(TimeStopCapture::onRenderEnd);

        // Music bookkeeping: clears the random-song flag when our pick finishes
        // and keeps vanilla from layering a second song on top while it plays.
        ClientTickEvents.END_CLIENT_TICK.register(client ->
        {
            MusicSwitcher.clientTick();
            HelmetDisguise.clientTick();
        });

        RandomArmorRenderer armor = new RandomArmorRenderer();
        ArmorRenderer.register(armor, ModItems.RANDOM_HELMET, ModItems.RANDOM_CHESTPLATE,
                ModItems.RANDOM_LEGGINGS, ModItems.RANDOM_BOOTS);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener()
        {
            public ResourceLocation getFabricId() { return new ResourceLocation(AllIsRandom.MODID, "armor_models"); }
            public void onResourceManagerReload(ResourceManager manager) { armor.resetModels(); }
        });

        ItemProperties.register(ModItems.RANDOM_BOW, new ResourceLocation("pull"),
                (stack, level, entity, seed) -> entity != null && entity.getUseItem() == stack
                        ? (stack.getUseDuration() - entity.getUseItemRemainingTicks()) / 20.0F : 0.0F);
        ItemProperties.register(ModItems.RANDOM_BOW, new ResourceLocation("pulling"),
                (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack
                        ? 1.0F : 0.0F);
    }
}
