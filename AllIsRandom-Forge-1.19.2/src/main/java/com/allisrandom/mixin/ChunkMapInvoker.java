package com.allisrandom.mixin;

import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChunkMap.class)
public interface ChunkMapInvoker
{
    /** The no-argument overload updates entity trackers without ticking chunks or entities. */
    @Invoker("tick")
    void allIsRandom$sync();
}
