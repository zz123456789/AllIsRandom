package com.allisrandom.mixin;

import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface ChunkMapInvoker
{
    /** Only update entity tracking, without advancing the world simulation. */
    @Invoker("tick")
    void allIsRandom$sync();
}
