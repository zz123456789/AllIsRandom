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

import net.minecraft.world.item.Item;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems
{
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AllIsRandom.MODID);

    private static final ResourceKey<EquipmentAsset> RANDOM_ARMOR = ResourceKey.create(
            EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(AllIsRandom.MODID, "random_armor"));

    private static Item.Properties armor(Item.Properties props, ArmorType type)
    {
        return props.humanoidArmor(ArmorMaterials.DIAMOND, type)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(type.getSlot())
                        .setEquipSound(ArmorMaterials.DIAMOND.equipSound()).setAsset(RANDOM_ARMOR).build());
    }

    // 26.1: every registration uses the registerItem(String, Function<Properties, Item>)
    // overload - the framework injects the registration id into the Properties it
    // passes in. A plain Supplier leaves "Item id not set" and crashes RegisterEvent.

    // Right-click to obtain a completely random item.
    public static final DeferredItem<Item> RANDOM_GIVER = ITEMS.registerItem("random_giver",
            props -> new RandomGiverItem(props.stacksTo(1)));

    // Right-click a block to transform it into a completely random block. Consumed on use.
    public static final DeferredItem<Item> RANDOM_WAND = ITEMS.registerItem("random_wand",
            props -> new RandomBlockWandItem(props.stacksTo(1)));

    // Right-click (block or air) to summon a completely random creature.
    public static final DeferredItem<Item> RANDOM_SPAWN_EGG = ITEMS.registerItem("random_spawn_egg",
            RandomSpawnEggItem::new);

    // Drinkable potion giving one random potion effect for 8 minutes.
    public static final DeferredItem<Item> RANDOM_POTION = ITEMS.registerItem("random_potion",
            props -> new RandomPotionItem(props.stacksTo(1)));

    // Sword dealing 0 ~ 2.1 billion random damage per attack (see ModEvents).
    public static final DeferredItem<Item> RANDOM_SWORD = ITEMS.registerItem("random_sword",
            props -> new RandomSwordItem(props.sword(ToolMaterial.DIAMOND, 3.0F, -2.4F)));

    // Pickaxe that drops one random item per broken block (see RandomPickaxeItem).
    public static final DeferredItem<Item> RANDOM_PICKAXE = ITEMS.registerItem("random_pickaxe",
            props -> new RandomPickaxeItem(props.pickaxe(ToolMaterial.DIAMOND, 1.0F, -2.8F).component(DataComponents.UNBREAKABLE, Unit.INSTANCE)));

    // While worn on the feet, blocks the player walks over turn into random blocks.
    public static final DeferredItem<Item> RANDOM_BOOTS = ITEMS.registerItem("random_boots",
            props -> new RandomBootsItem(armor(props, ArmorType.BOOTS)));

    // While worn on the chest, incoming damage is randomly reduced by 0% ~ 100%
    // (see ModEvents.onLivingDamage).
    public static final DeferredItem<Item> RANDOM_CHESTPLATE = ITEMS.registerItem("random_chestplate",
            props -> new RandomChestplateItem(armor(props, ArmorType.CHESTPLATE)));

    // While worn on the legs, every jump reaches a random height of 0 ~ 32
    // blocks and fall damage is negated (see ModEvents).
    public static final DeferredItem<Item> RANDOM_LEGGINGS = ITEMS.registerItem("random_leggings",
            props -> new RandomLeggingsItem(armor(props, ArmorType.LEGGINGS)));

    // While worn, every creature the wearer sees is rendered as a random other
    // creature (client-side visual disguise only, see ClientEvents).
    public static final DeferredItem<Item> RANDOM_HELMET = ITEMS.registerItem("random_helmet",
            props -> new RandomHelmetItem(armor(props, ArmorType.HELMET)));

    // Paired items: releasing the Random Bow consumes one Random Arrow and the
    // shot becomes any non-living entity in the game (see RandomBowItem).
    public static final DeferredItem<Item> RANDOM_BOW = ITEMS.registerItem("random_bow",
            props -> new RandomBowItem(props.stacksTo(1)));

    public static final DeferredItem<Item> RANDOM_ARROW = ITEMS.registerItem("random_arrow",
            RandomArrowItem::new);

    // Dirt-soft block whose mined drops roll the whole mod item pool
    // (including itself), 1 ~ 32 per break (see RandomBlock).
    public static final DeferredItem<Item> RANDOM_BLOCK = ITEMS.registerItem("random_block",
            props -> new RandomBlockItem(ModBlocks.RANDOM_BLOCK.get(), props));

    // Right-click to receive one random creative-only item.
    public static final DeferredItem<Item> RANDOM_BOX = ITEMS.registerItem("random_box",
            props -> new RandomBoxItem(props.stacksTo(16)));

    // Right-click to randomly switch the game music (client-side toy).
    public static final DeferredItem<Item> RANDOM_MUSIC = ITEMS.registerItem("random_music",
            RandomMusicItem::new);

    // Right-click fires a firework rocket with fully random properties.
    public static final DeferredItem<Item> RANDOM_FIREWORK = ITEMS.registerItem("random_firework",
            RandomFireworkItem::new);

    // Right-click freezes the whole singleplayer world (see TimeStopScreen).
    public static final DeferredItem<Item> RANDOM_WATCH = ITEMS.registerItem("random_watch",
            RandomWatchItem::new);

    // 随机·果: +325 hunger / +325 saturation (uncapped) and a 1%~200% reroll
    // of the eater's health-modifier attribute (see RandomFruitItem).
    public static final DeferredItem<Item> RANDOM_FRUIT = ITEMS.registerItem("random_fruit",
            props -> new RandomFruitItem(props
                    .stacksTo(16)
                    .food(new FoodProperties.Builder()
                            .nutrition(325)
                            // FoodData math: saturation = nutrition * mod * 2 = 325
                            .saturationModifier(0.5F)
                            .alwaysEdible()
                            .build())));
}
