package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// Open a box to receive a random operator item or spawn egg.
public class RandomBoxItem extends Item
{
    private static volatile List<Item> creativeOnlyPool;

    public RandomBoxItem(Properties properties)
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
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer)
        {
            open(serverLevel, serverPlayer, stack);
            // Short cooldown so holding right-click does not chain-open boxes.
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void open(ServerLevel level, ServerPlayer player, ItemStack box)
    {
        List<Item> pool = creativeOnlyPool();
        ItemStack gift = new ItemStack(pool.get(player.getRandom().nextInt(pool.size())));

        // Capture the display name BEFORE inserting: Inventory.add empties
        // the stack in place, and an empty stack's getItem() is Items.AIR,
        // which would make the message say "Air".
        Component giftName = gift.getHoverName().copy().withStyle(ChatFormatting.AQUA);

        if (!player.getInventory().add(gift))
        {
            // Inventory full: drop the gift at the player's feet.
            player.drop(gift, false);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.CHEST_OPEN, player.getSoundSource(), 0.6F, 1.0F);

        if (!player.getAbilities().instabuild)
        {
            box.shrink(1);
        }
        player.displayClientMessage(Component.translatable("message.all_is_random.box_opened",
                giftName), true);
    }

    // 1.19.2 has no operator or spawn-egg tabs. Include vanilla operator
    // items explicitly and collect all registered eggs, including modded ones.
    private static List<Item> creativeOnlyPool()
    {
        List<Item> pool = creativeOnlyPool;
        if (pool == null)
        {
            List<Item> entries = new ArrayList<>(List.of(
                    Items.COMMAND_BLOCK, Items.REPEATING_COMMAND_BLOCK, Items.CHAIN_COMMAND_BLOCK,
                    Items.COMMAND_BLOCK_MINECART, Items.STRUCTURE_BLOCK, Items.STRUCTURE_VOID,
                    Items.JIGSAW, Items.BARRIER, Items.DEBUG_STICK, Items.LIGHT));
            for (Item item : ForgeRegistries.ITEMS.getValues())
            {
                if (item instanceof SpawnEggItem)
                {
                    entries.add(item);
                }
            }
            creativeOnlyPool = pool = List.copyOf(entries);
        }
        return pool;
    }
}
