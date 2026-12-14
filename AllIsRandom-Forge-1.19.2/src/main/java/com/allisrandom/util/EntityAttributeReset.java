package com.allisrandom.util;

import net.minecraft.core.Registry;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

/** Server-side attribute reset shared with the pocket watch's refresh action. */
public final class EntityAttributeReset
{
    private EntityAttributeReset() { }

    @SuppressWarnings("unchecked") // The supplied instance proves its entity type is living.
    public static void reset(LivingEntity living)
    {
        AttributeSupplier defaults = DefaultAttributes.getSupplier(
                (EntityType<? extends LivingEntity>) living.getType());
        for (Attribute attribute : Registry.ATTRIBUTE)
        {
            AttributeInstance instance = living.getAttributes().getInstance(attribute);
            if (instance != null)
            {
                // Attribute defaults are generic (e.g. 20 HP); registered entity
                // defaults retain species values such as the cow's 10 HP.
                instance.setBaseValue(defaults != null && defaults.hasAttribute(attribute)
                        ? defaults.getBaseValue(attribute) : attribute.getDefaultValue());
                instance.removeModifiers();
            }
        }
        // The equipment tracker only reapplies bonuses when a slot changes.
        for (EquipmentSlot slot : EquipmentSlot.values())
        {
            living.getAttributes().addTransientAttributeModifiers(
                    living.getItemBySlot(slot).getAttributeModifiers(slot));
        }
    }
}
