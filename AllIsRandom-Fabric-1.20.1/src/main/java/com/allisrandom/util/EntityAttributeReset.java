package com.allisrandom.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** Restores the entity type's configured defaults rather than generic attribute defaults. */
public final class EntityAttributeReset
{
    private EntityAttributeReset() { }

    @SuppressWarnings("unchecked")
    public static void reset(LivingEntity living)
    {
        AttributeSupplier defaults = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) living.getType());
        for (Attribute attribute : BuiltInRegistries.ATTRIBUTE)
        {
            AttributeInstance instance = living.getAttribute(attribute);
            if (instance == null) continue;
            if (defaults != null && defaults.hasAttribute(attribute))
            {
                // Copies both the species-specific base and any default modifiers.
                instance.replaceFrom(defaults.createInstance(ignored -> { }, attribute));
            }
            else
            {
                instance.removeModifiers();
                instance.setBaseValue(attribute.getDefaultValue());
            }
        }
        // Vanilla only installs equipment modifiers when a slot changes. The
        // equipped stacks did not change, so restore their modifiers explicitly.
        for (EquipmentSlot slot : EquipmentSlot.values())
        {
            living.getAttributes().addTransientAttributeModifiers(
                    living.getItemBySlot(slot).getAttributeModifiers(slot));
        }
        living.setHealth(living.getMaxHealth());
    }
}
