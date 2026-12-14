package com.allisrandom.mixin;

import com.allisrandom.client.WatchClientActions;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class WatchClientLevelMixin
{
    @Inject(method = {"tick", "tickEntities"}, require = 2,
            at = @At("HEAD"), cancellable = true)
    private void allIsRandom$stopClientLevel(CallbackInfo ci)
    {
        if (WatchClientActions.frozen()) ci.cancel();
    }
}
