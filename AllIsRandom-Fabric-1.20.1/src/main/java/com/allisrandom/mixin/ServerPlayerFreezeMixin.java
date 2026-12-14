package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerFreezeMixin
{
    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void allisrandom$freezePlayer(CallbackInfo ci)
    {
        if (WatchSessions.isFrozen(((ServerPlayer) (Object) this).server)) ci.cancel();
    }
}
