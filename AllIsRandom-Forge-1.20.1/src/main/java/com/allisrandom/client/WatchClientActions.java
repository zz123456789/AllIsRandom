package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.watch.WatchNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** The client never grants itself a shared session. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
public final class WatchClientActions
{
    private static UUID active;

    public static boolean frozen() { return active != null; }

    public static void open(Player player)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished()
                && mc.screen == null && active == null)
            mc.setScreen(new TimeStopScreen());
    }

    public static void receive(WatchNetwork.State state)
    {
        Minecraft mc = Minecraft.getInstance();
        if (!state.active())
        {
            if (!state.session().equals(active)) return;
            active = null;
            if (mc.screen instanceof TimeStopScreen screen && screen.isSession(state.session()))
                mc.setScreen(null);
            return;
        }
        boolean first = !state.session().equals(active);
        active = state.session();
        if (mc.player == null || !mc.player.getUUID().equals(state.owner()))
        {
            if (mc.screen instanceof AbstractContainerScreen<?>) mc.setScreen(null);
            return;
        }
        if (first) mc.setScreen(new TimeStopScreen(active));
        if (state.copied() && mc.screen instanceof TimeStopScreen screen && screen.isSession(active))
            screen.copied();
    }

    @SubscribeEvent
    public static void onOpen(ScreenEvent.Opening event)
    {
        if (frozen() && event.getNewScreen() instanceof AbstractContainerScreen<?>) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) { active = null; }

    @SubscribeEvent
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered event)
    {
        if (frozen())
        {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }
}
