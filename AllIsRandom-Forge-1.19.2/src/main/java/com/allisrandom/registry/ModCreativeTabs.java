package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs
{
    private ModCreativeTabs() {}

    public static final CreativeModeTab ALL_IS_RANDOM_TAB = new CreativeModeTab(AllIsRandom.MODID)
    {
        @Override
        public ItemStack makeIcon()
        {
            return new ItemStack(ModItems.RANDOM_GIVER.get());
        }
    };
}
