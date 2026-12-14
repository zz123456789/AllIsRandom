package com.allisrandom.item;

import com.allisrandom.Config;
import com.allisrandom.util.Randomness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

// Right-click (a block or the air) to summon a completely random creature.
public class RandomSpawnEggItem extends RandomItem
{
    public RandomSpawnEggItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        Level level = context.getLevel();
        if (!level.isClientSide)
        {
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            // Spawn on top of the clicked block, or directly at it if the block is not full.
            BlockPos spawnPos = state.getCollisionShape(level, pos).isEmpty() ? pos : pos.above();
            EntityType<?> type = Randomness.randomEntityType(level.getRandom());
            if (!spawnMob((ServerLevel) level, type, spawnPos))
            {
                return InteractionResult.FAIL;
            }
            level.playSound(null, spawnPos, SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.0F);
            ((ServerLevel) level).sendParticles(ParticleTypes.POOF,
                    spawnPos.getX() + 0.5, spawnPos.getY() + 0.5, spawnPos.getZ() + 0.5,
                    24, 0.5, 0.5, 0.5, 0.0);
            // Single-use item: one egg = one random creature.
            context.getItemInHand().consume(1, context.getPlayer());
        }

        Player player = context.getPlayer();
        if (player != null)
        {
            player.getCooldowns().addCooldown(this, Config.RANDOM_EGG_COOLDOWN.get());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand)
    {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide)
        {
            EntityType<?> type = Randomness.randomEntityType(level.getRandom());
            if (!spawnMob((ServerLevel) level, type, player.blockPosition()))
            {
                return InteractionResultHolder.fail(stack);
            }
            stack.consume(1, player);
        }
        player.getCooldowns().addCooldown(this, Config.RANDOM_EGG_COOLDOWN.get());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private boolean spawnMob(ServerLevel level, EntityType<?> type, BlockPos pos)
    {
        // EntityType.spawn returns the created instance even if EntityJoinLevelEvent vetoed it.
        Entity entity = type.spawn(level, pos, MobSpawnType.SPAWN_EGG);
        return entity != null && level.getEntity(entity.getUUID()) == entity;
    }
}
