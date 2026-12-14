package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext level, TooltipDisplay display,
                            Consumer<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide())
        {
            ItemStack rocket = buildRandomFirework(player.getRandom());
            FireworkRocketEntity entity = new FireworkRocketEntity(level, player,
                    player.getX(), player.getEyeY(), player.getZ(), rocket);
            level.addFreshEntity(entity);
            // Never consumed - the show goes on forever.
        }
        return InteractionResult.SUCCESS;
    }

    /** Builds a firework rocket item with fully random explosion data. */
    private static ItemStack buildRandomFirework(RandomSource random)
    {
        List<FireworkExplosion> explosions = new ArrayList<>();
        int count = 1 + random.nextInt(4); // 1 ~ 4 explosion layers
        for (int i = 0; i < count; i++)
        {
            // Shape id order matches the old NBT "Type" 0..4: ball/star/large ball/creeper/burst.
            FireworkExplosion.Shape shape = FireworkExplosion.Shape.values()[random.nextInt(5)];
            IntList colors = IntList.of(randomColors(random, 1 + random.nextInt(3)));
            IntList fade = random.nextBoolean()
                    ? IntList.of(randomColors(random, 1 + random.nextInt(4)))
                    : IntList.of();
            explosions.add(new FireworkExplosion(shape, colors, fade,
                    random.nextBoolean(),   // trail
                    random.nextBoolean())); // twinkle (flicker)
        }
        Fireworks fireworks = new Fireworks(1 + random.nextInt(3), explosions); // flight duration 1 ~ 3

        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, fireworks);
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
