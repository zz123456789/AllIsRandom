package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

// Unbreakable pickaxe (no durability = max damage 0, so it never loses durability)
// that drops a random item when breaking blocks (handled in ModEvents.onBlockBreak).
public class RandomPickaxeItem extends PickaxeItem
{
    public RandomPickaxeItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties)
    {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
    }

    @Override
    public int getMaxDamage(ItemStack stack)
    {
        // TieredItem adds the tier's durability even when none was configured.
        return 0;
    }

    @Override
    public boolean canBeDepleted()
    {
        return false;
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
