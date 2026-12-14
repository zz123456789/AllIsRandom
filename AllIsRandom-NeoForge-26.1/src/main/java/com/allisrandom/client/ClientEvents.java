package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.item.RandomHelmetItem;
import com.allisrandom.util.Randomness;
import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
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
 * cancelled and a substitute of a random type is submitted in its place.
 * Purely visual - the real entity, its hitbox, AI and health are untouched,
 * and only the helmet wearer sees the disguises.
 *
 * 26.1 renders entities through detached render states (LivingEntityRenderer
 * fires the event with the state instead of the entity), so the disguise is
 * keyed by the entity UUID copied into render data during extraction, and the
 * substitute is rendered through EntityRenderDispatcher.extractEntity + submit
 * with camera-relative offsets - the same call shape LevelRenderer itself uses.
 * Assignments are stable per key and re-rolled every RESHUFFLE_MS.
 */
@EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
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

    private static final ContextKey<UUID> ENTITY_ID =
            new ContextKey<>(Identifier.fromNamespaceAndPath(AllIsRandom.MODID, "disguise_entity_id"));

    @SubscribeEvent
    public static void registerRenderStateModifiers(RegisterRenderStateModifiersEvent event)
    {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {},
                (entity, state) -> state.setRenderData(ENTITY_ID, entity.getUUID()));
    }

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
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event)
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
            viewer.sendOverlayMessage(Component.translatable("message.all_is_random.helmet_swap"));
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

        LivingEntityRenderState state = event.getRenderState();
        // The wearer keeps their own look; invisible entities stay hidden.
        UUID key = state.getRenderData(ENTITY_ID);
        if (key == null || key.equals(viewer.getUUID()))
        {
            return;
        }
        if (state.isInvisible)
        {
            return;
        }


        Disguise disguise = disguiseFor(key, state.entityType);
        if (disguise == null || BROKEN_TYPES.contains(disguise.type()))
        {
            return;
        }
        LivingEntity fake = disguise.fake();
        if (fake.level() != Minecraft.getInstance().level)
        {
            // Dimension changed since creation - drop it and re-roll next frame.
            DISGUISES.remove(key);
            return;
        }

        // Copy the target's visible state onto the substitute: position,
        // rotations, anims, size (26.1 detaches render states from entities,
        // so the copy runs state -> entity and the dispatcher re-extracts).
        EntityRenderState fakeState;
        try
        {
            copyVisualState(state, fake);
            fakeState = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(fake, event.getPartialTick());
        }
        catch (Exception e)
        {
            BROKEN_TYPES.add(disguise.type());
            LOGGER.error("Random Helmet: state extraction for {} failed on a disguise, rendering normally instead",
                    disguise.type(), e);
            return;
        }

        // Cancel the vanilla render and submit the substitute with the same
        // zero offset: the outer dispatcher has already translated the pose stack.
        // Isolate the pose stack so a failing modded renderer cannot unbalance vanilla's stack.
        PoseStack poses = new PoseStack();
        poses.mulPose(event.getPoseStack().last().pose());
        RENDERING_SUBSTITUTE.set(true);
        try
        {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            CameraRenderState camera = new CameraRenderState();
            dispatcher.camera.extractRenderState(camera, event.getPartialTick());
            dispatcher.submit(fakeState, camera,
                    0.0D, 0.0D, 0.0D,
                    poses, event.getSubmitNodeCollector());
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

    /** Stable per key, re-rolled every RESHUFFLE_MS while the helmet is worn. */
    private static Disguise disguiseFor(UUID key, EntityType<?> entityType)
    {
        long now = System.currentTimeMillis();
        if (DISGUISES.size() > 256)
        {
            DISGUISES.values().removeIf(d -> now > d.reshuffleAt);
        }

        Disguise existing = DISGUISES.get(key);
        if (existing != null && now < existing.reshuffleAt && existing.fake.level() == Minecraft.getInstance().level)
        {
            return existing;
        }

        // Seed by the target key + current shuffle window, so the pick is
        // stable within one window and re-rolls when the window advances.
        RandomSource random = RandomSource.create(key.hashCode() ^ (now / RESHUFFLE_MS));
        EntityType<?> type = Randomness.randomDisguiseType(random, entityType);
        if (BROKEN_TYPES.contains(type))
        {
            return null;
        }
        Entity created;
        try
        {
            created = type.create(Minecraft.getInstance().level, EntitySpawnReason.COMMAND);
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
        DISGUISES.put(key, fresh);
        return fresh;
    }

    /** Copies everything that shapes the render: position, rotations, anims, size. */
    private static void copyVisualState(LivingEntityRenderState from, LivingEntity to)
    {
        to.setPos(from.x, from.y, from.z);
        to.xOld = from.x;
        to.yOld = from.y;
        to.zOld = from.z;
        to.xRotO = from.xRot;
        to.setXRot(from.xRot);
        to.yRotO = from.yRot;
        to.setYRot(from.yRot);
        to.yBodyRotO = from.bodyRot;
        to.yBodyRot = from.bodyRot;
        to.deathTime = (int) from.deathTime;
        to.setRemainingFireTicks(from.displayFireAnimation ? 1 : -1);
        to.walkAnimation.setSpeed(from.walkAnimationSpeed);

        if (to instanceof AgeableMob toAge)
        {
            toAge.setBaby(from.isBaby);
        }
        if (to instanceof Slime toSlime && from.scale > 0)
        {
            toSlime.setSize(Math.max(1, Math.round(from.scale / 0.51F)), false);
        }
    }

    private record Disguise(EntityType<?> type, LivingEntity fake, long reshuffleAt)
    {
    }
}
