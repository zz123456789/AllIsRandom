package com.allisrandom.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.ArrayList;
import java.util.List;

// Client-side random music switcher: picks a random registered sound event
// whose path starts with "music" (the whole vanilla soundtrack, every music
// disc track, and all modded tracks following the same naming convention),
// stops the current song and starts the pick.
//
// No reflection: the picked song is remembered in ACTIVE_SONG and
// ClientEvents#onPlaySound suppresses any OTHER music-source sound while it
// plays (so vanilla never layers a second song on top). When the pick ends
// the suppression clears itself and vanilla situational music resumes.
// Only ever touched from the client side (guarded in RandomMusicItem).
public class MusicSwitcher
{
    private static volatile SoundInstance activeSong = null;

    /** The random song currently playing, or null. */
    public static SoundInstance activeSong()
    {
        return activeSong;
    }

    /** Called when the active song has finished playing. */
    public static void clearSong()
    {
        activeSong = null;
    }

    public static void switchMusic(Player player)
    {
        Minecraft mc = Minecraft.getInstance();
        SoundManager sounds = mc.getSoundManager();

        List<ResourceLocation> library = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.SOUND_EVENT.keySet())
        {
            if (id.getPath().startsWith("music") && sounds.getSoundEvent(id) != null)
            {
                library.add(id);
            }
        }
        ResourceLocation track = library.isEmpty()
                ? ResourceLocation.fromNamespaceAndPath("minecraft", "music.game")
                : library.get(player.getRandom().nextInt(library.size()));

        // Stop our previous pick (if any) and any vanilla music in progress.
        if (activeSong != null)
        {
            sounds.stop(activeSong);
            clearSong(); // stop is asynchronous; do not suppress our next PlaySoundEvent.
        }
        mc.getMusicManager().stopPlaying();

        SimpleSoundInstance song = new SimpleSoundInstance(track, SoundSource.MUSIC, 1.0F, 1.0F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D, true);
        sounds.play(song);
        activeSong = song;

        player.displayClientMessage(Component.translatable("message.all_is_random.music_switch",
                Component.literal(track.toString()).withStyle(ChatFormatting.LIGHT_PURPLE)), true);
    }
}
