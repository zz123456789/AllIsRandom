package com.allisrandom.mixin;

import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPacketFreezeMixin
{
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;
    @Shadow private int aboveGroundTickCount;
    @Shadow private int aboveGroundVehicleTickCount;

    @Inject(method = "tick", at = @At("HEAD"))
    private void allisrandom$keepFrozenConnectionAlive(CallbackInfo ci)
    {
        if (WatchSessions.isFrozen(player.server))
        {
            clientIsFloating = false;
            clientVehicleIsFloating = false;
            aboveGroundTickCount = 0;
            aboveGroundVehicleTickCount = 0;
        }
    }

    // Vanilla first moves received packets onto the server thread. Only cancel
    // there, preserving that scheduling, keepalive, chat and custom RELEASE packets.
    @Inject(method = {"handleMovePlayer", "handleMoveVehicle", "handlePlayerAction", "handleUseItemOn",
            "handleUseItem", "handleInteract", "handleContainerClick", "handleContainerButtonClick",
            "handleSetCreativeModeSlot", "handlePlayerCommand", "handlePlayerInput", "handlePaddleBoat",
            "handlePlayerAbilities", "handleTeleportToEntityPacket", "handleAnimate", "handlePickItem",
            "handlePlaceRecipe", "handleRenameItem", "handleSetBeaconPacket", "handleSelectTrade",
            "handleEditBook", "handleSignUpdate", "handleSetCommandBlock", "handleSetCommandMinecart",
            "handleSetStructureBlock", "handleSetJigsawBlock", "handleJigsawGenerate"},
            at = @At("HEAD"), cancellable = true)
    private void allisrandom$blockFrozenInteraction(CallbackInfo ci)
    {
        if (player.server.isSameThread() && WatchSessions.isFrozen(player.server)) ci.cancel();
    }
}
