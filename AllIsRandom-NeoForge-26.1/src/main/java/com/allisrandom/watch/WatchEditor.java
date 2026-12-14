package com.allisrandom.watch;

import com.allisrandom.util.WatchActions;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.util.ProblemReporter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;

import java.util.UUID;

/** One server-owned clipboard per watch session. Never accepts serialized entity data from a client. */
public final class WatchEditor
{
    private EntityType<?> copiedType;
    private CompoundTag clipboard;

    public boolean hasCopy() { return clipboard != null; }

    public boolean apply(ServerPlayer p, WatchAction action, UUID target, Vec3 pos, String typeId, double value)
    {
        ServerLevel level = p.level();
        if (!p.isAlive() || p.isSpectator() || !Double.isFinite(value)) return false;
        if (action == WatchAction.SPAWN || action == WatchAction.PASTE)
        {
            if (pos == null || !Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z)
                    || p.getEyePosition().distanceToSqr(pos) > 64 * 64) return false;
            BlockPos block = BlockPos.containing(pos);
            if (!level.isInWorldBounds(block) || !level.getWorldBorder().isWithinBounds(block)
                    || !level.hasChunkAt(block)) return false;
            boolean paste = action == WatchAction.PASTE;
            EntityType<?> type = copiedType;
            if (!paste)
            {
                var id = typeId == null ? null : Identifier.tryParse(typeId);
                if (id == null) return false;
                type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
                if (type == null || type.getCategory() == MobCategory.MISC || !type.canSummon()) return false;
            }
            if (type == null || type == EntityType.PLAYER || (paste && !hasCopy())) return false;
            try
            {
                if (!(type.create(level, EntitySpawnReason.COMMAND) instanceof LivingEntity created) || created instanceof Player) return false;
                if (paste)
                {
                    try (var reporter = new ProblemReporter.ScopedCollector(created.problemPath(), LogUtils.getLogger()))
                    {
                        created.load(TagValueInput.create(reporter, level.registryAccess(), clipboard.copy()));
                    }
                }
                created.absSnapTo(pos.x, pos.y, pos.z, created.getYRot(), created.getXRot());
                if (!level.addFreshEntity(created)) return false;
                feedback(p, paste ? "pasted" : "spawned", created);
                return true;
            }
            catch (RuntimeException e)
            {
                LogUtils.getLogger().warn("Cannot create watch entity {}", type, e);
                return false;
            }
        }
        if (target == null || !(level.getEntity(target) instanceof LivingEntity living)
                || living instanceof Player || !living.isAlive() || living.isRemoved()
                || living.distanceToSqr(p) > 64 * 64 || !level.getWorldBorder().isWithinBounds(living.blockPosition()))
            return false;
        switch (action)
        {
            case COPY -> {
                CompoundTag tag;
                try (var reporter = new ProblemReporter.ScopedCollector(living.problemPath(), LogUtils.getLogger()))
                {
                    TagValueOutput output = TagValueOutput.createWithContext(reporter, living.registryAccess());
                    living.saveWithoutId(output);
                    tag = output.buildResult();
                }
                for (String key : new String[]{"UUID", "Pos", "Passengers", "Leash", "Team", "RootVehicle", "leash", "team"})
                    tag.remove(key);
                clipboard = tag;
                copiedType = living.getType();
                feedback(p, "copied", living);
            }
            case KILL -> living.kill(level);
            case NOAI -> {
                if (!(living instanceof Mob mob)) return false;
                mob.setNoAi(true);
                mob.getNavigation().stop();
                living.setDeltaMovement(Vec3.ZERO);
            }
            case HEALTH, ARMOR, ATTACK -> {
                if (value < (action == WatchAction.HEALTH ? 0.5D : 0.0D) || value > 1024.0D) return false;
                var attr = living.getAttribute(switch (action) {
                    case HEALTH -> Attributes.MAX_HEALTH;
                    case ARMOR -> Attributes.ARMOR;
                    default -> Attributes.ATTACK_DAMAGE;
                });
                if (attr == null) return false;
                attr.setBaseValue(value);
                if (action == WatchAction.HEALTH) living.setHealth((float) Math.min(value, living.getMaxHealth()));
            }
            case REFRESH -> {
                WatchActions.resetAttributes(living);
                living.clearFire();
                living.setTicksFrozen(0);
                living.setAirSupply(living.getMaxAirSupply());
                living.setInvulnerable(false);
                living.fallDistance = 0;
                if (living instanceof Mob mob)
                {
                    mob.setNoAi(false);
                    calm(mob);
                    leave(p, mob);
                }
                feedback(p, "refreshed", living);
            }
            case HOSTILE -> {
                if (!(living instanceof Mob mob)) return false;
                leave(p, mob);
                mob.setTarget(p);
                feedback(p, "relation_hostile_done", living);
            }
            case FRIENDLY -> {
                if (!(living instanceof Mob mob)) return false;
                calm(mob);
                var board = level.getScoreboard();
                PlayerTeam team = board.getPlayersTeam(p.getScoreboardName());
                if (team == null)
                {
                    String name = "air_" + p.getUUID().toString().replace("-", "").substring(0, 12);
                    team = board.getPlayerTeam(name);
                    if (team == null) team = board.addPlayerTeam(name);
                    board.addPlayerToTeam(p.getScoreboardName(), team);
                }
                board.addPlayerToTeam(mob.getScoreboardName(), team);
                feedback(p, "relation_friendly_done", living);
            }
            case TAME -> {
                if (!(living instanceof TamableAnimal animal) || animal.isTame()) return false;
                animal.tame(p);
                feedback(p, "relation_tame_done", living);
            }
            default -> { return false; }
        }
        return true;
    }

    private static void calm(Mob mob)
    {
        if (mob instanceof NeutralMob neutral) neutral.stopBeingAngry();
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
    }

    private static void leave(ServerPlayer p, Mob mob)
    {
        var board = p.level().getScoreboard();
        var team = board.getPlayersTeam(mob.getScoreboardName());
        if (team != null && team == board.getPlayersTeam(p.getScoreboardName()))
            board.removePlayerFromTeam(mob.getScoreboardName(), team);
    }

    private static void feedback(ServerPlayer p, String key, LivingEntity living)
    {
        p.sendOverlayMessage(Component.translatable("gui.all_is_random.timestop_" + key, living.getName()));
    }
}
