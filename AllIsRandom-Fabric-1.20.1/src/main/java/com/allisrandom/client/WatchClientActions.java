package com.allisrandom.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

// Keep Screen types out of the common item's verifier-visible bytecode so
// loading the item registry is safe on a dedicated server.
@Environment(EnvType.CLIENT)
public final class WatchClientActions
{
    private WatchClientActions() { }

    public static void open(Player player)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null && !mc.getSingleplayerServer().isPublished() && mc.screen == null)
        {
            mc.setScreen(new TimeStopScreen());
        }
    }
}
