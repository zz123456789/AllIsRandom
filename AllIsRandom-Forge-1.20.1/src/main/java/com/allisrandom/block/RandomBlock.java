package com.allisrandom.block;

import com.allisrandom.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// Random Block: dirt-soft block that, when mined, drops a random 1 ~ 32 of
// ANY item registered by this mod (including itself). The pool is read live
// from ModItems.ITEMS, so every future item joins the loot automatically.
public class RandomBlock extends Block
{
    public RandomBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, ItemStack tool)
    {
        // The empty loot table keeps stats / exhaustion but drops nothing;
        // the real loot is rolled here.
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (level.isClientSide || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))
        {
            return;
        }

        RandomSource random = level.getRandom();
        List<Item> pool = modItemPool();
        if (pool.isEmpty())
        {
            return;
        }

        // Roll how many DIFFERENT items this break yields: 1 ~ 32.
        int kinds = 1 + random.nextInt(32);
        if (kinds > pool.size())
        {
            // Cannot roll more distinct items than the pool currently holds
            // (it grows automatically as new items are added).
            kinds = pool.size();
        }

        // Partial Fisher-Yates: the first `kinds` entries become distinct picks.
        for (int i = 0; i < kinds; i++)
        {
            int j = i + random.nextInt(pool.size() - i);
            Item tmp = pool.get(i);
            pool.set(i, pool.get(j));
            pool.set(j, tmp);

            ItemEntity entity = new ItemEntity(level,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(pool.get(i)));
            entity.setDefaultPickUpDelay();
            level.addFreshEntity(entity);
        }
    }

    /** Live pool of every item this mod registers - new items join automatically. */
    private static List<Item> modItemPool()
    {
        List<Item> items = new ArrayList<>();
        for (RegistryObject<Item> entry : ModItems.ITEMS.getEntries())
        {
            items.add(entry.get());
        }
        return items;
    }
}
