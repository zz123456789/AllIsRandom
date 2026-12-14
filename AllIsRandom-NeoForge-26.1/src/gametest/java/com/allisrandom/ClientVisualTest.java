package com.allisrandom;

import com.allisrandom.client.MusicSwitcher;
import com.allisrandom.watch.WatchSessions;
import com.allisrandom.registry.ModCreativeTabs;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.entity.LivingEntity;
import com.allisrandom.client.TimeStopScreen;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;


/** Opt-in in-game checks. Run with -PregressionTests and AIR_VISUAL_TEST set to an output directory. */
@EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
public final class ClientVisualTest
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String OUTPUT = System.getenv("AIR_VISUAL_TEST");
    private static final long DEADLINE = System.currentTimeMillis() + 180_000L;
    private static int stage;
    private static CompletableFuture<Boolean> result;
    private static long next;
    private static boolean disguised;
    private static volatile java.util.UUID cow;

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onRender(RenderLivingEvent.Pre<?, ?, ?> event)
    {
        if (OUTPUT != null && event.getRenderState().entityType == EntityType.COW && event.isCanceled()) disguised = true;
    }

    private static void check(boolean ok, String message)
    {
        if (!ok) throw new AssertionError(message);
        LOGGER.info("AIR_VISUAL_PASS {}", message);
    }

    private static void capture(Minecraft mc, String file) throws Exception
    {
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), screenshot -> {
            try (screenshot)
            {
                screenshot.writeToFile(Path.of(OUTPUT, file));
            }
            catch (Exception e)
            {
                LOGGER.error("AIR_VISUAL_CAPTURE_FAILED {}", file, e);
            }
        });
    }

    private static void arrange(Minecraft mc)
    {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var level = server.overworld();
            var user = server.getPlayerList().getPlayer(id);
            level.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
            for (int x = -8; x <= 8; x++) for (int z = -7; z <= 10; z++)
            {
                level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.GRASS_BLOCK.defaultBlockState());
            }
            user.teleportTo(level, 0.5, -59, -4, java.util.Set.of(), 0, 6, true);
            var subject = EntityType.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            subject.absSnapTo(0.5, -59, 2.5, 180, 0);
            subject.setYHeadRot(180);
            subject.setYBodyRot(180);
            subject.setNoAi(true);
            level.addFreshEntity(subject);
            cow = subject.getUUID();
            var stand = new ArmorStand(level, 2.5, -59, 2.5);
            stand.setYRot(180);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.RANDOM_HELMET.get()));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE.get()));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RANDOM_LEGGINGS.get()));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RANDOM_BOOTS.get()));
            level.addFreshEntity(stand);
            level.setBlockAndUpdate(new BlockPos(-2, -59, 2), ModBlocks.RANDOM_BLOCK.get().defaultBlockState());
        });
    }

    private static void inspectModels(Minecraft mc)
    {
        for (var entry : ModItems.ITEMS.getEntries())
        {
            var item = new ItemStack(entry.get());
            var model = new ItemStackRenderState();
            mc.getItemModelResolver().updateForLiving(model, item, ItemDisplayContext.GUI, mc.player);
            check(!model.isEmpty()
                    && model.pickParticleMaterial(mc.player.getRandom()).sprite().contents().name().getNamespace().equals(AllIsRandom.MODID),
                    "Baked model and sprite " + entry.getId());
        }
        var bow = new ItemStack(ModItems.RANDOM_BOW.get());
        int index = 0;
        for (int ticks : new int[] { 1, 14, 20 })
        {
            var drawing = new ArmorStand(mc.level, 0, 0, 0)
            {
                @Override public boolean isUsingItem() { return true; }
                @Override public ItemStack getUseItem() { return bow; }
                @Override public int getUseItemRemainingTicks() { return 72000 - ticks; }
            };
            var model = new ItemStackRenderState();
            mc.getItemModelResolver().updateForLiving(model, bow, ItemDisplayContext.GUI, drawing);
            check(model.pickParticleMaterial(mc.player.getRandom()).sprite().contents().name().getPath().equals("item/random_bow_pulling_" + index),
                    "Bow draw frame " + index++);
        }
    }

    private static void equip(Minecraft mc, boolean wear)
    {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> server.getPlayerList().getPlayer(id).setItemSlot(EquipmentSlot.HEAD,
                wear ? new ItemStack(ModItems.RANDOM_HELMET.get()) : ItemStack.EMPTY));
    }

    @SubscribeEvent
    public static void tick(RenderFrameEvent.Post event)
    {
        if (OUTPUT == null || stage < 0 || System.currentTimeMillis() < next) return;
        var mc = Minecraft.getInstance();
        try
        {
            if (System.currentTimeMillis() > DEADLINE) throw new AssertionError("Client check timed out");
            if (stage == 0)
            {
                if (mc.screen == null || mc.getOverlay() != null) return;
                stage++;
                Files.createDirectories(Path.of(OUTPUT));
                mc.options.pauseOnLostFocus = false;
                mc.options.renderDistance().set(6);
                mc.options.simulationDistance().set(5);
                mc.options.guiScale().set(2);
                mc.options.fov().set(48);
                mc.options.bobView().set(false);
                mc.options.hideGui = true;
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                mc.createWorldOpenFlows().createFreshLevel("air-visual-" + System.currentTimeMillis(),
                        new LevelSettings("All Is Random visual test", GameType.CREATIVE,
                                LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1902, false, false), access -> access.lookupOrThrow(Registries.WORLD_PRESET)
                                .getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
                return;
            }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
            if (stage == 1)
            {
                if (mc.screen != null) return;
                inspectModels(mc);
                arrange(mc);
                next = System.currentTimeMillis() + 5500;
            }
            else if (stage == 2)
            {
                mc.player.setYRot(0);
                mc.player.setXRot(6);
                mc.getToastManager().clear();
                next = System.currentTimeMillis() + 1000;
            }
            else if (stage == 3)
            {
                capture(mc, "armor.png");
                equip(mc, true);
                next = System.currentTimeMillis() + 2000;
            }
            else if (stage == 4)
            {
                capture(mc, "helmet.png");
                check(disguised, "Random Helmet replaced the displayed cow");
                equip(mc, false);
                mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_MUSIC.get()));
                mc.player.getMainHandItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
                var first = MusicSwitcher.activeSong();
                check(first != null && mc.getSoundManager().isActive(first), "Music track starts");
                MusicSwitcher.switchMusic(mc.player);
                var second = MusicSwitcher.activeSong();
                check(second != first && mc.getSoundManager().isActive(second), "Replacement track starts");
                mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
                next = System.currentTimeMillis() + 2200;
            }
            else if (stage == 5)
            {
                mc.options.hideGui = false;
                mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
                mc.player.getMainHandItem().use(mc.level, mc.player, InteractionHand.MAIN_HAND);
                next = System.currentTimeMillis() + 600;
            }
            else if (stage == 6)
            {
                check(mc.screen instanceof TimeStopScreen && mc.isPaused(), "Watch pauses the integrated server");
                var watch = (TimeStopScreen) mc.screen;
                watch.mouseClicked(new MouseButtonEvent(watch.width / 2, watch.height / 2, new MouseButtonInfo(0, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(20, 40, new MouseButtonInfo(1, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(32, 40 + 3 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(148, 40 + 3 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                check(watch.getFocused() instanceof EditBox, "Selected cow and opened the health editor");
                watch.charTyped(new CharacterEvent('9'));
                next = System.currentTimeMillis() + 450;
            }
            else if (stage == 7)
            {
                capture(mc, "watch-health.png");
                var watch = (TimeStopScreen) mc.screen;
                watch.keyPressed(new KeyEvent(256, 0, 0));
                watch.mouseClicked(new MouseButtonEvent(20, 40, new MouseButtonInfo(1, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(32, 40 + 6 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(watch.width / 2, watch.height / 2 - 60, new MouseButtonInfo(0, 0)), false);
                watch.charTyped(new CharacterEvent('C'));
                check(watch.getFocused() instanceof EditBox box && box.getValue().equals("C"),
                        "Spawn search stays open and receives typed text");
                next = System.currentTimeMillis() + 450;
            }
            else if (stage == 8)
            {
                capture(mc, "watch-search.png");
                next = System.currentTimeMillis() + 500;
            }
            else if (stage == 9)
            {

                mc.setScreen(null);
                next = System.currentTimeMillis() + 700;
            }
            else if (stage == 10)
            {
                var server = mc.getSingleplayerServer();
                var id = mc.player.getUUID();
                // Exercise both network handlers on the existing connection, without publishing a LAN socket.
                result = server.submit(() -> {
                    var owner = server.getPlayerList().getPlayer(id);
                    owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_WATCH.get()));
                    owner.setGameMode(GameType.SURVIVAL);
                    owner.setRemainingFireTicks(203);
                    return WatchSessions.start(owner) != null && server.tickRateManager().isFrozen();
                });
                next = System.currentTimeMillis() + 1200;
            }
            else if (stage == 11)
            {
                if (!result.isDone()) return;
                check(result.join() && mc.screen instanceof TimeStopScreen && !mc.screen.isPauseScreen(),
                        "Server freeze packet opens the network editor");
                var watch = (TimeStopScreen) mc.screen;
                watch.mouseClicked(new MouseButtonEvent(watch.width / 2, watch.height / 2, new MouseButtonInfo(0, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(20, 40, new MouseButtonInfo(1, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(32, 40 + 3 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(148, 40 + 3 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                check(watch.getFocused() instanceof EditBox, "Network health field opens for the selected cow");
                watch.charTyped(new CharacterEvent('8'));
                watch.keyPressed(new KeyEvent(257, 0, 0));
                watch.mouseClicked(new MouseButtonEvent(20, 40, new MouseButtonInfo(1, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(32, 40 + 18 + 8, new MouseButtonInfo(0, 0)), false);
                next = System.currentTimeMillis() + 900;
            }
            else if (stage == 12)
            {
                var watch = (TimeStopScreen) mc.screen;
                int x = watch.width / 2 + 70;
                int y = Math.min(watch.height / 2 + 30, watch.height - 150);
                watch.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0)), false);
                watch.mouseClicked(new MouseButtonEvent(x + 12, y + 2 * 18 + 8, new MouseButtonInfo(0, 0)), false);
                next = System.currentTimeMillis() + 800;
            }
            else if (stage == 13)
            {
                capture(mc, "watch-server.png");
                var server = mc.getSingleplayerServer();
                result = server.submit(() -> {
                    var level = server.overworld();
                    if (!(level.getEntity(cow) instanceof LivingEntity original)) return false;
                    var owner = server.getPlayerList().getPlayers().getFirst();
                    boolean held = owner.getRemainingFireTicks() == 203;
                    LOGGER.info("AIR_NETWORK_CHECK fire={} health={} frozen={}",
                            owner.getRemainingFireTicks(), original.getHealth(), server.tickRateManager().isFrozen());
                    owner.clearFire();
                    return held && server.tickRateManager().isFrozen() && original.getHealth() == 8
                            && level.getEntitiesOfClass(LivingEntity.class, original.getBoundingBox().inflate(16),
                            e -> e.getType() == EntityType.COW && e.getHealth() == 8).size() == 2;
                });
                next = System.currentTimeMillis() + 500;
            }
            else if (stage == 14)
            {
                if (!result.isDone()) return;
                check(result.join(), "Health, copy acknowledgment and paste reached the server while frozen");
                var watch = (TimeStopScreen) mc.screen;
                watch.mouseClicked(new MouseButtonEvent(watch.width / 2, 16, new MouseButtonInfo(0, 0)), false);
                next = System.currentTimeMillis() + 800;
            }
            else if (stage == 15)
            {
                var server = mc.getSingleplayerServer();
                result = server.submit(() -> !server.tickRateManager().isFrozen());
                next = System.currentTimeMillis() + 200;
            }
            else if (stage == 16)
            {
                if (!result.isDone()) return;
                check(mc.screen == null && result.join(), "Release button resumes world ticks");
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    var owner = server.getPlayerList().getPlayers().getFirst();
                    owner.setGameMode(GameType.CREATIVE);
                    owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_BOW.get()));
                    owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.RANDOM_ARROW.get(), 3));
                });
                next = System.currentTimeMillis() + 1100;
            }
            else if (stage == 17)
            {
                check(mc.player.getMainHandItem().is(ModItems.RANDOM_BOW.get()), "Random bow equipped");
                capture(mc, "bow-idle.png");
                mc.options.keyUse.setDown(true);
                next = System.currentTimeMillis() + 1650;
            }
            else if (stage == 18)
            {
                check(mc.player.isUsingItem() && mc.player.getTicksUsingItem() >= 20, "Bow reaches full draw in game");
                capture(mc, "bow-drawn.png");
                mc.player.stopUsingItem();
                mc.options.keyUse.setDown(false);
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    var owner = server.getPlayerList().getPlayers().getFirst();
                    owner.stopUsingItem();
                    owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    owner.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                });
                next = System.currentTimeMillis() + 500;
            }
            else if (stage == 19)
            {
                var inventory = new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false);
                mc.setScreen(inventory);
                var tab = ModCreativeTabs.ALL_IS_RANDOM_TAB.get();
                var selectTab = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                selectTab.setAccessible(true);
                selectTab.invoke(inventory, tab);
                check(tab.getDisplayItems().size() == ModItems.ITEMS.getEntries().size(),
                        "All registered items appear in the creative tab");
                next = System.currentTimeMillis() + 900;
            }
            else if (stage == 20)
            {
                capture(mc, "creative-tab.png");
                next = System.currentTimeMillis() + 500;
            }
            else if (stage == 21)
            {
                LOGGER.info("AIR_VISUAL_COMPLETE");
                stage = -1;
                mc.stop();
                return;
            }
            stage++;
        }
        catch (Throwable failure)
        {
            LOGGER.error("AIR_VISUAL_FAILED stage=" + stage, failure);
            stage = -1;
            mc.stop();
        }
    }
}
