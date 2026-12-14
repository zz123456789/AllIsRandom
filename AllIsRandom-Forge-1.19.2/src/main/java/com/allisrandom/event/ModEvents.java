package com.allisrandom.event;

import com.allisrandom.item.RandomChestplateItem;
import com.allisrandom.item.RandomLeggingsItem;
import com.allisrandom.registry.ModItems;
import com.allisrandom.util.Randomness;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Forge event handlers for All Is Random items.
//
// Registered MANUALLY in AllIsRandom.commonSetup() (after every mod has loaded)
// instead of via @Mod.EventBusSubscriber. Reason: L2DamageTracker (used by
// l2complements / curseofpandora / celestial_core) hooks LivingDamageEvent at
// EventPriority.LOWEST and overwrites the amount with its own computed damage.
// By registering our handler at LOWEST as well, but AFTER L2DamageTracker has
// registered, our random damage is applied last and wins.
public class ModEvents
{
    // Maximum random damage of the Random Sword: 21亿 = 2,100,000,000.
    private static final int MAX_RANDOM_DAMAGE = 2100000000;

    // Last block position each player stood on (for the Random Boots walk effect).
    private static final Map<UUID, BlockPos> LAST_WALKED = new HashMap<>();
    private static final List<PendingBreak> PENDING_BREAKS = new ArrayList<>();

    // Maximum random jump height of the Random Leggings, in blocks.
    private static final int MAX_JUMP_HEIGHT = 32;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event)
    {
        DamageSource source = event.getSource();
        if (source.getEntity() instanceof Player player
                && source.getDirectEntity() == player
                && "player".equals(source.getMsgId())
                && player.getMainHandItem().is(ModItems.RANDOM_SWORD.get()))
        {
            // 0 ~ 2.1 billion, inclusive.
            int roll = player.getRandom().nextInt(MAX_RANDOM_DAMAGE + 1);
            event.setAmount(roll);

            // The roll IS applied, but an entity's health cannot go below 0, so the
            // actually-dealt damage is capped by the target's health before the hit.
            // Show both so the random roll and the real HP loss are both visible.
            int applied = (int) Math.min(roll, event.getEntity().getHealth());
            player.displayClientMessage(Component.translatable("message.all_is_random.sword_damage",
                    Component.literal(String.format("%,d", roll)).withStyle(ChatFormatting.GOLD),
                    Component.literal(String.format("%,d", applied)).withStyle(ChatFormatting.RED)), true);
        }

        // Random Leggings: while worn, fall damage is negated (the random
        // 0~32 block jumps would otherwise be lethal).
        if (event.getAmount() > 0
                && event.getSource() == DamageSource.FALL
                && event.getEntity().getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof RandomLeggingsItem)
        {
            event.setAmount(0);
            return;
        }

        // Random Chestplate: every incoming hit is randomly reduced by 0 ~ 100%.
        // Shares this LOWEST listener with the sword so it always runs after
        // L2DamageTracker and sees the final settled amount (already reduced by
        // armor, resistance and absorption).
        if (event.getAmount() > 0 && !event.getEntity().getLevel().isClientSide())
        {
            ItemStack chest = event.getEntity().getItemBySlot(EquipmentSlot.CHEST);
            if (chest.getItem() instanceof RandomChestplateItem)
            {
                float before = event.getAmount();
                int percent = event.getEntity().getRandom().nextInt(101);
                float reduced = before * (100 - percent) / 100.0f;
                event.setAmount(reduced);

                if (event.getEntity() instanceof ServerPlayer victim)
                {
                    victim.displayClientMessage(Component.translatable("message.all_is_random.chestplate_reduce",
                            Component.literal(percent + "%").withStyle(ChatFormatting.GREEN),
                            Component.literal(String.format("%.1f", before)).withStyle(ChatFormatting.WHITE),
                            Component.literal(String.format("%.1f", reduced)).withStyle(ChatFormatting.AQUA)), true);
                }
            }
        }
    }

    // Random Leggings: every jump reaches a random height of 0 ~ 32 blocks.
    //
    // Fires on BOTH sides on purpose: mobs are simulated server-side, but a
    // player's movement is client-authoritative, so each side rolls for itself
    // and whichever side actually moves the entity applies the velocity. The
    // action-bar message is only shown by the client that owns the player, so
    // the displayed number always matches the jump that really happens.
    @SubscribeEvent
    public static void onLivingJump(LivingEvent.LivingJumpEvent event)
    {
        LivingEntity entity = event.getEntity();
        if (!(entity.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof RandomLeggingsItem))
        {
            return;
        }

        int targetBlocks = entity.getRandom().nextInt(MAX_JUMP_HEIGHT + 1);
        double velocity = jumpVelocityFor(targetBlocks);
        Vec3 motion = entity.getDeltaMovement();
        entity.setDeltaMovement(motion.x, velocity, motion.z);

        if (entity.getLevel().isClientSide() && entity instanceof Player player)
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

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event)
    {
        Player player = event.getPlayer();
        if (player == null || player.isCreative()
                || !player.getMainHandItem().is(ModItems.RANDOM_PICKAXE.get()))
        {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level))
        {
            return;
        }

        // Other listeners can still cancel BreakEvent after this listener, and
        // the block has not been removed yet. Verify the final result at tick end.
        PENDING_BREAKS.add(new PendingBreak(event, level));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END)
        {
            return;
        }
        for (PendingBreak pending : PENDING_BREAKS)
        {
            BlockEvent.BreakEvent broken = pending.event();
            ServerLevel level = pending.level();
            if (broken.isCanceled() || !level.hasChunkAt(broken.getPos())
                    || level.getBlockState(broken.getPos()) == broken.getState()
                    || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))
            {
                continue;
            }
            dropRandomItem(level, broken.getPlayer(), broken.getPos());
        }
        PENDING_BREAKS.clear();
    }

    private record PendingBreak(BlockEvent.BreakEvent event, ServerLevel level) { }

    private static void dropRandomItem(ServerLevel level, Player player, BlockPos pos)
    {
        // Drop one completely random item at the broken block (in addition to normal drops).
        ItemStack drop = new ItemStack(Randomness.randomItem(player.getRandom()));
        if (drop.isEmpty())
        {
            return;
        }
        ItemEntity entity = new ItemEntity(level,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                drop);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    // Random Boots: while worn on the feet, the block the player steps onto
    // turns into a random block.
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || event.player.getLevel().isClientSide())
        {
            return;
        }
        if (!(event.player instanceof ServerPlayer player))
        {
            return;
        }
        if (player.isSpectator() || !player.isAlive()
                || !player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.RANDOM_BOOTS.get()))
        {
            // Boots unequipped: forget this player's last walked position.
            LAST_WALKED.remove(player.getUUID());
            return;
        }
        // Only transform blocks that are actually being walked on (not jumped/flown over).
        if (!player.isOnGround())
        {
            return;
        }

        BlockPos pos = player.getOnPos().immutable();
        BlockPos last = LAST_WALKED.put(player.getUUID(), pos);
        if (last != null && last.equals(pos))
        {
            // Still standing on / walking within the same block.
            return;
        }

        Level level = player.getLevel();
        BlockState oldState = level.getBlockState(pos);
        if (oldState.isAir())
        {
            return;
        }
        BlockState newState = Randomness.randomBlockState(player.getRandom());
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

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        LAST_WALKED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event)
    {
        LAST_WALKED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event)
    {
        LAST_WALKED.clear();
        PENDING_BREAKS.clear();
    }

    // Random Bow + Random Arrow: the pair is required. Releasing the bow always
    // cancels the vanilla arrow path; if a Random Arrow is present it is
    // consumed and the shot becomes ANY non-living entity in the game:
    // projectile-like results fly from the player exactly like an arrow, every
    // other result appears at the simulated arrow impact point.
    @SubscribeEvent
    public static void onArrowLoose(ArrowLooseEvent event)
    {
        Player player = event.getEntity();
        if (!event.getBow().is(ModItems.RANDOM_BOW.get()))
        {
            return;
        }

        // The random bow never runs the vanilla arrow release path.
        event.setCanceled(true);

        Level level = player.getLevel();
        if (level.isClientSide)
        {
            return;
        }

        float power = bowPower(event.getCharge());
        if (power < 0.1F)
        {
            // Charge too weak - same gate as vanilla, nothing is shot.
            return;
        }

        Inventory inventory = player.getInventory();
        int ammoSlot = -1;
        for (int i = 0; i < inventory.getContainerSize(); i++)
        {
            if (inventory.getItem(i).is(ModItems.RANDOM_ARROW.get()))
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
