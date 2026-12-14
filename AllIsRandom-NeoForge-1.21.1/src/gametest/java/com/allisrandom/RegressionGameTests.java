package com.allisrandom;

import com.allisrandom.event.ModEvents;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModItems;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.UUID;

@GameTestHolder(AllIsRandom.MODID)
@PrefixGameTestTemplate(false)
public final class RegressionGameTests
{
    @GameTest(template = "empty")
    public static void unbreakableEquipment(GameTestHelper test)
    {
        for (Item item : new Item[] { ModItems.RANDOM_PICKAXE.get(), ModItems.RANDOM_HELMET.get(),
                ModItems.RANDOM_CHESTPLATE.get(), ModItems.RANDOM_LEGGINGS.get(), ModItems.RANDOM_BOOTS.get() })
        {
            test.assertTrue(!new ItemStack(item).isDamageableItem(), item + " must be unbreakable");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void nonPlayerPotionConsumer(GameTestHelper test)
    {
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        ItemStack potions = new ItemStack(ModItems.RANDOM_POTION.get(), 2);
        ItemStack result = potions.finishUsingItem(test.getLevel(), cow);
        test.assertTrue(result.getCount() == 1, "Exactly one potion must be consumed");
        test.assertTrue(!cow.getActiveEffects().isEmpty(), "A non-player consumer must receive an effect");
        test.assertTrue(test.getLevel().getEntitiesOfClass(ItemEntity.class, cow.getBoundingBox().inflate(2),
                item -> item.getItem().is(Items.GLASS_BOTTLE)).size() == 1,
                "A non-player with remaining potions must drop the bottle");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void swordDoesNotBuffIndirectDamage(GameTestHelper test)
    {
        ServerLevel level = test.getLevel();
        FakePlayer player = player(level);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_SWORD.get()));
        var cow = test.spawn(EntityType.COW, 1, 1, 1);
        var arrow = EntityType.ARROW.create(level);
        var projectile = new LivingDamageEvent.Pre(cow, new DamageContainer(level.damageSources().arrow(arrow, player), 3.0F));
        ModEvents.onLivingDamage(projectile);
        test.assertTrue(projectile.getNewDamage() == 3.0F, "Switching to the sword must not amplify arrows");
        var thorns = new LivingDamageEvent.Pre(cow, new DamageContainer(level.damageSources().thorns(player), 2.0F));
        ModEvents.onLivingDamage(thorns);
        test.assertTrue(thorns.getNewDamage() == 2.0F, "Holding the sword must not amplify thorns");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void canceledAndDisabledDrops(GameTestHelper test)
    {
        ServerLevel level = test.getLevel();
        FakePlayer player = player(level);
        ItemStack tool = new ItemStack(ModItems.RANDOM_PICKAXE.get());
        BlockPos pos = test.absolutePos(new BlockPos(1, 1, 1));
        var canceled = new BlockDropsEvent(level, pos, Blocks.STONE.defaultBlockState(), null,
                new ArrayList<>(), player, tool);
        canceled.setCanceled(true);
        NeoForge.EVENT_BUS.post(canceled);
        test.assertTrue(canceled.getDrops().isEmpty(), "Canceled drops must not receive a bonus item");

        var allowed = new BlockDropsEvent(level, pos, Blocks.STONE.defaultBlockState(), null,
                new ArrayList<>(), player, tool);
        NeoForge.EVENT_BUS.post(allowed);
        test.assertTrue(allowed.getDrops().size() == 1, "A harvested stone block must receive one bonus item");

        var rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean previous = rule.get();
        try
        {
            rule.set(false, level.getServer());
            var disabled = new BlockDropsEvent(level, pos, ModBlocks.RANDOM_BLOCK.get().defaultBlockState(), null,
                    new ArrayList<>(), player, tool);
            NeoForge.EVENT_BUS.post(disabled);
            test.assertTrue(disabled.getDrops().isEmpty(), "Both random drop paths must obey doTileDrops=false");
        }
        finally
        {
            rule.set(previous, level.getServer());
        }
        test.succeed();
    }

    private static FakePlayer player(ServerLevel level)
    {
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "regression"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return player;
    }
}
