package com.allisrandom.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/**
 * Shared wearable appearance for the four Random armor pieces. The leggings
 * use Minecraft's second armor UV layer; every other armor slot uses the
 * first layer.
 */
public abstract class RandomArmorItem extends ArmorItem
{
    protected RandomArmorItem(ArmorMaterial material, EquipmentSlot slot, Properties properties)
    {
        super(material, slot, properties);
    }

    @Override
    public int getMaxDamage(ItemStack stack)
    {
        // ArmorItem adds the material's durability even when no durability was configured.
        return 0;
    }

    @Override
    public boolean canBeDepleted()
    {
        return false;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type)
    {
        int layer = slot == EquipmentSlot.LEGS ? 2 : 1;
        return "all_is_random:textures/models/armor/random_armor_layer_" + layer + ".png";
    }
}
