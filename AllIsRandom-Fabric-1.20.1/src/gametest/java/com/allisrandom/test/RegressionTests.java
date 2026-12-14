package com.allisrandom.test;

import com.allisrandom.Config;
import com.allisrandom.event.ModEvents;
import com.allisrandom.item.RandomFruitItem;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModItems;
import com.allisrandom.util.EntityAttributeReset;
import com.allisrandom.util.EntityRaycast;
import com.allisrandom.util.Randomness;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongPredicate;

public class RegressionTests implements FabricGameTest
{
    // Vanilla's GameTest mock hardcodes isSpectator=false and isCreative=true;
    // real ServerPlayer instances are required for game-mode authorization tests.
    private static net.minecraft.server.level.ServerPlayer serverPlayer(GameTestHelper test)
    {
        var player = new net.minecraft.server.level.ServerPlayer(test.getLevel().getServer(), test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "air-test-player"));
        test.getLevel().getServer().getPlayerList().placeNewPlayer(
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "watch_freeze", timeoutTicks = 100)
    public void watchFreezesActualWorldTicksAndRestores(GameTestHelper test)
    {
        var player = serverPlayer(test);
        var server = test.getLevel().getServer();
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
        var cow = test.spawnWithNoFreeWill(EntityType.COW, 2, 2, 2);
        long gameTime = test.getLevel().getGameTime();
        int entityTicks = cow.tickCount;
        Vec3 position = player.position();
        ModItems.RANDOM_WATCH.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertFalse(com.allisrandom.watch.WatchSessions.isFrozen(server),
                "Real item use must reject a client without the watch-state handshake");
        test.assertTrue(com.allisrandom.watch.WatchSessions.activate(player),
                "The server-owned test path must activate a watch session");
        player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(
                position.x + 10, position.y + 10, position.z + 10, false));
        test.assertTrue(player.position().equals(position), "Movement packets must not move players while frozen");
        player.connection.handleInteract(net.minecraft.network.protocol.game.ServerboundInteractPacket.createAttackPacket(cow, false));
        test.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Frozen interaction packets must not attack creatures");
        try
        {
            // GameTest's own clock is world time. Drive the real tick method
            // directly so freezing it cannot stall/restart the test harness.
            for (int i = 0; i < 8; i++) test.getLevel().tick(() -> true);
            test.assertTrue(test.getLevel().getGameTime() == gameTime && cow.tickCount == entityTicks,
                    "Real server world and entity ticks must remain frozen while networking runs");
            com.allisrandom.watch.WatchSessions.release(server);
            test.getLevel().tick(() -> true);
            test.assertTrue(test.getLevel().getGameTime() > gameTime && cow.tickCount > entityTicks,
                    "Real world and entity ticks must resume after release");
        }
        finally
        {
            com.allisrandom.watch.WatchSessions.release(server);
            server.getPlayerList().remove(player);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "watch_resync")
    public void watchClosesContainersOnceAndResynchronizesConnectedPlayers(GameTestHelper test)
    {
        var owner = serverPlayer(test);
        var viewer = serverPlayer(test);
        var departed = serverPlayer(test);
        var server = test.getLevel().getServer();
        var sent = new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        var offlineSent = new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        viewer.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), viewer)
        {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { sent.add(packet); }
        };
        departed.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), departed)
        {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { offlineSent.add(packet); }
        };
        try
        {
            owner.setGameMode(GameType.SURVIVAL);
            owner.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
            viewer.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, player) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory),
                    net.minecraft.network.chat.Component.literal("Watch test container")));
            test.assertTrue(viewer.containerMenu != viewer.inventoryMenu, "Viewer must start with an open container");
            sent.clear();
            Vec3 motion = new Vec3(0.25, 0.125, -0.5);
            viewer.setDeltaMovement(motion);
            test.assertTrue(com.allisrandom.watch.WatchSessions.activate(owner), "Resynchronization test must start a session");
            test.assertTrue(viewer.containerMenu == viewer.inventoryMenu, "Starting time stop must close existing containers");
            long closePackets = sent.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundContainerClosePacket).count();
            test.assertTrue(closePackets == 1, "Container must receive exactly one close packet at session start");
            var cow = test.spawnWithNoFreeWill(EntityType.COW, 2, 2, 2);
            test.assertTrue(com.allisrandom.watch.WatchSessions.apply(owner,
                    com.allisrandom.watch.WatchSessions.sessionId(server), com.allisrandom.watch.WatchAction.COPY,
                    cow.getUUID(), null, "", 0), "Copy must update clipboard availability");
            test.assertTrue(sent.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundContainerClosePacket).count() == 1,
                    "Clipboard state updates must not close containers/screens again");
            departed.disconnect();
            offlineSent.clear();
            sent.clear();
            com.allisrandom.watch.WatchSessions.release(server);
            test.assertTrue(offlineSent.isEmpty(), "Release must skip disconnected recipients before sending packets");
            test.assertTrue(sent.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket),
                    "Release must correct the client's predicted world clock");
            test.assertTrue(sent.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket),
                    "Release must correct predicted player position");
            test.assertTrue(sent.stream().anyMatch(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket),
                    "Release must send the authoritative complete inventory");
            var motionPacket = (net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket) sent.stream()
                    .filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket)
                    .findFirst().orElseThrow();
            test.assertTrue(motionPacket.getXa() == 2000 && motionPacket.getYa() == 1000 && motionPacket.getZa() == -4000
                            && viewer.getDeltaMovement().equals(motion),
                    "Release must synchronize and preserve the server's pre-freeze velocity");
        }
        finally
        {
            com.allisrandom.watch.WatchSessions.release(server);
            server.getPlayerList().remove(owner);
            server.getPlayerList().remove(viewer);
            server.getPlayerList().remove(departed);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "watch_authority")
    public void watchAuthenticatesOwnerSessionAndRejectsPlayers(GameTestHelper test)
    {
        var owner = serverPlayer(test);
        var other = serverPlayer(test);
        var server = test.getLevel().getServer();
        try
        {
            owner.setGameMode(GameType.SURVIVAL);
            owner.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
            test.assertFalse(com.allisrandom.watch.WatchSessions.activate(owner), "A player without a held watch cannot start time stop");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
            owner.setGameMode(GameType.SPECTATOR);
            test.assertFalse(com.allisrandom.watch.WatchSessions.activate(owner), "Spectators cannot start time stop");
            owner.setGameMode(GameType.SURVIVAL);
            test.assertTrue(com.allisrandom.watch.WatchSessions.activate(owner), "A living survival watch holder can start time stop");
            java.util.UUID id = com.allisrandom.watch.WatchSessions.sessionId(server);
            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
            test.assertFalse(com.allisrandom.watch.WatchSessions.activate(other), "A second holder cannot replace the active owner");
            test.assertFalse(com.allisrandom.watch.WatchSessions.apply(other, id, com.allisrandom.watch.WatchAction.RELEASE, null, null, "", 0),
                    "Knowing another player's session ID must not authorize release");
            test.assertFalse(com.allisrandom.watch.WatchSessions.apply(owner, java.util.UUID.randomUUID(), com.allisrandom.watch.WatchAction.RELEASE, null, null, "", 0),
                    "An obsolete or forged session ID must be rejected");
            var cow = test.spawnWithNoFreeWill(EntityType.COW, 2, 2, 2);
            test.assertTrue(com.allisrandom.watch.WatchSessions.apply(owner, id, com.allisrandom.watch.WatchAction.HEALTH, cow.getUUID(), null, "", 75),
                    "The real owner can edit an in-range creature");
            test.assertTrue(cow.getMaxHealth() == 75, "Authorized edit must reach authoritative entity attributes");
            test.assertFalse(com.allisrandom.watch.WatchSessions.apply(owner, id, com.allisrandom.watch.WatchAction.HEALTH, cow.getUUID(), null, "", 76),
                    "Rapid repeated edit requests must be rate-limited");
            var editor = new com.allisrandom.watch.WatchEditor();
            test.assertFalse(editor.apply(owner, com.allisrandom.watch.WatchAction.KILL, owner.getUUID(), null, "", 0),
                    "The editor must reject player targets even for the session owner");
            test.assertFalse(editor.apply(owner, com.allisrandom.watch.WatchAction.HEALTH, cow.getUUID(), null, "", Double.NaN),
                    "Non-finite attribute values must be rejected");
            test.assertFalse(editor.apply(owner, com.allisrandom.watch.WatchAction.SPAWN, null, owner.position(), "minecraft:player", 0),
                    "The watch cannot create player entities");
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            com.allisrandom.watch.WatchSessions.tick(server);
            test.assertFalse(com.allisrandom.watch.WatchSessions.isFrozen(server), "Losing the held watch must release the session");
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
            test.assertTrue(com.allisrandom.watch.WatchSessions.activate(owner), "The watch can start a new session after cleanup");
            owner.setServerLevel(server.getLevel(net.minecraft.world.level.Level.NETHER));
            com.allisrandom.watch.WatchSessions.tick(server);
            test.assertFalse(com.allisrandom.watch.WatchSessions.isFrozen(server), "Changing dimensions must release the session");
            owner.setServerLevel(test.getLevel());
        }
        finally
        {
            com.allisrandom.watch.WatchSessions.release(server);
            owner.setServerLevel(test.getLevel());
            server.getPlayerList().remove(owner);
            server.getPlayerList().remove(other);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "watch_timeout", timeoutTicks = 100)
    public void watchTimeoutAndDisconnectCannotLeaveWorldFrozen(GameTestHelper test) throws Exception
    {
        var player = serverPlayer(test);
        var server = test.getLevel().getServer();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH));
        int previous = Config.WATCH_TIMEOUT_SECONDS;
        Config.WATCH_TIMEOUT_SECONDS = 1;
        test.assertTrue(com.allisrandom.watch.WatchSessions.activate(player), "Timeout test must acquire a session");
        try
        {
                var sessionsField = com.allisrandom.watch.WatchSessions.class.getDeclaredField("SESSIONS");
                sessionsField.setAccessible(true);
                Object session = ((java.util.Map<?, ?>) sessionsField.get(null)).get(server);
                var startedField = session.getClass().getDeclaredField("startedNanos");
                startedField.setAccessible(true);
                startedField.setLong(session, System.nanoTime() - 2_000_000_000L);
                com.allisrandom.watch.WatchSessions.tick(server);
                test.assertFalse(com.allisrandom.watch.WatchSessions.isFrozen(server), "Configured real-time timeout must unfreeze the world");
                test.assertTrue(com.allisrandom.watch.WatchSessions.activate(player), "Timed-out owner must be able to acquire a fresh session");
                server.getPlayerList().remove(player);
                com.allisrandom.watch.WatchSessions.tick(server);
                test.assertFalse(com.allisrandom.watch.WatchSessions.isFrozen(server), "A missing/disconnected owner must release the session");
        }
        finally
        {
            Config.WATCH_TIMEOUT_SECONDS = previous;
            com.allisrandom.watch.WatchSessions.release(server);
            if (server.getPlayerList().getPlayer(player.getUUID()) != null) server.getPlayerList().remove(player);
        }
        test.succeed();
    }

    private static long seedMatching(LongPredicate matches)
    {
        for (long seed = 0; seed < 100_000; seed++) if (matches.test(seed)) return seed;
        throw new AssertionError("No seed reaches the required gameplay case");
    }

    private static long blockSeed(net.minecraft.world.level.block.Block block)
    {
        return seedMatching(seed -> Randomness.randomBlockState(RandomSource.create(seed)).is(block));
    }

    private static Player playerAt(GameTestHelper test)
    {
        Player player = test.makeMockSurvivalPlayer();
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void flowerGivesOneGiftAndHandlesFullInventory(GameTestHelper test)
    {
        var player = serverPlayer(test);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
        try
        {
        Item expected = Randomness.randomItem(RandomSource.create(12));
        ItemStack flower = new ItemStack(ModItems.RANDOM_GIVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, flower);
        player.getRandom().setSeed(12);
        ModItems.RANDOM_GIVER.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(flower.isEmpty(), "A survival flower must be consumed");
        test.assertTrue(player.getInventory().countItem(expected) == 1, "Flower must give exactly the rolled item");
        test.assertTrue(player.getCooldowns().isOnCooldown(ModItems.RANDOM_GIVER), "Flower cooldown missing");

        for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        flower = new ItemStack(ModItems.RANDOM_GIVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, flower);
        player.getRandom().setSeed(12);
        ModItems.RANDOM_GIVER.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertItemEntityPresent(expected, new BlockPos(2, 2, 2), 2);
        player.getAbilities().instabuild = true;
        flower = new ItemStack(ModItems.RANDOM_GIVER);
        player.setItemInHand(InteractionHand.MAIN_HAND, flower);
        ModItems.RANDOM_GIVER.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(flower.getCount() == 1, "Creative flower must be retained");
        }
        finally { test.getLevel().getServer().getPlayerList().remove(player); }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shellTransformsBlockAndConsumesOnlyOnSuccess(GameTestHelper test)
    {
        Player player = playerAt(test);
        BlockPos pos = test.absolutePos(new BlockPos(2, 1, 2));
        test.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        ItemStack shell = new ItemStack(ModItems.RANDOM_WAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, shell);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        long seed = blockSeed(Blocks.GOLD_BLOCK);
        test.getLevel().random.setSeed(seed);
        ModItems.RANDOM_WAND.useOn(context);
        test.assertTrue(test.getLevel().getBlockState(pos).is(Blocks.GOLD_BLOCK), "Shell must install the rolled block");
        test.assertTrue(shell.isEmpty(), "Successful survival transformation must consume a shell");
        shell = new ItemStack(ModItems.RANDOM_WAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, shell);
        context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        test.getLevel().random.setSeed(seed);
        ModItems.RANDOM_WAND.useOn(context);
        test.assertTrue(shell.getCount() == 1, "Unchanged block must not consume a shell");
        player.getAbilities().instabuild = true;
        test.getLevel().random.setSeed(blockSeed(Blocks.DIAMOND_BLOCK));
        ModItems.RANDOM_WAND.useOn(context);
        test.assertTrue(test.getLevel().getBlockState(pos).is(Blocks.DIAMOND_BLOCK) && shell.getCount() == 1,
                "Creative transformation must change the block without consumption");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eggSummonsLivingCreatureFromAirAndBlock(GameTestHelper test)
    {
        Player player = playerAt(test);
        long seed = seedMatching(value -> Randomness.randomEntityType(RandomSource.create(value)) == EntityType.COW);
        ItemStack egg = new ItemStack(ModItems.RANDOM_SPAWN_EGG, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, egg);
        test.getLevel().random.setSeed(seed);
        ModItems.RANDOM_SPAWN_EGG.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        List<net.minecraft.world.entity.animal.Cow> cows = test.getEntities(EntityType.COW, new BlockPos(2, 2, 2), 3);
        test.assertTrue(cows.size() == 1 && egg.getCount() == 1, "Air use must summon one living creature and consume one egg");
        cows.forEach(Entity::discard);
        BlockPos pos = test.absolutePos(new BlockPos(2, 1, 2));
        test.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        player.getAbilities().instabuild = true;
        test.getLevel().random.setSeed(seed);
        ModItems.RANDOM_SPAWN_EGG.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        test.assertTrue(test.getEntities(EntityType.COW, new BlockPos(2, 2, 2), 3).size() == 1,
                "Block use must summon the creature above the solid block");
        test.assertTrue(egg.getCount() == 1, "Creative egg must be retained");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void potionEffectsLastEightMinutesAndReturnBottle(GameTestHelper test)
    {
        Player player = playerAt(test);
        for (int seed = 0; seed < 64; seed++)
        {
            player.removeAllEffects();
            var expected = Randomness.randomPotionEffect(RandomSource.create(seed));
            player.getRandom().setSeed(seed);
            ItemStack result = ModItems.RANDOM_POTION.finishUsingItem(new ItemStack(ModItems.RANDOM_POTION), test.getLevel(), player);
            var effect = player.getEffect(expected.getEffect());
            test.assertTrue(result.is(Items.GLASS_BOTTLE), "Last potion must become one glass bottle");
            test.assertTrue(effect != null && effect.getDuration() == 9600 && effect.getAmplifier() == expected.getAmplifier(),
                    "Potion must apply the rolled effect at its original strength for exactly eight minutes");
            test.assertFalse(effect.getEffect().isInstantenous(), "Instant effects cannot satisfy an eight-minute duration");
        }
        player.getAbilities().instabuild = true;
        ItemStack potion = new ItemStack(ModItems.RANDOM_POTION);
        test.assertTrue(ModItems.RANDOM_POTION.finishUsingItem(potion, test.getLevel(), player) == potion
                && potion.getCount() == 1, "Creative potion must not be consumed or replaced by a bottle");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void pickaxeDropsRandomItemAndKeepsDiamondMining(GameTestHelper test)
    {
        Player player = playerAt(test);
        ItemStack pickaxe = new ItemStack(ModItems.RANDOM_PICKAXE);
        Item expected = Randomness.randomItem(RandomSource.create(42));
        player.getRandom().setSeed(42);
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        pickaxe.mineBlock(test.getLevel(), Blocks.OBSIDIAN.defaultBlockState(), pos, player);
        var drops = test.getEntities(EntityType.ITEM, new BlockPos(2, 2, 2), 2);
        test.assertTrue(drops.size() == 1 && drops.get(0).getItem().is(expected) && drops.get(0).getItem().getCount() == 1,
                "Mining must produce one extra rolled item");
        test.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Pickaxe must retain diamond mining tier");
        test.assertTrue(pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState())
                == new ItemStack(Items.DIAMOND_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState()), "Pickaxe mining speed changed");
        test.assertTrue(pickaxe.getDamageValue() == 0 && pickaxe.getCount() == 1, "Mining must not damage the random pickaxe");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bootsTransformOnlyGroundedNewSteps(GameTestHelper test) throws Exception
    {
        var player = serverPlayer(test);
        var tick = ModEvents.class.getDeclaredMethod("onPlayerTick", net.minecraft.server.level.ServerPlayer.class);
        tick.setAccessible(true);
        BlockPos floor = test.absolutePos(new BlockPos(2, 1, 2));
        try
        {
            player.setPos(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5);
            player.setOnGround(true);
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RANDOM_BOOTS));
            test.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            player.getRandom().setSeed(blockSeed(Blocks.GOLD_BLOCK));
            tick.invoke(null, player);
            test.assertTrue(test.getLevel().getBlockState(floor).is(Blocks.GOLD_BLOCK), "Grounded boots must transform the walked block");
            player.getRandom().setSeed(blockSeed(Blocks.DIAMOND_BLOCK));
            tick.invoke(null, player);
            test.assertTrue(test.getLevel().getBlockState(floor).is(Blocks.GOLD_BLOCK), "Standing still must not repeatedly reroll");
            player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            tick.invoke(null, player);
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RANDOM_BOOTS));
            player.setOnGround(false);
            tick.invoke(null, player);
            test.assertTrue(test.getLevel().getBlockState(floor).is(Blocks.GOLD_BLOCK), "Airborne boots must not change terrain");
            player.setOnGround(true);
            tick.invoke(null, player);
            test.assertTrue(test.getLevel().getBlockState(floor).is(Blocks.DIAMOND_BLOCK), "Reequipping boots must permit a fresh grounded step");
            player.setGameMode(GameType.SPECTATOR);
            test.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            tick.invoke(null, player);
            test.assertTrue(test.getLevel().getBlockState(floor).is(Blocks.STONE), "Spectator boots must not modify the world");
        }
        finally { player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY); test.getLevel().getServer().getPlayerList().remove(player); }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leggingsJumpReachesBothRangeEndpoints(GameTestHelper test)
    {
        Player player = playerAt(test);
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RANDOM_LEGGINGS));
        for (int blocks : new int[] {0, 1, 16, 32})
        {
            player.getRandom().setSeed(seedMatching(seed -> RandomSource.create(seed).nextInt(33) == blocks));
            player.setDeltaMovement(0.2, 0, 0.3);
            player.jumpFromGround(); // Exercise the actual mixin, not only its helper.
            double velocity = player.getDeltaMovement().y;
            double height = 0;
            for (int tick = 0; tick < 512 && velocity > 0; tick++)
            {
                height += velocity;
                velocity = (velocity - 0.08) * 0.98;
            }
            test.assertTrue(Math.abs(height - blocks) < 0.00001, "Jump velocity must reach the rolled height: " + blocks);
            test.assertTrue(player.getDeltaMovement().x == 0.2 && player.getDeltaMovement().z == 0.3,
                    "Random jump must preserve horizontal movement");
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordAndChestplateDamageRanges(GameTestHelper test)
    {
        Player attacker = playerAt(test);
        Player victim = playerAt(test);
        attacker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_SWORD));
        for (int seed = 0; seed < 256; seed++)
        {
            attacker.getRandom().setSeed(seed);
            float damage = ModEvents.randomSwordDamage(victim, test.getLevel().damageSources().playerAttack(attacker), 1);
            test.assertTrue(damage >= 0 && damage <= 2_100_000_000F, "Sword roll left its advertised range");
        }
        victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE));
        for (int percent : new int[] {0, 50, 100})
        {
            victim.getRandom().setSeed(seedMatching(seed -> RandomSource.create(seed).nextInt(101) == percent));
            test.assertTrue(ModEvents.reduceChestplateDamage(victim, 200) == 200 - 2 * percent,
                    "Chestplate must support exact reduction endpoint " + percent);
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bowRequiresRandomAmmoAndOnlyConsumesSuccessfulShots(GameTestHelper test)
    {
        Player player = playerAt(test);
        ItemStack bow = new ItemStack(ModItems.RANDOM_BOW);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.getInventory().setItem(1, new ItemStack(Items.ARROW, 4));
        test.assertTrue(ModItems.RANDOM_BOW.use(test.getLevel(), player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL,
                "Ordinary arrows must not satisfy the Random Bow's dedicated ammunition requirement");
        ItemStack ammo = new ItemStack(ModItems.RANDOM_ARROW, 4);
        player.getInventory().setItem(1, ammo);
        test.assertTrue(ModItems.RANDOM_BOW.use(test.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "Random arrows must allow drawing the Random Bow");
        ModItems.RANDOM_BOW.releaseUsing(bow, test.getLevel(), player, bow.getUseDuration());
        test.assertTrue(ammo.getCount() == 4, "An uncharged release must not consume ammo");
        long seed = seedMatching(value -> Randomness.randomMiscEntityType(RandomSource.create(value)) == EntityType.SNOWBALL);
        player.getRandom().setSeed(seed);
        ModItems.RANDOM_BOW.releaseUsing(bow, test.getLevel(), player, bow.getUseDuration() - 20);
        var shots = test.getEntities(EntityType.SNOWBALL, new BlockPos(2, 2, 2), 3);
        test.assertTrue(shots.size() == 1 && ammo.getCount() == 3, "A full shot must create exactly one rolled entity and consume one arrow");
        test.assertTrue(shots.get(0).getOwner() == player,
                "A projectile roll must preserve shooter ownership: " + shots.get(0).getOwner());
        test.assertTrue(Math.abs(shots.get(0).getDeltaMovement().length() - 3) < 0.0001,
                "A projectile roll must preserve full bow velocity: " + shots.get(0).getDeltaMovement());
        shots.forEach(Entity::discard);
        player.getAbilities().instabuild = true;
        player.getRandom().setSeed(seed);
        ModItems.RANDOM_BOW.releaseUsing(bow, test.getLevel(), player, bow.getUseDuration() - 20);
        test.assertTrue(ammo.getCount() == 3, "Creative shots must retain ammunition");
        test.getEntities(EntityType.SNOWBALL, new BlockPos(2, 2, 2), 3).forEach(Entity::discard);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void arrowWorksWithVanillaBowAndRandomShotsAreNonliving(GameTestHelper test)
    {
        Player player = playerAt(test);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        ItemStack arrow = new ItemStack(ModItems.RANDOM_ARROW);
        player.getInventory().setItem(1, arrow);
        test.assertTrue(Items.BOW.use(test.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(),
                "Random Arrow must remain valid vanilla-bow ammunition");
        test.assertTrue(((ArrowItem) ModItems.RANDOM_ARROW).createArrow(test.getLevel(), arrow, player) instanceof Arrow,
                "A normal bow must create an ordinary arrow");
        Set<EntityType<?>> sampled = new HashSet<>();
        for (int seed = 0; seed < 2048; seed++) sampled.add(Randomness.randomMiscEntityType(RandomSource.create(seed)));
        for (EntityType<?> type : sampled)
        {
            Entity created = type.create(test.getLevel());
            test.assertTrue(created != null && !(created instanceof net.minecraft.world.entity.LivingEntity),
                    "Random Bow pool contains a living or uncreatable entity: " + EntityType.getKey(type));
        }
        test.assertFalse(sampled.contains(EntityType.ARMOR_STAND), "Armor stands are living entities despite their MISC category");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fireworksSpawnWithValidRandomPropertiesWithoutConsumption(GameTestHelper test)
    {
        Player player = playerAt(test);
        ItemStack item = new ItemStack(ModItems.RANDOM_FIREWORK);
        player.setItemInHand(InteractionHand.MAIN_HAND, item);
        Set<Integer> flights = new HashSet<>();
        Set<Integer> shapes = new HashSet<>();
        for (int seed = 0; seed < 128; seed++)
        {
            player.getRandom().setSeed(seed);
            ModItems.RANDOM_FIREWORK.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
            var rockets = test.getEntities(EntityType.FIREWORK_ROCKET, new BlockPos(2, 2, 2), 3);
            test.assertTrue(rockets.size() == 1, "One use must launch one firework");
            var data = rockets.get(0).getItem().getTag().getCompound("Fireworks");
            int flight = data.getByte("Flight");
            flights.add(flight);
            test.assertTrue(flight >= 1 && flight <= 3, "Firework flight must be 1..3");
            var explosions = data.getList("Explosions", 10);
            test.assertTrue(explosions.size() >= 1 && explosions.size() <= 4, "Firework must have 1..4 explosion layers");
            for (int index = 0; index < explosions.size(); index++)
            {
                var explosion = explosions.getCompound(index);
                int shape = explosion.getByte("Type");
                shapes.add(shape);
                test.assertTrue(shape >= 0 && shape <= 4, "Invalid firework shape");
                int[] colors = explosion.getIntArray("Colors");
                test.assertTrue(colors.length >= 1 && colors.length <= 3, "Firework must have 1..3 primary colors");
                test.assertTrue(java.util.Arrays.stream(colors).distinct().count() == colors.length, "Firework colors must be distinct");
                int[] fades = explosion.getIntArray("FadeColors");
                test.assertTrue(fades.length <= 4 && java.util.Arrays.stream(fades).distinct().count() == fades.length,
                        "Fade colors must contain at most four distinct values");
            }
            rockets.forEach(Entity::discard);
        }
        test.assertTrue(item.getCount() == 1 && flights.size() == 3 && shapes.size() == 5,
                "Fireworks must be reusable and support every flight duration and shape");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void boxGivesOnlyCreativeExclusiveItems(GameTestHelper test)
    {
        var player = serverPlayer(test);
        try
        {
            player.setGameMode(GameType.SURVIVAL);
            Set<Item> allowed = new HashSet<>(List.of(Items.COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK,
                    Items.REPEATING_COMMAND_BLOCK, Items.COMMAND_BLOCK_MINECART, Items.BARRIER, Items.LIGHT,
                    Items.STRUCTURE_VOID, Items.STRUCTURE_BLOCK, Items.JIGSAW, Items.DEBUG_STICK, Items.SPAWNER));
            for (int seed = 0; seed < 64; seed++)
            {
                player.getInventory().clearContent();
                ItemStack box = new ItemStack(ModItems.RANDOM_BOX, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, box);
                player.getRandom().setSeed(seed);
                ModItems.RANDOM_BOX.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
                test.assertTrue(box.getCount() == 1, "Opening a survival box must consume exactly one");
                int gifts = 0;
                for (int slot = 1; slot < 36; slot++)
                {
                    ItemStack gift = player.getInventory().getItem(slot);
                    if (!gift.isEmpty())
                    {
                        gifts += gift.getCount();
                        test.assertTrue(allowed.contains(gift.getItem()) || gift.getItem() instanceof net.minecraft.world.item.SpawnEggItem,
                                "Box gave a survival-obtainable item: " + gift);
                    }
                }
                test.assertTrue(gifts == 1, "One box must give exactly one creative-only item");
            }
            player.getAbilities().instabuild = true;
            ItemStack box = new ItemStack(ModItems.RANDOM_BOX);
            player.setItemInHand(InteractionHand.MAIN_HAND, box);
            ModItems.RANDOM_BOX.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
            test.assertTrue(box.getCount() == 1, "Creative box must be retained");
        }
        finally { test.getLevel().getServer().getPlayerList().remove(player); }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fruitAddsUncappedFoodAndCoversHealthEndpoints(GameTestHelper test)
    {
        Player player = playerAt(test);
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5);
        for (int percent : new int[] {1, 100, 200})
        {
            player.getRandom().setSeed(seedMatching(seed -> RandomSource.create(seed).nextInt(200) + 1 == percent));
            ItemStack fruit = new ItemStack(ModItems.RANDOM_FRUIT, 2);
            ModItems.RANDOM_FRUIT.finishUsingItem(fruit, test.getLevel(), player);
            test.assertTrue(fruit.getCount() == 1, "Every bite must consume one fruit");
            test.assertTrue(Math.abs(player.getAttributeValue(ModAttributes.HEALTH_MODIFIER) - percent / 100D) < 0.00001,
                    "Health correction attribute must support " + percent + "%");
            // Vanilla MAX_HEALTH has a one-HP minimum; retain its safety range.
            test.assertTrue(Math.abs(player.getMaxHealth() - Math.max(1, 20F * percent / 100F)) < 0.00001,
                    "Health correction must replace previous rolls within vanilla attribute limits");
            test.assertTrue(player.getHealth() <= player.getMaxHealth(), "Reduced maximum health must clamp current health");
        }
        test.assertTrue(player.getFoodData().getFoodLevel() == 995 && player.getFoodData().getSaturationLevel() == 980,
                "Each fruit must add exactly 325 hunger and saturation beyond vanilla caps");
        player.getAbilities().instabuild = true;
        ItemStack fruit = new ItemStack(ModItems.RANDOM_FRUIT);
        ModItems.RANDOM_FRUIT.finishUsingItem(fruit, test.getLevel(), player);
        test.assertTrue(fruit.getCount() == 1, "Creative fruit must be retained");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void clientItemsAreSafeOnDedicatedServer(GameTestHelper test)
    {
        Player player = playerAt(test);
        for (Item item : List.of(ModItems.RANDOM_MUSIC, ModItems.RANDOM_WATCH))
        {
            ItemStack stack = new ItemStack(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            item.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
            test.assertTrue(stack.getCount() == 1 && player.getCooldowns().isOnCooldown(item),
                    "Client-only toy must remain reusable and apply its server cooldown");
        }
        test.assertTrue(ModItems.ALL.size() == 18 && new HashSet<>(ModItems.ALL).size() == 18,
                "All eighteen registered contents must appear exactly once in the random-block pool");
        test.assertTrue(ModBlocks.RANDOM_BLOCK.defaultBlockState().getDestroySpeed(test.getLevel(), BlockPos.ZERO)
                == Blocks.DIRT.defaultBlockState().getDestroySpeed(test.getLevel(), BlockPos.ZERO), "Random Block must be dirt-soft");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void watchRaySelectsNearestSurfaceInsteadOfNearestCenter(GameTestHelper test)
    {
        var small = test.spawnWithNoFreeWill(EntityType.COW, 2, 2, 2);
        var large = test.spawnWithNoFreeWill(EntityType.COW, 2, 2, 2);
        small.setPos(5, 2, 0);
        small.setBoundingBox(new AABB(4.5, 1, -1, 5.5, 3, 1));
        large.setPos(10, 2, 0);
        large.setBoundingBox(new AABB(2, 1, -1, 12, 3, 1));
        Vec3 from = new Vec3(0, 2, 0);
        Vec3 to = new Vec3(20, 2, 0);
        test.assertTrue(EntityRaycast.nearestLiving(List.of(small, large), null, from, to) == large,
                "Large nearby surface must win even when its entity center is farther away");
        test.assertTrue(EntityRaycast.nearestLiving(List.of(small, large), large, from, to) == small,
                "Viewer/excluded entity must never intercept its own ray");
        test.assertTrue(EntityRaycast.nearestLiving(List.of(small), null, new Vec3(0, 20, 0), new Vec3(20, 20, 0)) == null,
                "A missed ray must not select an entity");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void attributesAndUnbreakablePickaxe(GameTestHelper test)
    {
        Player player = test.makeMockSurvivalPlayer();
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        test.assertTrue(player.getAttribute(ModAttributes.HEALTH_MODIFIER) != null, "Player health attribute missing");
        test.assertTrue(cow.getAttribute(ModAttributes.HEALTH_MODIFIER) != null, "Mob health attribute missing");
        RandomFruitItem.applyHealthCorrection(player, 0.5D);
        test.assertTrue(player.getMaxHealth() == 10.0F, "Fruit must apply 50% health");
        RandomFruitItem.applyHealthCorrection(player, 2.0D);
        test.assertTrue(player.getMaxHealth() == 40.0F, "Fruit reroll must replace the old modifier");
        test.assertFalse(new ItemStack(ModItems.RANDOM_PICKAXE).isDamageableItem(), "Random Pickaxe must be unbreakable");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void allRandomArmorIsUnbreakable(GameTestHelper test)
    {
        Player player = test.makeMockSurvivalPlayer();
        for (var item : List.of(ModItems.RANDOM_HELMET, ModItems.RANDOM_CHESTPLATE,
                ModItems.RANDOM_LEGGINGS, ModItems.RANDOM_BOOTS))
        {
            var armor = (net.minecraft.world.item.ArmorItem) item;
            ItemStack stack = new ItemStack(item);
            test.assertFalse(stack.isDamageableItem(), "Random armor must not inherit material durability");
            // Existing 1.1.0 stacks can still carry Damage NBT after upgrading.
            stack.setDamageValue(400);
            stack.hurtAndBreak(100_000, player, broken -> test.fail("Random armor broke"));
            test.assertTrue(stack.getCount() == 1 && stack.getDamageValue() == 400,
                    "Damage attempts must leave existing armor stacks intact");
            test.assertTrue(armor.getDefense() == net.minecraft.world.item.ArmorMaterials.DIAMOND.getDefenseForType(armor.getType()),
                    "Unbreakable armor must retain diamond protection");
            test.assertTrue(armor.getMaterial().getName().equals("diamond"), "Armor texture material name changed");
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leggingsProtectPlayers(GameTestHelper test)
    {
        Player player = test.makeMockSurvivalPlayer();
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RANDOM_LEGGINGS));
        player.hurt(test.getLevel().damageSources().fall(), 100.0F);
        test.assertTrue(player.getHealth() == 20.0F, "Player override must not bypass leggings fall protection");
        player.hurt(test.getLevel().damageSources().generic(), 2.0F);
        test.assertTrue(player.getHealth() < 20.0F, "Leggings must not cancel unrelated damage");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordOnlyRandomizesDirectMelee(GameTestHelper test)
    {
        Player attacker = test.makeMockSurvivalPlayer();
        Player victim = test.makeMockSurvivalPlayer();
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_SWORD));
        attacker.getRandom().setSeed(1L);
        Arrow arrow = new Arrow(test.getLevel(), attacker);
        float indirect = ModEvents.randomSwordDamage(victim, test.getLevel().damageSources().arrow(arrow, attacker), 3.0F);
        test.assertTrue(indirect == 3.0F, "Holding the sword must not change projectile damage");
        victim.hurt(test.getLevel().damageSources().playerAttack(attacker), 1.0F);
        test.assertTrue(victim.isDeadOrDying(), "Player damage override must receive the random sword roll");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chestplateReducesRandomSwordHits(GameTestHelper test)
    {
        Player attacker = test.makeMockSurvivalPlayer();
        Player victim = test.makeMockSurvivalPlayer();
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_SWORD));
        victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE));
        attacker.getRandom().setSeed(7L);
        victim.getRandom().setSeed(42L);
        float roll = net.minecraft.util.RandomSource.create(7L).nextInt(ModEvents.MAX_RANDOM_DAMAGE + 1);
        int percent = net.minecraft.util.RandomSource.create(42L).nextInt(101);
        test.assertTrue(percent > 0 && percent < 100, "Test seed must exercise a partial reduction");
        float expected = roll * (100 - percent) / 100.0F;
        victim.setAbsorptionAmount(2_100_000_000.0F);
        victim.hurt(test.getLevel().damageSources().playerAttack(attacker), 10.0F);
        float absorbed = 2_100_000_000.0F - victim.getAbsorptionAmount();
        test.assertTrue(Math.abs(absorbed - expected) < 256.0F,
                "Chestplate must reduce the rolled sword damage before vanilla absorption");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void randomLootIsDistinctAndRespectsGameRule(GameTestHelper test)
    {
        var level = test.getLevel();
        Player player = test.makeMockSurvivalPlayer();
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        var rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean oldValue = rule.get();
        try
        {
            rule.set(true, level.getServer());
            for (int i = 0; i < 32; i++)
            {
                ModBlocks.RANDOM_BLOCK.playerDestroy(level, player, pos, ModBlocks.RANDOM_BLOCK.defaultBlockState(), null, ItemStack.EMPTY);
                List<ItemEntity> drops = test.getEntities(EntityType.ITEM, new BlockPos(2, 2, 2), 2.0D);
                var unique = new HashSet<>();
                for (ItemEntity drop : drops)
                {
                    test.assertTrue(unique.add(drop.getItem().getItem()), "A block roll produced duplicate item kinds");
                    drop.discard();
                }
                test.assertTrue(!unique.isEmpty() && unique.size() <= ModItems.ALL.size(), "Invalid loot count");
            }
            rule.set(false, level.getServer());
            ModBlocks.RANDOM_BLOCK.playerDestroy(level, player, pos, ModBlocks.RANDOM_BLOCK.defaultBlockState(), null, ItemStack.EMPTY);
            new ItemStack(ModItems.RANDOM_PICKAXE).mineBlock(level, Blocks.STONE.defaultBlockState(), pos, player);
            test.assertTrue(test.getEntities(EntityType.ITEM, new BlockPos(2, 2, 2), 2.0D).isEmpty(), "doTileDrops=false must suppress custom block loot");
        }
        finally
        {
            rule.set(oldValue, level.getServer());
        }
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nonPlayerPotionConsumption(GameTestHelper test)
    {
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        ItemStack result = ModItems.RANDOM_POTION.finishUsingItem(new ItemStack(ModItems.RANDOM_POTION, 2), test.getLevel(), cow);
        test.assertTrue(result.getCount() == 1, "Potion must consume one item");
        test.assertItemEntityPresent(Items.GLASS_BOTTLE, new BlockPos(2, 2, 2), 2.0D);
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void resetRestoresSpeciesAttributes(GameTestHelper test)
    {
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        var speed = cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double defaultSpeed = speed.getBaseValue();
        speed.setBaseValue(2.0D);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100.0D);
        RandomFruitItem.applyHealthCorrection(cow, 2.0D);
        EntityAttributeReset.reset(cow);
        test.assertTrue(cow.getMaxHealth() == 10.0F && cow.getHealth() == 10.0F,
                "Reset must restore a cow's 10 HP, not the generic 20 HP default");
        test.assertTrue(speed.getBaseValue() == defaultSpeed, "Reset must restore species movement speed");
        test.assertTrue(cow.getAttributeValue(ModAttributes.HEALTH_MODIFIER) == 1.0D,
                "Reset must remove the fruit correction");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void resetPreservesEquippedArmorAndWeapon(GameTestHelper test)
    {
        var zombie = test.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2);
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        zombie.tick(); // Let vanilla install its normal equipment modifiers.
        double armor = zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        double attack = zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        test.assertTrue(armor > 2 && attack > 3, "Equipment must be applied before reset");
        EntityAttributeReset.reset(zombie);
        zombie.tick();
        test.assertTrue(zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == armor,
                "Reset must preserve the defense of equipment still being worn");
        test.assertTrue(zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == attack,
                "Reset must preserve the held weapon's attack modifier");
        EntityAttributeReset.reset(zombie);
        test.assertTrue(zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == armor,
                "Repeated reset must not duplicate equipment modifiers");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fruitDoesNotOverflowHunger(GameTestHelper test)
    {
        Player player = test.makeMockSurvivalPlayer();
        player.getFoodData().setFoodLevel(Integer.MAX_VALUE - 10);
        ModItems.RANDOM_FRUIT.finishUsingItem(new ItemStack(ModItems.RANDOM_FRUIT), test.getLevel(), player);
        test.assertTrue(player.getFoodData().getFoodLevel() == Integer.MAX_VALUE,
                "Fruit must saturate large saved hunger values instead of wrapping negative");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nonPlayerFruitIsConsumed(GameTestHelper test)
    {
        var cow = test.spawn(EntityType.COW, 2, 2, 2);
        cow.getRandom().setSeed(7L);
        ItemStack fruit = new ItemStack(ModItems.RANDOM_FRUIT, 2);
        ModItems.RANDOM_FRUIT.finishUsingItem(fruit, test.getLevel(), cow);
        test.assertTrue(fruit.getCount() == 1, "A non-player consumer must consume one fruit");
        test.assertTrue(cow.getAttributeValue(ModAttributes.HEALTH_MODIFIER) != 1.0D,
                "The fruit health roll must also apply to a non-player consumer");
        test.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void malformedConfigDoesNotCrashOrOverwrite(GameTestHelper test) throws Exception
    {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("all_is_random.json");
        byte[] original = Files.exists(path) ? Files.readAllBytes(path) : null;
        String broken = "{\"randomGiverCooldown\": [";
        try
        {
            Files.createDirectories(path.getParent());
            Files.writeString(path, broken);
            Config.load();
            test.assertTrue(Files.readString(path).equals(broken), "Malformed config must remain available for repair");
        }
        finally
        {
            if (original != null) Files.write(path, original);
            else Files.deleteIfExists(path);
        }
        test.succeed();
    }
}
