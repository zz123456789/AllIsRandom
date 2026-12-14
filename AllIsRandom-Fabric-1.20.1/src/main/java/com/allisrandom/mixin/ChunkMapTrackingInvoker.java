package com.allisrandom.mixin;

import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface ChunkMapTrackingInvoker
{
    /** The no-argument overload only updates entity tracking and sends packets. */
    @Invoker("tick")
    void allisrandom$sendFrozenEntityChanges();
}
