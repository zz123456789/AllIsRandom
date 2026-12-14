package com.allisrandom.showcase.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps concurrent desktop activity from moving this opt-in capture camera. */
@Mixin(MouseHandler.class)
public abstract class RedrawMouseMixin
{
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void allisrandom$fixedCaptureCamera(CallbackInfo ci)
    {
        if (Boolean.getBoolean("all_is_random.redrawCheck")) ci.cancel();
    }
}
