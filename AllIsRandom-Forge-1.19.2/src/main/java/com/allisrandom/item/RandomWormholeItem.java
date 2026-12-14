package com.allisrandom.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Right-click to teleport a random horizontal distance from 1 to 21,000,000 blocks. */
public class RandomWormholeItem extends RandomItem
{
    private static final double MIN_DISTANCE = 1.0D;
    private static final double MAX_DISTANCE = 21_000_000.0D;
    private static final double BORDER_MARGIN = 2.0D;

    public RandomWormholeItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
        {
            teleportRandomly((ServerLevel) level, serverPlayer);
        }
        player.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private void teleportRandomly(ServerLevel level, ServerPlayer player)
    {
        RandomSource random = level.getRandom();
        double requestedDistance = Mth.nextDouble(random, MIN_DISTANCE, MAX_DISTANCE);
        double angle = random.nextDouble() * Math.PI * 2.0D;

        double unclampedX = player.getX() + Math.cos(angle) * requestedDistance;
        double unclampedZ = player.getZ() + Math.sin(angle) * requestedDistance;
        double targetX = Mth.clamp(unclampedX,
                level.getWorldBorder().getMinX() + BORDER_MARGIN,
                level.getWorldBorder().getMaxX() - BORDER_MARGIN);
        double targetZ = Mth.clamp(unclampedZ,
                level.getWorldBorder().getMinZ() + BORDER_MARGIN,
                level.getWorldBorder().getMaxZ() - BORDER_MARGIN);

        int blockX = Mth.floor(targetX);
        int blockZ = Mth.floor(targetZ);

        // Force the remote chunk to finish generating before querying its surface.
        level.getChunk(SectionPos.blockToSectionCoord(blockX), SectionPos.blockToSectionCoord(blockZ));
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
        int targetY = Mth.clamp(surfaceY, level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 2);

        double oldX = player.getX();
        double oldY = player.getY();
        double oldZ = player.getZ();
        level.sendParticles(ParticleTypes.PORTAL, oldX, oldY + 1.0D, oldZ,
                64, 0.7D, 1.0D, 0.7D, 1.0D);
        level.playSound(null, new BlockPos(oldX, oldY, oldZ),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.75F);

        player.teleportTo(level, blockX + 0.5D, targetY, blockZ + 0.5D,
                player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;

        level.sendParticles(ParticleTypes.REVERSE_PORTAL, blockX + 0.5D, targetY + 1.0D, blockZ + 0.5D,
                96, 0.8D, 1.0D, 0.8D, 1.0D);
        level.playSound(null, new BlockPos(blockX, targetY, blockZ),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.25F);

        long actualDistance = Math.round(Math.hypot((blockX + 0.5D) - oldX, (blockZ + 0.5D) - oldZ));
        player.displayClientMessage(Component.translatable(
                "message.all_is_random.wormhole_teleported", actualDistance, blockX, targetY, blockZ), true);
    }
}
