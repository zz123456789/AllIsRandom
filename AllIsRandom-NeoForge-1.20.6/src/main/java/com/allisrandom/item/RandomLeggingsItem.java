package com.allisrandom.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;

// Random Leggings: while worn on the legs, every jump reaches a random height
// of 0 ~ 32 blocks and fall damage is negated (see ModEvents.onLivingJump /
// ModEvents.onLivingDamage). No durability set, so like the other All Is
// Random items it never breaks.
public class RandomLeggingsItem extends RandomArmorItem
{
    public RandomLeggingsItem(Holder<ArmorMaterial> material, Type type, Properties properties)
    {
        super(material, type, properties);
    }
}
