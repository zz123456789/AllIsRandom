package com.allisrandom.mixin;

import com.allisrandom.event.ModEvents;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Fabric replacement for Forge's LivingJumpEvent: the Random Leggings roll a
// random jump height after every vanilla ground jump. jumpFromGround runs on
// both sides, matching the Forge event's dual-side behaviour.
@Mixin(LivingEntity.class)
public abstract class LivingEntityJumpMixin
{
    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void allisrandom$onJump(CallbackInfo ci)
    {
        ModEvents.onLivingJump((LivingEntity) (Object) this);
    }
}
