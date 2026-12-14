package com.allisrandom.client;

import com.allisrandom.item.RandomHelmetItem;
import com.allisrandom.util.Randomness;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Slime;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// CLIENT ONLY: Random Helmet visual disguise (Fabric port of the Forge
// ClientEvents logic - called from LivingEntityRendererMixin at the same
// point where Forge fired RenderLivingEvent.Pre).
//
// While the viewing player wears the helmet, every rendered living entity is
// swapped for a random other creature at render time: the vanilla render is
// cancelled and a substitute entity of a random type is rendered in its place
// instead. Purely visual - the real entity, its hitbox, AI and health are
// untouched, and only the helmet wearer sees the disguises.
//
// Assignments are stable per entity and re-rolled every RESHUFFLE_MS.
public final class HelmetDisguise
{
    private static final Logger LOGGER = LogUtils.getLogger();

    // How long one disguise assignment lasts before it re-rolls.
    private static final long RESHUFFLE_MS = 10_000L;

    private static final Map<UUID, Disguise> DISGUISES = new HashMap<>();

    // Remembers whether the helmet was worn last frame, so the "world
    // reshuffled" action-bar note fires exactly once per equip.
    private static final Map<UUID, Boolean> HELMET_ON = new HashMap<>();
    private static ClientLevel lastLevel;

    // Entity types whose renderer crashed on a substitute are rendered
    // normally from then on, instead of leaving invisible creatures around.
    private static final Set<EntityType<?>> BROKEN_TYPES = new HashSet<>();

    // Guard so the substitute we render ourselves is never disguised again
    // (LivingEntityRenderer.render runs for the substitute as well).
    private static final ThreadLocal<Boolean> RENDERING_SUBSTITUTE = ThreadLocal.withInitial(() -> false);

    private HelmetDisguise()
    {
    }

    public static void clientTick()
    {
        Minecraft client = Minecraft.getInstance();
        if (client.level != lastLevel)
        {
            DISGUISES.clear();
            HELMET_ON.clear();
            BROKEN_TYPES.clear();
            lastLevel = client.level;
        }
        if (client.player == null || client.player.isSpectator()
                || !(client.player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof RandomHelmetItem))
        {
            DISGUISES.clear();
            HELMET_ON.clear();
        }
    }

    /**
     * Renders a random substitute instead of the target when the viewer wears
     * the Random Helmet. Returns true when the vanilla render must be
     * cancelled (the substitute was drawn in its place).
     */
    public static boolean onRenderLiving(Entity entity, float partialTick,
                                         PoseStack poseStack, MultiBufferSource buffer, int packedLight)
    {
        if (RENDERING_SUBSTITUTE.get())
        {
            return false;
        }
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null || viewer.isSpectator())
        {
            return false;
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
            return false;
        }

        LivingEntity target = entity instanceof LivingEntity living ? living : null;
        if (target == null)
        {
            return false;
        }
        // The wearer keeps their own look; invisible and spectator entities stay hidden.
        if (target == viewer || target.isSpectator() || target.isInvisible())
        {
            return false;
        }

        Disguise disguise = disguiseFor(target);
        if (disguise == null || BROKEN_TYPES.contains(disguise.type()))
        {
            return false;
        }
        LivingEntity fake = disguise.fake();
        if (fake.level() != target.level())
        {
            // Dimension changed since creation - drop it and re-roll next frame.
            DISGUISES.remove(target.getUUID());
            return false;
        }

        // LivingEntityRenderer.render receives the pose stack already pushed
        // and translated to the target's camera-relative render position.
        // Re-rendering the substitute with a ZERO offset therefore lands it
        // exactly on the original spot. (Passing absolute world coords throws
        // it millions of blocks away - models "vanish"; adding the
        // camera-relative offset AGAIN doubles the distance, which made
        // models sink into the ground when looking down.)
        double ix = Mth.lerp(partialTick, target.xOld, target.getX());
        double iy = Mth.lerp(partialTick, target.yOld, target.getY());
        double iz = Mth.lerp(partialTick, target.zOld, target.getZ());
        float yaw = Mth.lerp(partialTick, target.yRotO, target.getYRot());

        copyVisualState(target, fake, ix, iy, iz);

        RENDERING_SUBSTITUTE.set(true);
        try
        {
            // Isolate third-party renderers: a failed renderer must not leave
            // unbalanced pushes or transformed matrices in the caller's stack.
            PoseStack substitutePoses = new PoseStack();
            substitutePoses.last().pose().set(poseStack.last().pose());
            substitutePoses.last().normal().set(poseStack.last().normal());
            Minecraft.getInstance().getEntityRenderDispatcher().render(
                    fake, 0.0D, 0.0D, 0.0D, yaw,
                    partialTick, substitutePoses, buffer, packedLight);
        }
        catch (Exception e)
        {
            // A (possibly modded) renderer choked on the fresh substitute:
            // blacklist the type so it renders normally instead of vanishing.
            BROKEN_TYPES.add(disguise.type());
            LOGGER.error("Random Helmet: renderer for {} failed on a disguise, rendering normally instead",
                    disguise.type(), e);
            return false;
        }
        finally
        {
            RENDERING_SUBSTITUTE.set(false);
        }
        return true;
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
        EntityType<?> type = Randomness.randomEntityType(random);
        for (int attempt = 0; type == target.getType() && attempt < 8; attempt++)
        {
            type = Randomness.randomEntityType(random);
        }
        if (type == target.getType()) return existing;
        if (BROKEN_TYPES.contains(type)) return existing;
        Entity created;
        try
        {
            created = type.create(target.level());
        }
        catch (Exception e)
        {
            BROKEN_TYPES.add(type);
            LOGGER.error("Random Helmet: failed to create substitute {}", type, e);
            return existing;
        }
        if (!(created instanceof LivingEntity fake))
        {
            if (created != null)
            {
                created.discard();
            }
            return existing;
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
        to.yo = iy;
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
