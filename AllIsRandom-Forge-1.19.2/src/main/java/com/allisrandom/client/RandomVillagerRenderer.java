package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.entity.RandomVillager;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Vanilla villager geometry with a rainbow headband and matching robe. */
public class RandomVillagerRenderer extends MobRenderer<RandomVillager, VillagerModel<RandomVillager>>
{
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            AllIsRandom.MODID, "textures/entity/random_villager.png");

    public RandomVillagerRenderer(EntityRendererProvider.Context context)
    {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(RandomVillager entity)
    {
        return TEXTURE;
    }
}
