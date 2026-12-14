package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;
import java.util.List;

// Random Helmet: while worn, every creature the wearer sees is rendered as a
// random other creature (client-side visual disguise only, see
// HelmetDisguise). RandomArmorItem makes it unbreakable.
public class RandomHelmetItem extends RandomArmorItem
{
    public RandomHelmetItem(ArmorMaterial material, Type type, Properties properties)
    {
        super(material, type, properties);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }
}
