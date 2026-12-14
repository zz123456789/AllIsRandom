package com.allisrandom.item;

import com.allisrandom.entity.RandomVillager;
import com.allisrandom.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Right-clicking a block summons a rainbow villager with freshly rolled trades. */
public class RandomVillagerItem extends RandomItem
{
    public RandomVillagerItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        Level level = context.getLevel();
        if (!level.isClientSide)
        {
            BlockPos clicked = context.getClickedPos();
            BlockState state = level.getBlockState(clicked);
            BlockPos spawnPos = state.getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.above();
            RandomVillager villager = ModEntities.RANDOM_VILLAGER.get().create(level);
            if (villager != null)
            {
                villager.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                        level.getRandom().nextFloat() * 360.0F, 0.0F);
                villager.finalizeSpawn((ServerLevel) level, level.getCurrentDifficultyAt(spawnPos),
                        MobSpawnType.SPAWN_EGG, null, null);
                villager.lockProfession();
                villager.rollTrades();
                if (!level.addFreshEntity(villager))
                {
                    return InteractionResult.FAIL;
                }
                level.playSound(null, spawnPos, SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0F, 1.0F);

                Player player = context.getPlayer();
                if (player != null && !player.getAbilities().instabuild)
                {
                    context.getItemInHand().shrink(1);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
