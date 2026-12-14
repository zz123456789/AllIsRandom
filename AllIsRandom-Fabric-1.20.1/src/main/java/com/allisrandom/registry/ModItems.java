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
import com.allisrandom.item.RandomWatchItem;
import com.allisrandom.item.RandomChestplateItem;
import com.allisrandom.item.RandomGiverItem;
import com.allisrandom.item.RandomHelmetItem;
import com.allisrandom.item.RandomLeggingsItem;
import com.allisrandom.item.RandomPickaxeItem;
import com.allisrandom.item.RandomPotionItem;
import com.allisrandom.item.RandomSpawnEggItem;
import com.allisrandom.item.RandomSwordItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tiers;

import java.util.ArrayList;
import java.util.List;

public class ModItems
{
    // Live pool of every item this mod registers (see RandomBlock).
    public static final List<Item> ALL = new ArrayList<>();

    // Right-click to obtain a completely random item.
    public static Item RANDOM_GIVER;
    // Right-click a block to transform it into a completely random block. Consumed on use.
    public static Item RANDOM_WAND;
    // Right-click (block or air) to summon a completely random creature.
    public static Item RANDOM_SPAWN_EGG;
    // Drinkable potion giving one random potion effect for 8 minutes.
    public static Item RANDOM_POTION;
    // Sword dealing 0 ~ 2.1 billion random damage per attack (see ModEvents).
    public static Item RANDOM_SWORD;
    // Unbreakable pickaxe (no durability set = max damage 0) that drops a random
    // item when breaking blocks (see RandomPickaxeItem.mineBlock).
    public static Item RANDOM_PICKAXE;
    // While worn on the feet, blocks the player walks over turn into random blocks.
    public static Item RANDOM_BOOTS;
    // While worn on the chest, incoming damage is randomly reduced by 0% ~ 100%
    // (see LivingEntityDamageMixin / ModEvents).
    public static Item RANDOM_CHESTPLATE;
    // While worn on the legs, every jump reaches a random height of 0 ~ 32
    // blocks and fall damage is negated (see ModEvents).
    public static Item RANDOM_LEGGINGS;
    // While worn, every creature the wearer sees is rendered as a random other
    // creature (client-side visual disguise only, see HelmetDisguise).
    public static Item RANDOM_HELMET;
    // Paired items: releasing the Random Bow consumes one Random Arrow and the
    // shot becomes any non-living entity in the game (see RandomBowItem).
    public static Item RANDOM_BOW;
    public static Item RANDOM_ARROW;
    // Dirt-soft block whose mined drops roll the whole mod item pool
    // (including itself), 1 ~ 32 per break (see RandomBlock).
    public static Item RANDOM_BLOCK;
    // Right-click to receive one random creative-only item.
    public static Item RANDOM_BOX;
    // Right-click to randomly switch the game music (client-side toy).
    public static Item RANDOM_MUSIC;
    // Right-click fires a firework rocket with fully random properties.
    public static Item RANDOM_FIREWORK;
    // Right-click freezes the whole singleplayer world (see TimeStopScreen).
    public static Item RANDOM_WATCH;
    // 随机·果: +325 hunger / +325 saturation (uncapped) and a 1%~200% reroll
    // of the eater's health-modifier attribute (see RandomFruitItem).
    public static Item RANDOM_FRUIT;

    public static void register()
    {
        RANDOM_GIVER = item("random_giver", new RandomGiverItem(new Item.Properties().stacksTo(1)));
        RANDOM_WAND = item("random_wand", new RandomBlockWandItem(new Item.Properties().stacksTo(1)));
        RANDOM_SPAWN_EGG = item("random_spawn_egg", new RandomSpawnEggItem(new Item.Properties()));
        RANDOM_POTION = item("random_potion", new RandomPotionItem(new Item.Properties().stacksTo(1)));
        RANDOM_SWORD = item("random_sword", new RandomSwordItem(Tiers.DIAMOND, 3, -2.4F,
                new Item.Properties().durability(Tiers.DIAMOND.getUses())));
        RANDOM_PICKAXE = item("random_pickaxe", new RandomPickaxeItem(Tiers.DIAMOND, 1, -2.8F,
                new Item.Properties().stacksTo(1)));
        RANDOM_BOOTS = item("random_boots", new RandomBootsItem(ArmorMaterials.DIAMOND, ArmorItem.Type.BOOTS,
                new Item.Properties().stacksTo(1)));
        RANDOM_CHESTPLATE = item("random_chestplate", new RandomChestplateItem(ArmorMaterials.DIAMOND, ArmorItem.Type.CHESTPLATE,
                new Item.Properties().stacksTo(1)));
        RANDOM_LEGGINGS = item("random_leggings", new RandomLeggingsItem(ArmorMaterials.DIAMOND, ArmorItem.Type.LEGGINGS,
                new Item.Properties().stacksTo(1)));
        RANDOM_HELMET = item("random_helmet", new RandomHelmetItem(ArmorMaterials.DIAMOND, ArmorItem.Type.HELMET,
                new Item.Properties().stacksTo(1)));
        RANDOM_BOW = item("random_bow", new RandomBowItem(new Item.Properties().stacksTo(1)));
        RANDOM_ARROW = item("random_arrow", new RandomArrowItem(new Item.Properties()));
        RANDOM_BLOCK = item("random_block", new RandomBlockItem(ModBlocks.RANDOM_BLOCK, new Item.Properties()));
        RANDOM_BOX = item("random_box", new RandomBoxItem(new Item.Properties().stacksTo(16)));
        RANDOM_MUSIC = item("random_music", new RandomMusicItem(new Item.Properties()));
        RANDOM_FIREWORK = item("random_firework", new RandomFireworkItem(new Item.Properties()));
        RANDOM_WATCH = item("random_watch", new RandomWatchItem(new Item.Properties()));
        RANDOM_FRUIT = item("random_fruit", new RandomFruitItem(new Item.Properties()
                .stacksTo(16)
                .food(new FoodProperties.Builder()
                        .nutrition(325)
                        // FoodData math: saturation = nutrition * mod * 2 = 325
                        .saturationMod(0.5F)
                        .alwaysEat()
                        .build())));
    }

    private static Item item(String name, Item item)
    {
        ALL.add(item);
        return Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(AllIsRandom.MODID, name), item);
    }
}
