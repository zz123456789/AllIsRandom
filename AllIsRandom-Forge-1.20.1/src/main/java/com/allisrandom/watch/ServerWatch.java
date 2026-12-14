package com.allisrandom.watch;

import com.allisrandom.AllIsRandom;
import com.allisrandom.Config;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** Server thread owns this session. Network handlers can read the volatile active flag. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID)
public final class ServerWatch
{
    private static volatile ServerWatch current;
    private final UUID id = UUID.randomUUID();
    private final MinecraftServer server;
    private final ServerPlayer owner;
    private final ServerLevel dimension;
    private final WatchEditor editor = new WatchEditor();
    private final long deadline;
    private int requestTick = -1;
    private int edits;

    private ServerWatch(ServerPlayer player)
    {
        owner = player;
        server = player.getServer();
        dimension = player.serverLevel();
        deadline = Util.getMillis() + 1000L * Config.WATCH_SECONDS.get();
    }

    public static boolean frozen(MinecraftServer server)
    {
        var session = current;
        return session != null && session.server == server;
    }

    static UUID activeSession(MinecraftServer server)
    {
        return frozen(server) ? current.id : null;
    }

    private static boolean eligible(ServerPlayer p)
    {
        return p.isAlive() && !p.isSpectator() && !p.isRemoved()
                && p.isHolding(ModItems.RANDOM_WATCH.get());
    }

    private boolean valid()
    {
        return Util.getMillis() < deadline && owner.serverLevel() == dimension && eligible(owner)
                && server.getPlayerList().getPlayer(owner.getUUID()) == owner && !owner.hasDisconnected();
    }

    public static boolean begin(ServerPlayer player)
    {
        if (current != null || !eligible(player) || player.getServer().getPlayerList().getPlayer(player.getUUID()) != player)
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_busy"), true);
            return false;
        }
        var session = new ServerWatch(player);
        current = session;
        try
        {
            for (var recipient : session.server.getPlayerList().getPlayers()) session.sendStart(recipient);
        }
        catch (RuntimeException failure)
        {
            session.end();
            throw failure;
        }
        return true;
    }

    private void sendStart(ServerPlayer recipient)
    {
        if (recipient.containerMenu != recipient.inventoryMenu) recipient.closeContainer();
        if (recipient.isUsingItem()) recipient.stopUsingItem();
        WatchNetwork.notify(recipient, new WatchNetwork.State(id, owner.getUUID(), true, editor.hasCopy()));
        // Pin the client's predicted clock to this tick before vanilla's next
        // periodic time sync, which can otherwise jump during a short pause.
        ServerLevel level = recipient.serverLevel();
        recipient.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(
                level.getGameTime(), level.getDayTime(),
                level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)));
        recipient.displayClientMessage(Component.translatable("message.all_is_random.watch_start",
                owner.getDisplayName(), Config.WATCH_SECONDS.get()), true);
    }

    public static void handle(ServerPlayer player, WatchNetwork.Request req)
    {
        var session = current;
        if (session == null || session.owner != player || !session.id.equals(req.session())) return;
        if (req.action() == WatchAction.RELEASE || !session.valid())
        {
            session.end();
            return;
        }
        int tick = session.server.getTickCount();
        if (tick != session.requestTick)
        {
            session.requestTick = tick;
            session.edits = 0;
        }
        if (++session.edits > 4) return;
        try
        {
            if (!session.editor.apply(player, req.action(), req.target(), req.pos(), req.typeId(), req.value()))
            {
                player.displayClientMessage(Component.translatable("message.all_is_random.watch_rejected"), true);
                return;
            }
            if (req.action() == WatchAction.COPY)
                WatchNetwork.notify(player, new WatchNetwork.State(session.id, player.getUUID(), true, true));
        }
        catch (RuntimeException error)
        {
            LogUtils.getLogger().warn("Error editing a watch target, releasing the world", error);
            session.end();
        }
    }

    private void end()
    {
        if (current != this) return;
        current = null;
        var state = new WatchNetwork.State(id, owner.getUUID(), false, false);
        for (var player : server.getPlayerList().getPlayers())
        {
            if (player.hasDisconnected()) continue;
            WatchNetwork.notify(player, state);
            player.displayClientMessage(Component.translatable("message.all_is_random.watch_end"), true);
            // Discard local movement and inventory predictions made while the
            // freeze message was in flight, preserving pre-freeze velocity.
            if (!player.isPassenger() && player.isAlive())
                player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            player.containerMenu.sendAllDataToRemote();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event)
    {
        var session = current;
        if (session != null && session.server == event.getServer() && event.phase == TickEvent.Phase.START && !session.valid())
            session.end();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event)
    {
        var session = current;
        if (session != null && event.getEntity() instanceof ServerPlayer p && session.server == p.getServer())
            session.sendStart(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        var session = current;
        if (session != null && event.getEntity() == session.owner) session.end();
    }

    @SubscribeEvent
    public static void onStop(ServerStoppingEvent event)
    {
        if (frozen(event.getServer())) current = null;
    }
}
