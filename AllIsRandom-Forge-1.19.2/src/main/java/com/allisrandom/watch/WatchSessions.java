package com.allisrandom.watch;

import com.allisrandom.AllIsRandom;
import com.allisrandom.Config;
import com.allisrandom.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** One active session across the server's dimensions. All writes run on the server thread. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID)
public final class WatchSessions
{
    private static volatile Session active;

    private WatchSessions() {}

    private static final class Session
    {
        final UUID id = UUID.randomUUID();
        final MinecraftServer server;
        final ServerPlayer owner;
        final ResourceKey<Level> dimension;
        final WatchEditor editor = new WatchEditor();
        final long deadline;
        int lastEditTick;

        Session(ServerPlayer owner)
        {
            this.owner = owner;
            server = owner.getLevel().getServer();
            dimension = owner.getLevel().dimension();
            deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(Config.WATCH_TIMEOUT_SECONDS.get());
            lastEditTick = server.getTickCount() - 2;
        }

        boolean valid()
        {
            return System.nanoTime() - deadline < 0 && owner.getLevel().dimension() == dimension
                    && !owner.hasDisconnected() && eligible(owner) && server.getPlayerList().getPlayer(owner.getUUID()) == owner;
        }

        void start(ServerPlayer player)
        {
            sync(player);
            // Align each client's clock before the next vanilla time packet can
            // correct a predicted offset in the middle of a freeze.
            var level = player.getLevel();
            player.connection.send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(),
                    level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)));
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_start",
                    owner.getDisplayName(), Config.WATCH_TIMEOUT_SECONDS.get()), true);
        }

        void sync(ServerPlayer player)
        {
            WatchNetwork.notifyPlayer(player, new WatchNetwork.Status(id, true, player == owner,
                    player == owner && editor.hasCopy()));
        }
    }

    public static boolean frozen(MinecraftServer server)
    {
        Session session = active;
        return session != null && session.server == server;
    }

    private static boolean eligible(ServerPlayer player)
    {
        return player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.isHolding(ModItems.RANDOM_WATCH.get());
    }

    public static boolean begin(ServerPlayer owner)
    {
        if (active != null || !eligible(owner)) return false;
        var server = owner.getLevel().getServer();
        if (server.getPlayerList().getPlayer(owner.getUUID()) != owner) return false;
        Session session = new Session(owner);
        active = session;
        for (var player : server.getPlayerList().getPlayers())
        {
            if (player.containerMenu != player.inventoryMenu) player.closeContainer();
            if (player.isUsingItem()) player.stopUsingItem();
            session.start(player);
        }
        return true;
    }

    public static void handle(ServerPlayer sender, WatchNetwork.Request request)
    {
        Session session = active;
        if (session == null || sender != session.owner || !session.id.equals(request.session())) return;
        if (request.action() == WatchAction.RELEASE || !session.valid())
        {
            release(session);
            return;
        }
        int tick = session.server.getTickCount();
        if (tick - session.lastEditTick < 2) return;
        session.lastEditTick = tick;
        boolean success;
        try
        {
            success = session.editor.apply(sender, request.action(), request.target(), request.pos(),
                    request.typeId(), request.value());
        }
        catch (RuntimeException error)
        {
            com.mojang.logging.LogUtils.getLogger().warn("Could not edit a watch target. Resuming world", error);
            release(session);
            return;
        }
        if (!success)
            sender.displayClientMessage(Component.translatable("message.all_is_random.watch_rejected"), true);
        else if (request.action() == WatchAction.COPY)
            session.sync(sender);
    }

    private static void release(Session session)
    {
        if (session != active) return;
        active = null;
        for (var player : session.server.getPlayerList().getPlayers())
        {
            if (player.hasDisconnected()) continue;
            WatchNetwork.notifyPlayer(player, new WatchNetwork.Status(session.id, false, false, false));
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_end"), true);
            // Discard any client prediction made just before the freeze packet arrived.
            if (!player.isPassenger())
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.containerMenu.sendAllDataToRemote();
        }
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event)
    {
        Session session = active;
        if (event.phase == TickEvent.Phase.START && session != null && session.server == event.getServer()
                && !session.valid()) release(session);
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent event)
    {
        Session session = active;
        if (session != null && event.getEntity() instanceof ServerPlayer player
                && session.server == player.getServer()) session.start(player);
    }

    @SubscribeEvent
    public static void disconnected(PlayerEvent.PlayerLoggedOutEvent event)
    {
        Session session = active;
        if (session != null && event.getEntity() == session.owner) release(session);
    }

    @SubscribeEvent
    public static void dimensionChange(PlayerEvent.PlayerChangedDimensionEvent event)
    {
        Session session = active;
        if (session != null && event.getEntity() == session.owner) release(session);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event)
    {
        Session session = active;
        if (session != null && session.server == event.getServer()) active = null;
    }
}
