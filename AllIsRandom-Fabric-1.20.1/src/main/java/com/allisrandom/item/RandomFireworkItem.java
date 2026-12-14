package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Random Firework: right-click fires a firework rocket whose every property
// is random - explosion count, shape, colors, fade colors, trail, twinkle
// and flight duration. The item itself is never consumed: unlimited show.
public class RandomFireworkItem extends Item
{
    public RandomFireworkItem(Properties properties)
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
        if (!level.isClientSide)
        {
            ItemStack rocket = buildRandomFirework(player.getRandom());
            FireworkRocketEntity entity = new FireworkRocketEntity(level, player,
                    player.getX(), player.getEyeY(), player.getZ(), rocket);
            level.addFreshEntity(entity);
            // Never consumed - the show goes on forever.
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Builds a firework rocket item with fully random explosion data. */
    private static ItemStack buildRandomFirework(RandomSource random)
    {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        CompoundTag fireworks = new CompoundTag();
        fireworks.putByte("Flight", (byte) (1 + random.nextInt(3))); // 1 ~ 3

        ListTag explosions = new ListTag();
        int count = 1 + random.nextInt(4); // 1 ~ 4 explosion layers
        for (int i = 0; i < count; i++)
        {
            CompoundTag explosion = new CompoundTag();
            explosion.putByte("Type", (byte) random.nextInt(5)); // ball/star/large ball/creeper/burst
            explosion.putIntArray("Colors", randomColors(random, 1 + random.nextInt(3)));
            if (random.nextBoolean())
            {
                explosion.putIntArray("FadeColors", randomColors(random, 1 + random.nextInt(4)));
            }
            if (random.nextBoolean())
            {
                explosion.putBoolean("Trail", true);
            }
            if (random.nextBoolean())
            {
                explosion.putBoolean("Flicker", true);
            }
            explosions.add(explosion);
        }
        fireworks.put("Explosions", explosions);
        rocket.getOrCreateTag().put("Fireworks", fireworks);
        return rocket;
    }

    /** Picks n distinct dye firework colors. */
    private static int[] randomColors(RandomSource random, int n)
    {
        Set<Integer> colors = new LinkedHashSet<>();
        DyeColor[] dyes = DyeColor.values();
        while (colors.size() < n)
        {
            colors.add(dyes[random.nextInt(dyes.length)].getFireworkColor());
        }
        int[] result = new int[colors.size()];
        int i = 0;
        for (int color : colors)
        {
            result[i++] = color;
        }
        return result;
    }
}
