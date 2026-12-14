package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin
{
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void allIsRandom$pauseSimulation(CallbackInfo ci)
    {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!WatchSessions.frozen(level.getServer())) return;
        ((ChunkMapInvoker) (Object) level.getChunkSource().chunkMap).allIsRandom$sync();
        ci.cancel();
    }
}
