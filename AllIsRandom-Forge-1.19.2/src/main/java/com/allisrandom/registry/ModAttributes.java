package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

// Custom attributes.
//
// HEALTH_MODIFIER ("生命修正"): the final correction factor of max health.
// Every living entity receives it (see ModAttributeEvents) with the 100%
// default. The Random Fruit rerolls it to 1% ~ 200% and mirrors the value
// onto a MULTIPLY_TOTAL modifier of MAX_HEALTH - the computation step that
// vanilla attribute math runs last, i.e. a true "final correction".
public class ModAttributes
{
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, AllIsRandom.MODID);

    // Range 1% ~ 200%: the value never leaves the bounds the fruit can roll.
    // Syncable so other mods / client overlays can read it.
    public static final RegistryObject<Attribute> HEALTH_MODIFIER = ATTRIBUTES.register("health_modifier",
            () -> new RangedAttribute("attribute.all_is_random.health_modifier",
                    1.0D, 0.01D, 2.0D).setSyncable(true));

    public static final RegistryObject<Attribute> MINING_SPEED = ATTRIBUTES.register("mining_speed",
            () -> new RangedAttribute("attribute.all_is_random.mining_speed",
                    1.0D, 0.10D, 100.0D).setSyncable(true));

    public static final RegistryObject<Attribute> INTELLIGENCE = ATTRIBUTES.register("intelligence",
            () -> new RangedAttribute("attribute.all_is_random.intelligence",
                    0.0D, 0.0D, 200.0D).setSyncable(true));

    public static final RegistryObject<Attribute> QUALITY = ATTRIBUTES.register("quality",
            () -> new RangedAttribute("attribute.all_is_random.quality",
                    0.0D, 0.0D, 100.0D).setSyncable(true));

    public static final RegistryObject<Attribute> RANDOM_SPEED = ATTRIBUTES.register("random_speed",
            () -> new RangedAttribute("attribute.all_is_random.random_speed",
                    0.0D, -20.0D, 20.0D).setSyncable(true));
}
