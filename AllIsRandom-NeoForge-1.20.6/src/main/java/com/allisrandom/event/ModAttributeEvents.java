package com.allisrandom.event;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

// Mod-bus handler: attaches the health-modifier attribute to EVERY living
// entity type with the 100% default, so "任何拥有该属性的对象" is literally
// every living thing - players, mobs, armor stands, everything.
@EventBusSubscriber(modid = AllIsRandom.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModAttributeEvents
{
    @SubscribeEvent
    public static void onEntityAttributeModification(EntityAttributeModificationEvent event)
    {
        for (EntityType<? extends LivingEntity> type : event.getTypes())
        {
            // DeferredHolder implements Holder<Attribute> - the 1.20.5+ event key type.
            event.add(type, ModAttributes.HEALTH_MODIFIER);
        }
    }
}
