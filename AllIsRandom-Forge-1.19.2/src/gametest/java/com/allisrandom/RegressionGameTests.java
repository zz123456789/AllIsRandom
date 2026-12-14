package com.allisrandom;

import com.allisrandom.event.ModEvents;
import com.allisrandom.item.RandomCurioItem;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModItems;
import com.allisrandom.util.EntityAttributeReset;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.UUID;

@GameTestHolder(AllIsRandom.MODID)
@PrefixGameTestTemplate(false)
public final class RegressionGameTests
{
    @GameTest(template = "empty")
    public static void refreshRestoresSpeciesAttributes(GameTestHelper test)
    {
        var cow = EntityType.COW.create(test.getLevel());
        var health = cow.getAttribute(Attributes.MAX_HEALTH);
        health.setBaseValue(100.0D);
        health.addPermanentModifier(new AttributeModifier(UUID.randomUUID(), "test", 50.0D,
                AttributeModifier.Operation.ADDITION));
        EntityAttributeReset.reset(cow);
        check(test, cow.getMaxHealth() == 10.0F, "Refresh must restore a cow's 10 HP, not the generic 20");
        check(test, health.getModifiers().isEmpty(), "Refresh must remove existing attribute modifiers");
        var zombie = EntityType.ZOMBIE.create(test.getLevel());
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(100.0D);
        EntityAttributeReset.reset(zombie);
        check(test, zombie.getAttributeBaseValue(Attributes.ARMOR) == 2.0D,
                "Refresh must preserve the zombie species' base armor");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void equipmentAndAmmo(GameTestHelper test)
    {
        for (var item : new net.minecraft.world.item.Item[] {
                ModItems.RANDOM_PICKAXE.get(), ModItems.RANDOM_HELMET.get(),
                ModItems.RANDOM_CHESTPLATE.get(), ModItems.RANDOM_LEGGINGS.get(), ModItems.RANDOM_BOOTS.get()})
        {
            check(test, !new ItemStack(item).isDamageableItem(), item + " must be unbreakable");
        }
        BowItem bow = (BowItem) ModItems.RANDOM_BOW.get();
        check(test, bow.getAllSupportedProjectiles().test(new ItemStack(ModItems.RANDOM_ARROW.get())),
                "Random arrows must be accepted");
        check(test, !bow.getAllSupportedProjectiles().test(new ItemStack(Items.ARROW)),
                "Vanilla arrows must not start a random bow shot");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void nonPlayerPotionConsumer(GameTestHelper test)
    {
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        ItemStack potions = new ItemStack(ModItems.RANDOM_POTION.get(), 2);
        ItemStack result = potions.finishUsingItem(test.getLevel(), cow);
        check(test, result.getCount() == 1, "Exactly one potion must be consumed");
        check(test, !cow.getActiveEffects().isEmpty(), "A non-player consumer must receive an effect");
        check(test, test.getLevel().getEntitiesOfClass(ItemEntity.class,
                cow.getBoundingBox().inflate(2), item -> item.getItem().is(Items.GLASS_BOTTLE)).size() == 1,
                "The remaining potion stack must not lose its bottle or crash");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void swordDoesNotBuffProjectiles(GameTestHelper test)
    {
        ServerLevel level = test.getLevel();
        FakePlayer player = player(level);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_SWORD.get()));
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        Arrow arrow = new Arrow(level, player);
        LivingDamageEvent projectile = new LivingDamageEvent(cow, DamageSource.arrow(arrow, player), 3.0F);
        ModEvents.onLivingDamage(projectile);
        check(test, projectile.getAmount() == 3.0F, "Switching to a sword must not amplify an arrow");
        LivingDamageEvent thorns = new LivingDamageEvent(cow, DamageSource.thorns(player), 2.0F);
        ModEvents.onLivingDamage(thorns);
        check(test, thorns.getAmount() == 2.0F, "Holding a sword must not amplify thorns");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void canceledAndDisabledDrops(GameTestHelper test)
    {
        ServerLevel level = test.getLevel();
        FakePlayer player = player(level);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_PICKAXE.get()));
        BlockPos pos = test.absolutePos(new BlockPos(1, 1, 1));
        AABB area = new AABB(pos).inflate(1);
        var state = Blocks.STONE.defaultBlockState();
        level.setBlockAndUpdate(pos, state);
        BlockEvent.BreakEvent canceled = new BlockEvent.BreakEvent(level, pos, state, player);
        ModEvents.onBlockBreak(canceled);
        canceled.setCanceled(true); // Emulate a later protection listener.
        flush(level);
        check(test, level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                "Canceled breaks must not create random drops");

        BlockEvent.BreakEvent successful = new BlockEvent.BreakEvent(level, pos, state, player);
        ModEvents.onBlockBreak(successful);
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        flush(level);
        var drops = level.getEntitiesOfClass(ItemEntity.class, area);
        check(test, drops.size() == 1, "An accepted, removed block must yield one bonus drop");
        drops.forEach(ItemEntity::discard);

        var dropsRule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean previous = dropsRule.get();
        try
        {
            dropsRule.set(false, level.getServer());
            level.setBlockAndUpdate(pos, state);
            ModEvents.onBlockBreak(new BlockEvent.BreakEvent(level, pos, state, player));
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            flush(level);
            ModBlocks.RANDOM_BLOCK.get().playerDestroy(level, player, pos,
                    ModBlocks.RANDOM_BLOCK.get().defaultBlockState(), null, player.getMainHandItem());
            check(test, level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                    "Both random drop paths must respect doTileDrops=false");
        }
        finally
        {
            dropsRule.set(previous, level.getServer());
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void registeredAccessorySlots(GameTestHelper test)
    {
        FakePlayer player = player(test.getLevel());
        var helper = CuriosApi.getCuriosHelper();
        var slots = CuriosApi.getSlotHelper();
        int checked = 0;
        for (var registered : ModItems.ITEMS.getEntries())
        {
            if (!(registered.get() instanceof RandomCurioItem item))
            {
                continue;
            }
            var tags = helper.getCurioTags(item);
            check(test, tags.size() == 1, item + " must have one slot type");
            String slot = tags.iterator().next();
            check(test, slots.getSlotType(slot).isPresent(), "Missing slot " + slot);
            check(test, slots.getSlotsForType(player, slot) >= 1, "No player slots for " + slot);
            ItemStack stack = new ItemStack(item);
            SlotContext context = new SlotContext(slot, player, 0, false, true);
            check(test, helper.isStackValid(context, stack), item + " must fit " + slot);
            check(test, item.canEquipFromUse(context, stack), item + " should equip from hand");
            helper.setEquippedCurio(player, slot, 0, stack);
            check(test, helper.findFirstCurio(player, item).isPresent(), item + " was not equipped");
            checked++;
        }
        check(test, checked == 8, "All eight accessories must be registered");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void swappingFlightAccessoriesRestoresAbilities(GameTestHelper test)
    {
        FakePlayer player = player(test.getLevel());
        RandomCurioItem item = (RandomCurioItem) ModItems.RANDOM_BACK_ACCESSORY.get();
        SlotContext context = new SlotContext("back", player, 0, false, true);
        ItemStack first = new ItemStack(item);
        ItemStack second = new ItemStack(item);
        item.curioTick(context, first);
        check(test, player.getAbilities().mayfly, "The back accessory must enable flight");
        item.onUnequip(context, second, first);
        item.curioTick(context, second);
        item.onUnequip(context, ItemStack.EMPTY, second);
        check(test, !player.getAbilities().mayfly, "Swapping accessories must not make flight permanent");
        check(test, Math.abs(player.getAbilities().getFlyingSpeed() - 0.05F) < 0.0001F,
                "Removing a swapped accessory must restore normal flying speed");
        test.succeed();
    }

    private static void check(GameTestHelper test, boolean condition, String message)
    {
        if (!condition)
        {
            test.fail(message);
        }
    }

    private static FakePlayer player(ServerLevel level)
    {
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "regression"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }

    private static void flush(ServerLevel level)
    {
        ModEvents.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END, () -> true, level.getServer()));
    }
}
