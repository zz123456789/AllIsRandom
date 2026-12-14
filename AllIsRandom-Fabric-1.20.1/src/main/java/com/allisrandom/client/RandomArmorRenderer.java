package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Uses this mod's armor skins without changing the shared diamond material. */
public final class RandomArmorRenderer implements ArmorRenderer
{
    private static final ResourceLocation OUTER_TEXTURE = new ResourceLocation(AllIsRandom.MODID,
            "textures/models/armor/random_armor_layer_1.png");
    private static final ResourceLocation INNER_TEXTURE = new ResourceLocation(AllIsRandom.MODID,
            "textures/models/armor/random_armor_layer_2.png");
    private HumanoidModel<LivingEntity> outerModel;
    private HumanoidModel<LivingEntity> innerModel;

    public void resetModels()
    {
        outerModel = null;
        innerModel = null;
    }

    @Override
    public void render(PoseStack poses, MultiBufferSource buffers, ItemStack stack,
                       LivingEntity entity, EquipmentSlot slot, int light,
                       HumanoidModel<LivingEntity> contextModel)
    {
        if (outerModel == null || innerModel == null)
        {
            var models = Minecraft.getInstance().getEntityModels();
            outerModel = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
            innerModel = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
        }
        HumanoidModel<LivingEntity> model = slot == EquipmentSlot.LEGS ? innerModel : outerModel;
        contextModel.copyPropertiesTo(model);
        model.setAllVisible(false);
        switch (slot)
        {
            case HEAD -> { model.head.visible = true; model.hat.visible = true; }
            case CHEST -> { model.body.visible = true; model.leftArm.visible = true; model.rightArm.visible = true; }
            case LEGS -> { model.body.visible = true; model.leftLeg.visible = true; model.rightLeg.visible = true; }
            case FEET -> { model.leftLeg.visible = true; model.rightLeg.visible = true; }
            default -> { return; }
        }
        ArmorRenderer.renderPart(poses, buffers, light, stack, model,
                slot == EquipmentSlot.LEGS ? INNER_TEXTURE : OUTER_TEXTURE);
    }
}
