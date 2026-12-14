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
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems
{
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AllIsRandom.MODID);

    // Right-click to obtain a completely random item.
    public static final DeferredItem<Item> RANDOM_GIVER = ITEMS.register("random_giver",
            () -> new RandomGiverItem(new Item.Properties().stacksTo(1)));

    // Right-click a block to transform it into a completely random block. Consumed on use.
    public static final DeferredItem<Item> RANDOM_WAND = ITEMS.register("random_wand",
            () -> new RandomBlockWandItem(new Item.Properties().stacksTo(1)));

    // Right-click (block or air) to summon a completely random creature.
    public static final DeferredItem<Item> RANDOM_SPAWN_EGG = ITEMS.register("random_spawn_egg",
            () -> new RandomSpawnEggItem(new Item.Properties()));

    // Drinkable potion giving one random potion effect for 8 minutes.
    public static final DeferredItem<Item> RANDOM_POTION = ITEMS.register("random_potion",
            () -> new RandomPotionItem(new Item.Properties().stacksTo(1)));

    // Sword dealing 0 ~ 2.1 billion random damage per attack (see ModEvents).
    public static final DeferredItem<Item> RANDOM_SWORD = ITEMS.register("random_sword",
            () -> new RandomSwordItem(Tiers.DIAMOND,
                    new Item.Properties().durability(Tiers.DIAMOND.getUses())));

    // Unbreakable pickaxe (no durability set = max damage 0) that drops a random
    // item when breaking blocks (see ModEvents).
    public static final DeferredItem<Item> RANDOM_PICKAXE = ITEMS.register("random_pickaxe",
            () -> new RandomPickaxeItem(Tiers.DIAMOND, new Item.Properties().stacksTo(1).component(DataComponents.UNBREAKABLE, new Unbreakable(true))));

    // While worn on the feet, blocks the player walks over turn into random blocks.
    public static final DeferredItem<Item> RANDOM_BOOTS = ITEMS.register("random_boots",
            () -> new RandomBootsItem(ArmorMaterials.DIAMOND, ArmorItem.Type.BOOTS,
                    new Item.Properties().stacksTo(1)));

    // While worn on the chest, incoming damage is randomly reduced by 0% ~ 100%
    // (see ModEvents.onLivingDamage).
    public static final DeferredItem<Item> RANDOM_CHESTPLATE = ITEMS.register("random_chestplate",
            () -> new RandomChestplateItem(ArmorMaterials.DIAMOND, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().stacksTo(1)));

    // While worn on the legs, every jump reaches a random height of 0 ~ 32
    // blocks and fall damage is negated (see ModEvents).
    public static final DeferredItem<Item> RANDOM_LEGGINGS = ITEMS.register("random_leggings",
            () -> new RandomLeggingsItem(ArmorMaterials.DIAMOND, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().stacksTo(1)));

    // While worn, every creature the wearer sees is rendered as a random other
    // creature (client-side visual disguise only, see ClientEvents).
    public static final DeferredItem<Item> RANDOM_HELMET = ITEMS.register("random_helmet",
            () -> new RandomHelmetItem(ArmorMaterials.DIAMOND, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1)));

    // Paired items: releasing the Random Bow consumes one Random Arrow and the
    // shot becomes any non-living entity in the game (see ModEvents.onArrowLoose).
    public static final DeferredItem<Item> RANDOM_BOW = ITEMS.register("random_bow",
            () -> new RandomBowItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> RANDOM_ARROW = ITEMS.register("random_arrow",
            () -> new RandomArrowItem(new Item.Properties()));

    // Dirt-soft block whose mined drops roll the whole mod item pool
    // (including itself), 1 ~ 32 per break (see RandomBlock).
    public static final DeferredItem<Item> RANDOM_BLOCK = ITEMS.register("random_block",
            () -> new RandomBlockItem(ModBlocks.RANDOM_BLOCK.get(), new Item.Properties()));

    // Right-click to receive one random creative-only item.
    public static final DeferredItem<Item> RANDOM_BOX = ITEMS.register("random_box",
            () -> new RandomBoxItem(new Item.Properties().stacksTo(16)));

    // Right-click to randomly switch the game music (client-side toy).
    public static final DeferredItem<Item> RANDOM_MUSIC = ITEMS.register("random_music",
            () -> new RandomMusicItem(new Item.Properties()));

    // Right-click fires a firework rocket with fully random properties.
    public static final DeferredItem<Item> RANDOM_FIREWORK = ITEMS.register("random_firework",
            () -> new RandomFireworkItem(new Item.Properties()));

    // Right-click freezes the whole singleplayer world (see TimeStopScreen).
    public static final DeferredItem<Item> RANDOM_WATCH = ITEMS.register("random_watch",
            () -> new RandomWatchItem(new Item.Properties()));

    // 随机·果: +325 hunger / +325 saturation (uncapped) and a 1%~200% reroll
    // of the eater's health-modifier attribute (see RandomFruitItem).
    public static final DeferredItem<Item> RANDOM_FRUIT = ITEMS.register("random_fruit",
            () -> new RandomFruitItem(new Item.Properties()
                    .stacksTo(16)
                    .food(new FoodProperties.Builder()
                            .nutrition(325)
                            // FoodData math: saturation = nutrition * mod * 2 = 325
                            .saturationModifier(0.5F)
                            .alwaysEdible()
                            .build())));
}
