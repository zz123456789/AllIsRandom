package com.allisrandom.watch;

import com.allisrandom.Config;
import com.allisrandom.registry.ModItems;
import com.allisrandom.watch.WatchNetwork.Request;
import com.allisrandom.watch.WatchNetwork.State;
import com.allisrandom.watch.WatchNetwork.Update;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/** One server-thread-owned editing session per server. Vanilla tick freeze keeps networking alive. */
public final class WatchSessions
{
    private static final Map<MinecraftServer, WatchSessions> ACTIVE = new IdentityHashMap<>();
    private final UUID id = UUID.randomUUID();
    private final ServerPlayer owner;
    private final ResourceKey<Level> dimension;
    private final long deadline;
    private final WatchEditor editor = new WatchEditor();
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    private long windowStart;
    private int edits;

    private WatchSessions(ServerPlayer player)
    {
        owner = player;
        dimension = player.level().dimension();
        windowStart = System.nanoTime();
        deadline = windowStart + TimeUnit.SECONDS.toNanos(Config.WATCH_TIMEOUT_SECONDS.get());
    }

    private static boolean eligible(ServerPlayer player)
    {
        return player.isAlive() && !player.isSpectator() && !player.hasDisconnected()
                && player.isHolding(ModItems.RANDOM_WATCH.get());
    }

    public static UUID start(ServerPlayer player)
    {
        MinecraftServer server = player.level().getServer();
        var ticks = server.tickRateManager();
        if (!eligible(player) || ticks.isFrozen() || ticks.isSprinting() || ACTIVE.containsKey(server))
        {
            player.sendSystemMessage(Component.translatable("message.all_is_random.watch_busy"));
            return null;
        }
        var session = new WatchSessions(player);
        ACTIVE.put(server, session);
        try
        {
            ticks.setFrozen(true);
            for (var member : server.getPlayerList().getPlayers())
            {
                session.anchor(member);
                if (member != player) session.update(member, State.HOLD);
            }
            session.update(player, State.OPEN);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("message.all_is_random.watch_start",
                    player.getDisplayName(), Config.WATCH_TIMEOUT_SECONDS.get()), false);
            return session.id;
        }
        catch (RuntimeException failure)
        {
            session.finish(server);
            throw failure;
        }
    }

    private void update(ServerPlayer player, State state)
    {
        PacketDistributor.sendToPlayer(player, new Update(id, state));
    }

    private boolean valid(MinecraftServer server, long now)
    {
        return now - deadline < 0 && server.tickRateManager().isFrozen() && eligible(owner)
                && owner.level().dimension().equals(dimension) && owner.level().getServer() == server;
    }

    public static void handle(ServerPlayer sender, Request request)
    {
        var server = sender.level().getServer();
        var session = ACTIVE.get(server);
        if (session == null || session.owner != sender || !session.id.equals(request.session())) return;
        long now = System.nanoTime();
        // Closing a screen must always work, including after an edit burst or a dropped watch.
        if (request.action() == WatchAction.RELEASE || !session.valid(server, now))
        {
            session.finish(server);
            return;
        }
        if (now - session.windowStart >= TimeUnit.SECONDS.toNanos(1))
        {
            session.windowStart = now;
            session.edits = 0;
        }
        if (++session.edits > 12) return;
        try
        {
            boolean applied = session.editor.apply(sender, request.action(), request.target(),
                    request.pos(), request.typeId(), request.value());
            if (!applied) sender.sendSystemMessage(Component.translatable("message.all_is_random.watch_rejected"));
            else if (request.action() == WatchAction.COPY && session.editor.hasCopy()) session.update(sender, State.COPIED);
        }
        catch (RuntimeException error)
        {
            LogUtils.getLogger().warn("Could not apply pocket watch action {}", request.action(), error);
            sender.sendSystemMessage(Component.translatable("message.all_is_random.watch_rejected"));
        }
    }

    private void finish(MinecraftServer server)
    {
        if (!ACTIVE.remove(server, this)) return;
        if (server.tickRateManager().isFrozen()) server.tickRateManager().setFrozen(false);
        for (var member : server.getPlayerList().getPlayers())
        {
            Anchor anchor = anchors.get(member.getUUID());
            if (anchor != null && anchor.root == member.getRootVehicle()) anchor.root.setDeltaMovement(anchor.velocity);
            if (!member.hasDisconnected()) update(member, State.CLOSE);
        }
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.all_is_random.watch_end"), false);
    }

    // Vanilla /tick freeze explicitly exempts players and their mounts. Pin their positions
    // without changing game modes, dismounting riders or stopping the packet/chat loop.
    private record Anchor(Entity root, ResourceKey<Level> dimension, Vec3 position, Vec3 velocity) {}

    private void anchor(ServerPlayer player)
    {
        var root = player.getRootVehicle();
        var anchor = anchors.get(player.getUUID());
        if (anchor == null || anchor.root != root || !anchor.dimension.equals(root.level().dimension()))
        {
            anchor = new Anchor(root, root.level().dimension(), root.position(), root.getDeltaMovement());
            anchors.put(player.getUUID(), anchor);
        }
        if (player.isUsingItem()) player.stopUsingItem();
        root.setDeltaMovement(Vec3.ZERO);
        Vec3 pos = anchor.position;
        if (root.position().distanceToSqr(pos) > 1.0E-8)
        {
            if (root == player) player.connection.teleport(pos.x, pos.y, pos.z, player.getYRot(), player.getXRot());
            else root.setPos(pos);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event)
    {
        check(event.getServer(), System.nanoTime());
    }

    static void check(MinecraftServer server, long now)
    {
        var session = ACTIVE.get(server);
        if (session == null) return;
        if (!session.valid(server, now))
        {
            session.finish(server);
            return;
        }
        for (var player : server.getPlayerList().getPlayers()) session.anchor(player);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            var session = ACTIVE.get(player.level().getServer());
            if (session == null) return;
            session.anchor(player);
            session.update(player, State.HOLD);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            var server = player.level().getServer();
            var session = ACTIVE.get(server);
            if (session == null) return;
            if (session.owner == player) session.finish(server);
            else session.anchors.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event)
    {
        var session = ACTIVE.get(event.getServer());
        if (session != null) session.finish(event.getServer());
    }

    public static boolean frozen(Entity entity)
    {
        return !entity.level().isClientSide() && ACTIVE.containsKey(entity.level().getServer());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void freezePlayersAndMounts(EntityTickEvent.Pre event)
    {
        Entity vehicle = event.getEntity();
        if ((vehicle instanceof ServerPlayer || vehicle.isVehicle() && vehicle.countPlayerPassengers() > 0)
                && frozen(vehicle)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteractSpecific event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.EntityInteract event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickBlock event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.RightClickItem event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(PlayerInteractEvent.LeftClickBlock event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(AttackEntityEvent event)
    {
        if (frozen(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void breakBlock(BreakBlockEvent event)
    {
        if (frozen(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void startUse(LivingEntityUseItemEvent.Start event)
    {
        if (event.getEntity() instanceof ServerPlayer player && frozen(player)) event.setCanceled(true);
    }
}
