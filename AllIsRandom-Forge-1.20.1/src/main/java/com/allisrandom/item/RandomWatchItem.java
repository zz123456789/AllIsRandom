package com.allisrandom.item;

import com.allisrandom.client.WatchClientActions;
import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

// Random Pocket Watch: right-click freezes the entire singleplayer world -
// level ticks, the player and the integrated server pause exactly like the
// vanilla Esc menu (TimeStopScreen reports isPauseScreen() == true), with a
// gray veil and a release button. While frozen, creatures can be selected
// with the mouse and edited through a context menu. Shared worlds wait
// for the server's session acknowledgement before opening that menu.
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
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide)
        {
            WatchClientActions.open(player);
        }
        else if (player instanceof net.minecraft.server.level.ServerPlayer sender
                && (sender.getServer().isDedicatedServer() || sender.getServer().isPublished()))
        {
            if (!com.allisrandom.watch.ServerWatch.begin(sender))
                return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
