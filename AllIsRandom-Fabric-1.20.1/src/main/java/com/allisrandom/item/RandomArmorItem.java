package com.allisrandom.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** Keeps the source material's protection and appearance without durability. */
public class RandomArmorItem extends ArmorItem
{
    public RandomArmorItem(ArmorMaterial material, Type type, Properties properties)
    {
        super(unbreakableMaterial(material), type, properties);
    }

    private static ArmorMaterial unbreakableMaterial(ArmorMaterial base)
    {
        // ArmorItem supplies the material durability even when Properties did
        // not set it. Vanilla ItemStack checks the resulting max damage directly.
        return new ArmorMaterial()
        {
            public int getDurabilityForType(Type type) { return 0; }
            public int getDefenseForType(Type type) { return base.getDefenseForType(type); }
            public int getEnchantmentValue() { return base.getEnchantmentValue(); }
            public SoundEvent getEquipSound() { return base.getEquipSound(); }
            public Ingredient getRepairIngredient() { return base.getRepairIngredient(); }
            public String getName() { return base.getName(); }
            public float getToughness() { return base.getToughness(); }
            public float getKnockbackResistance() { return base.getKnockbackResistance(); }
        };
    }
}
