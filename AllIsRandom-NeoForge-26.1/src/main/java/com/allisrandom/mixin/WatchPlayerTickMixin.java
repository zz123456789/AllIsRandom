package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The network listener runs a second player tick even when all world entities are frozen. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class WatchPlayerTickMixin
{
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;

    @WrapWithCondition(method = "tickPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V"))
    private boolean all_is_random$allowPlayerTick(ServerPlayer player)
    {
        if (!WatchSessions.frozen(player)) return true;
        // A player or mount frozen mid-air sends no motion updates. Keep chat and keepalives running.
        this.clientIsFloating = false;
        this.clientVehicleIsFloating = false;
        return false;
    }
}
