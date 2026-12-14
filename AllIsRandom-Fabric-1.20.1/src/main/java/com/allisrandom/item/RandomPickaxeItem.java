package com.allisrandom.item;

import com.allisrandom.util.RandomText;
import com.allisrandom.util.Randomness;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import java.util.List;

// Unbreakable pickaxe (no durability = max damage 0, so it never loses durability)
// that drops a random item when breaking blocks.
//
// Forge's BlockEvent.BreakEvent is replaced by the vanilla mineBlock hook,
// which fires for this item's stack right after a block it mined is destroyed.
public class RandomPickaxeItem extends PickaxeItem
{
    public RandomPickaxeItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties)
    {
        super(unbreakableTier(tier), attackDamageModifier, attackSpeedModifier, properties);
    }

    private static Tier unbreakableTier(Tier base)
    {
        // TieredItem fills in durability from the tier even when the item
        // properties did not specify it. Keep diamond mining statistics but
        // give this tool zero durability so old and new stacks cannot break.
        return new Tier()
        {
            public int getUses() { return 0; }
            public float getSpeed() { return base.getSpeed(); }
            public float getAttackDamageBonus() { return base.getAttackDamageBonus(); }
            public int getLevel() { return base.getLevel(); }
            public int getEnchantmentValue() { return base.getEnchantmentValue(); }
            public Ingredient getRepairIngredient() { return base.getRepairIngredient(); }
        };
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

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity)
    {
        boolean result = super.mineBlock(stack, level, state, pos, entity);
        if (level.isClientSide || !(entity instanceof Player player)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS))
        {
            return result;
        }

        // Drop one completely random item at the broken block (in addition to normal drops).
        ItemStack drop = new ItemStack(Randomness.randomItem(player.getRandom()));
        if (drop.isEmpty())
        {
            return result;
        }
        ItemEntity dropEntity = new ItemEntity(level,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                drop);
        dropEntity.setDefaultPickUpDelay();
        level.addFreshEntity(dropEntity);
        return result;
    }
}
