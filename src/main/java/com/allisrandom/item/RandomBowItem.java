package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

// Random Bow: paired with the Random Arrow (they must be used together).
// Releasing this bow consumes one Random Arrow and the shot becomes any
// non-living entity in the game (see ModEvents.onArrowLoose). No durability
// set, so like the other All Is Random items it never breaks.
public class RandomBowItem extends BowItem
{
    public RandomBowItem(Properties properties)
    {
        super(properties);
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
