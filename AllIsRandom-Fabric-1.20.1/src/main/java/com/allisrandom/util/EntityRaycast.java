package com.allisrandom.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Cursor selection orders intersections along the camera ray, not entity centers. */
public final class EntityRaycast
{
    private EntityRaycast() { }

    public static Entity nearestLiving(Iterable<? extends Entity> entities, Entity excluded, Vec3 from, Vec3 to)
    {
        Entity best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Entity entity : entities)
        {
            if (entity == excluded || !(entity instanceof LivingEntity)
                    || entity instanceof net.minecraft.world.entity.player.Player || !entity.isAlive()) continue;
            AABB box = entity.getBoundingBox().inflate(0.4D);
            double distance = box.contains(from) ? 0.0D
                    : box.clip(from, to).map(from::distanceToSqr).orElse(Double.POSITIVE_INFINITY);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = entity;
            }
        }
        return best;
    }
}
