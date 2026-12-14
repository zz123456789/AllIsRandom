package com.allisrandom.mixin;

import com.allisrandom.client.HelmetDisguise;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Fabric replacement for Forge's RenderLivingEvent.Pre: while the viewing
// player wears the Random Helmet, every living entity render is swapped for
// a random other creature. LivingEntityRenderer.render receives a pose stack
// that the dispatcher has already translated to the camera-relative render
// position - the same injection point the Forge event used.
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin
{
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private void allisrandom$disguiseRender(LivingEntity entity, float entityYaw, float partialTicks,
                                            PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                                            CallbackInfo ci)
    {
        if (HelmetDisguise.onRenderLiving(entity, partialTicks, poseStack, buffer, packedLight))
        {
            ci.cancel();
        }
    }
}
