package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

// Random Boots: while worn on the feet, blocks the player walks over turn into
// random blocks (see ModEvents.onPlayerTick).
public class RandomBootsItem extends RandomArmorItem
{
    public RandomBootsItem(ArmorMaterial material, EquipmentSlot slot, Properties properties)
    {
        super(material, slot, properties);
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
