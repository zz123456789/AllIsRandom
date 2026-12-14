package com.allisrandom.mixin;

import com.allisrandom.client.WatchClientActions;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin
{
    @Inject(method = {"tick", "tickEntities"}, at = @At("HEAD"), cancellable = true, require = 2)
    private void allIsRandom$pauseSimulation(CallbackInfo ci)
    {
        if (WatchClientActions.frozen()) ci.cancel();
    }
}
