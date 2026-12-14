package com.allisrandom;

import com.allisrandom.block.RandomBlock;
import com.allisrandom.item.RandomFruitItem;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModItems;
import com.allisrandom.util.Randomness;
import com.allisrandom.util.WatchActions;
import com.allisrandom.watch.WatchRegression;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/** Uses the actual registry, event bus and item paths. Client rendering and audio need a client. */
@EventBusSubscriber(modid = AllIsRandom.MODID)
public final class ItemGameTests
{
    private static final Map<String, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
            Map.entry("flower_and_box", ItemGameTests::flowerAndBox),
            Map.entry("shell_transforms_and_protects", ItemGameTests::shellTransformsAndProtects),
            Map.entry("egg_only_consumes_on_spawn", ItemGameTests::eggOnlyConsumesOnSpawn),
            Map.entry("fruit_and_potion", ItemGameTests::fruitAndPotion),
            Map.entry("sword_chestplate_and_leggings", ItemGameTests::swordChestplateAndLeggings),
            Map.entry("boots_only_on_new_steps", ItemGameTests::bootsOnlyOnNewSteps),
            Map.entry("block_and_pickaxe_drops", ItemGameTests::blockAndPickaxeDrops),
            Map.entry("bow_and_arrow", ItemGameTests::bowAndArrow),
            Map.entry("random_firework", ItemGameTests::randomFirework),
            Map.entry("armor_and_disguise_selection", ItemGameTests::armorAndDisguiseSelection),
            Map.entry("watch_session", ItemGameTests::watchSession),
            Map.entry("watch_editing", ItemGameTests::watchEditing),
            Map.entry("watch_protocol", ItemGameTests::watchProtocol),
            Map.entry("music_and_watch_server_use", ItemGameTests::musicAndWatchServerUse));

    @SubscribeEvent
    public static void functions(RegisterEvent event)
    {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach((name, task) ->
                helper.register(Identifier.fromNamespaceAndPath(AllIsRandom.MODID, name), task)));
    }

    @SubscribeEvent
    public static void tests(RegisterGameTestsEvent event)
    {
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath(AllIsRandom.MODID, "regression"));
        var empty = Identifier.fromNamespaceAndPath(AllIsRandom.MODID, "empty");
        for (String name : TESTS.keySet())
        {
            var id = Identifier.fromNamespaceAndPath(AllIsRandom.MODID, name);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(environment, empty, 100, 1, true)));
        }
    }

    private static final InteractionHand MAIN = InteractionHand.MAIN_HAND;

    private static FakePlayer player(GameTestHelper test)
    {
        FakePlayer player = FakePlayerFactory.get(test.getLevel(), new GameProfile(UUID.randomUUID(), "random_test"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(1, 1, 1))));
        player.getRandom().setSeed(78241L);
        return player;
    }

    private static ItemStack hold(FakePlayer player, Item item)
    {
        var stack = new ItemStack(item);
        player.setItemInHand(MAIN, stack);
        return stack;
    }

    private static boolean cooling(FakePlayer player, Item item)
    {
        return player.getCooldowns().isOnCooldown(new ItemStack(item));
    }

    // Select tame test outcomes without replacing registry contents or invoking unchecked bosses.
    private static void seedFor(RandomSource target, Predicate<RandomSource> outcome)
    {
        for (long seed = 0; seed < 20000; seed++)
        {
            target.setSeed(seed);
            if (outcome.test(target))
            {
                target.setSeed(seed);
                return;
            }
        }
        throw new IllegalStateException("No matching registered outcome");
    }

    private static List<ItemStack> contents(FakePlayer player)
    {
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
        {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) items.add(stack);
        }
        return items;
    }

    public static void flowerAndBox(GameTestHelper test)
    {
        var flowerUser = player(test);
        var flower = hold(flowerUser, ModItems.RANDOM_GIVER.get());
        flower.use(test.getLevel(), flowerUser, MAIN);
        test.assertTrue(flower.isEmpty() && contents(flowerUser).size() == 1,
                "One flower should grant one non-empty reward");
        test.assertTrue(cooling(flowerUser, ModItems.RANDOM_GIVER.get()), "Last flower lost its cooldown");

        var boxUser = player(test);
        var box = hold(boxUser, ModItems.RANDOM_BOX.get());
        box.use(test.getLevel(), boxUser, MAIN);
        test.assertTrue(box.isEmpty() && contents(boxUser).size() == 1, "Box must grant exactly one reward");
        test.assertTrue(cooling(boxUser, ModItems.RANDOM_BOX.get()), "Last box lost its cooldown");
        Item gift = contents(boxUser).getFirst().getItem();
        var tabs = BuiltInRegistries.CREATIVE_MODE_TAB;
        var op = tabs.get(CreativeModeTabs.OP_BLOCKS).orElseThrow().value();
        var eggs = tabs.get(CreativeModeTabs.SPAWN_EGGS).orElseThrow().value();
        test.assertTrue(List.of(op, eggs).stream().anyMatch(tab ->
                tab.getDisplayItems().stream().anyMatch(stack -> stack.is(gift))),
                "Box reward must come from operator tools or spawn eggs");
        test.succeed();
    }

    public static void shellTransformsAndProtects(GameTestHelper test)
    {
        var user = player(test);
        var shell = hold(user, ModItems.RANDOM_WAND.get());
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(1, 1, 1));
        var context = new UseOnContext(user, MAIN, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
        shell.getItem().useOn(context);
        test.assertTrue(!shell.isEmpty() && level.getBlockState(pos).is(Blocks.BEDROCK),
                "Shell must respect unbreakable blocks");
        level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        seedFor(level.getRandom(), rng -> Randomness.randomBlockState(rng).is(Blocks.STONE));
        shell.getItem().useOn(context);
        test.assertTrue(shell.isEmpty() && level.getBlockState(pos).is(Blocks.STONE),
                "A successful transformation must change the actual block and consume one shell");
        test.assertTrue(cooling(user, ModItems.RANDOM_WAND.get()), "Last shell lost its cooldown");
        test.succeed();
    }

    public static final class SpawnRecorder
    {
        public final List<Entity> spawned = new ArrayList<>();
        public boolean cancel;

        @SubscribeEvent
        public void onSpawn(EntityJoinLevelEvent event)
        {
            spawned.add(event.getEntity());
            if (cancel) event.setCanceled(true);
        }
    }

    public static void eggOnlyConsumesOnSpawn(GameTestHelper test)
    {
        var user = player(test);
        var egg = hold(user, ModItems.RANDOM_SPAWN_EGG.get());
        var level = test.getLevel();
        SpawnRecorder events = new SpawnRecorder();
        NeoForge.EVENT_BUS.register(events);
        try
        {
            events.cancel = true;
            seedFor(level.getRandom(), rng -> Randomness.randomEntityType(rng) == EntityType.COW);
            egg.use(level, user, MAIN);
            test.assertTrue(!egg.isEmpty() && events.spawned.size() == 1,
                    "A canceled creature spawn must not consume an egg or bypass cancellation by retrying");
            events.cancel = false;
            events.spawned.clear();
            seedFor(level.getRandom(), rng -> Randomness.randomEntityType(rng) == EntityType.COW);
            egg.use(level, user, MAIN);
            test.assertTrue(egg.isEmpty() && events.spawned.size() == 1 && events.spawned.getFirst().getType() == EntityType.COW,
                    "Each egg must spawn one creature");
            test.assertTrue(cooling(user, ModItems.RANDOM_SPAWN_EGG.get()), "Last egg lost its cooldown");
        }
        finally
        {
            NeoForge.EVENT_BUS.unregister(events);
        }
        test.succeed();
    }

    public static void fruitAndPotion(GameTestHelper test)
    {
        var user = player(test);
        var food = user.getFoodData();
        food.setFoodLevel(20);
        food.setSaturation(5);
        var fruit = hold(user, ModItems.RANDOM_FRUIT.get());
        fruit.finishUsingItem(test.getLevel(), user);
        test.assertTrue(fruit.isEmpty() && food.getFoodLevel() == 345 && food.getSaturationLevel() == 330,
                "Fruit must add 325 hunger and saturation above the vanilla limit");
        food.setFoodLevel(Integer.MAX_VALUE - 1);
        new ItemStack(ModItems.RANDOM_FRUIT.get()).finishUsingItem(test.getLevel(), user);
        test.assertTrue(food.getFoodLevel() == Integer.MAX_VALUE, "Saved hunger overflowed");
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var bites = new ItemStack(ModItems.RANDOM_FRUIT.get(), 3);
        for (int left = 2; left >= 0; left--)
        {
            bites.finishUsingItem(test.getLevel(), cow);
            double pct = cow.getAttributeValue(ModAttributes.HEALTH_MODIFIER);
            test.assertTrue(bites.getCount() == left && pct >= 0.01 && pct <= 2,
                    "Each non-player bite must consume one fruit and reroll health");
            test.assertTrue(Math.abs(cow.getMaxHealth() - Math.max(1, 10 * pct)) < 0.001,
                    "Repeated health corrections must replace rather than stack");
        }
        var potion = new ItemStack(ModItems.RANDOM_POTION.get());
        var bottle = potion.finishUsingItem(test.getLevel(), user);
        test.assertTrue(bottle.is(Items.GLASS_BOTTLE) && user.getActiveEffects().size() == 1,
                "Drink must leave one bottle and one effect");
        test.assertTrue(user.getActiveEffects().iterator().next().getDuration() == 9600, "Effect must last eight minutes");
        test.succeed();
    }

    private static float damage(LivingEntity target, DamageSource source, float amount)
    {
        var event = new LivingDamageEvent.Pre(target, new DamageContainer(source, amount));
        NeoForge.EVENT_BUS.post(event);
        return event.getNewDamage();
    }

    public static void swordChestplateAndLeggings(GameTestHelper test)
    {
        var attacker = player(test);
        hold(attacker, ModItems.RANDOM_SWORD.get());
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var sources = test.getLevel().damageSources();
        var hits = new HashSet<Float>();
        for (int i = 0; i < 12; i++)
        {
            float dealt = damage(cow, sources.playerAttack(attacker), 1);
            test.assertTrue(dealt >= 0 && dealt <= 2_100_000_000F, "Sword roll outside its range");
            hits.add(dealt);
        }
        test.assertTrue(hits.size() > 1 && damage(cow, sources.thorns(attacker), 5) == 5,
                "Only direct attacks may roll random sword damage");
        cow.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE.get()));
        cow.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RANDOM_LEGGINGS.get()));
        test.assertTrue(damage(cow, sources.fall(), 40) == 0, "Leggings must fully negate fall damage");
        var heights = new HashSet<Long>();
        hits.clear();
        for (int i = 0; i < 32; i++)
        {
            float reduced = damage(cow, sources.generic(), 100);
            test.assertTrue(reduced >= 0 && reduced <= 100, "Chestplate must never amplify or invert damage");
            hits.add(reduced);
            NeoForge.EVENT_BUS.post(new LivingEvent.LivingJumpEvent(cow));
            double y = 0;
            for (double vy = cow.getDeltaMovement().y; vy > 0; vy = (vy - 0.08) * 0.98) y += vy;
            test.assertTrue(y >= 0 && y <= 32.00001 && Math.abs(y - Math.round(y)) < 0.00001,
                    "Leggings must produce an integer jump height between zero and 32");
            heights.add(Math.round(y));
        }
        test.assertTrue(heights.size() > 1 && hits.size() > 1, "Jump and damage rolls cannot be fixed");
        test.succeed();
    }

    public static void bootsOnlyOnNewSteps(GameTestHelper test)
    {
        var level = test.getLevel();
        var user = player(test);
        user.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RANDOM_BOOTS.get()));
        BlockPos pos = user.blockPosition().below();
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        user.setOnGround(false);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(user));
        test.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "Airborne boots must not transform blocks");
        user.setOnGround(true);
        seedFor(user.getRandom(), rng -> Randomness.randomBlockState(rng).is(Blocks.DIRT));
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(user));
        test.assertTrue(level.getBlockState(pos).is(Blocks.DIRT), "Boots must change the block stepped on");
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(user));
        test.assertTrue(level.getBlockState(pos).is(Blocks.STONE), "Standing still must not trigger a second roll");
        user.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(user));
        test.succeed();
    }

    public static void blockAndPickaxeDrops(GameTestHelper test)
    {
        var level = test.getLevel();
        var user = player(test);
        var pos = user.blockPosition();
        var block = ModBlocks.RANDOM_BLOCK.get().defaultBlockState();
        test.assertTrue(block.getDestroySpeed(level, pos) == Blocks.DIRT.defaultBlockState().getDestroySpeed(level, pos),
                "Random block must have dirt hardness");
        var all = new HashSet<Item>();
        var rng = RandomSource.create(42L);
        for (int count = 0; count < 64; count++)
        {
            var rolled = RandomBlock.rollDrops(rng);
            var unique = new HashSet<Item>();
            test.assertTrue(!rolled.isEmpty() && rolled.size() <= 32, "Block drop count out of range");
            for (ItemStack stack : rolled)
            {
                test.assertTrue(unique.add(stack.getItem()) && stack.getCount() == 1, "Duplicate block drop");
            }
            all.addAll(unique);
        }
        test.assertTrue(all.contains(ModItems.RANDOM_BLOCK.get()) && all.size() == ModItems.ITEMS.getEntries().size(),
                "Every mod item, including the block, must be obtainable");
        var drops = new BlockDropsEvent(level, pos, block, null, new ArrayList<>(), user, ItemStack.EMPTY);
        NeoForge.EVENT_BUS.post(drops);
        test.assertTrue(!drops.getDrops().isEmpty(), "Registered random block drop handler did not fire");
        var pick = hold(user, ModItems.RANDOM_PICKAXE.get());
        var bonus = new BlockDropsEvent(level, pos, Blocks.STONE.defaultBlockState(), null, new ArrayList<>(), user, pick);
        NeoForge.EVENT_BUS.post(bonus);
        test.assertTrue(bonus.getDrops().size() == 1 && !bonus.getDrops().getFirst().getItem().isEmpty()
                && !pick.isDamageableItem(), "Pickaxe must be unbreakable and add exactly one random bonus");
        test.succeed();
    }

    public static void bowAndArrow(GameTestHelper test)
    {
        var level = test.getLevel();
        var user = player(test);
        var bow = hold(user, ModItems.RANDOM_BOW.get());
        user.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
        test.assertTrue(user.getProjectile(bow).isEmpty(), "Ordinary arrows must not load a Random Bow");
        var ammo = new ItemStack(ModItems.RANDOM_ARROW.get(), 2);
        user.setItemInHand(InteractionHand.OFF_HAND, ammo);
        test.assertTrue(user.getProjectile(bow) == ammo, "Random Bow did not accept Random Arrow");
        var recorder = new SpawnRecorder();
        NeoForge.EVENT_BUS.register(recorder);
        try
        {
            bow.releaseUsing(level, user, 71999);
            test.assertTrue(ammo.getCount() == 2 && recorder.spawned.isEmpty(), "Weak draw must not fire");
            recorder.cancel = true;
            seedFor(user.getRandom(), rng -> Randomness.randomMiscEntityType(rng) == EntityType.SNOWBALL);
            bow.releaseUsing(level, user, 71980);
            test.assertTrue(ammo.getCount() == 2 && recorder.spawned.size() == 1, "Rejected shot consumed ammo");
            recorder.cancel = false;
            recorder.spawned.clear();
            seedFor(user.getRandom(), rng -> Randomness.randomMiscEntityType(rng) == EntityType.SNOWBALL);
            bow.releaseUsing(level, user, 71980);
            test.assertTrue(ammo.getCount() == 1 && recorder.spawned.size() == 1
                    && recorder.spawned.getFirst().getType() == EntityType.SNOWBALL, "Shot must convert one arrow");
        }
        finally
        {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        for (int i = 0; i < 256; i++)
        {
            test.assertTrue(!DefaultAttributes.hasSupplier(Randomness.randomMiscEntityType(user.getRandom())),
                    "Living entities cannot be bow results");
        }
        test.succeed();
    }

    public static void randomFirework(GameTestHelper test)
    {
        var user = player(test);
        var firework = hold(user, ModItems.RANDOM_FIREWORK.get());
        var patterns = new HashSet<>();
        var recorder = new SpawnRecorder();
        NeoForge.EVENT_BUS.register(recorder);
        try
        {
            for (int i = 0; i < 8; i++)
            {
                firework.use(test.getLevel(), user, MAIN);
                test.assertTrue(!firework.isEmpty() && recorder.spawned.size() == i + 1,
                        "Each use must spawn one rocket and preserve the item");
                var rocket = (FireworkRocketEntity) recorder.spawned.get(i);
                var fireworks = rocket.getItem().get(DataComponents.FIREWORKS);
                test.assertTrue(fireworks.flightDuration() >= 1 && fireworks.flightDuration() <= 3
                        && !fireworks.explosions().isEmpty() && fireworks.explosions().size() <= 4
                        && fireworks.explosions().stream().allMatch(explosion -> !explosion.colors().isEmpty()),
                        "A rocket needs a valid flight duration and colored explosions");
                patterns.add(fireworks);
                rocket.discard();
            }
        }
        finally
        {
            NeoForge.EVENT_BUS.unregister(recorder);
        }
        test.assertTrue(patterns.size() > 1, "Fireworks cannot use a fixed pattern");
        test.succeed();
    }

    public static void armorAndDisguiseSelection(GameTestHelper test)
    {
        var user = player(test);
        for (Item piece : List.of(ModItems.RANDOM_HELMET.get(), ModItems.RANDOM_CHESTPLATE.get(),
                ModItems.RANDOM_LEGGINGS.get(), ModItems.RANDOM_BOOTS.get()))
        {
            var stack = new ItemStack(piece);
            test.assertTrue(!stack.isDamageableItem(), "The random armor set must be unbreakable");
            var asset = stack.get(DataComponents.EQUIPPABLE).assetId().orElseThrow();
            test.assertTrue(asset.identifier().toString().equals("all_is_random:random_armor"),
                    "Incorrect worn armor asset " + asset.identifier());
        }
        var types = new HashSet<EntityType<?>>();
        for (int i = 0; i < 256; i++)
        {
            var type = Randomness.randomDisguiseType(user.getRandom(), EntityType.COW);
            test.assertTrue(type != EntityType.COW && DefaultAttributes.hasSupplier(type), "Invalid helmet disguise");
            types.add(type);
        }
        test.assertTrue(types.size() > 1, "Helmet disguise pool must vary");
        test.succeed();
    }

    public static void musicAndWatchServerUse(GameTestHelper test)
    {
        var user = player(test);
        for (Item item : List.of(ModItems.RANDOM_MUSIC.get(), ModItems.RANDOM_WATCH.get()))
        {
            var stack = hold(user, item);
            stack.use(test.getLevel(), user, MAIN);
            test.assertTrue(!stack.isEmpty() && cooling(user, item), "Client toy must be reusable with cooldown");
            for (int i = 0; i < 30; i++) user.getCooldowns().tick();
            test.assertTrue(!cooling(user, item), "Cooldown must end after 30 ticks");
        }
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var pig = test.spawn(EntityType.PIG, 2, 1, 1);
        cow.setBoundingBox(new AABB(4, 0, 0, 5, 2, 1));
        pig.setBoundingBox(new AABB(2, 0, 0, 9, 2, 1));
        test.assertTrue(WatchActions.pickEntity(List.of(cow, pig), new Vec3(0, 1, 0.5), new Vec3(9, 1, 0.5)) == pig,
                "Watch must pick the nearest camera intersection, independent of entity origin");
        cow.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE.get()));
        cow.getAttribute(Attributes.ARMOR).setBaseValue(15);
        RandomFruitItem.applyHealthCorrection(cow, 0.5);
        WatchActions.resetAttributes(cow);
        WatchActions.resetAttributes(cow);
        test.assertTrue(cow.getMaxHealth() == 10 && cow.getHealth() == 10 && cow.getArmorValue() == 8,
                "Refresh must reset species health and keep equipment bonuses exactly once");
        test.succeed();
    }

    public static void watchSession(GameTestHelper test)
    {
        WatchRegression.session(test, player(test), player(test));
    }

    public static void watchEditing(GameTestHelper test)
    {
        WatchRegression.editing(test, player(test));
    }

    public static void watchProtocol(GameTestHelper test)
    {
        WatchRegression.protocol(test);
    }
}
