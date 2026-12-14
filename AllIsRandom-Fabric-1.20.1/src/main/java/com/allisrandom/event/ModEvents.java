package com.allisrandom.event;

import com.allisrandom.item.RandomLeggingsItem;
import com.allisrandom.registry.ModItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// Fabric event handlers for All Is Random items.
//
// Forge-specific events (LivingDamageEvent, LivingJumpEvent) have no Fabric
// API equivalent, so the damage and jump behaviour is driven from the mixins
// in com.allisrandom.mixin instead; this class holds the shared logic they
// call, plus the events Fabric does provide (server tick, disconnect).
public class ModEvents
{
    // Maximum random damage of the Random Sword: 21亿 = 2,100,000,000.
    public static final int MAX_RANDOM_DAMAGE = 2100000000;

    // Maximum random jump height of the Random Leggings, in blocks.
    public static final int MAX_JUMP_HEIGHT = 32;

    // Last block position each player stood on (for the Random Boots walk effect).
    private static final Map<UUID, GlobalPos> LAST_WALKED = new HashMap<>();

    public static void register()
    {
        // Random Boots: while worn on the feet, the block the player steps onto
        // turns into a random block.
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            for (ServerPlayer player : server.getPlayerList().getPlayers())
            {
                onPlayerTick(player);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                LAST_WALKED.remove(handler.player.getUUID()));
    }

    private static void onPlayerTick(ServerPlayer player)
    {
        if (!player.isAlive() || player.isSpectator()
                || !player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.RANDOM_BOOTS))
        {
            // Boots unequipped: forget this player's last walked position.
            LAST_WALKED.remove(player.getUUID());
            return;
        }
        // Only transform blocks that are actually being walked on (not jumped/flown over).
        if (!player.onGround())
        {
            return;
        }

        BlockPos pos = player.getOnPos().immutable();
        GlobalPos walked = GlobalPos.of(player.level().dimension(), pos);
        GlobalPos last = LAST_WALKED.put(player.getUUID(), walked);
        if (walked.equals(last))
        {
            // Still standing on / walking within the same block.
            return;
        }

        Level level = player.level();
        BlockState oldState = level.getBlockState(pos);
        if (oldState.isAir())
        {
            return;
        }
        BlockState newState = com.allisrandom.util.Randomness.randomBlockState(player.getRandom());
        if (newState.isAir())
        {
            return;
        }
        if (level.setBlockAndUpdate(pos, newState) && level instanceof ServerLevel serverLevel)
        {
            // Small poof as feedback; no sound to avoid step spam.
            serverLevel.sendParticles(ParticleTypes.POOF,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    8, 0.25, 0.25, 0.25, 0.0);
        }
    }

    // ------------------------------------------------------------------
    // Damage pipeline (called from LivingEntityDamageMixin).
    // ------------------------------------------------------------------

    /**
     * Random Chestplate: every incoming hit is randomly reduced by 0 ~ 100%.
     * Applied to the post-armor damage value. Server side only.
     */
    public static float reduceChestplateDamage(LivingEntity victim, float amount)
    {
        if (amount <= 0 || victim.level().isClientSide())
        {
            return amount;
        }
        ItemStack chest = victim.getItemBySlot(EquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof com.allisrandom.item.RandomChestplateItem))
        {
            return amount;
        }
        int percent = victim.getRandom().nextInt(101);
        float reduced = amount * (100 - percent) / 100.0f;

        if (victim instanceof ServerPlayer victimPlayer)
        {
            victimPlayer.displayClientMessage(Component.translatable("message.all_is_random.chestplate_reduce",
                    Component.literal(percent + "%").withStyle(ChatFormatting.GREEN),
                    Component.literal(String.format("%.1f", amount)).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format("%.1f", reduced)).withStyle(ChatFormatting.AQUA)), true);
        }
        return reduced;
    }

    /**
     * Random Leggings: while worn, fall damage is negated (the random
     * 0~32 block jumps would otherwise be lethal).
     * Returns true when the whole damage pipeline should be cancelled.
     */
    public static boolean shouldCancelDamage(LivingEntity victim, DamageSource source, float amount)
    {
        return amount > 0
                && source.is(DamageTypes.FALL)
                && victim.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof RandomLeggingsItem;
    }

    /**
     * Random Sword: every attack deals a random amount of damage between 0 and
     * 2.1 billion. The roll replaces the final damage; because an entity's
     * health cannot go below 0, the actually-dealt damage is capped by the
     * target's health before the hit - both numbers are shown.
     * Returns the rolled damage to vanilla's normal damage pipeline.
     */
    public static float randomSwordDamage(LivingEntity victim, DamageSource source, float amount)
    {
        if (!isRandomSwordAttack(victim, source, amount))
        {
            return amount;
        }
        // 0 ~ 2.1 billion, inclusive.
        return ((Player) source.getEntity()).getRandom().nextInt(MAX_RANDOM_DAMAGE + 1);
    }

    /** Offensive modifiers run first so the chestplate also reduces random sword hits. */
    public static float applyDamageModifiers(LivingEntity victim, DamageSource source, float amount)
    {
        float rolled = randomSwordDamage(victim, source, amount);
        float reduced = reduceChestplateDamage(victim, rolled);
        if (isRandomSwordAttack(victim, source, amount))
        {
            Player player = (Player) source.getEntity();
            float applied = Math.min(Math.max(0.0F, reduced - victim.getAbsorptionAmount()), victim.getHealth());
            player.displayClientMessage(Component.translatable("message.all_is_random.sword_damage",
                    Component.literal(String.format("%,d", (int) rolled)).withStyle(ChatFormatting.GOLD),
                    Component.literal(String.format("%,d", (int) applied)).withStyle(ChatFormatting.RED)), true);
        }
        return reduced;
    }

    private static boolean isRandomSwordAttack(LivingEntity victim, DamageSource source, float amount)
    {
        return amount > 0 && !victim.level().isClientSide()
                && source.is(DamageTypes.PLAYER_ATTACK)
                && source.getEntity() instanceof Player player
                && source.getDirectEntity() == player
                && player.getMainHandItem().is(ModItems.RANDOM_SWORD);
    }

    // ------------------------------------------------------------------
    // Jump pipeline (called from LivingEntityJumpMixin).
    // ------------------------------------------------------------------

    // Random Leggings: every jump reaches a random height of 0 ~ 32 blocks.
    //
    // Fires on BOTH sides on purpose: mobs are simulated server-side, but a
    // player's movement is client-authoritative, so each side rolls for itself
    // and whichever side actually moves the entity applies the velocity. The
    // action-bar message is only shown by the client that owns the player, so
    // the displayed number always matches the jump that really happens.
    public static void onLivingJump(LivingEntity entity)
    {
        if (!(entity.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof RandomLeggingsItem))
        {
            return;
        }

        int targetBlocks = entity.getRandom().nextInt(MAX_JUMP_HEIGHT + 1);
        double velocity = jumpVelocityFor(targetBlocks);
        net.minecraft.world.phys.Vec3 motion = entity.getDeltaMovement();
        entity.setDeltaMovement(motion.x, velocity, motion.z);

        if (entity.level().isClientSide() && entity instanceof Player player)
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.leggings_jump",
                    Component.literal(String.valueOf(targetBlocks)).withStyle(ChatFormatting.YELLOW)), true);
        }
    }

    /** Binary-searches the initial jump velocity whose vanilla arc peaks at {@code targetBlocks} blocks. */
    private static double jumpVelocityFor(int targetBlocks)
    {
        if (targetBlocks <= 0)
        {
            return 0.0;
        }
        double low = 0.0;
        double high = 4.0; // reaches ~59 blocks, far above 32
        for (int i = 0; i < 64; i++)
        {
            double mid = (low + high) / 2.0;
            if (simulateJumpHeight(mid) < targetBlocks)
            {
                low = mid;
            }
            else
            {
                high = mid;
            }
        }
        return (low + high) / 2.0;
    }

    /**
     * Simulates vanilla upward physics: each tick the entity rises by the
     * current velocity, then the velocity becomes {@code (vy - 0.08) * 0.98}.
     * Returns the total peak height in blocks (0.42 -> the vanilla 1.25 jump).
     */
    private static double simulateJumpHeight(double velocity)
    {
        double height = 0.0;
        double vy = velocity;
        for (int tick = 0; tick < 512 && vy > 0; tick++)
        {
            height += vy;
            vy = (vy - 0.08) * 0.98;
        }
        return height;
    }
}
