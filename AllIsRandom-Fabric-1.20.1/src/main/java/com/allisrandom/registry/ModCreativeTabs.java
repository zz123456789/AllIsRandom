package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public class ModCreativeTabs
{
    public static CreativeModeTab ALL_IS_RANDOM_TAB;

    public static void register()
    {
        ALL_IS_RANDOM_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
                new ResourceLocation(AllIsRandom.MODID, "all_is_random_tab"),
                CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                        .icon(() -> new ItemStack(ModItems.RANDOM_GIVER))
                        .title(Component.translatable("itemGroup.all_is_random"))
                        .displayItems((parameters, output) -> {
                            output.accept(ModItems.RANDOM_GIVER);
                            output.accept(ModItems.RANDOM_WAND);
                            output.accept(ModItems.RANDOM_SPAWN_EGG);
                            output.accept(ModItems.RANDOM_POTION);
                            output.accept(ModItems.RANDOM_SWORD);
                            output.accept(ModItems.RANDOM_PICKAXE);
                            output.accept(ModItems.RANDOM_BOOTS);
                            output.accept(ModItems.RANDOM_CHESTPLATE);
                            output.accept(ModItems.RANDOM_LEGGINGS);
                            output.accept(ModItems.RANDOM_HELMET);
                            output.accept(ModItems.RANDOM_BOW);
                            output.accept(ModItems.RANDOM_ARROW);
                            output.accept(ModItems.RANDOM_BLOCK);
                            output.accept(ModItems.RANDOM_BOX);
                            output.accept(ModItems.RANDOM_MUSIC);
                            output.accept(ModItems.RANDOM_FIREWORK);
                            output.accept(ModItems.RANDOM_WATCH);
                            output.accept(ModItems.RANDOM_FRUIT);
                        })
                        .build());
    }
}
