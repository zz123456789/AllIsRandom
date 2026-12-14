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

import org.jetbrains.annotations.Nullable;
import java.util.List;

// Random Pocket Watch: right-click freezes the entire singleplayer world -
// level ticks, the player and the integrated server pause exactly like the
// vanilla Esc menu in private singleplayer. LAN and dedicated servers use an
// authenticated server-wide session, with frozen world ticks and a networked
// creature editor. Closing the screen releases the current owner's session.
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
        else if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && (!serverPlayer.server.isSingleplayer() || serverPlayer.server.isPublished()))
        {
            com.allisrandom.watch.WatchSessions.activateFromItem(serverPlayer);
        }
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
