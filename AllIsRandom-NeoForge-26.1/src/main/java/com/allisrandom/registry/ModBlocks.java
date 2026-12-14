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
    // 26.1: registerBlock's Function receives the Block.Properties with the
    // registration id already injected - a plain Supplier would leave
    // "Block id not set" and crash the RegisterEvent.
    public static final DeferredBlock<Block> RANDOM_BLOCK = BLOCKS.registerBlock("random_block",
            props -> new RandomBlock(props.mapColor(MapColor.DIRT).strength(0.5F).sound(SoundType.GRAVEL)));
}
