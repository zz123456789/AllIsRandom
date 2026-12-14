package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
public abstract class ServerLevelFreezeMixin
{
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void allisrandom$freezeWorld(BooleanSupplier hasTimeLeft, CallbackInfo ci)
    {
        ServerLevel level = (ServerLevel) (Object) this;
        if (WatchSessions.isFrozen(level.getServer()))
        {
            ((ChunkMapTrackingInvoker) level.getChunkSource().chunkMap).allisrandom$sendFrozenEntityChanges();
            ci.cancel();
        }
    }
}
