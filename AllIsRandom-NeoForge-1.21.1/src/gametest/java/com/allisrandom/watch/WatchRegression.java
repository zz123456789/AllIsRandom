package com.allisrandom.watch;

import com.allisrandom.registry.ModItems;
import com.allisrandom.watch.WatchNetwork.Request;
import com.allisrandom.watch.WatchNetwork.Update;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.allisrandom.watch.WatchAction.*;

/** The server is frozen and released in the same test tick, even on assertion failure. */
public final class WatchRegression
{
    private static Request request(UUID id, WatchAction action, UUID target, double value)
    {
        return new Request(id, action, target, null, "", value);
    }

    public static void session(GameTestHelper test, ServerPlayer owner, ServerPlayer guest)
    {
        var server = test.getLevel().getServer();
        var rate = server.tickRateManager();
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var target = cow.getUUID();
        long timeout = TimeUnit.DAYS.toNanos(1);
        try
        {
            test.assertTrue(WatchSessions.start(owner) == null, "An empty hand cannot start a watch");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
            guest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
            rate.setFrozen(true);
            test.assertTrue(WatchSessions.start(owner) == null && rate.isFrozen(), "External freeze must be preserved");
            rate.setFrozen(false);
            var id = WatchSessions.start(owner);
            test.assertTrue(id != null && rate.isFrozen() && WatchSessions.start(guest) == null,
                    "A server can have only one watch owner");
            var attack = NeoForge.EVENT_BUS.post(new AttackEntityEvent(guest, cow));
            test.assertTrue(attack.isCanceled(), "Players cannot attack during the freeze");
            WatchSessions.handle(guest, request(id, HEALTH, target, 30));
            WatchSessions.handle(guest, request(id, RELEASE, null, 0));
            WatchSessions.handle(owner, request(UUID.randomUUID(), HEALTH, target, 50));
            test.assertTrue(cow.getHealth() == 10 && rate.isFrozen(), "Ignore other players and stale sessions");
            for (int i = 1; i <= 13; i++) WatchSessions.handle(owner, request(id, HEALTH, target, 20 + i));
            test.assertTrue(cow.getHealth() == 32, "Accept at most twelve edits per second");
            WatchSessions.handle(owner, request(id, RELEASE, null, 0));
            test.assertTrue(!rate.isFrozen(), "Release may not be rate limited");
            id = WatchSessions.start(guest);
            test.assertTrue(id != null && rate.isFrozen(), "Any player may use a watch in the off hand");
            guest.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            WatchSessions.handle(guest, request(id, HEALTH, target, 60));
            test.assertTrue(!rate.isFrozen() && cow.getHealth() == 32, "Dropped watch must terminate the session");
            test.assertTrue(WatchSessions.start(owner) != null, "Watch unavailable after item loss");
            WatchSessions.check(server, System.nanoTime() + timeout);
            test.assertTrue(!rate.isFrozen(), "Time limit must unfreeze the server");
            test.assertTrue(WatchSessions.start(owner) != null, "Watch unavailable after timeout");
            WatchSessions.logout(new PlayerEvent.PlayerLoggedOutEvent(owner));
            test.assertTrue(!rate.isFrozen(), "Disconnected owner must release the freeze");
            owner.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            test.assertTrue(WatchSessions.start(owner) == null, "Spectators cannot start the watch");
        }
        finally
        {
            WatchSessions.check(server, System.nanoTime() + timeout);
            rate.setFrozen(false);
        }
        test.succeed();
    }

    public static void editing(GameTestHelper test, ServerPlayer owner)
    {
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var wolf = test.spawn(EntityType.WOLF, 2, 1, 1);
        var target = cow.getUUID();
        var editor = new WatchEditor();
        var pos = cow.position().add(1, 0, 1);
        test.assertTrue(!editor.apply(owner, HEALTH, target, null, "", Double.NaN)
                && !editor.apply(owner, HEALTH, target, null, "", 1025)
                && !editor.apply(owner, HEALTH, target, null, "", -1)
                && !editor.apply(owner, KILL, owner.getUUID(), null, "", 0)
                && !editor.apply(owner, KILL, UUID.randomUUID(), null, "", 0), "Invalid entity edit was accepted");
        test.assertTrue(!editor.apply(owner, PASTE, null, pos, "", 0)
                && !editor.apply(owner, SPAWN, null, pos, "test:unknown", 0)
                && !editor.apply(owner, SPAWN, null, pos, "minecraft:player", 0)
                && !editor.apply(owner, SPAWN, null, pos.add(70, 0, 0), "minecraft:pig", 0)
                && !editor.apply(owner, SPAWN, null, pos.add(0, Double.NaN, 0), "minecraft:pig", 0),
                "Invalid spawn or empty clipboard accepted");
        test.assertTrue(editor.apply(owner, HEALTH, target, null, "", 42) && cow.getHealth() == 42
                && editor.apply(owner, ARMOR, target, null, "", 9) && cow.getArmorValue() == 9
                && editor.apply(owner, ATTACK, wolf.getUUID(), null, "", 5)
                && wolf.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() == 5, "Attribute editing failed");
        test.assertTrue(editor.apply(owner, NOAI, target, null, "", 0) && cow.isNoAi(), "AI not disabled");
        test.assertTrue(editor.apply(owner, COPY, target, null, "", 0) && editor.hasCopy()
                && editor.apply(owner, PASTE, null, pos, "", 0), "Clipboard failed");
        var clones = test.getLevel().getEntitiesOfClass(cow.getClass(), cow.getBoundingBox().inflate(2),
                e -> !e.getUUID().equals(target) && e.position().distanceToSqr(pos) < 0.01 && e.getHealth() == 42);
        test.assertTrue(clones.size() == 1, "Exactly one new UUID with copied health must be created");
        test.assertTrue(editor.apply(owner, SPAWN, null, pos, "minecraft:pig", 0), "Spawn failed");
        test.assertTrue(editor.apply(owner, REFRESH, target, null, "", 0)
                && cow.getHealth() == 10 && !cow.isNoAi(), "Refresh must restore default health and AI");
        // Test players can keep spawn protection even after switching game mode.
        owner.setInvulnerable(false);
        owner.getAbilities().invulnerable = false;
        test.assertTrue(editor.apply(owner, HOSTILE, target, null, "", 0) && cow.getTarget() == owner,
                "Hostility failed: " + owner.isCreative() + "/" + cow.canAttack(owner)
                        + "/" + test.getLevel().getDifficulty() + "/" + owner.canBeSeenAsEnemy());
        test.assertTrue(editor.apply(owner, FRIENDLY, target, null, "", 0) && cow.getTarget() == null
                && cow.isAlliedTo(owner), "Friendly relationship failed");
        test.assertTrue(editor.apply(owner, TAME, wolf.getUUID(), null, "", 0) && wolf.isTame()
                && !editor.apply(owner, TAME, wolf.getUUID(), null, "", 0), "Taming must occur once");
        test.assertTrue(editor.apply(owner, KILL, target, null, "", 0) && !cow.isAlive(), "Removal failed");
        test.succeed();
    }

    public static void protocol(GameTestHelper test)
    {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try
        {
            var id = UUID.randomUUID();
            for (var action : WatchAction.values())
            {
                var req = new Request(id, action, UUID.randomUUID(), new Vec3(1.5, -40.5, 9), "minecraft:cow", 16.5);
                Request.CODEC.encode(buf, req);
                test.assertTrue(req.equals(Request.CODEC.decode(buf)), "Invalid request codec: " + action);
            }
            var close = request(id, RELEASE, null, 0);
            Request.CODEC.encode(buf, close);
            test.assertTrue(close.equals(Request.CODEC.decode(buf)), "Invalid release request");
            for (var state : WatchNetwork.State.values())
            {
                var update = new Update(id, state);
                Update.CODEC.encode(buf, update);
                test.assertTrue(update.equals(Update.CODEC.decode(buf)), "Invalid update codec: " + state);
            }
            test.assertTrue(!buf.isReadable(), "Unexpected trailing bytes");
        }
        finally
        {
            buf.release();
        }
        test.succeed();
    }
}
