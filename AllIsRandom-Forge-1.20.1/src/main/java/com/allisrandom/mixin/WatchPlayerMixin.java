package com.allisrandom.mixin;

import com.allisrandom.watch.ServerWatch;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class WatchPlayerMixin
{
    // Network connections run doTick independently of ServerLevel.tick.
    @Inject(method = {"doTick"}, at = @At("HEAD"), cancellable = true)
    private void allIsRandom$stopPlayer(CallbackInfo ci)
    {
        if (ServerWatch.frozen(((ServerPlayer) (Object) this).getServer())) ci.cancel();
    }
}
