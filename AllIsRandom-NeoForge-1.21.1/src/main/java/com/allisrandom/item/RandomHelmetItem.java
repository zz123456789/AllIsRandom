package com.allisrandom.item;

import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorMaterial;

// Random Helmet: while worn, every creature the wearer sees is rendered as a
// random other creature (client-side visual disguise only, see
// ClientEvents.onRenderLiving). No durability set, so like the other All Is
// Random items it never breaks.
public class RandomHelmetItem extends RandomArmorItem
{
    public RandomHelmetItem(Holder<ArmorMaterial> material, Type type, Properties properties)
    {
        super(material, type, properties);
    }
}
