package com.allisrandom.watch;

import com.allisrandom.Config;
import com.allisrandom.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;

/** A server-authoritative watch session. Network/chat tick independently of the frozen levels. */
public final class WatchSessions
{
    public static final ResourceLocation STATE = new ResourceLocation("all_is_random", "watch_state");
    public static final ResourceLocation ACTION = new ResourceLocation("all_is_random", "watch_action");
    private static final Map<MinecraftServer, Session> SESSIONS = new IdentityHashMap<>();

    private WatchSessions() { }

    public static void register()
    {
        ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buffer, sender) ->
        {
            try
            {
                UUID session = buffer.readUUID();
                WatchAction action = buffer.readEnum(WatchAction.class);
                UUID target = buffer.readBoolean() ? buffer.readUUID() : null;
                Vec3 pos = buffer.readBoolean() ? new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()) : null;
                String type = buffer.readUtf(256);
                double value = buffer.readDouble();
                if (buffer.isReadable()) return;
                server.execute(() -> apply(player, session, action, target, pos, type, value));
            }
            catch (RuntimeException ignored) { /* Malformed packets never reach an editor. */ }
        });
        ServerTickEvents.START_SERVER_TICK.register(WatchSessions::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
        {
            Session session = SESSIONS.get(server);
            if (session != null && session.owner.equals(handler.player.getUUID())) release(server);
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
        {
            Session session = SESSIONS.get(server);
            if (session != null) sendStart(handler.player, session);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(WatchSessions::release);
        ServerLifecycleEvents.SERVER_STOPPED.register(SESSIONS::remove);
    }

    public static boolean isFrozen(MinecraftServer server) { return SESSIONS.containsKey(server); }
    public static UUID sessionId(MinecraftServer server)
    {
        Session session = SESSIONS.get(server);
        return session == null ? null : session.id;
    }

    public static boolean isHoldingWatch(ServerPlayer player)
    {
        return player.getMainHandItem().is(ModItems.RANDOM_WATCH) || player.getOffhandItem().is(ModItems.RANDOM_WATCH);
    }

    /** Real item entry point: older clients cannot own a session they cannot close. */
    public static boolean activateFromItem(ServerPlayer player)
    {
        if (!ServerPlayNetworking.canSend(player, STATE))
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_client_update"), true);
            return false;
        }
        return activate(player);
    }

    /** Server-owned start, also used by the isolated server GameTests. */
    public static boolean activate(ServerPlayer player)
    {
        MinecraftServer server = player.server;
        if (!player.isAlive() || player.isSpectator() || player.isRemoved() || player.hasDisconnected()
                || server.getPlayerList().getPlayer(player.getUUID()) != player || !isHoldingWatch(player)) return false;
        if (SESSIONS.containsKey(server))
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_busy"), true);
            return false;
        }
        Session session = new Session(player);
        SESSIONS.put(server, session);
        try
        {
            for (ServerPlayer viewer : server.getPlayerList().getPlayers()) sendStart(viewer, session);
        }
        catch (RuntimeException failure)
        {
            release(server);
            throw failure;
        }
        return true;
    }

    private static void sendStart(ServerPlayer viewer, Session session)
    {
        if (viewer.hasDisconnected()) return;
        // Send container close before STATE so it cannot later close the new
        // watch screen. State updates (for example COPY) never repeat this step.
        if (viewer.containerMenu != viewer.inventoryMenu) viewer.closeContainer();
        if (viewer.isUsingItem()) viewer.stopUsingItem();
        if (sendState(viewer, session, true)) syncClock(viewer);
        ServerPlayer owner = viewer.server.getPlayerList().getPlayer(session.owner);
        if (owner != null)
            viewer.displayClientMessage(Component.translatable("message.all_is_random.watch_frozen", owner.getDisplayName()), true);
    }

    public static boolean apply(ServerPlayer player, UUID id, WatchAction action, UUID target, Vec3 pos, String type, double value)
    {
        MinecraftServer server = player.server;
        Session session = SESSIONS.get(server);
        if (session == null || !session.id.equals(id) || !session.owner.equals(player.getUUID())) return false;
        if (action == WatchAction.RELEASE)
        {
            release(server);
            return true;
        }
        if (!validOwner(player, session) || !Double.isFinite(value)) return false;
        long now = System.nanoTime();
        if (now - session.lastActionNanos < 100_000_000L) return false;
        session.lastActionNanos = now;
        boolean success = session.editor.apply(player, action, target, pos, type, value);
        if (success) sendState(player, session, true);
        else player.displayClientMessage(Component.translatable("message.all_is_random.watch_action_failed"), true);
        return success;
    }

    public static void tick(MinecraftServer server)
    {
        Session session = SESSIONS.get(server);
        if (session == null) return;
        ServerPlayer owner = server.getPlayerList().getPlayer(session.owner);
        if (owner == null || !validOwner(owner, session)
                || System.nanoTime() - session.startedNanos >= Config.WATCH_TIMEOUT_SECONDS * 1_000_000_000L)
        {
            release(server);
        }
    }

    private static boolean validOwner(ServerPlayer owner, Session session)
    {
        return owner.isAlive() && !owner.isSpectator() && !owner.isRemoved() && !owner.hasDisconnected()
                && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && isHoldingWatch(owner)
                && owner.level().dimension().equals(session.dimension);
    }

    public static void release(MinecraftServer server)
    {
        Session session = SESSIONS.remove(server);
        if (session == null) return;
        for (ServerPlayer viewer : server.getPlayerList().getPlayers())
        {
            if (viewer.hasDisconnected()) continue;
            sendState(viewer, session, false);
            syncClock(viewer);
            // Correct predictions made while the freeze message was in flight;
            // the server's pre-freeze velocity is retained, not replaced by zero.
            if (!viewer.isPassenger() && viewer.isAlive())
                viewer.connection.teleport(viewer.getX(), viewer.getY(), viewer.getZ(), viewer.getYRot(), viewer.getXRot());
            viewer.connection.send(new ClientboundSetEntityMotionPacket(viewer));
            viewer.containerMenu.sendAllDataToRemote();
            viewer.displayClientMessage(Component.translatable("message.all_is_random.watch_resumed"), true);
        }
    }

    private static void syncClock(ServerPlayer player)
    {
        var level = player.serverLevel();
        player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(),
                level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)));
    }

    private static boolean sendState(ServerPlayer player, Session session, boolean active)
    {
        if (!ServerPlayNetworking.canSend(player, STATE)) return false;
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeUUID(session.id);
        buffer.writeUUID(session.owner);
        buffer.writeBoolean(active);
        buffer.writeBoolean(session.editor.hasCopy());
        ServerPlayNetworking.send(player, STATE, buffer);
        return true;
    }

    private static final class Session
    {
        final UUID id = UUID.randomUUID();
        final UUID owner;
        final ResourceKey<Level> dimension;
        final long startedNanos = System.nanoTime();
        final WatchEditor editor = new WatchEditor();
        long lastActionNanos;
        Session(ServerPlayer player)
        {
            owner = player.getUUID();
            dimension = player.level().dimension();
        }
    }
}
