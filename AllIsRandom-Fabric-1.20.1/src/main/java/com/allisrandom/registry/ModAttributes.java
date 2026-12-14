package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

// Custom attributes.
//
// HEALTH_MODIFIER ("生命修正"): the final correction factor of max health.
// Every living entity receives it (see LivingEntityAttributesMixin) with the
// 100% default. The Random Fruit rerolls it to 1% ~ 200% and mirrors the value
// onto a MULTIPLY_TOTAL modifier of MAX_HEALTH - the computation step that
// vanilla attribute math runs last, i.e. a true "final correction".
//
// Fabric has no attribute-modification event: the attachment to every living
// entity happens in LivingEntityAttributesMixin instead.
public class ModAttributes
{
    // Range 1% ~ 200%: the value never leaves the bounds the fruit can roll.
    // Syncable so other mods / client overlays can read it.
    // Vanilla builds default entity attributes before Fabric's main entrypoint.
    // Create the identity now so the mixin can attach it during that bootstrap;
    // register the same instance when the mod registry window opens.
    public static final Attribute HEALTH_MODIFIER = new RangedAttribute(
            "attribute.all_is_random.health_modifier", 1.0D, 0.01D, 2.0D).setSyncable(true);

    public static void register()
    {
        Registry.register(BuiltInRegistries.ATTRIBUTE,
                new ResourceLocation(AllIsRandom.MODID, "health_modifier"),
                HEALTH_MODIFIER);
    }
}
