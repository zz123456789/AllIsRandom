package com.allisrandom.event;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModAttributes;
import com.allisrandom.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import top.theillusivec4.curios.api.CuriosApi;

/** Cross-system effects provided while one of the random Curios is equipped. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RandomAccessoryEvents
{
    private RandomAccessoryEvents()
    {
    }

    public static boolean isEquipped(LivingEntity entity, Item item)
    {
        return CuriosApi.getCuriosHelper().findFirstCurio(entity, item).isPresent();
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event)
    {
        double multiplier = event.getEntity().getAttributeValue(ModAttributes.MINING_SPEED.get());
        event.setNewSpeed((float) (event.getNewSpeed() * multiplier));
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getInventory() instanceof CraftingContainer crafting)
                || crafting.getWidth() != 3 || crafting.getHeight() != 3
                || player.getAttributeValue(ModAttributes.INTELLIGENCE.get()) <= 100.0D)
        {
            return;
        }

        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty())
        {
            return;
        }

        // The normal result is already delivered by vanilla. Add exactly one
        // extra result; any portion that would exceed one stack is dropped at
        // the player's position as requested.
        int extraCount = crafted.getCount();
        int roomInResultStack = Math.max(0, crafted.getMaxStackSize() - crafted.getCount());
        int inventoryCount = Math.min(extraCount, roomInResultStack);
        if (inventoryCount > 0)
        {
            ItemStack inventoryCopy = crafted.copy();
            inventoryCopy.setCount(inventoryCount);
            if (!player.getInventory().add(inventoryCopy) && !inventoryCopy.isEmpty())
            {
                player.drop(inventoryCopy, false);
            }
        }

        int overflow = extraCount - inventoryCount;
        while (overflow > 0)
        {
            ItemStack dropped = crafted.copy();
            int amount = Math.min(overflow, dropped.getMaxStackSize());
            dropped.setCount(amount);
            player.drop(dropped, false);
            overflow -= amount;
        }
    }

    @SubscribeEvent
    public static void onBedRightClick(PlayerInteractEvent.RightClickBlock event)
    {
        if (!event.getLevel().getBlockState(event.getPos()).is(BlockTags.BEDS)
                || !isEquipped(event.getEntity(), ModItems.RANDOM_BELT.get()))
        {
            return;
        }
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer player)
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.belt_no_sleep"), true);
        }
    }

    @SubscribeEvent
    public static void onSleep(PlayerSleepInBedEvent event)
    {
        if (isEquipped(event.getEntity(), ModItems.RANDOM_BELT.get()))
        {
            event.setResult(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onProjectileImpact(ProjectileImpactEvent event)
    {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target)
                || !isEquipped(target, ModItems.RANDOM_CHARM.get()))
        {
            return;
        }

        event.setCanceled(true);
        Projectile projectile = event.getProjectile();
        if (projectile.getLevel().isClientSide())
        {
            return;
        }

        Vec3 incoming = projectile.getDeltaMovement();
        Vec3 reflected = incoming.lengthSqr() < 0.0001D
                ? target.getLookAngle().scale(-1.0D)
                : incoming.reverse();
        projectile.setOwner(target);
        projectile.setDeltaMovement(reflected.scale(1.15D));
        Vec3 away = reflected.normalize().scale(0.6D);
        projectile.setPos(target.getX() + away.x,
                target.getEyeY() - 0.15D + away.y,
                target.getZ() + away.z);
        projectile.hasImpulse = true;

        if (target.getLevel() instanceof ServerLevel level)
        {
            level.sendParticles(ParticleTypes.ENCHANTED_HIT,
                    target.getX(), target.getEyeY(), target.getZ(), 12, 0.35D, 0.35D, 0.35D, 0.15D);
            level.playSound(null, target.blockPosition(), SoundEvents.SHIELD_BLOCK,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onProjectileAttack(LivingAttackEvent event)
    {
        // Fallback for modded projectiles that deal damage without firing a
        // normal entity impact event.
        if (event.getSource().isProjectile()
                && isEquipped(event.getEntity(), ModItems.RANDOM_CHARM.get()))
        {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTargetChange(LivingChangeTargetEvent event)
    {
        LivingEntity target = event.getNewTarget();
        if (target != null
                && isEquipped(target, ModItems.RANDOM_NECKLACE.get())
                && target.getAttributeValue(ModAttributes.QUALITY.get()) >= 50.0D)
        {
            event.setCanceled(true);
        }
    }
}
