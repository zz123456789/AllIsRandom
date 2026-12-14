package com.allisrandom.client;

import com.allisrandom.watch.WatchAction;
import com.allisrandom.watch.WatchSessions;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Client mirrors only the server's freeze state; editing authority remains on the server. */
public final class WatchNetworkClient
{
    private static UUID session;
    private static UUID owner;
    private static boolean hasCopy;

    private WatchNetworkClient() { }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(WatchSessions.STATE, (client, handler, buffer, sender) ->
        {
            UUID id = buffer.readUUID();
            UUID ownerId = buffer.readUUID();
            boolean active = buffer.readBoolean();
            boolean copied = buffer.readBoolean();
            client.execute(() ->
            {
                if (active)
                {
                    boolean newlyStarted = !id.equals(session);
                    session = id;
                    owner = ownerId;
                    hasCopy = copied;
                    if (newlyStarted && client.player != null && owner.equals(client.player.getUUID())
                            && (!(client.screen instanceof TimeStopScreen screen) || !screen.isSession(id)))
                    {
                        client.setScreen(new TimeStopScreen(id));
                    }
                }
                else if (id.equals(session))
                {
                    reset();
                    if (client.screen instanceof TimeStopScreen screen && screen.isSession(id)) client.setScreen(null);
                }
            });
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    public static boolean isFrozen() { return session != null; }
    public static boolean hasCopy(UUID id) { return id.equals(session) && hasCopy; }

    public static void send(UUID id, WatchAction action, UUID target, Vec3 pos, String type, double value)
    {
        Minecraft client = Minecraft.getInstance();
        if (!id.equals(session) || client.player == null || !client.player.getUUID().equals(owner)
                || !ClientPlayNetworking.canSend(WatchSessions.ACTION)) return;
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeUUID(id);
        buffer.writeEnum(action);
        buffer.writeBoolean(target != null);
        if (target != null) buffer.writeUUID(target);
        buffer.writeBoolean(pos != null);
        if (pos != null) buffer.writeDouble(pos.x).writeDouble(pos.y).writeDouble(pos.z);
        buffer.writeUtf(type == null ? "" : type, 256);
        buffer.writeDouble(value);
        ClientPlayNetworking.send(WatchSessions.ACTION, buffer);
    }

    private static void reset()
    {
        session = null;
        owner = null;
        hasCopy = false;
    }
}
