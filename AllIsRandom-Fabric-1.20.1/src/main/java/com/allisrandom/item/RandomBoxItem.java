package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Random Box: right-click to open it and receive ONE random creative-only
// item - things survival mode can never obtain: command blocks, barriers,
// structure blocks, jigsaws, debug sticks, every spawn egg (vanilla and
// modded) and so on. The pool is derived from the creative tabs themselves:
// items displayed in the operator tools / spawn egg tabs and in NO normal
// category tab. Always consumed, always with a chest sound and a message.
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
        List<Item> pool = creativeOnlyPool(level);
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

    /**
     * Creative-only items: displayed in the operator tools or spawn egg tab
     * and in no normal category tab. The tab contents are rebuilt on demand
     * (with operator permissions so the OP tab is always populated) and the
     * result is cached for the session.
     */
    private static List<Item> creativeOnlyPool(Level level)
    {
        List<Item> pool = creativeOnlyPool;
        if (pool != null)
        {
            return pool;
        }
        CreativeModeTab opTab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.OP_BLOCKS);
        CreativeModeTab eggTab = BuiltInRegistries.CREATIVE_MODE_TAB.get(CreativeModeTabs.SPAWN_EGGS);
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());

        Set<Item> special = new HashSet<>();
        Set<Item> normal = new HashSet<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs())
        {
            CreativeModeTab.Type type = tab.getType();
            if (type == CreativeModeTab.Type.SEARCH || type == CreativeModeTab.Type.HOTBAR
                    || type == CreativeModeTab.Type.INVENTORY)
            {
                continue; // search/hotbar/survival tabs would pollute the sets
            }
            boolean isSpecial = tab == opTab || tab == eggTab;
            for (ItemStack display : tab.getDisplayItems())
            {
                if (!display.isEmpty())
                {
                    (isSpecial ? special : normal).add(display.getItem());
                }
            }
        }
        special.removeAll(normal);
        pool = new ArrayList<>(special);
        if (pool.isEmpty())
        {
            pool.add(Items.COMMAND_BLOCK); // paranoia fallback
        }
        creativeOnlyPool = pool;
        return pool;
    }
}
