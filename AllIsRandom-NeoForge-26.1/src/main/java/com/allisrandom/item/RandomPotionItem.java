package com.allisrandom.item;

import com.allisrandom.util.Randomness;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

// Drinkable potion: right-click to drink, then receive one random potion effect
// with the duration of a real vanilla potion. Returns a glass bottle.
public class RandomPotionItem extends RandomItem
{
    public RandomPotionItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity)
    {
        Player player = entity instanceof Player ? (Player) entity : null;
        if (player == null || !player.getAbilities().instabuild)
        {
            stack.consume(1, entity);
        }

        if (!level.isClientSide())
        {
            MobEffectInstance effect = Randomness.randomPotionEffect(entity.getRandom());
            entity.addEffect(effect);
            level.playSound(null, entity.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        if (player == null || !player.getAbilities().instabuild)
        {
            if (stack.isEmpty())
            {
                return new ItemStack(Items.GLASS_BOTTLE);
            }
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (player != null)
            {
                if (!player.getInventory().add(bottle))
                {
                    player.drop(bottle, false);
                }
            }
            else if (!level.isClientSide())
            {
                entity.spawnAtLocation((net.minecraft.server.level.ServerLevel) level, bottle);
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity)
    {
        return 32;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack)
    {
        return ItemUseAnimation.DRINK;
    }
}
