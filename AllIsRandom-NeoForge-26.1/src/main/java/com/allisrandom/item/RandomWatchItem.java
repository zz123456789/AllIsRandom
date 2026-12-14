package com.allisrandom.item;

import com.allisrandom.client.WatchClientActions;
import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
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

import java.util.function.Consumer;

// Private worlds use vanilla screen pause. LAN and dedicated sessions are server-owned.
public class RandomWatchItem extends Item
{
    public RandomWatchItem(Properties properties)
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
            WatchClientActions.openPrivateWorld();
        }
        else if (player instanceof ServerPlayer user && !(user instanceof FakePlayer)
                && (level.getServer().isDedicatedServer() || level.getServer().isPublished()))
        {
            WatchSessions.start(user);
        }
        player.getCooldowns().addCooldown(stack, 30);
        return InteractionResult.SUCCESS;
    }
}
