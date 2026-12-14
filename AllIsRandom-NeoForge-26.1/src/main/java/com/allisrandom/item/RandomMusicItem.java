package com.allisrandom.item;

import com.allisrandom.client.MusicSwitcher;
import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.List;

// Random Music: right-click to randomly switch the game music, drawing from
// the whole music library (soundtrack, music discs, modded music). Pure
// client-side toy: nothing is consumed, short cooldown guards against spam.
public class RandomMusicItem extends Item
{
    public RandomMusicItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext level, TooltipDisplay display,
                            Consumer<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide())
        {
            MusicSwitcher.switchMusic(player);
        }
        player.getCooldowns().addCooldown(stack, 30);
        return InteractionResult.SUCCESS;
    }
}
