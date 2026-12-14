package com.allisrandom.mixin;

import com.allisrandom.watch.ServerWatch;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class WatchConnectionMixin
{
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;

    // Let keepalives, chat, disconnects and custom watch payloads continue.
    @Inject(method = {"tick"}, at = @At("HEAD"))
    private void allIsRandom$preventFalseFlightKick(CallbackInfo ci)
    {
        if (ServerWatch.frozen(((ServerGamePacketListenerImpl) (Object) this).player.getServer()))
        {
            clientIsFloating = false;
            clientVehicleIsFloating = false;
        }
    }

    @Inject(method = {
            "handleMovePlayer", "handleMoveVehicle",
            "handlePlayerInput", "handlePaddleBoat",
            "handlePlayerAction", "handlePlayerCommand",
            "handleUseItem", "handleUseItemOn", "handleInteract",
            "handleSetCreativeModeSlot", "handleContainerClick"}, require = 11,
            at = @At("HEAD"), cancellable = true)
    private void allIsRandom$pauseActions(CallbackInfo ci)
    {
        if (ServerWatch.frozen(((ServerGamePacketListenerImpl) (Object) this).player.getServer())) ci.cancel();
    }
}
