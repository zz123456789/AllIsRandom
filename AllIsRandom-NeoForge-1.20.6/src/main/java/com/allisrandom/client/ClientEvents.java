package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.item.RandomHelmetItem;
import com.allisrandom.util.Randomness;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * CLIENT ONLY: Random Helmet visual disguise.
 *
 * While the viewing player wears the helmet, every rendered living entity is
 * swapped for a random other creature at render time: the vanilla render is
 * cancelled and a substitute entity of a random type is rendered in its place
 * instead. Purely visual - the real entity, its hitbox, AI and health are
 * untouched, and only the helmet wearer sees the disguises.
 *
 * Assignments are stable per entity and re-rolled every RESHUFFLE_MS.
 */
@EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ClientEvents
{
    private static final Logger LOGGER = LogUtils.getLogger();

    // While a Random Music pick is playing, any OTHER music-source sound
    // (vanilla situational music, other mods' playlists) is suppressed so
    // songs never layer. When the pick finishes, vanilla music flows again.
    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event)
    {
        SoundInstance ours = MusicSwitcher.activeSong();
        if (ours == null)
        {
            return;
        }
        if (!event.getEngine().isActive(ours))
        {
            MusicSwitcher.clearSong(); // our song finished
            return;
        }
        if (event.getSound() != ours && event.getSound() != null
                && event.getSound().getSource() == SoundSource.MUSIC)
        {
            event.setSound(null);
        }
    }

    // How long one disguise assignment lasts before it re-rolls.
    private static final long RESHUFFLE_MS = 10_000L;

    private static final Map<UUID, Disguise> DISGUISES = new HashMap<>();

    // Remembers whether the helmet was worn last frame, so the "world
    // reshuffled" action-bar note fires exactly once per equip.
    private static final Map<UUID, Boolean> HELMET_ON = new HashMap<>();

    // Entity types whose renderer crashed on a substitute are rendered
    // normally from then on, instead of leaving invisible creatures around.
    private static final Set<EntityType<?>> BROKEN_TYPES = new HashSet<>();

    // Guard so the substitute we render ourselves is never disguised again
    // (LivingEntityRenderer fires RenderLivingEvent.Pre for it as well).
    private static final ThreadLocal<Boolean> RENDERING_SUBSTITUTE = ThreadLocal.withInitial(() -> false);

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event)
    {
        DISGUISES.clear();
        HELMET_ON.clear();
        BROKEN_TYPES.clear();
        MusicSwitcher.clearSong();
        TimeStopScreen.clearSession();
        WatchClientActions.disconnect();
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event)
    {
        if (event.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel)
        {
            // Each substitute retains its client world even after the target despawns.
            DISGUISES.clear();
            HELMET_ON.clear();
        }
    }

    private ClientEvents()
    {
    }

    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event)
    {
        if (RENDERING_SUBSTITUTE.get())
        {
            return;
        }
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null || viewer.isSpectator())
        {
            return;
        }

        boolean helmetOn = viewer.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof RandomHelmetItem;
        boolean wasOn = Boolean.TRUE.equals(HELMET_ON.put(viewer.getUUID(), helmetOn));
        if (helmetOn && !wasOn)
        {
            viewer.displayClientMessage(Component.translatable("message.all_is_random.helmet_swap"), true);
        }
        if (!helmetOn)
        {
            // Helmet just came off: drop all disguises so their fake entities
            // are freed and the next equip re-rolls everything.
            if (wasOn)
            {
                DISGUISES.clear();
            }
            return;
        }

        LivingEntity target = event.getEntity();
        // The wearer keeps their own look; invisible and spectator entities stay hidden.
        if (target == viewer || target.isSpectator() || target.isInvisible())
        {
            return;
        }

        Disguise disguise = disguiseFor(target);
        if (disguise == null || BROKEN_TYPES.contains(disguise.type()))
        {
            return;
        }
        LivingEntity fake = disguise.fake();
        if (fake.level() != target.level())
        {
            // Dimension changed since creation - drop it and re-roll next frame.
            DISGUISES.remove(target.getUUID());
            return;
        }

        // By the time RenderLivingEvent.Pre fires, EntityRenderDispatcher has
        // already pushed the pose stack and translated it to the target's
        // camera-relative render position. Re-rendering the substitute with a
        // ZERO offset therefore lands it exactly on the original spot.
        // (Passing absolute world coords throws it millions of blocks away -
        // models "vanish"; adding the camera-relative offset AGAIN doubles the
        // distance, which made models sink into the ground when looking down.)
        float partialTick = event.getPartialTick();
        double ix = Mth.lerp(partialTick, target.xOld, target.getX());
        double iy = Mth.lerp(partialTick, target.yOld, target.getY());
        double iz = Mth.lerp(partialTick, target.zOld, target.getZ());
        float yaw = Mth.lerp(partialTick, target.yRotO, target.getYRot());

        // Isolate the pose stack so a failing modded renderer cannot unbalance vanilla's stack.
        PoseStack poses = new PoseStack();
        poses.mulPose(event.getPoseStack().last().pose());
        RENDERING_SUBSTITUTE.set(true);
        try
        {
            copyVisualState(target, fake, ix, iy, iz);
            Minecraft.getInstance().getEntityRenderDispatcher().render(
                    fake, 0.0D, 0.0D, 0.0D, yaw,
                    partialTick, poses, event.getMultiBufferSource(),
                    event.getPackedLight());
            event.setCanceled(true);
        }
        catch (Exception e)
        {
            // A (possibly modded) renderer choked on the fresh substitute:
            // blacklist the type so it renders normally instead of vanishing.
            BROKEN_TYPES.add(disguise.type());
            LOGGER.error("Random Helmet: renderer for {} failed on a disguise, rendering normally instead",
                    disguise.type(), e);
        }
        finally
        {
            RENDERING_SUBSTITUTE.set(false);
        }
    }

    /** Stable per entity, re-rolled every RESHUFFLE_MS while the helmet is worn. */
    private static Disguise disguiseFor(LivingEntity target)
    {
        long now = System.currentTimeMillis();
        if (DISGUISES.size() > 256)
        {
            DISGUISES.values().removeIf(d -> now > d.reshuffleAt);
        }

        Disguise existing = DISGUISES.get(target.getUUID());
        if (existing != null && now < existing.reshuffleAt && existing.fake.level() == target.level())
        {
            return existing;
        }

        // Seed by entity UUID + current shuffle window, so the pick is stable
        // within one window and re-rolls when the window advances.
        RandomSource random = RandomSource.create(target.getUUID().getMostSignificantBits() ^ (now / RESHUFFLE_MS));
        EntityType<?> type = Randomness.randomDisguiseType(random, target.getType());
        if (BROKEN_TYPES.contains(type))
        {
            return null;
        }
        Entity created;
        try
        {
            created = type.create(target.level());
        }
        catch (Exception e)
        {
            BROKEN_TYPES.add(type);
            LOGGER.error("Random Helmet: cannot create a client disguise for {}", type, e);
            return null;
        }
        if (!(created instanceof LivingEntity fake))
        {
            if (created != null)
            {
                created.discard();
            }
            BROKEN_TYPES.add(type);
            return null;
        }
        Disguise fresh = new Disguise(type, fake, now + RESHUFFLE_MS);
        DISGUISES.put(target.getUUID(), fresh);
        return fresh;
    }

    /** Copies everything that shapes the render: position, rotations, anims, size. */
    private static void copyVisualState(LivingEntity from, LivingEntity to, double ix, double iy, double iz)
    {
        to.setPos(ix, iy, iz);
        to.xOld = ix;
        to.yOld = iy;
        to.zOld = iz;
        to.xRotO = from.xRotO;
        to.setXRot(from.getXRot());
        to.yRotO = from.yRotO;
        to.setYRot(from.getYRot());
        to.yBodyRotO = from.yBodyRotO;
        to.yBodyRot = from.yBodyRot;
        to.yHeadRotO = from.yHeadRotO;
        to.yHeadRot = from.yHeadRot;
        to.tickCount = from.tickCount;
        to.hurtTime = from.hurtTime;
        to.hurtDuration = from.hurtDuration;
        to.deathTime = from.deathTime;
        to.attackAnim = from.attackAnim;
        to.swinging = from.swinging;
        to.setRemainingFireTicks(from.getRemainingFireTicks());
        to.walkAnimation.setSpeed(from.walkAnimation.speed());

        if (from instanceof AgeableMob fromAge && to instanceof AgeableMob toAge)
        {
            toAge.setBaby(fromAge.isBaby());
        }
        if (from instanceof Slime fromSlime && to instanceof Slime toSlime)
        {
            toSlime.setSize(fromSlime.getSize(), false);
        }
    }

    private record Disguise(EntityType<?> type, LivingEntity fake, long reshuffleAt)
    {
    }
}
