package com.allisrandom.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLEnvironment;

import java.util.List;

// Text helpers: animated rainbow names and styled lore lines.
public final class RandomText
{
    // On the client item names are rendered as an animated rainbow; on the server
    // the plain translatable names are kept so chat messages and logs stay clean.
    private static final boolean CLIENT = FMLEnvironment.dist.isClient();

    private RandomText()
    {
    }

    /** Item display name: animated rainbow on the client, plain translatable on the server. */
    public static Component itemName(Item item, ItemStack stack)
    {
        if (CLIENT)
        {
            return rainbowFlowing(Component.translatable(item.getDescriptionId(stack)).getString());
        }
        return Component.translatable(item.getDescriptionId(stack));
    }

    /**
     * Styled lore, three lines:
     * 1. gray-italic functional description
     * 2. themed effect description, each item in its own rainbow-scheme color
     * 3. the mod signature "Everything is random!" in an animated rainbow
     */
    public static void appendLore(Item item, ItemStack stack, List<Component> tooltip)
    {
        tooltip.add(Component.translatable(item.getDescriptionId(stack) + ".lore")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));

        tooltip.add(Component.translatable(item.getDescriptionId(stack) + ".lore2")
                .withStyle(loreColor(item)));

        tooltip.add(rainbowFlowing(Component.translatable("lore.all_is_random.flavor").getString()));
    }

    /** Each All Is Random item gets its own color, together forming a rainbow. */
    private static ChatFormatting loreColor(Item item)
    {
        String descriptionId = item.getDescriptionId();
        String path = descriptionId.substring(descriptionId.lastIndexOf('.') + 1);
        return switch (path)
        {
            case "random_giver" -> ChatFormatting.GOLD;
            case "random_wand" -> ChatFormatting.AQUA;
            case "random_spawn_egg" -> ChatFormatting.DARK_GREEN;
            case "random_villager" -> ChatFormatting.DARK_AQUA;
            case "random_potion" -> ChatFormatting.LIGHT_PURPLE;
            case "random_sword" -> ChatFormatting.RED;
            case "random_pickaxe" -> ChatFormatting.BLUE;
            case "random_boots" -> ChatFormatting.DARK_AQUA;
            case "random_chestplate" -> ChatFormatting.GREEN;
            case "random_leggings" -> ChatFormatting.DARK_BLUE;
            case "random_helmet" -> ChatFormatting.DARK_PURPLE;
            case "random_bow" -> ChatFormatting.YELLOW;
            case "random_arrow" -> ChatFormatting.DARK_RED;
            case "random_block" -> ChatFormatting.WHITE;
            case "random_box" -> ChatFormatting.GRAY;
            case "random_music" -> ChatFormatting.DARK_GRAY;
            case "random_firework" -> ChatFormatting.GOLD;
            case "random_watch" -> ChatFormatting.GRAY;
            case "random_name" -> ChatFormatting.LIGHT_PURPLE;
            case "random_texture" -> ChatFormatting.AQUA;
            case "random_wormhole" -> ChatFormatting.DARK_PURPLE;
            case "random_back_accessory" -> ChatFormatting.AQUA;
            case "random_hand_accessory" -> ChatFormatting.GOLD;
            case "random_head_accessory" -> ChatFormatting.LIGHT_PURPLE;
            case "random_necklace" -> ChatFormatting.GREEN;
            case "random_ring" -> ChatFormatting.BLUE;
            case "random_belt" -> ChatFormatting.YELLOW;
            case "random_charm" -> ChatFormatting.RED;
            case "random_foot_accessory" -> ChatFormatting.DARK_AQUA;
            default -> ChatFormatting.GRAY;
        };
    }

    /** Builds an animated rainbow name: every character gets a color taken from the HSV color wheel. */
    public static MutableComponent rainbowFlowing(String text)
    {
        MutableComponent root = Component.literal("");
        int len = text.length();
        if (len == 0)
        {
            return root;
        }

        // Full color cycle every 6 seconds, frame-independent.
        long now = System.currentTimeMillis();
        float time = (now % 6000L) / 6000.0f;

        for (int i = 0; i < len; i++)
        {
            float hue = (time + (float) i / len) % 1.0f;
            int color = hsvToRgb(hue, 0.9f, 1.0f);
            root.append(Component.literal(text.substring(i, i + 1)).withStyle(style -> style.withColor(color)));
        }
        return root;
    }

    public static int hsvToRgb(float h, float s, float v)
    {
        int r, g, b;
        h = ((h % 1.0f) + 1.0f) % 1.0f;
        int i = (int) (h * 6.0f);
        float f = h * 6.0f - i;
        float p = v * (1.0f - s);
        float q = v * (1.0f - f * s);
        float t = v * (1.0f - (1.0f - f) * s);
        switch (i % 6)
        {
            case 0 -> { r = (int) (v * 255); g = (int) (t * 255); b = (int) (p * 255); }
            case 1 -> { r = (int) (q * 255); g = (int) (v * 255); b = (int) (p * 255); }
            case 2 -> { r = (int) (p * 255); g = (int) (v * 255); b = (int) (t * 255); }
            case 3 -> { r = (int) (p * 255); g = (int) (q * 255); b = (int) (v * 255); }
            case 4 -> { r = (int) (t * 255); g = (int) (p * 255); b = (int) (v * 255); }
            default -> { r = (int) (v * 255); g = (int) (p * 255); b = (int) (q * 255); }
        }
        return (r << 16) | (g << 8) | b;
    }
}
