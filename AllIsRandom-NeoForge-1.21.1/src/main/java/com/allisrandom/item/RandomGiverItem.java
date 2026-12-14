package com.allisrandom.item;

import com.allisrandom.Config;
import com.allisrandom.util.Randomness;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

// Right-click to obtain a completely random item.
public class RandomGiverItem extends RandomItem
{
    public RandomGiverItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide)
        {
            // Pick a random item, re-rolling just in case an empty/air stack slips through.
            ItemStack gift = new ItemStack(Randomness.randomItem(player.getRandom()));
            int attempts = 0;
            while (gift.isEmpty() && attempts < 10)
            {
                gift = new ItemStack(Randomness.randomItem(player.getRandom()));
                attempts++;
            }
            if (gift.isEmpty())
            {
                gift = new ItemStack(Items.STICK);
            }

            // Capture the display name BEFORE inserting: Inventory.add
            // empties the stack in place, and an empty stack's getItem()
            // is Items.AIR, which would make the message say "Air".
            Component giftName = gift.getHoverName().copy().withStyle(ChatFormatting.YELLOW);

            if (!player.getInventory().add(gift))
            {
                // Inventory full: drop the gift at the player's feet.
                player.drop(gift, false);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.0F);
            player.displayClientMessage(Component.translatable("message.all_is_random.got_item",
                    giftName), true);

            // Single-use item: one flower = one random gift.
            if (!player.getAbilities().instabuild)
            {
                stack.shrink(1);
            }
        }

        // Apply cooldown on both sides so the hotbar animation shows on the client
        // and the server refuses rapid spam.
        player.getCooldowns().addCooldown(this, Config.RANDOM_GIVER_COOLDOWN.get());

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
