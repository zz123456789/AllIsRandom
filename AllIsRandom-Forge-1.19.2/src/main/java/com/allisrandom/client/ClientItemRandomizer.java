package com.allisrandom.client;

import com.allisrandom.AllIsRandom;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns the two display-only global randomizers.
 *
 * Names are swapped at the language lookup layer and textures are swapped by
 * replacing inventory baked models after a resource reload. Neither path
 * mutates registries, ItemStacks, NBT, recipes, tags, or save data.
 */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientItemRandomizer
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static volatile Map<ResourceLocation, ResourceLocation> textureMapping = Map.of();
    private static volatile boolean textureReloading;
    private static boolean textureToggleArmed = true;
    private static int releasedUseKeyTicks;
    private static Language baseLanguage;
    private static boolean namesShuffled;

    private ClientItemRandomizer()
    {
    }

    public static void toggleNames(Player player)
    {
        if (namesShuffled)
        {
            if (baseLanguage != null)
            {
                Language.inject(baseLanguage);
            }
            baseLanguage = null;
            namesShuffled = false;
            player.displayClientMessage(Component.translatable("message.all_is_random.names_restored"), true);
            return;
        }

        baseLanguage = unwrap(Language.getInstance());
        namesShuffled = true;
        installShuffledLanguage(baseLanguage);
        player.displayClientMessage(Component.translatable("message.all_is_random.names_shuffled"), true);
    }

    public static void toggleTextures(Player player)
    {
        // A resource reload can finish while the physical use key is still held.
        // Require a real key release before another toggle so that the same
        // right-click cannot immediately restore and start an endless loop.
        if (!textureToggleArmed)
        {
            return;
        }
        textureToggleArmed = false;
        releasedUseKeyTicks = 0;

        if (textureReloading)
        {
            player.displayClientMessage(Component.translatable("message.all_is_random.texture_busy"), true);
            return;
        }

        boolean restoring = !textureMapping.isEmpty();
        textureMapping = restoring ? Map.of() : createTextureMapping();
        textureReloading = true;

        Minecraft minecraft = Minecraft.getInstance();
        player.displayClientMessage(Component.translatable(restoring
                ? "message.all_is_random.textures_restoring"
                : "message.all_is_random.textures_shuffling"), true);

        minecraft.reloadResourcePacks().whenComplete((ignored, error) -> minecraft.execute(() -> {
            textureReloading = false;
            if (error != null)
            {
                LOGGER.error("Failed to reload resources for the Random Texture item", error);
                if (!restoring)
                {
                    textureMapping = Map.of();
                }
                player.displayClientMessage(Component.translatable("message.all_is_random.texture_failed"), true);
            }
            else
            {
                player.displayClientMessage(Component.translatable(restoring
                        ? "message.all_is_random.textures_restored"
                        : "message.all_is_random.textures_shuffled"), true);
            }
        }));
    }

    /** Called at the end of each client tick by the Forge-bus input guard. */
    public static void clientTick()
    {
        if (textureToggleArmed || textureReloading)
        {
            return;
        }

        if (Minecraft.getInstance().options.keyUse.isDown())
        {
            releasedUseKeyTicks = 0;
        }
        else if (++releasedUseKeyTicks >= 2)
        {
            textureToggleArmed = true;
            releasedUseKeyTicks = 0;
        }
    }

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event)
    {
        event.registerReloadListener((ResourceManagerReloadListener) resourceManager -> {
            if (namesShuffled)
            {
                baseLanguage = unwrap(Language.getInstance());
                installShuffledLanguage(baseLanguage);
            }
        });
    }

    @SubscribeEvent
    public static void modifyBakedItemModels(ModelEvent.BakingCompleted event)
    {
        Map<ResourceLocation, ResourceLocation> mapping = textureMapping;
        if (mapping.isEmpty())
        {
            return;
        }

        Map<ResourceLocation, BakedModel> models = event.getModels();
        Map<ResourceLocation, BakedModel> originalTargets = new HashMap<>();
        for (ResourceLocation target : mapping.values())
        {
            originalTargets.computeIfAbsent(target,
                    id -> models.get(new ModelResourceLocation(id, "inventory")));
        }

        mapping.forEach((source, target) -> {
            BakedModel targetModel = originalTargets.get(target);
            if (targetModel != null)
            {
                models.put(new ModelResourceLocation(source, "inventory"), targetModel);
            }
        });
    }

    private static void installShuffledLanguage(Language language)
    {
        List<Item> sourceItems = randomizableItems();
        List<Item> targetItems = derangedCopy(sourceItems);
        Map<String, String> overrides = new HashMap<>();
        for (int i = 0; i < sourceItems.size(); i++)
        {
            String sourceKey = sourceItems.get(i).getDescriptionId();
            String targetKey = targetItems.get(i).getDescriptionId();
            overrides.put(sourceKey, language.getOrDefault(targetKey));
        }
        Language.inject(new ShuffledLanguage(language, overrides));
    }

    private static Map<ResourceLocation, ResourceLocation> createTextureMapping()
    {
        List<ResourceLocation> sources = new ArrayList<>();
        for (Item item : randomizableItems())
        {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            if (id != null)
            {
                sources.add(id);
            }
        }

        List<ResourceLocation> targets = derangedCopy(sources);
        Map<ResourceLocation, ResourceLocation> result = new LinkedHashMap<>();
        for (int i = 0; i < sources.size(); i++)
        {
            result.put(sources.get(i), targets.get(i));
        }
        return Map.copyOf(result);
    }

    private static List<Item> randomizableItems()
    {
        List<Item> result = new ArrayList<>();
        for (Item item : ForgeRegistries.ITEMS.getValues())
        {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
            if (item != Items.AIR && id != null && !isProtected(id))
            {
                result.add(item);
            }
        }
        return result;
    }

    private static boolean isProtected(ResourceLocation id)
    {
        return id.equals(ModItems.RANDOM_NAME.getId()) || id.equals(ModItems.RANDOM_TEXTURE.getId());
    }

    /** Sattolo's algorithm produces a random single cycle, so no entry maps to itself. */
    private static <T> List<T> derangedCopy(List<T> source)
    {
        List<T> result = new ArrayList<>(source);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = result.size() - 1; i > 0; i--)
        {
            int j = random.nextInt(i);
            Collections.swap(result, i, j);
        }
        return result;
    }

    private static Language unwrap(Language language)
    {
        return language instanceof ShuffledLanguage shuffled ? shuffled.delegate : language;
    }

    private static final class ShuffledLanguage extends Language
    {
        private final Language delegate;
        private final Map<String, String> data;

        private ShuffledLanguage(Language delegate, Map<String, String> overrides)
        {
            this.delegate = delegate;
            Map<String, String> combined = new HashMap<>(delegate.getLanguageData());
            combined.putAll(overrides);
            this.data = Map.copyOf(combined);
        }

        @Override
        public String getOrDefault(String key)
        {
            return data.getOrDefault(key, delegate.getOrDefault(key));
        }

        @Override
        public boolean has(String key)
        {
            return data.containsKey(key) || delegate.has(key);
        }

        @Override
        public boolean isDefaultRightToLeft()
        {
            return delegate.isDefaultRightToLeft();
        }

        @Override
        public FormattedCharSequence getVisualOrder(FormattedText text)
        {
            return delegate.getVisualOrder(text);
        }

        @Override
        public Map<String, String> getLanguageData()
        {
            return data;
        }
    }
}
