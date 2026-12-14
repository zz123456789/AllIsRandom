package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

// Random Leggings: while worn on the legs, every jump reaches a random height
// of 0 ~ 32 blocks and fall damage is negated (see ModEvents.onLivingJump /
// ModEvents.onLivingDamage). No durability set, so like the other All Is
// Random items it never breaks.
public class RandomLeggingsItem extends RandomArmorItem
{
    public RandomLeggingsItem(ArmorMaterial material, EquipmentSlot slot, Properties properties)
    {
        super(material, slot, properties);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return RandomText.itemName(this, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)
    {
        RandomText.appendLore(this, stack, tooltip);
    }
}
