package com.allisrandom.mixin;

import com.allisrandom.event.ModEvents;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Fabric replacement for Forge's LivingDamageEvent on the Random Sword,
// Random Chestplate and Random Leggings.
//
// Both players and mobs delegate to these LivingEntity methods. Player has
// its own actuallyHurt override, so hooking that method would miss players.
// Keep vanilla's health, absorption, combat tracking and death pipeline.
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin
{
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void allisrandom$onDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir)
    {
        LivingEntity self = (LivingEntity) (Object) this;
        if (ModEvents.shouldCancelDamage(self, source, amount))
        {
            cir.setReturnValue(false);
        }
    }

    @ModifyReturnValue(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"))
    private float allisrandom$modifyDamage(float amount, DamageSource source, float incomingAmount)
    {
        LivingEntity self = (LivingEntity) (Object) this;
        return ModEvents.applyDamageModifiers(self, source, amount);
    }
}
