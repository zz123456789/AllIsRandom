package com.allisrandom.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;

// Random Chestplate: while worn on the chest, every incoming hit is randomly
// reduced by 0% ~ 100% (see ModEvents.onLivingDamage). No durability set,
// so like the other All Is Random items it never breaks.
public class RandomChestplateItem extends RandomArmorItem
{
    public RandomChestplateItem(Holder<ArmorMaterial> material, Type type, Properties properties)
    {
        super(material, type, properties);
    }
}
