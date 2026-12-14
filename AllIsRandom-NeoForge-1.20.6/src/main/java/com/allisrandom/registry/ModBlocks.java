package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import com.allisrandom.block.RandomBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks
{
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AllIsRandom.MODID);

    // Random Block: as soft as dirt; mining it rolls the whole mod item pool.
    public static final DeferredBlock<Block> RANDOM_BLOCK = BLOCKS.register("random_block",
            () -> new RandomBlock(Block.Properties.of().mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL)));
}
