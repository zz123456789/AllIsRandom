package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs
{
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AllIsRandom.MODID);

    public static final RegistryObject<CreativeModeTab> ALL_IS_RANDOM_TAB = CREATIVE_MODE_TABS.register("all_is_random_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.RANDOM_GIVER.get()))
                    .title(Component.translatable("itemGroup.all_is_random"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.RANDOM_GIVER.get());
                        output.accept(ModItems.RANDOM_WAND.get());
                        output.accept(ModItems.RANDOM_SPAWN_EGG.get());
                        output.accept(ModItems.RANDOM_VILLAGER.get());
                        output.accept(ModItems.RANDOM_POTION.get());
                        output.accept(ModItems.RANDOM_SWORD.get());
                        output.accept(ModItems.RANDOM_PICKAXE.get());
                        output.accept(ModItems.RANDOM_BOOTS.get());
                        output.accept(ModItems.RANDOM_CHESTPLATE.get());
                        output.accept(ModItems.RANDOM_LEGGINGS.get());
                        output.accept(ModItems.RANDOM_HELMET.get());
                        output.accept(ModItems.RANDOM_BOW.get());
                        output.accept(ModItems.RANDOM_ARROW.get());
                        output.accept(ModItems.RANDOM_BLOCK.get());
                        output.accept(ModItems.RANDOM_BOX.get());
                        output.accept(ModItems.RANDOM_MUSIC.get());
                        output.accept(ModItems.RANDOM_FIREWORK.get());
                        output.accept(ModItems.RANDOM_WATCH.get());
                        output.accept(ModItems.RANDOM_NAME.get());
                        output.accept(ModItems.RANDOM_TEXTURE.get());
                        output.accept(ModItems.RANDOM_WORMHOLE.get());
                        output.accept(ModItems.RANDOM_BACK_ACCESSORY.get());
                        output.accept(ModItems.RANDOM_HAND_ACCESSORY.get());
                        output.accept(ModItems.RANDOM_HEAD_ACCESSORY.get());
                        output.accept(ModItems.RANDOM_NECKLACE.get());
                        output.accept(ModItems.RANDOM_RING.get());
                        output.accept(ModItems.RANDOM_BELT.get());
                        output.accept(ModItems.RANDOM_CHARM.get());
                        output.accept(ModItems.RANDOM_FOOT_ACCESSORY.get());
                        output.accept(ModItems.RANDOM_FRUIT.get());
                    })
                    .build());
}
