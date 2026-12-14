package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import com.allisrandom.entity.RandomVillager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities
{
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, AllIsRandom.MODID);

    public static final RegistryObject<EntityType<RandomVillager>> RANDOM_VILLAGER =
            ENTITY_TYPES.register("random_villager", () -> EntityType.Builder
                    .of(RandomVillager::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("random_villager"));

    private ModEntities()
    {
    }
}
