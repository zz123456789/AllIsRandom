package com.allisrandom;

import com.allisrandom.entity.RandomVillager;
import com.allisrandom.watch.WatchEditor;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static com.allisrandom.watch.WatchAction.*;
import com.allisrandom.event.ModEvents;
import com.allisrandom.event.RandomAccessoryEvents;
import com.allisrandom.item.RandomCurioItem;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.util.EntityAttributeReset;
import com.allisrandom.util.Randomness;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.allisrandom.registry.ModItems.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;

/** Exercises registered items in an isolated server world, including the Forge-only set. */
@GameTestHolder(AllIsRandom.MODID)
@PrefixGameTestTemplate(false)
public final class GameplayTests
{
    private static final String VALUE = "AllIsRandomAccessoryValue";
    private static final String NEXT = "AllIsRandomAccessoryNextRoll";

    private static FakePlayer wearer(GameTestHelper test)
    {
        var player = FakePlayerFactory.get(test.getLevel(), new GameProfile(UUID.randomUUID(), "air_test"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.moveTo(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(1, 1, 1))));
        player.getRandom().setSeed(4839);
        return player;
    }

    private static ItemStack hold(FakePlayer player, Item item, int count)
    {
        var stack = new ItemStack(item, count);
        player.setItemInHand(MAIN_HAND, stack);
        return stack;
    }

    private static UseOnContext click(FakePlayer player, BlockPos pos)
    {
        return new UseOnContext(player, MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    @GameTest(template = "empty")
    public static void giftsAndCreativeBox(GameTestHelper t)
    {
        for (Item item : new Item[]{RANDOM_GIVER.get(), RANDOM_BOX.get()})
        {
            var p = wearer(t);
            ItemStack stack = hold(p, item, 2);
            stack.use(t.getLevel(), p, MAIN_HAND);
            t.assertTrue(stack.getCount() == 1 && p.getCooldowns().isOnCooldown(item), "Gift cost/cooldown " + item);
            var gifts = p.getInventory().items.stream().filter(s -> !s.isEmpty() && s != stack).toList();
            t.assertTrue(gifts.size() == 1 && gifts.get(0).getCount() == 1, "Exactly one nonempty gift " + item);
            var gift = gifts.get(0).getItem();
            if (item == RANDOM_BOX.get())
            {
                t.assertTrue(gift instanceof SpawnEggItem || Set.of(Items.COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK,
                        Items.REPEATING_COMMAND_BLOCK, Items.BARRIER, Items.STRUCTURE_BLOCK, Items.STRUCTURE_VOID,
                        Items.DEBUG_STICK, Items.LIGHT, Items.JIGSAW, Items.COMMAND_BLOCK_MINECART).contains(gift),
                        "Box produced a normal item " + gift);
            }
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void shellBootsAndBlock(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        BlockPos pos = p.blockPosition().below();
        level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
        var shell = hold(p, RANDOM_WAND.get(), 2);
        shell.useOn(click(p, pos));
        t.assertTrue(!level.getBlockState(pos).is(Blocks.BARRIER) && shell.getCount() == 1, "Shell transformation");
        level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(RANDOM_BOOTS.get()));
        p.setOnGround(true);
        ModEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        t.assertTrue(!level.getBlockState(pos).is(Blocks.BARRIER), "Boots transform contact block");
        level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
        ModEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        t.assertTrue(level.getBlockState(pos).is(Blocks.BARRIER), "Boots do not reroll while stationary");
        var block = ModBlocks.RANDOM_BLOCK.get();
        t.assertTrue(block.defaultBlockState().getDestroySpeed(level, pos)
                == Blocks.DIRT.defaultBlockState().getDestroySpeed(level, pos), "Dirt hardness");
        var area = new AABB(pos).inflate(1);
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        var pool = new HashSet<Item>();
        ITEMS.getEntries().forEach(entry -> pool.add(entry.get()));
        t.assertTrue(pool.size() == 30 && pool.contains(RANDOM_BLOCK.get()), "All 30 distinct entries include the block");
        for (int i = 0; i < 8; i++)
        {
            block.playerDestroy(level, p, pos, block.defaultBlockState(), null, ItemStack.EMPTY);
            var drops = level.getEntitiesOfClass(ItemEntity.class, area, e -> e.isAlive());
            t.assertTrue(!drops.isEmpty() && drops.size() <= Math.min(32, pool.size()), "Drop count");
            var seen = new HashSet<Item>();
            for (var drop : drops)
            {
                Item item = drop.getItem().getItem();
                t.assertTrue(seen.add(item) && pool.contains(item), "Only distinct mod items");
                drop.discard();
            }
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void eggAndTradingVillager(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        var pos = p.blockPosition().below();
        // Select a harmless registry result, even when the entity ordering changes.
        var random = RandomSource.create();
        int seed = 0;
        do { random.setSeed(++seed); }
        while (Randomness.randomEntityType(random) != EntityType.COW && seed < 10000);
        t.assertTrue(seed < 10000, "Cow must be in the pool");
        level.getRandom().setSeed(seed);
        var egg = hold(p, RANDOM_SPAWN_EGG.get(), 2);
        egg.useOn(click(p, pos));
        t.assertTrue(egg.getCount() == 1 && level.getEntities(EntityType.COW, new AABB(pos).inflate(3),
                e -> e.isAlive()).size() == 1, "One egg produces one live mob");
        var token = hold(p, RANDOM_VILLAGER.get(), 2);
        token.useOn(click(p, pos));
        var villagers = level.getEntitiesOfClass(RandomVillager.class, new AABB(pos).inflate(3));
        t.assertTrue(token.getCount() == 1 && villagers.size() == 1, "One villager per token");
        var offers = villagers.get(0).getOffers();
        t.assertTrue(offers.size() == 8, "Eight trades");
        for (var offer : offers)
        {
            for (var stack : new ItemStack[]{offer.getBaseCostA(), offer.getResult()})
                t.assertTrue(!stack.isEmpty() && stack.getCount() <= stack.getMaxStackSize(), "Valid trade stack");
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void fruitPotionAndWatchRefresh(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        var food = p.getFoodData();
        food.setFoodLevel(20);
        food.setSaturation(5);
        var fruit = hold(p, RANDOM_FRUIT.get(), 3);
        fruit.finishUsingItem(level, p);
        t.assertTrue(food.getFoodLevel() == 345 && food.getSaturationLevel() == 330 && fruit.getCount() == 2,
                "Fruit gives +325 hunger and saturation beyond 20");
        double pct = p.getAttributeValue(ModAttributes.HEALTH_MODIFIER.get());
        t.assertTrue(pct >= 0.01 && pct <= 2 && Math.abs(p.getMaxHealth() - Math.max(1, 20 * pct)) < 0.001,
                "Health correction actually scales max HP");
        food.setFoodLevel(Integer.MAX_VALUE - 2);
        fruit.finishUsingItem(level, p);
        t.assertTrue(food.getFoodLevel() == Integer.MAX_VALUE, "Food overflow");
        var cow = t.spawn(EntityType.COW, 1, 1, 1);
        t.assertTrue(fruit.finishUsingItem(level, cow).isEmpty(), "Non-player consumes fruit");
        var bottle = new ItemStack(RANDOM_POTION.get()).finishUsingItem(level, p);
        t.assertTrue(bottle.is(Items.GLASS_BOTTLE) && p.getActiveEffects().stream().anyMatch(e -> e.getDuration() == 9600),
                "Potion gives a bottle and eight-minute effect");
        var mob = EntityType.ZOMBIE.create(level);
        mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        for (int i = 0; i < 2; i++)
        {
            EntityAttributeReset.reset(mob);
            t.assertTrue(mob.getArmorValue() == 10 && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == 8,
                    "Refresh must retain but not stack armor and attack bonuses");
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void damageJumpAndArmor(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        hold(p, RANDOM_SWORD.get(), 1);
        var cow = t.spawn(EntityType.COW, 1, 1, 1);
        var damage = new LivingDamageEvent(cow, level.damageSources().playerAttack(p), 1);
        ModEvents.onLivingDamage(damage);
        t.assertTrue(damage.getAmount() > 1 && damage.getAmount() <= 2_100_000_000F, "Seeded melee roll");
        cow.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RANDOM_CHESTPLATE.get()));
        cow.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RANDOM_LEGGINGS.get()));
        cow.getRandom().setSeed(446);
        var hit = new LivingDamageEvent(cow, level.damageSources().generic(), 100);
        ModEvents.onLivingDamage(hit);
        t.assertTrue(hit.getAmount() >= 0 && hit.getAmount() < 100, "Seeded chest reduction");
        var fall = new LivingDamageEvent(cow, level.damageSources().fall(), 100);
        ModEvents.onLivingDamage(fall);
        t.assertTrue(fall.getAmount() == 0, "Fall immunity");
        ModEvents.onLivingJump(new LivingEvent.LivingJumpEvent(cow));
        double height = 0;
        for (double v = cow.getDeltaMovement().y; v > 0; v = (v - 0.08) * 0.98) height += v;
        t.assertTrue(height > 0 && height <= 32.001 && Math.abs(height - Math.rint(height)) < 0.001, "Seeded jump arc");
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void bowAmmoAndFirework(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        var bow = hold(p, RANDOM_BOW.get(), 1);
        var ammo = new ItemStack(RANDOM_ARROW.get(), 3);
        p.setItemInHand(InteractionHand.OFF_HAND, ammo);
        ModEvents.onArrowLoose(new ArrowLooseEvent(p, bow, level, 1, true));
        t.assertTrue(ammo.getCount() == 3, "Short draw consumes nothing");
        var random = RandomSource.create();
        int seed = 0;
        do { random.setSeed(++seed); }
        while (Randomness.randomMiscEntityType(random) != EntityType.ARROW && seed < 10000);
        t.assertTrue(seed < 10000, "Arrow must be in the pool");
        p.getRandom().setSeed(seed);
        var event = new ArrowLooseEvent(p, bow, level, 20, true);
        ModEvents.onArrowLoose(event);
        var area = p.getBoundingBox().inflate(2);
        t.assertTrue(event.isCanceled() && ammo.getCount() == 2 && level.getEntitiesOfClass(Arrow.class, area,
                a -> a.getOwner() == p && a.getDeltaMovement().length() > 2.9).size() == 1, "Charged shot and cost");
        var item = hold(p, RANDOM_FIREWORK.get(), 1);
        item.use(level, p, MAIN_HAND);
        var rockets = level.getEntitiesOfClass(FireworkRocketEntity.class, area);
        t.assertTrue(item.getCount() == 1 && rockets.size() == 1, "Reusable firework");
        var tag = rockets.get(0).getItem().getTagElement("Fireworks");
        var effects = tag.getList("Explosions", Tag.TAG_COMPOUND);
        t.assertTrue(tag.getByte("Flight") >= 1 && tag.getByte("Flight") <= 3 &&
                !effects.isEmpty() && effects.size() <= 4, "Flight and explosion count");
        for (int i = 0; i < effects.size(); i++)
        {
            var e = effects.getCompound(i);
            t.assertTrue(e.getByte("Type") >= 0 && e.getByte("Type") <= 4 &&
                    e.getIntArray("Colors").length > 0, "Explosion shape and colors");
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void clientItemServerContracts(GameTestHelper t)
    {
        var p = wearer(t);
        for (Item item : new Item[]{RANDOM_WATCH.get(), RANDOM_MUSIC.get(), RANDOM_NAME.get(), RANDOM_TEXTURE.get()})
        {
            var stack = hold(p, item, 1);
            stack.use(t.getLevel(), p, MAIN_HAND);
            t.assertTrue(!stack.isEmpty() && p.getCooldowns().isOnCooldown(item), "Reusable client action " + item);
        }
        var helmet = new ItemStack(RANDOM_HELMET.get());
        p.setItemSlot(EquipmentSlot.HEAD, helmet);
        t.assertTrue(p.getItemBySlot(EquipmentSlot.HEAD) == helmet && !helmet.isDamageableItem(), "Helmet");
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void wormholeRespectsBorder(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        var border = level.getWorldBorder();
        // FakePlayer's default connection ignores teleports. Exercise the vanilla
        // position update and suppress only the outbound network packet.
        p.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), p) {
            @Override public void send(Packet<?> packet) { }
        };
        double cx = border.getCenterX(), cz = border.getCenterZ(), size = border.getSize();
        try
        {
            var start = p.position();
            border.setCenter(start.x, start.z);
            border.setSize(48);
            var stack = hold(p, RANDOM_WORMHOLE.get(), 1);
            p.fallDistance = 10;
            p.setDeltaMovement(0, -3, 0);
            stack.use(level, p, MAIN_HAND);
            t.assertTrue(border.isWithinBounds(p.blockPosition()) && p.position().distanceTo(start) >= 1 &&
                    p.fallDistance == 0 && p.getDeltaMovement().lengthSqr() == 0, "Border-safe teleport resets falling");
            t.assertTrue(!stack.isEmpty() && p.getCooldowns().isOnCooldown(stack.getItem()), "Wormhole cooldown");
        }
        finally
        {
            border.setCenter(cx, cz);
            border.setSize(size);
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void curioSlotsRollsAndModifiers(GameTestHelper t)
    {
        var p = wearer(t);
        String[] slots = {"back", "bracelet", "head", "necklace", "feet"};
        Item[] items = {RANDOM_BACK_ACCESSORY.get(), RANDOM_HAND_ACCESSORY.get(),
                RANDOM_HEAD_ACCESSORY.get(), RANDOM_NECKLACE.get(), RANDOM_FOOT_ACCESSORY.get()};
        double[] mins = {1, 0.1, 1, 1, 0.01}, maxes = {100, 100, 200, 100, 20};
        long now = t.getLevel().getGameTime();
        for (int i = 0; i < slots.length; i++)
        {
            var item = (RandomCurioItem) items[i];
            var stack = new ItemStack(item);
            var context = new SlotContext(slots[i], p, 0, false, true);
            t.assertTrue(item.canEquip(context, stack) &&
                    !item.canEquip(new SlotContext("wrong", p, 0, false, true), stack), slots[i] + " slot");
            item.curioTick(context, stack);
            var tag = stack.getOrCreateTag();
            var value = tag.getDouble(VALUE);
            t.assertTrue(Math.abs(value) >= mins[i] && Math.abs(value) <= maxes[i]
                    && tag.getLong(NEXT) == now + 300, slots[i] + " range and period");
            item.curioTick(context, stack);
            t.assertTrue(tag.getDouble(VALUE) == value, "No per-tick reroll");
            var modifiers = item.getAttributeModifiers(context, UUID.randomUUID(), stack);
            p.getAttributes().addTransientAttributeModifiers(modifiers);
            double actual = switch (i)
            {
                case 0 -> p.getAbilities().getFlyingSpeed() / 0.05D;
                case 1 -> p.getAttributeValue(ModAttributes.MINING_SPEED.get());
                case 2 -> p.getAttributeValue(ModAttributes.INTELLIGENCE.get());
                case 3 -> p.getAttributeValue(ModAttributes.QUALITY.get());
                default -> p.getAttributeValue(ModAttributes.RANDOM_SPEED.get());
            };
            t.assertTrue(Math.abs(actual - value) < 0.0001, "Applied " + slots[i]);
            if (i == 4)
                t.assertTrue(Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) -
                        p.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * Math.max(0, 1 + value)) < 0.0001, "Foot speed");
            p.getAttributes().removeAttributeModifiers(modifiers);
            tag.putLong(NEXT, now);
            item.curioTick(context, stack);
            t.assertTrue(tag.getLong(NEXT) == now + 300, "Due reroll");
            item.onUnequip(context, ItemStack.EMPTY, stack);
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void curioCraftMiningAndTargeting(GameTestHelper t)
    {
        var p = wearer(t);
        var level = t.getLevel();
        var inventory = CuriosApi.getCuriosInventory(p).resolve().orElseThrow();
        inventory.setEquippedCurio("necklace", 0, new ItemStack(RANDOM_NECKLACE.get()));
        var mob = t.spawn(EntityType.ZOMBIE, 1, 1, 1);
        p.getAttribute(ModAttributes.QUALITY.get()).setBaseValue(50);
        mob.setTarget(p);
        t.assertTrue(mob.getTarget() == null, "Quality 50 prevents aggro");
        p.getAttribute(ModAttributes.QUALITY.get()).setBaseValue(49);
        mob.setTarget(p);
        t.assertTrue(mob.getTarget() == p, "Quality 49 allows aggro");
        p.getAttribute(ModAttributes.MINING_SPEED.get()).setBaseValue(7.5);
        var speed = new net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed(p,
                Blocks.STONE.defaultBlockState(), 2f, p.blockPosition());
        RandomAccessoryEvents.onBreakSpeed(speed);
        t.assertTrue(speed.getNewSpeed() == 15f, "Mining multiplier");
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(p.inventoryMenu, 3, 3);
        var result = new ItemStack(Items.STICK, 4);
        var craft = new net.minecraftforge.event.entity.player.PlayerEvent.ItemCraftedEvent(p, result, grid);
        p.getAttribute(ModAttributes.INTELLIGENCE.get()).setBaseValue(100);
        RandomAccessoryEvents.onCrafted(craft);
        t.assertTrue(p.getInventory().countItem(Items.STICK) == 0, "No bonus at 100");
        p.getAttribute(ModAttributes.INTELLIGENCE.get()).setBaseValue(101);
        RandomAccessoryEvents.onCrafted(craft);
        t.assertTrue(p.getInventory().countItem(Items.STICK) == 4, "Exactly one extra 3x3 result over 100");
        inventory.setEquippedCurio("belt", 0, new ItemStack(RANDOM_BELT.get()));
        var sleep = new net.minecraftforge.event.entity.player.PlayerSleepInBedEvent(p, java.util.Optional.of(p.blockPosition()));
        RandomAccessoryEvents.onSleep(sleep);
        t.assertTrue(sleep.getResultStatus() != null, "Belt prevents sleep");
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void livingTypesAndSpectatorExclusions(GameTestHelper t)
    {
        var player = wearer(t);
        var pos = player.blockPosition().below();
        var level = t.getLevel();
        level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(RANDOM_BOOTS.get()));
        player.setOnGround(true);
        player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        ModEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        t.assertTrue(level.getBlockState(pos).is(Blocks.BARRIER), "Spectator must not reroll floor blocks");
        var random = RandomSource.create(1024);
        for (int i = 0; i < 256; i++)
        {
            var type = Randomness.randomMiscEntityType(random);
            t.assertTrue(!DefaultAttributes.hasSupplier(type) && type != EntityType.ARMOR_STAND,
                    "A random arrow rolled a living entity " + type);
        }
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void canceledSpawnsKeepItems(GameTestHelper t)
    {
        var level = t.getLevel();
        var p = wearer(t);
        var pos = p.blockPosition().below();
        var cancel = new RejectSpawn();
        MinecraftForge.EVENT_BUS.register(cancel);
        try
        {
            var egg = hold(p, RANDOM_SPAWN_EGG.get(), 1);
            var random = RandomSource.create();
            int seed = 0;
            do { random.setSeed(++seed); }
            while (Randomness.randomEntityType(random) != EntityType.COW && seed < 10000);
            level.getRandom().setSeed(seed);
            egg.useOn(click(p, pos));
            t.assertTrue(egg.getCount() == 1 && cancel.canceled == 1, "Canceled egg spawn must keep item");
            var villager = hold(p, RANDOM_VILLAGER.get(), 1);
            villager.useOn(click(p, pos));
            t.assertTrue(villager.getCount() == 1 && cancel.canceled == 2, "Canceled villager spawn must keep token");
            var bow = hold(p, RANDOM_BOW.get(), 1);
            var arrows = new ItemStack(RANDOM_ARROW.get(), 1);
            p.setItemInHand(InteractionHand.OFF_HAND, arrows);
            seed = 0;
            do { random.setSeed(++seed); }
            while (Randomness.randomMiscEntityType(random) != EntityType.ARROW && seed < 10000);
            p.getRandom().setSeed(seed);
            ModEvents.onArrowLoose(new ArrowLooseEvent(p, bow, level, 20, true));
            t.assertTrue(arrows.getCount() == 1 && cancel.canceled == 3, "Canceled shot must keep ammo");
        }
        finally
        {
            MinecraftForge.EVENT_BUS.unregister(cancel);
        }
        t.succeed();
    }

    public static final class RejectSpawn
    {
        int canceled;

        @SubscribeEvent
        public void cancel(EntityJoinLevelEvent event)
        {
            if (event.getEntity().getType() == EntityType.COW || event.getEntity() instanceof RandomVillager
                    || event.getEntity() instanceof Arrow)
            {
                event.setCanceled(true);
                canceled++;
            }
        }
    }

    @GameTest(template = "empty")
    public static void watchEditAndResetAllAttributes(GameTestHelper t)
    {
        var p = wearer(t);
        var level = t.getLevel();
        var editor = new WatchEditor();
        var mob = t.spawn(EntityType.ZOMBIE, 1, 1, 1);
        var id = mob.getUUID();
        t.assertTrue(editor.apply(p, NOAI, id, null, "", 0) && mob.isNoAi(), "Disable AI");
        t.assertTrue(editor.apply(p, HEALTH, id, null, "", 44) && mob.getHealth() == 44, "Adjust health");
        t.assertTrue(editor.apply(p, ARMOR, id, null, "", 15) && mob.getArmorValue() == 15, "Adjust armor");
        t.assertTrue(editor.apply(p, ATTACK, id, null, "", 33)
                && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == 33, "Adjust attack");
        t.assertTrue(editor.apply(p, HOSTILE, id, null, "", 0) && mob.getTarget() == p, "Set hostile target");
        t.assertTrue(editor.apply(p, FRIENDLY, id, null, "", 0) && mob.getTarget() == null && mob.isAlliedTo(p),
                "Friendly relation");
        t.assertTrue(editor.apply(p, REFRESH, id, null, "", 0) && !mob.isNoAi() && !mob.isAlliedTo(p)
                && mob.getHealth() == 20 && mob.getArmorValue() == 2, "Reset AI, team and species stats");
        var wolf = t.spawn(EntityType.WOLF, 1, 1, 1);
        // FakePlayer is absent from the online player list, so getOwner() cannot
        // resolve it. Check the actual synchronized and persisted owner ID.
        t.assertTrue(editor.apply(p, TAME, wolf.getUUID(), null, "", 0) && wolf.isTame()
                && p.getUUID().equals(wolf.getOwnerUUID()), "Tame wolf");
        t.assertTrue(editor.apply(p, KILL, id, null, "", 0) && !mob.isAlive(), "Delete mob");
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void watchSpawnPasteAndRejectInvalidEdits(GameTestHelper t)
    {
        var p = wearer(t);
        var editor = new WatchEditor();
        var cow = t.spawn(EntityType.COW, 1, 1, 1);
        var id = cow.getUUID();
        var pos = p.position();
        var box = p.getBoundingBox().inflate(2);
        t.assertTrue(editor.apply(p, HEALTH, id, null, "", 55), "Adjust original");
        t.assertTrue(editor.apply(p, COPY, id, null, "", 0) && editor.hasCopy(), "Server clipboard");
        t.assertTrue(!new WatchEditor().hasCopy(), "No clipboard leakage between sessions");
        t.assertTrue(editor.apply(p, PASTE, null, pos, "minecraft:player", 0), "Paste server copy only");
        var copies = t.getLevel().getEntities(EntityType.COW, box, c -> !c.getUUID().equals(id));
        t.assertTrue(copies.size() == 1 && copies.get(0).getHealth() == 55, "Fresh UUID, same stats");
        t.assertTrue(editor.apply(p, SPAWN, null, pos, "minecraft:pig", 0)
                && t.getLevel().getEntities(EntityType.PIG, box, c -> c.isAlive()).size() == 1, "Spawn requested mob");
        for (String type : new String[]{"minecraft:player", "minecraft:tnt", "missing:id", ":"})
            t.assertTrue(!editor.apply(p, SPAWN, null, pos, type, 0), "Reject invalid type " + type);
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1, 1025})
            t.assertTrue(!editor.apply(p, HEALTH, id, null, "", value) && cow.getHealth() == 55, "Reject invalid value");
        t.assertTrue(!editor.apply(p, PASTE, null, pos.add(1000, 0, 0), "", 0)
                && !editor.apply(p, PASTE, null, new Vec3(Double.NaN, 0, 0), "", 0), "Bounded placement");
        t.assertTrue(!editor.apply(p, KILL, p.getUUID(), null, "", 0) && p.isAlive(), "No player editing");
        p.moveTo(pos.add(100, 0, 0));
        t.assertTrue(!editor.apply(p, KILL, id, null, "", 0) && cow.isAlive(), "Distance rechecked by server");
        t.succeed();
    }

    @GameTest(template = "empty")
    public static void ringBeltAndCharm(GameTestHelper t)
    {
        var p = wearer(t);
        var level = t.getLevel();
        var ring = (RandomCurioItem) RANDOM_RING.get();
        var stack = new ItemStack(ring);
        var slot = new SlotContext("ring", p, 0, false, true);
        ring.curioTick(slot, stack);
        t.assertTrue(p.getActiveEffects().stream().anyMatch(e -> e.getDuration() == 2400), "Two minute ring effect");
        p.removeAllEffects();
        ring.curioTick(slot, stack);
        t.assertTrue(!p.getActiveEffects().isEmpty(), "Ring repairs removed effect");
        ring.onUnequip(slot, ItemStack.EMPTY, stack);
        t.assertTrue(p.getActiveEffects().isEmpty(), "Effect removed on unequip");
        var belt = (RandomCurioItem) RANDOM_BELT.get();
        var beltStack = new ItemStack(belt);
        long old = level.getDayTime();
        try
        {
            level.setDayTime(23999L);
            belt.curioTick(new SlotContext("belt", p, 0, false, true), beltStack);
            double roll = beltStack.getOrCreateTag().getDouble(VALUE);
            t.assertTrue(roll >= 1 && roll <= 100 && level.getDayTime() == 24000, "First night shortening");
        }
        finally { level.setDayTime(old); }
        var inventory = CuriosApi.getCuriosInventory(p).resolve().orElseThrow();
        inventory.setEquippedCurio("charm", 0, new ItemStack(RANDOM_CHARM.get()));
        var arrow = new Arrow(level, p.getX(), p.getEyeY(), p.getZ());
        arrow.setDeltaMovement(1, 0, 0);
        var impact = new ProjectileImpactEvent(arrow, new EntityHitResult(p));
        RandomAccessoryEvents.onProjectileImpact(impact);
        t.assertTrue(arrow.getOwner() == p && arrow.getDeltaMovement().x < 0, "Equipped charm reflects a projectile");
        t.succeed();
    }
}
