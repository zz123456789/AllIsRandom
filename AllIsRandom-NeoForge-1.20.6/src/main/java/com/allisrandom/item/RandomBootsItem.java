package com.allisrandom.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;

// Random Boots: while worn on the feet, blocks the player walks over turn into
// random blocks (see ModEvents.onPlayerTick).
public class RandomBootsItem extends RandomArmorItem
{
    public RandomBootsItem(Holder<ArmorMaterial> material, Type type, Properties properties)
    {
        super(material, type, properties);
    }
}
