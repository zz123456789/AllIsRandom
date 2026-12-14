package com.allisrandom.block;

import com.allisrandom.registry.ModItems;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;

// Loot is added through BlockDropsEvent so canceled drops and game rules are respected.
public class RandomBlock extends Block
{
    public RandomBlock(Properties properties)
    {
        super(properties);
    }

    public static List<ItemStack> rollDrops(RandomSource random)
    {
        List<Item> pool = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries())
        {
            pool.add(entry.get());
        }
        List<ItemStack> drops = new ArrayList<>();
        int kinds = Math.min(1 + random.nextInt(32), pool.size());
        for (int i = 0; i < kinds; i++)
        {
            int j = i + random.nextInt(pool.size() - i);
            Item tmp = pool.get(i);
            pool.set(i, pool.get(j));
            pool.set(j, tmp);
            drops.add(new ItemStack(pool.get(i)));
        }
        return drops;
    }
}