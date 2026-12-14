package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the connection, keepalive, custom watch packets and chat running. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerPlayMixin
{
    @Shadow @Final private MinecraftServer server;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;

    @Inject(method = "tick", at = @At("HEAD"))
    private void allIsRandom$pauseAirTime(CallbackInfo ci)
    {
        if (WatchSessions.frozen(server))
        {
            clientIsFloating = false;
            clientVehicleIsFloating = false;
        }
    }

    @Inject(method = {"handleMovePlayer", "handleMoveVehicle", "handlePlayerInput", "handlePaddleBoat",
            "handlePlayerAction", "handlePlayerCommand", "handleInteract", "handleUseItem", "handleUseItemOn",
            "handleContainerClick", "handleContainerButtonClick", "handleSetCreativeModeSlot", "handlePlaceRecipe",
            "handlePickItem"}, at = @At("HEAD"), cancellable = true, require = 14)
    private void allIsRandom$pauseActions(CallbackInfo ci)
    {
        // This injection can run on the network thread. Read only the published flag.
        if (WatchSessions.frozen(server)) ci.cancel();
    }
}
