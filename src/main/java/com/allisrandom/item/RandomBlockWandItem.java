package com.allisrandom.item;

import com.allisrandom.Config;
import com.allisrandom.util.Randomness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

// Right-click a block to transform it into a completely random block.
// Consumed on use (one item per successful transformation, not in creative).
public class RandomBlockWandItem extends RandomItem
{
    public RandomBlockWandItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();

        if (!level.isClientSide)
        {
            BlockState newState = Randomness.randomBlockState(level.getRandom());
            if (newState.isAir())
            {
                return InteractionResult.FAIL;
            }

            // Replaces the block and removes the old block entity (e.g. a chest's contents).
            boolean changed = level.setBlockAndUpdate(pos, newState);
            if (changed)
            {
                level.playSound(null, pos, newState.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
                if (level instanceof ServerLevel serverLevel)
                {
                    serverLevel.sendParticles(ParticleTypes.POOF,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            24, 0.5, 0.5, 0.5, 0.0);
                }

                // Consume one item on a successful transformation.
                if (player != null && !player.getAbilities().instabuild)
                {
                    context.getItemInHand().shrink(1);
                }
            }
        }

        if (player != null)
        {
            player.getCooldowns().addCooldown(this, Config.RANDOM_WAND_COOLDOWN.get());
        }

        // Return SUCCESS so the targeted block's own use action (e.g. opening a chest) is not triggered.
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
