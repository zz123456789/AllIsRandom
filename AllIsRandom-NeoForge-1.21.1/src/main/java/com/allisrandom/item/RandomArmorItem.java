package com.allisrandom.item;

import com.allisrandom.AllIsRandom;
import com.allisrandom.util.RandomText;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Keeps the original diamond equipment stats and changes only our four items' armor textures. */
public abstract class RandomArmorItem extends ArmorItem
{
    private static final ArmorMaterial.Layer TEXTURE =
            new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(AllIsRandom.MODID, "random_armor"));

    protected RandomArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties)
    {
        super(material, type, properties);
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot,
                                             ArmorMaterial.Layer layer, boolean innerModel)
    {
        return TEXTURE.texture(innerModel);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }
}
