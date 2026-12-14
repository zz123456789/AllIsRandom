package com.allisrandom.item;

import com.allisrandom.registry.ModItems;
import com.allisrandom.util.RandomText;
import com.allisrandom.util.Randomness;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.function.Predicate;

// The Random Bow: releasing it consumes one Random Arrow and the shot becomes
// ANY non-living entity in the game - projectile-like results fly from the
// player exactly like an arrow, every other result appears at the simulated
// arrow impact point.
//
// The random shot lives in this class (releaseUsing) so no loader event is
// needed: Forge's ArrowLooseEvent is replaced by the override itself.
public class RandomBowItem extends BowItem
{
    public RandomBowItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles()
    {
        return ammo -> ammo.is(ModItems.RANDOM_ARROW);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft)
    {
        if (!(entity instanceof Player player))
        {
            super.releaseUsing(stack, level, entity, timeLeft);
            return;
        }

        int charge = this.getUseDuration(stack) - timeLeft;
        float power = bowPower(charge);

        if (level.isClientSide)
        {
            // The server owns the custom spawn; skipping the vanilla release
            // path here means no vanilla arrow is ever spawned either side.
            return;
        }
        if (power < 0.1F)
        {
            // Charge too weak - same gate as vanilla, nothing is shot.
            return;
        }

        Inventory inventory = player.getInventory();
        int ammoSlot = -1;
        for (int i = 0; i < inventory.getContainerSize(); i++)
        {
            if (inventory.getItem(i).is(ModItems.RANDOM_ARROW))
            {
                ammoSlot = i;
                break;
            }
        }
        if (ammoSlot < 0)
        {
            if (player instanceof ServerPlayer viewer)
            {
                viewer.displayClientMessage(Component.translatable("message.all_is_random.need_arrow"), true);
            }
            return;
        }
        Vec3 direction = player.getViewVector(1.0F);
        Vec3 velocity = direction.scale(power * 3.0F);
        EntityType<?> type = Randomness.randomMiscEntityType(player.getRandom());
        Entity spawned = type.create(level);
        if (spawned == null)
        {
            return;
        }

        if (spawned instanceof Projectile projectile)
        {
            // Projectiles fly from the player with the bow's velocity.
            projectile.setOwner(player);
            spawned.moveTo(player.getEyePosition().x, player.getEyePosition().y, player.getEyePosition().z,
                    player.getYRot(), player.getXRot());
            spawned.setDeltaMovement(velocity);
            if (spawned instanceof ThrownPotion potion)
            {
                // An empty thrown potion would be a silent dud; give it water.
                potion.setItem(new ItemStack(Items.SPLASH_POTION));
            }
        }
        else
        {
            // Everything else appears where the arrow would have hit.
            Vec3 impact = simulateArrowImpact(level, player, player.getEyePosition(), velocity);
            spawned.moveTo(impact.x, impact.y, impact.z, player.getYRot(), 0.0F);
            if (spawned instanceof PrimedTnt tnt)
            {
                tnt.setFuse(40);
            }
            else if (spawned instanceof LightningBolt bolt)
            {
                bolt.setVisualOnly(false);
            }
            else if (spawned instanceof ItemEntity itemDrop)
            {
                itemDrop.setItem(new ItemStack(Randomness.randomItem(player.getRandom())));
            }
        }
        if (!level.addFreshEntity(spawned))
        {
            return;
        }
        if (!player.getAbilities().instabuild)
        {
            inventory.getItem(ammoSlot).shrink(1);
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT, player.getSoundSource(), 1.0F,
                1.0F / (player.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
        if (player instanceof ServerPlayer viewer)
        {
            viewer.displayClientMessage(Component.translatable("message.all_is_random.arrow_became",
                    spawned.getDisplayName()).withStyle(ChatFormatting.YELLOW), true);
        }
    }

    /** Same charge curve as BowItem.getPowerForTime. */
    private static float bowPower(int chargeTicks)
    {
        float f = chargeTicks / 20.0F;
        f = (f * f + f * 2.0F) / 3.0F;
        return Math.min(f, 1.0F);
    }

    /**
     * Simulates the vanilla arrow arc (gravity 0.05, drag 0.99 per tick) and
     * returns where it would hit a block - the spawn point for non-projectile
     * random entities.
     */
    private static Vec3 simulateArrowImpact(Level level, Player player, Vec3 start, Vec3 velocity)
    {
        Vec3 pos = start;
        Vec3 vel = velocity;
        for (int tick = 0; tick < 200; tick++)
        {
            Vec3 next = pos.add(vel);
            BlockHitResult hit = level.clip(new ClipContext(pos, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.MISS)
            {
                return hit.getLocation();
            }
            pos = next;
            vel = new Vec3(vel.x * 0.99, vel.y * 0.99 - 0.05, vel.z * 0.99);
        }
        return pos;
    }
}
