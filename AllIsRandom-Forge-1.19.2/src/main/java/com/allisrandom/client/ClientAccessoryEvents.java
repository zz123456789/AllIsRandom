package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModAttributes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Small HUD extension for the vanilla 3x3 crafting table screen. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientAccessoryEvents
{
    private ClientAccessoryEvents()
    {
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event)
    {
        if (!(event.getScreen() instanceof CraftingScreen screen)
                || Minecraft.getInstance().player == null)
        {
            return;
        }

        int intelligence = (int) Math.round(Minecraft.getInstance().player
                .getAttributeValue(ModAttributes.INTELLIGENCE.get()));
        Component text = Component.translatable("gui.all_is_random.intelligence", intelligence);
        Minecraft.getInstance().font.draw(event.getPoseStack(), text,
                screen.getGuiLeft() + 93, screen.getGuiTop() + 5, 0xFF55FF);
    }
}
