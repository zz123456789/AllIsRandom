package com.allisrandom.mixin;

import com.allisrandom.client.WatchNetworkClient;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelFreezeMixin
{
    @Inject(method = {"tick", "tickEntities"}, at = @At("HEAD"), cancellable = true)
    private void allisrandom$freezeRemoteWorld(CallbackInfo ci)
    {
        if (WatchNetworkClient.isFrozen()) ci.cancel();
    }
}
