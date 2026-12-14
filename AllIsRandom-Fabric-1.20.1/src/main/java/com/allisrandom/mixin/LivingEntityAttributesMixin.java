package com.allisrandom.mixin;

import com.allisrandom.registry.ModAttributes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Fabric replacement for Forge's EntityAttributeModificationEvent: every
// LivingEntity's attribute map is built through createLivingAttributes, so
// adding the health-modifier attribute here attaches it to EVERY living
// entity (players, mobs, armor stands, ...) with its 100% default.
@Mixin(LivingEntity.class)
public abstract class LivingEntityAttributesMixin
{
    @ModifyReturnValue(method = "createLivingAttributes", at = @At("RETURN"))
    private static AttributeSupplier.Builder allisrandom$addHealthModifier(AttributeSupplier.Builder builder)
    {
        if (ModAttributes.HEALTH_MODIFIER != null)
        {
            builder.add(ModAttributes.HEALTH_MODIFIER);
        }
        return builder;
    }
}
