package com.allisrandom.item;

import com.allisrandom.registry.ModAttributes;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One implementation shared by the eight Curios-powered random accessories. */
public class RandomCurioItem extends RandomItem implements ICurioItem
{
    private static final String VALUE = "AllIsRandomAccessoryValue";
    private static final String NEXT_ROLL = "AllIsRandomAccessoryNextRoll";
    private static final String EFFECT = "AllIsRandomAccessoryEffect";
    private static final String NIGHT_DAY = "AllIsRandomAccessoryNightDay";
    private static final String PREVIOUS_MAY_FLY = "AllIsRandomPreviousMayFly";
    private static final String PREVIOUS_FLY_SPEED = "AllIsRandomPreviousFlySpeed";
    private static final String HAS_FLIGHT_SNAPSHOT = "AllIsRandomHasFlightSnapshot";
    private static final String FLIGHT_SNAPSHOT = "AllIsRandomFlightSnapshot";
    private static final String PREVIOUS_GAME_MODE = "GameMode";
    private static final int ATTRIBUTE_ROLL_INTERVAL = 300;
    private static final int POTION_INTERVAL = 20 * 60 * 2;

    private final Kind kind;

    public RandomCurioItem(Kind kind, Properties properties)
    {
        super(properties);
        this.kind = kind;
    }

    public Kind kind()
    {
        return kind;
    }

    @Override
    public boolean canEquip(SlotContext slotContext, ItemStack stack)
    {
        return kind.slot.equals(slotContext.identifier());
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack)
    {
        return canEquip(slotContext, stack);
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack)
    {
        if (slotContext.entity().getLevel().isClientSide || !(slotContext.entity() instanceof ServerPlayer player))
        {
            return;
        }

        long now = player.getLevel().getGameTime();
        switch (kind)
        {
            case BACK -> {
                rollPeriodicValue(player, stack, now);
                applyFlight(player, stack);
            }
            case HAND, HEAD, FEET -> rollPeriodicValue(player, stack, now);
            case NECKLACE -> {
                rollPeriodicValue(player, stack, now);
                if (now % 20L == 0L)
                {
                    updateHatred(player, stack.getOrCreateTag().getDouble(VALUE));
                }
            }
            case RING -> tickPotion(player, stack, now);
            case BELT -> tickBelt(player, stack);
            case CHARM -> { }
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack stack)
    {
        // Curios also calls onUnequip when only the stack NBT changes. That is
        // a reroll, not a real removal, so persistent effects must stay active.
        if (newStack.getItem() == this || !(slotContext.entity() instanceof ServerPlayer player))
        {
            return;
        }

        if (kind == Kind.BACK)
        {
            restoreFlight(player, stack);
        }
        else if (kind == Kind.RING)
        {
            removeStoredEffect(player, stack.getTag());
        }
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(
            SlotContext slotContext, UUID uuid, ItemStack stack)
    {
        ImmutableMultimap.Builder<Attribute, AttributeModifier> modifiers = ImmutableMultimap.builder();
        double value = stack.hasTag() && stack.getTag().contains(VALUE)
                ? stack.getTag().getDouble(VALUE) : defaultValue();

        switch (kind)
        {
            case HAND -> modifiers.put(ModAttributes.MINING_SPEED.get(),
                    modifier(uuid, "random_hand_accessory", value - 1.0D, AttributeModifier.Operation.ADDITION));
            case HEAD -> modifiers.put(ModAttributes.INTELLIGENCE.get(),
                    modifier(uuid, "random_head_accessory", value, AttributeModifier.Operation.ADDITION));
            case NECKLACE -> modifiers.put(ModAttributes.QUALITY.get(),
                    modifier(uuid, "random_necklace", value, AttributeModifier.Operation.ADDITION));
            case FEET -> {
                modifiers.put(ModAttributes.RANDOM_SPEED.get(),
                        modifier(uuid, "random_foot_accessory_value", value, AttributeModifier.Operation.ADDITION));
                double movementMultiplier = value < 0.0D ? Math.max(value, -1.0D) : value;
                modifiers.put(Attributes.MOVEMENT_SPEED,
                        modifier(uuid, "random_foot_accessory_speed", movementMultiplier,
                                AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
            default -> { }
        }
        return modifiers.build();
    }

    private static AttributeModifier modifier(UUID slotUuid, String suffix, double amount,
                                              AttributeModifier.Operation operation)
    {
        UUID id = UUID.nameUUIDFromBytes((slotUuid + ":" + suffix).getBytes(StandardCharsets.UTF_8));
        return new AttributeModifier(id, "all_is_random:" + suffix, amount, operation);
    }

    private double defaultValue()
    {
        return kind == Kind.HAND ? 1.0D : 0.0D;
    }

    private void rollPeriodicValue(ServerPlayer player, ItemStack stack, long now)
    {
        CompoundTag tag = stack.getOrCreateTag();
        if (tag.contains(VALUE) && now < tag.getLong(NEXT_ROLL))
        {
            return;
        }

        RandomSource random = player.getRandom();
        double value = switch (kind)
        {
            case BACK -> 1.0D + random.nextDouble() * 99.0D;
            case HAND -> 0.10D + random.nextDouble() * 99.90D;
            case HEAD -> 1 + random.nextInt(200);
            case NECKLACE -> 1 + random.nextInt(100);
            case FEET -> (random.nextBoolean() ? 1.0D : -1.0D)
                    * (0.01D + random.nextDouble() * 19.99D);
            default -> 0.0D;
        };
        tag.putDouble(VALUE, value);
        tag.putLong(NEXT_ROLL, now + ATTRIBUTE_ROLL_INTERVAL);
        player.displayClientMessage(Component.translatable("message.all_is_random.accessory_rerolled",
                getName(stack), Component.literal(formatValue(value)).withStyle(ChatFormatting.AQUA)), true);
    }

    private void applyFlight(ServerPlayer player, ItemStack stack)
    {
        CompoundTag tag = stack.getOrCreateTag();
        Abilities abilities = player.getAbilities();
        // Ability state belongs to the wearer, not a transferable ItemStack.
        // Keeping it on the player also handles replacing one back accessory
        // with another without taking a snapshot of already-boosted abilities.
        CompoundTag playerData = player.getPersistentData();
        if (!playerData.contains(FLIGHT_SNAPSHOT))
        {
            CompoundTag snapshot = new CompoundTag();
            boolean legacySnapshot = tag.getBoolean(HAS_FLIGHT_SNAPSHOT);
            snapshot.putBoolean(PREVIOUS_MAY_FLY, legacySnapshot
                    ? player.isCreative() || player.isSpectator() : abilities.mayfly);
            snapshot.putFloat(PREVIOUS_FLY_SPEED, legacySnapshot
                    ? 0.05F : abilities.getFlyingSpeed());
            snapshot.putString(PREVIOUS_GAME_MODE, player.gameMode.getGameModeForPlayer().getName());
            playerData.put(FLIGHT_SNAPSHOT, snapshot);
        }
        // Remove the old, transferable snapshot format from 1.1.0 items.
        tag.remove(HAS_FLIGHT_SNAPSHOT);
        tag.remove(PREVIOUS_MAY_FLY);
        tag.remove(PREVIOUS_FLY_SPEED);

        float targetSpeed = (float) (0.05D * Math.max(1.0D, tag.getDouble(VALUE)));
        if (!abilities.mayfly || Math.abs(abilities.getFlyingSpeed() - targetSpeed) > 0.0001F)
        {
            abilities.mayfly = true;
            abilities.setFlyingSpeed(targetSpeed);
            player.onUpdateAbilities();
        }
    }

    private void restoreFlight(ServerPlayer player, ItemStack stack)
    {
        CompoundTag playerData = player.getPersistentData();
        if (!playerData.contains(FLIGHT_SNAPSHOT))
        {
            return;
        }

        CompoundTag snapshot = playerData.getCompound(FLIGHT_SNAPSHOT);
        Abilities abilities = player.getAbilities();
        boolean sameGameMode = snapshot.getString(PREVIOUS_GAME_MODE)
                .equals(player.gameMode.getGameModeForPlayer().getName());
        abilities.mayfly = player.isCreative() || player.isSpectator()
                || (sameGameMode && snapshot.getBoolean(PREVIOUS_MAY_FLY));
        abilities.setFlyingSpeed(snapshot.getFloat(PREVIOUS_FLY_SPEED));
        if (!abilities.mayfly)
        {
            abilities.flying = false;
        }
        player.onUpdateAbilities();
        playerData.remove(FLIGHT_SNAPSHOT);
    }

    private void tickPotion(ServerPlayer player, ItemStack stack, long now)
    {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains(EFFECT) || now >= tag.getLong(NEXT_ROLL))
        {
            removeStoredEffect(player, tag);
            List<MobEffect> effects = new ArrayList<>();
            for (MobEffect effect : ForgeRegistries.MOB_EFFECTS.getValues())
            {
                if (!effect.isInstantenous())
                {
                    effects.add(effect);
                }
            }
            if (effects.isEmpty())
            {
                return;
            }
            MobEffect effect = effects.get(player.getRandom().nextInt(effects.size()));
            ResourceLocation id = ForgeRegistries.MOB_EFFECTS.getKey(effect);
            if (id == null)
            {
                return;
            }
            tag.putString(EFFECT, id.toString());
            tag.putLong(NEXT_ROLL, now + POTION_INTERVAL);
            player.displayClientMessage(Component.translatable("message.all_is_random.ring_effect",
                    effect.getDisplayName()), true);
        }

        MobEffect effect = storedEffect(tag);
        if (effect == null)
        {
            tag.remove(EFFECT);
            return;
        }
        int remaining = (int) Math.max(1L, tag.getLong(NEXT_ROLL) - now);
        MobEffectInstance active = player.getEffect(effect);
        if (active == null || active.getAmplifier() != 0 || Math.abs(active.getDuration() - remaining) > 2)
        {
            player.removeEffect(effect);
            player.addEffect(new MobEffectInstance(effect, remaining, 0, false, true, true));
        }
    }

    private static void removeStoredEffect(ServerPlayer player, @Nullable CompoundTag tag)
    {
        MobEffect effect = storedEffect(tag);
        if (effect != null)
        {
            player.removeEffect(effect);
        }
    }

    @Nullable
    private static MobEffect storedEffect(@Nullable CompoundTag tag)
    {
        if (tag == null || !tag.contains(EFFECT))
        {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(EFFECT));
        return id == null ? null : ForgeRegistries.MOB_EFFECTS.getValue(id);
    }

    private void tickBelt(ServerPlayer player, ItemStack stack)
    {
        // Keeping this statistic at zero prevents phantom spawn attempts.
        player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));

        ServerLevel level = player.getLevel();
        if (!level.dimensionType().natural())
        {
            return;
        }

        long dayTime = level.getDayTime();
        long day = Math.floorDiv(dayTime, 24_000L);
        long timeOfDay = Math.floorMod(dayTime, 24_000L);
        CompoundTag tag = stack.getOrCreateTag();
        if (timeOfDay >= 12_000L && (!tag.contains(NIGHT_DAY) || tag.getLong(NIGHT_DAY) != day))
        {
            int reduction = 1 + player.getRandom().nextInt(100);
            tag.putLong(NIGHT_DAY, day);
            tag.putDouble(VALUE, reduction);
            player.displayClientMessage(Component.translatable("message.all_is_random.belt_night",
                    reduction), true);
        }

        int reduction = tag.contains(VALUE) ? (int) tag.getDouble(VALUE) : 1;
        long shortenedNightEnd = 12_000L + Math.round(12_000.0D * (100 - reduction) / 100.0D);
        if (timeOfDay >= 12_000L && timeOfDay >= shortenedNightEnd)
        {
            level.setDayTime((day + 1L) * 24_000L);
        }
    }

    private static void updateHatred(ServerPlayer wearer, double quality)
    {
        for (Entity entity : wearer.getLevel().getAllEntities())
        {
            if (!(entity instanceof Mob mob))
            {
                continue;
            }

            if (quality >= 50.0D)
            {
                if (mob.getTarget() == wearer)
                {
                    mob.setTarget(null);
                }
                if (mob instanceof NeutralMob neutral
                        && wearer.getUUID().equals(neutral.getPersistentAngerTarget()))
                {
                    neutral.stopBeingAngry();
                }
            }
            else
            {
                mob.setTarget(wearer);
                if (mob instanceof NeutralMob neutral)
                {
                    neutral.setPersistentAngerTarget(wearer.getUUID());
                    neutral.startPersistentAngerTimer();
                }
            }
        }
    }

    private String formatValue(double value)
    {
        return switch (kind)
        {
            case BACK -> String.format("%.1fx", value);
            case HAND -> String.format("%.1f%%", value * 100.0D);
            case HEAD, NECKLACE -> String.valueOf(Math.round(value));
            case FEET -> String.format("%+.1f%%", value * 100.0D);
            default -> String.format("%.1f", value);
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        super.appendHoverText(stack, level, tooltip, flag);
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(VALUE))
        {
            tooltip.add(Component.translatable("tooltip.all_is_random.accessory_value",
                    Component.literal(formatValue(tag.getDouble(VALUE))).withStyle(ChatFormatting.AQUA)));
        }
    }

    public enum Kind
    {
        BACK("back"),
        HAND("bracelet"),
        HEAD("head"),
        NECKLACE("necklace"),
        RING("ring"),
        BELT("belt"),
        CHARM("charm"),
        FEET("feet");

        private final String slot;

        Kind(String slot)
        {
            this.slot = slot;
        }
    }
}
