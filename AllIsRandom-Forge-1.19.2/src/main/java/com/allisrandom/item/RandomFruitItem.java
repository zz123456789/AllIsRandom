package com.allisrandom.item;

import com.allisrandom.registry.ModAttributes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

// 随机·果: an extreme snack plus a health gacha in one bite.
//
// Food: +325 hunger and +325 saturation. FoodData.eat() clamps both at 20,
// so the plain setters are used instead - the values persist through
// save/load like any other food stat. alwaysEat() on the FoodProperties
// keeps the fruit edible even with a full hunger bar.
//
// Gacha: every living entity carries the "health modifier" attribute
// (生命修正, default 100%). Eating the fruit rerolls it to a uniform
// 1% ~ 200% and mirrors the value onto a final MULTIPLY_TOTAL modifier of
// MAX_HEALTH - vanilla attribute math applies multiply-total last, which is
// exactly the requested "final correction": final max health =
// (base + additions) * (1 + correction).
public class RandomFruitItem extends RandomItem
{
    public static final int FOOD_VALUE = 325;

    // One fixed identity for the max-health correction modifier, so re-rolls
    // replace instead of stack, and the value persists in save data.
    private static final UUID CORRECTION_UUID =
            UUID.nameUUIDFromBytes("all_is_random:health_correction".getBytes());

    public RandomFruitItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity)
    {
        if (!level.isClientSide)
        {
            int percent = entity.getRandom().nextInt(200) + 1;
            applyHealthCorrection(entity, percent / 100.0D);
            if (entity instanceof Player player)
            {
                // Uncapped feast (vanilla eat() would clamp at 20/20).
                FoodData food = player.getFoodData();
                food.setFoodLevel((int) Math.min(Integer.MAX_VALUE, (long) food.getFoodLevel() + FOOD_VALUE));
                food.setSaturation(food.getSaturationLevel() + FOOD_VALUE);
                player.displayClientMessage(Component.translatable(
                        "message.all_is_random.fruit_health_mod", percent + "%"), true);

                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP,
                        SoundSource.PLAYERS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            }
        }

        // Single bite: consumed unless creative.
        if (!(entity instanceof Player player) || !player.getAbilities().instabuild)
        {
            stack.shrink(1);
        }
        return stack;
    }

    /**
     * Writes the health-modifier attribute and keeps the MAX_HEALTH
     * correction modifier in sync (permanent, so it survives save/load).
     * Safe to call repeatedly: it replaces the previous correction instead
     * of stacking.
     */
    public static void applyHealthCorrection(LivingEntity entity, double pct)
    {
        AttributeInstance modifier = entity.getAttribute(ModAttributes.HEALTH_MODIFIER.get());
        if (modifier != null)
        {
            modifier.setBaseValue(pct);
        }
        AttributeInstance health = entity.getAttribute(Attributes.MAX_HEALTH);
        if (health == null)
        {
            return;
        }
        health.removeModifier(CORRECTION_UUID);
        double amount = pct - 1.0D;
        if (Math.abs(amount) > 1.0E-6D)
        {
            health.addPermanentModifier(new AttributeModifier(CORRECTION_UUID,
                    "all_is_random_health_correction", amount,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        entity.setHealth((float) Math.min(entity.getHealth(), entity.getMaxHealth()));
    }
}
