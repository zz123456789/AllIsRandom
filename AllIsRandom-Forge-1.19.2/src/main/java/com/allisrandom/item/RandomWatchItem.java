package com.allisrandom.item;

import com.allisrandom.client.WatchClientActions;
import com.allisrandom.watch.WatchSessions;
import net.minecraft.server.level.ServerPlayer;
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

// Private worlds pause locally. Shared worlds wait for the server to grant a session.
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
            WatchClientActions.openPrivateWorld();
        }
        else if (player instanceof ServerPlayer owner
                && (owner.getLevel().getServer().isDedicatedServer() || owner.getLevel().getServer().isPublished())
                && !WatchSessions.begin(owner))
        {
            owner.displayClientMessage(Component.translatable("message.all_is_random.watch_busy"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, 30);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
