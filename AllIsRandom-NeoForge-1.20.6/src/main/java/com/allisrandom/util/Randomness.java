package com.allisrandom.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Helpers for picking truly random items / blocks / entities / effects from the game registries.
public final class Randomness
{
    // Blocks that are technical / useless to place, filtered out of random picks.
    private static final Set<Block> BLOCK_BLACKLIST = Set.of(
            Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR,
            Blocks.BARRIER, Blocks.LIGHT, Blocks.STRUCTURE_VOID,
            Blocks.STRUCTURE_BLOCK, Blocks.JIGSAW,
            Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK,
            Blocks.MOVING_PISTON, Blocks.FROSTED_ICE
    );

    private Randomness()
    {
    }

    /** Picks a random item from the item registry (never AIR / never an empty stack). */
    public static Item randomItem(RandomSource random)
    {
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM)
        {
            // Skip AIR and any item whose default stack is empty (e.g. placeholder
            // items added by other mods), so the giver never hands out "air".
            if (item != Items.AIR && !item.getDefaultInstance().isEmpty())
            {
                items.add(item);
            }
        }
        if (items.isEmpty())
        {
            return Items.STICK;
        }
        return items.get(random.nextInt(items.size()));
    }

    /** Picks a random non-air, non-technical block state from the block registry. */
    public static BlockState randomBlockState(RandomSource random)
    {
        List<Block> blocks = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK)
        {
            BlockState defaultState = block.defaultBlockState();
            if (!defaultState.isAir() && !BLOCK_BLACKLIST.contains(block))
            {
                blocks.add(block);
            }
        }
        if (blocks.isEmpty())
        {
            return Blocks.STONE.defaultBlockState();
        }
        return blocks.get(random.nextInt(blocks.size())).defaultBlockState();
    }

    /**
     * Picks a random living entity type.
     * Excludes the MISC category (boats, minecarts, arrows, xp orbs, ...) so only
     * actual creatures / monsters / water mobs can be summoned.
     */
    public static EntityType<?> randomEntityType(RandomSource random)
    {
        return randomDisguiseType(random, null);
    }

    /** Exclude the source species: a cow disguised as itself is not a disguise. */
    public static EntityType<?> randomDisguiseType(RandomSource random, EntityType<?> original)
    {
        List<EntityType<?>> types = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
        {
            if (type.getCategory() != MobCategory.MISC && type != EntityType.PLAYER && type != original)
            {
                types.add(type);
            }
        }
        if (types.isEmpty())
        {
            return original == EntityType.COW ? EntityType.PIG : EntityType.COW;
        }
        return types.get(random.nextInt(types.size()));
    }

    /**
     * Picks a random NON-living entity type (MobCategory.MISC): boats,
     * minecarts, TNT, projectiles, lightning, falling blocks, ...
     * Some living entities (armor stands, golems and villagers) are also MISC.
     * Excludes them, the player and the fishing hook (the hook's constructor expects
     * an owning player and would misbehave without one).
     */
    public static EntityType<?> randomMiscEntityType(RandomSource random)
    {
        List<EntityType<?>> types = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
        {
            if (type.getCategory() == MobCategory.MISC && type != EntityType.PLAYER
                    && type != EntityType.FISHING_BOBBER && !DefaultAttributes.hasSupplier(type))
            {
                types.add(type);
            }
        }
        if (types.isEmpty())
        {
            return EntityType.SNOWBALL;
        }
        return types.get(random.nextInt(types.size()));
    }

    // Duration of the Random Potion effect: 8 minutes in ticks (8 * 60 * 20).
    public static final int POTION_DURATION_TICKS = 9600;

    // Base potions that carry no real effect (1.20.5+ removed Potions.EMPTY;
    // these are identified by registry key path instead of object identity).
    private static final Set<String> BASE_POTION_KEYS = Set.of("water", "mundane", "thick", "awkward");

    /**
     * Picks a random vanilla potion (including long / strong variants) and returns
     * its first effect with a fixed duration of 8 minutes, keeping the potion's
     * amplifier. Instantaneous effects (instant health / damage) are excluded
     * because they cannot last 8 minutes.
     */
    public static MobEffectInstance randomPotionEffect(RandomSource random)
    {
        List<Potion> potions = new ArrayList<>();
        for (Potion potion : BuiltInRegistries.POTION)
        {
            ResourceLocation id = BuiltInRegistries.POTION.getKey(potion);
            if (id != null && !BASE_POTION_KEYS.contains(id.getPath())
                    && !potion.getEffects().isEmpty()
                    && !potion.getEffects().get(0).getEffect().value().isInstantenous())
            {
                potions.add(potion);
            }
        }
        if (potions.isEmpty())
        {
            return new MobEffectInstance(MobEffects.REGENERATION, POTION_DURATION_TICKS);
        }
        Potion potion = potions.get(random.nextInt(potions.size()));
        MobEffectInstance base = potion.getEffects().get(0);
        return new MobEffectInstance(base.getEffect(), POTION_DURATION_TICKS, base.getAmplifier());
    }
}
