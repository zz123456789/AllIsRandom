package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin
{
    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void allIsRandom$pauseSimulation(CallbackInfo ci)
    {
        if (WatchSessions.frozen(((ServerPlayer) (Object) this).getServer())) ci.cancel();
    }
}
