package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import com.allisrandom.block.RandomBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

public class ModBlocks
{
    // Random Block: as soft as dirt; mining it rolls the whole mod item pool.
    public static Block RANDOM_BLOCK;

    public static void register()
    {
        RANDOM_BLOCK = Registry.register(BuiltInRegistries.BLOCK,
                new ResourceLocation(AllIsRandom.MODID, "random_block"),
                new RandomBlock(Block.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL)));
    }
}
