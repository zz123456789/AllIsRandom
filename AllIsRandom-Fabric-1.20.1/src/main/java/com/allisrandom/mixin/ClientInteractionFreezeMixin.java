package com.allisrandom.mixin;

import com.allisrandom.client.WatchNetworkClient;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class ClientInteractionFreezeMixin
{
    @Inject(method = {"useItem", "useItemOn", "interact", "interactAt"}, at = @At("HEAD"), cancellable = true)
    private void allisrandom$blockFrozenUse(CallbackInfoReturnable<InteractionResult> cir)
    {
        if (WatchNetworkClient.isFrozen()) cir.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = {"startDestroyBlock", "continueDestroyBlock", "destroyBlock"}, at = @At("HEAD"), cancellable = true)
    private void allisrandom$blockFrozenBreak(CallbackInfoReturnable<Boolean> cir)
    {
        if (WatchNetworkClient.isFrozen()) cir.setReturnValue(false);
    }

    @Inject(method = {"attack", "handleInventoryMouseClick", "handleCreativeModeItemAdd", "handleCreativeModeItemDrop"},
            at = @At("HEAD"), cancellable = true)
    private void allisrandom$blockFrozenAction(CallbackInfo ci)
    {
        if (WatchNetworkClient.isFrozen()) ci.cancel();
    }
}
