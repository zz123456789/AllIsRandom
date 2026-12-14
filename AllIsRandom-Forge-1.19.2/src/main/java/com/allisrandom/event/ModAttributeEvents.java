package com.allisrandom.event;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModEntities;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Mod-bus handler: attaches the health-modifier attribute to EVERY living
// entity type with the 100% default, so "任何拥有该属性的对象" is literally
// every living thing - players, mobs, armor stands, everything.
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModAttributeEvents
{
    @SubscribeEvent
    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event)
    {
        event.put(ModEntities.RANDOM_VILLAGER.get(), Villager.createAttributes().build());
    }

    @SubscribeEvent
    public static void onEntityAttributeModification(EntityAttributeModificationEvent event)
    {
        for (EntityType<? extends LivingEntity> type : event.getTypes())
        {
            event.add(type, ModAttributes.HEALTH_MODIFIER.get());
        }
        event.add(EntityType.PLAYER, ModAttributes.MINING_SPEED.get());
        event.add(EntityType.PLAYER, ModAttributes.INTELLIGENCE.get());
        event.add(EntityType.PLAYER, ModAttributes.QUALITY.get());
        event.add(EntityType.PLAYER, ModAttributes.RANDOM_SPEED.get());
    }
}
