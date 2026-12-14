package com.allisrandom.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-safe logic shared by the singleplayer watch and regression tests. */
public final class WatchActions
{
    private WatchActions() {}

    public static void resetAttributes(LivingEntity living)
    {
        living.removeAllEffects();
        @SuppressWarnings("unchecked")
        EntityType<? extends LivingEntity> type = (EntityType<? extends LivingEntity>) living.getType();
        AttributeSupplier defaults = DefaultAttributes.getSupplier(type);
        for (Attribute attribute : BuiltInRegistries.ATTRIBUTE)
        {
            var holder = BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute);
            AttributeInstance current = living.getAttribute(holder);
            if (current == null)
            {
                continue;
            }
            AttributeInstance template = defaults == null ? null : defaults.createInstance(ignored -> {}, holder);
            if (template != null)
            {
                current.replaceFrom(template);
            }
            else
            {
                current.removeModifiers();
                current.setBaseValue(attribute.getDefaultValue());
            }
        }
        // Unchanged equipment will not be detected as newly equipped on the next tick.
        for (EquipmentSlot slot : EquipmentSlot.values())
        {
            ItemStack stack = living.getItemBySlot(slot);
            if (stack.isEmpty() || stack.isBroken())
            {
                continue;
            }
            stack.forEachModifier(slot, (attribute, modifier) -> {
                AttributeInstance target = living.getAttribute(attribute);
                if (target != null)
                {
                    target.removeModifier(modifier.id());
                    target.addTransientModifier(modifier);
                }
            });
        }
        living.setHealth(living.getMaxHealth());
    }

    public static LivingEntity pickEntity(Iterable<? extends Entity> candidates, Vec3 from, Vec3 to)
    {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity candidate : candidates)
        {
            if (!(candidate instanceof LivingEntity living) || living instanceof Player || !living.isAlive())
            {
                continue;
            }
            AABB box = living.getBoundingBox().inflate(0.4D);
            Vec3 hit = box.contains(from) ? from : box.clip(from, to).orElse(null);
            if (hit != null && from.distanceToSqr(hit) < bestDist)
            {
                bestDist = from.distanceToSqr(hit);
                best = living;
            }
        }
        return best;
    }
}
