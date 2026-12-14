package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import com.allisrandom.block.RandomBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.Material;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks
{
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, AllIsRandom.MODID);

    // Random Block: as soft as dirt; mining it rolls the whole mod item pool.
    public static final RegistryObject<Block> RANDOM_BLOCK = BLOCKS.register("random_block",
            () -> new RandomBlock(Block.Properties.of(Material.DIRT).strength(0.5F).sound(SoundType.GRAVEL)));
}
