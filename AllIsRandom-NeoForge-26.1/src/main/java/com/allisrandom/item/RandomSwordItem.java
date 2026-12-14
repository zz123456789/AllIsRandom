package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

// The Random Sword: every attack deals a random amount of damage between 0
// and 2.1 billion (see ModEvents.applyRandomSwordDamage). 26.1 has no
// SwordItem class - the weapon behavior comes from the WEAPON/TOOL components
// set through Properties#sword in ModItems.
public class RandomSwordItem extends Item
{
    public RandomSwordItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }
}
