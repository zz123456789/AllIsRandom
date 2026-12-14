package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.watch.WatchNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
public final class WatchClientActions
{
    private static UUID active;

    private WatchClientActions() {}

    public static boolean frozen() { return active != null; }
    public static boolean owns(UUID session) { return session != null && session.equals(active); }

    public static void openPrivateWorld()
    {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server != null && !server.isPublished() && mc.screen == null && !frozen())
            mc.setScreen(new TimeStopScreen());
    }

    public static void receive(WatchNetwork.Status state)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) return;
        if (!state.frozen())
        {
            if (!owns(state.session())) return;
            active = null;
            if (mc.screen instanceof TimeStopScreen screen && screen.matches(state.session()))
                mc.setScreen(null);
            return;
        }
        boolean start = !owns(state.session());
        active = state.session();
        if (!state.owner())
        {
            if (mc.screen instanceof AbstractContainerScreen<?>) mc.setScreen(null);
            return;
        }
        if (start) mc.setScreen(new TimeStopScreen(active));
        if (mc.screen instanceof TimeStopScreen screen && screen.matches(active))
            screen.setCanPaste(state.canPaste());
    }

    @SubscribeEvent
    public static void leaving(ClientPlayerNetworkEvent.LoggingOut event)
    {
        active = null;
    }

    @SubscribeEvent
    public static void interaction(InputEvent.InteractionKeyMappingTriggered event)
    {
        if (frozen())
        {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event)
    {
        if (frozen() && event.getNewScreen() instanceof AbstractContainerScreen<?>) event.setCanceled(true);
    }
}
