package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.watch.WatchAction;
import com.allisrandom.watch.WatchNetwork.Request;
import com.allisrandom.watch.WatchNetwork.State;
import com.allisrandom.watch.WatchNetwork.Update;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.UUID;

/** Client-only bridge for both vanilla private-world pause and server-owned watch sessions. */
@EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
public final class WatchClientActions
{
    private static UUID active;

    private WatchClientActions() {}

    public static void openPrivateWorld()
    {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server != null && !server.isPublished() && mc.screen == null)
        {
            mc.setScreen(new TimeStopScreen());
        }
    }

    public static void receive(Update update)
    {
        var mc = Minecraft.getInstance();
        if (update.state() == State.OPEN || update.state() == State.HOLD)
        {
            active = update.session();
            if (update.state() == State.OPEN)
            {
                if (mc.screen == null && mc.player != null) mc.setScreen(new TimeStopScreen(active));
                else send(new Request(active, WatchAction.RELEASE, null, null, "", 0));
            }
        }
        else if (update.session().equals(active))
        {
            if (update.state() == State.CLOSE) active = null;
            if (mc.screen instanceof TimeStopScreen watch && update.session().equals(watch.session()))
            {
                if (update.state() == State.CLOSE) mc.setScreen(null);
                else if (update.state() == State.COPIED) watch.enablePaste();
            }
        }
    }

    public static void send(Request request)
    {
        if (request.session().equals(active) && Minecraft.getInstance().getConnection() != null)
        {
            ClientPacketDistributor.sendToServer(request);
        }
    }

    static void disconnect()
    {
        active = null;
    }

    @SubscribeEvent
    public static void blockInput(InputEvent.InteractionKeyMappingTriggered event)
    {
        if (active != null)
        {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void stopMovement(EntityTickEvent.Pre event)
    {
        if (!event.getEntity().level().isClientSide() || active == null) return;
        var player = Minecraft.getInstance().player;
        if (player != null && (event.getEntity() == player || event.getEntity() == player.getRootVehicle()))
        {
            event.setCanceled(true);
        }
    }
}
