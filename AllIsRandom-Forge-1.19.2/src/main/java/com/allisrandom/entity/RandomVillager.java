package com.allisrandom.entity;

import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/** A normal villager whose offers are rolled from the complete item registry. */
public class RandomVillager extends Villager
{
    private static final int OFFER_COUNT = 8;

    public RandomVillager(EntityType<? extends Villager> type, Level level)
    {
        super(type, level);
    }

    @Override
    protected Component getTypeName()
    {
        // Vanilla appends a profession suffix; this entity has one localized name.
        return getType().getDescription();
    }

    /** Rolls a self-contained set of trades once, when this villager is summoned. */
    public void rollTrades()
    {
        MerchantOffers offers = this.getOffers();
        offers.clear();

        for (int i = 0; i < OFFER_COUNT; i++)
        {
            ItemStack cost = randomStack(this.getRandom());
            ItemStack result = randomStack(this.getRandom());
            offers.add(new MerchantOffer(cost, result, 12, 1, 0.05F));
        }
    }

    /**
     * A nitwit is a normal vanilla villager that never claims a job-site block.
     * Keeping this profession also prevents Villager's vanilla AI from closing
     * a merchant screen solely because the villager is unemployed.
     */
    public void lockProfession()
    {
        if (this.getVillagerData().getProfession() != VillagerProfession.NITWIT)
        {
            this.setVillagerData(this.getVillagerData().setProfession(VillagerProfession.NITWIT));
            if (this.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel)
            {
                this.refreshBrain(serverLevel);
            }
        }
    }

    @Override
    protected void customServerAiStep()
    {
        // Also repairs already-summoned villagers from earlier builds.
        this.lockProfession();
        super.customServerAiStep();
    }

    private static ItemStack randomStack(RandomSource random)
    {
        List<Item> items = new ArrayList<>();
        for (Item item : ForgeRegistries.ITEMS.getValues())
        {
            if (item != Items.AIR)
            {
                items.add(item);
            }
        }

        Item item = items.get(random.nextInt(items.size()));
        int count = 1 + random.nextInt(Math.max(1, Math.min(64, item.getMaxStackSize())));
        return new ItemStack(item, count);
    }
}
