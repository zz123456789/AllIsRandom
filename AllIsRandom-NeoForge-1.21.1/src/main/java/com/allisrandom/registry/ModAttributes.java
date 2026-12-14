package com.allisrandom.registry;

import com.allisrandom.AllIsRandom;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// Custom attributes.
//
// HEALTH_MODIFIER ("生命修正"): the final correction factor of max health.
// Every living entity receives it (see ModAttributeEvents) with the 100%
// default. The Random Fruit rerolls it to 1% ~ 200% and mirrors the value
// onto a MULTIPLY_TOTAL modifier of MAX_HEALTH - the computation step that
// vanilla attribute math runs last, i.e. a true "final correction".
//
// Since 1.20.5 attributes live in a vanilla registry, so this
// DeferredRegister targets Registries.ATTRIBUTE instead of the old
// ForgeRegistries.ATTRIBUTES. DeferredHolder implements Holder<Attribute>,
// so it plugs straight into the Holder-based attribute APIs.
public class ModAttributes
{
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, AllIsRandom.MODID);

    // Range 1% ~ 200%: the value never leaves the bounds the fruit can roll.
    // Syncable so other mods / client overlays can read it.
    public static final DeferredHolder<Attribute, Attribute> HEALTH_MODIFIER = ATTRIBUTES.register("health_modifier",
            () -> new RangedAttribute("attribute.all_is_random.health_modifier",
                    1.0D, 0.01D, 2.0D).setSyncable(true));
}
