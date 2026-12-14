package com.allisrandom.item;

import com.allisrandom.registry.ModItems;
import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.EventHooks;

import java.util.function.Predicate;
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
    public Predicate<ItemStack> getAllSupportedProjectiles()
    {
        return ammo -> ammo.is(ModItems.RANDOM_ARROW.get());
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int timeLeft)
    {
        // NeoForge 20.6.139's BowItem omits the arrow-loose hook. Dispatch it
        // here so ModEvents owns this shot and vanilla cannot fire a second one.
        if (shooter instanceof Player player)
        {
            EventHooks.onArrowLoose(stack, level, player, getUseDuration(stack) - timeLeft,
                    !player.getProjectile(stack).isEmpty());
        }
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }
}
