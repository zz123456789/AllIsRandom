package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import com.allisrandom.item.RandomArrowItem;
import com.allisrandom.item.RandomBlockItem;
import com.allisrandom.item.RandomBlockWandItem;
import com.allisrandom.item.RandomBootsItem;
import com.allisrandom.item.RandomBowItem;
import com.allisrandom.item.RandomBoxItem;
import com.allisrandom.item.RandomFireworkItem;
import com.allisrandom.item.RandomFruitItem;
import com.allisrandom.item.RandomMusicItem;
import com.allisrandom.item.RandomNameItem;
import com.allisrandom.item.RandomTextureItem;
import com.allisrandom.item.RandomWatchItem;
import com.allisrandom.item.RandomChestplateItem;
import com.allisrandom.item.RandomCurioItem;
import com.allisrandom.item.RandomGiverItem;
import com.allisrandom.item.RandomHelmetItem;
import com.allisrandom.item.RandomLeggingsItem;
import com.allisrandom.item.RandomPickaxeItem;
import com.allisrandom.item.RandomPotionItem;
import com.allisrandom.item.RandomSpawnEggItem;
import com.allisrandom.item.RandomSwordItem;
import com.allisrandom.item.RandomVillagerItem;
import com.allisrandom.item.RandomWormholeItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.food.FoodProperties;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems
{
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AllIsRandom.MODID);

    private static Item.Properties properties()
    {
        return new Item.Properties().tab(ModCreativeTabs.ALL_IS_RANDOM_TAB);
    }

    // Right-click to obtain a completely random item.
    public static final RegistryObject<Item> RANDOM_GIVER = ITEMS.register("random_giver",
            () -> new RandomGiverItem(properties().stacksTo(1)));

    // Right-click a block to transform it into a completely random block. Consumed on use.
    public static final RegistryObject<Item> RANDOM_WAND = ITEMS.register("random_wand",
            () -> new RandomBlockWandItem(properties().stacksTo(1)));

    // Right-click (block or air) to summon a completely random creature.
    public static final RegistryObject<Item> RANDOM_SPAWN_EGG = ITEMS.register("random_spawn_egg",
            () -> new RandomSpawnEggItem(properties()));

    // Right-click a block to summon a rainbow villager whose trades are all random.
    public static final RegistryObject<Item> RANDOM_VILLAGER = ITEMS.register("random_villager",
            () -> new RandomVillagerItem(properties()));

    // Drinkable potion giving one random potion effect for 8 minutes.
    public static final RegistryObject<Item> RANDOM_POTION = ITEMS.register("random_potion",
            () -> new RandomPotionItem(properties().stacksTo(1)));

    // Sword dealing 0 ~ 2.1 billion random damage per attack (see ModEvents).
    public static final RegistryObject<Item> RANDOM_SWORD = ITEMS.register("random_sword",
            () -> new RandomSwordItem(Tiers.DIAMOND, 3, -2.4F,
                    properties().durability(Tiers.DIAMOND.getUses())));

    // Unbreakable pickaxe (no durability set = max damage 0) that drops a random
    // item when breaking blocks (see ModEvents).
    public static final RegistryObject<Item> RANDOM_PICKAXE = ITEMS.register("random_pickaxe",
            () -> new RandomPickaxeItem(Tiers.DIAMOND, 1, -2.8F, properties().stacksTo(1)));

    // While worn on the feet, blocks the player walks over turn into random blocks.
    public static final RegistryObject<Item> RANDOM_BOOTS = ITEMS.register("random_boots",
            () -> new RandomBootsItem(ArmorMaterials.DIAMOND, EquipmentSlot.FEET,
                    properties().stacksTo(1)));

    // While worn on the chest, incoming damage is randomly reduced by 0% ~ 100%
    // (see ModEvents.onLivingDamage).
    public static final RegistryObject<Item> RANDOM_CHESTPLATE = ITEMS.register("random_chestplate",
            () -> new RandomChestplateItem(ArmorMaterials.DIAMOND, EquipmentSlot.CHEST,
                    properties().stacksTo(1)));

    // While worn on the legs, every jump reaches a random height of 0 ~ 32
    // blocks and fall damage is negated (see ModEvents).
    public static final RegistryObject<Item> RANDOM_LEGGINGS = ITEMS.register("random_leggings",
            () -> new RandomLeggingsItem(ArmorMaterials.DIAMOND, EquipmentSlot.LEGS,
                    properties().stacksTo(1)));

    // While worn, every creature the wearer sees is rendered as a random other
    // creature (client-side visual disguise only, see ClientEvents).
    public static final RegistryObject<Item> RANDOM_HELMET = ITEMS.register("random_helmet",
            () -> new RandomHelmetItem(ArmorMaterials.DIAMOND, EquipmentSlot.HEAD,
                    properties().stacksTo(1)));

    // Paired items: releasing the Random Bow consumes one Random Arrow and the
    // shot becomes any non-living entity in the game (see ModEvents.onArrowLoose).
    public static final RegistryObject<Item> RANDOM_BOW = ITEMS.register("random_bow",
            () -> new RandomBowItem(properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_ARROW = ITEMS.register("random_arrow",
            () -> new RandomArrowItem(properties()));

    // Dirt-soft block whose mined drops roll the whole mod item pool
    // (including itself), 1 ~ 32 per break (see RandomBlock).
    public static final RegistryObject<Item> RANDOM_BLOCK = ITEMS.register("random_block",
            () -> new RandomBlockItem(ModBlocks.RANDOM_BLOCK.get(), properties()));

    // Right-click to receive one random creative-only item.
    public static final RegistryObject<Item> RANDOM_BOX = ITEMS.register("random_box",
            () -> new RandomBoxItem(properties().stacksTo(16)));

    // Right-click to randomly switch the game music (client-side toy).
    public static final RegistryObject<Item> RANDOM_MUSIC = ITEMS.register("random_music",
            () -> new RandomMusicItem(properties()));

    // Right-click fires a firework rocket with fully random properties.
    public static final RegistryObject<Item> RANDOM_FIREWORK = ITEMS.register("random_firework",
            () -> new RandomFireworkItem(properties()));

    // Right-click pauses a private world locally or starts a shared server session.
    public static final RegistryObject<Item> RANDOM_WATCH = ITEMS.register("random_watch",
            () -> new RandomWatchItem(properties()));

    // Right-click toggles a client-side shuffle of every item display name.
    public static final RegistryObject<Item> RANDOM_NAME = ITEMS.register("random_name",
            () -> new RandomNameItem(properties().stacksTo(1)));

    // Right-click toggles a client-side shuffle of every baked item model.
    public static final RegistryObject<Item> RANDOM_TEXTURE = ITEMS.register("random_texture",
            () -> new RandomTextureItem(properties().stacksTo(1)));

    // Right-click to teleport 1 ~ 21,000,000 blocks in a random direction.
    public static final RegistryObject<Item> RANDOM_WORMHOLE = ITEMS.register("random_wormhole",
            () -> new RandomWormholeItem(properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_BACK_ACCESSORY = ITEMS.register("random_back_accessory",
            () -> new RandomCurioItem(RandomCurioItem.Kind.BACK, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_HAND_ACCESSORY = ITEMS.register("random_hand_accessory",
            () -> new RandomCurioItem(RandomCurioItem.Kind.HAND, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_HEAD_ACCESSORY = ITEMS.register("random_head_accessory",
            () -> new RandomCurioItem(RandomCurioItem.Kind.HEAD, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_NECKLACE = ITEMS.register("random_necklace",
            () -> new RandomCurioItem(RandomCurioItem.Kind.NECKLACE, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_RING = ITEMS.register("random_ring",
            () -> new RandomCurioItem(RandomCurioItem.Kind.RING, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_BELT = ITEMS.register("random_belt",
            () -> new RandomCurioItem(RandomCurioItem.Kind.BELT, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_CHARM = ITEMS.register("random_charm",
            () -> new RandomCurioItem(RandomCurioItem.Kind.CHARM, properties().stacksTo(1)));

    public static final RegistryObject<Item> RANDOM_FOOT_ACCESSORY = ITEMS.register("random_foot_accessory",
            () -> new RandomCurioItem(RandomCurioItem.Kind.FEET, properties().stacksTo(1)));

    // 随机·果: +325 hunger / +325 saturation (uncapped) and a 1%~200% reroll
    // of the eater's health-modifier attribute (see RandomFruitItem).
    public static final RegistryObject<Item> RANDOM_FRUIT = ITEMS.register("random_fruit",
            () -> new RandomFruitItem(properties()
                    .stacksTo(16)
                    .food(new FoodProperties.Builder()
                            .nutrition(325)
                            // FoodData math: saturation = nutrition * mod * 2 = 325
                            .saturationMod(0.5F)
                            .alwaysEat()
                            .build())));
}
