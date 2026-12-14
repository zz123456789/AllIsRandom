package com.allisrandom.showcase;

import com.allisrandom.AllIsRandom;
import com.allisrandom.client.HelmetDisguise;
import com.allisrandom.client.MusicSwitcher;
import com.allisrandom.client.TimeStopScreen;
import com.allisrandom.client.WatchNetworkClient;
import com.allisrandom.watch.WatchSessions;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModItems;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.impl.client.rendering.ArmorRendererRegistryImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Opt-in real-client assertions. Runs only with runShowcase -PredrawCheck. */
final class RedrawCheck
{
    private final Path output;
    private final UUID cowId;
    private final Map<String, Object> report = new LinkedHashMap<>();
    private final List<String> assertions = new ArrayList<>();
    private final List<String> captures = new ArrayList<>();
    private final Set<BakedModel> bowModels = new HashSet<>();
    private final Set<Integer> verifiedBowTicks = new HashSet<>();
    private int step;
    private long next;
    private CompletableFuture<?> pending;
    private BakedModel restingBow;
    private SoundInstance firstSong;
    private long pausedTime;
    private int cowCount;
    private boolean finished;
    private TimeStopScreen networkScreen;
    private ItemStack expectedRestoredSlot;

    RedrawCheck(Path output, UUID cowId)
    {
        this.output = output;
        this.cowId = cowId;
        report.put("loader", "Fabric 1.20.1");
        report.put("mod_version", "1.3.0");
        report.put("started_at", Instant.now().toString());
        report.put("output", output.toAbsolutePath().toString());
        report.put("assertions", assertions);
        report.put("screenshots", captures);
        captures.add("01-creative-inventory.png");
        captures.add("02-items-and-random-block.png");
    }

    void tick(Minecraft mc) throws Exception
    {
        if (finished || System.currentTimeMillis() < next) return;
        if (pending != null)
        {
            if (!pending.isDone()) return;
            pending.join();
            pending = null;
        }
        if (step >= 4 && step <= 6)
        {
            int ticks = bowTicks(mc);
            if (ticks == 12 || ticks == 13 || ticks == 17 || ticks == 18)
            {
                checkBowModel(mc, ticks < 13 ? 0 : ticks < 18 ? 1 : 2);
                check(verifiedBowTicks.add(ticks), "Bow transition verified at exact use tick " + ticks);
            }
        }
        switch (step)
        {
            case 0 ->
            {
                check(ModItems.ALL.size() == 18, "All eighteen registered items are present");
                Set<Item> creativeItems = new HashSet<>();
                ModCreativeTabs.ALL_IS_RANDOM_TAB.getDisplayItems().forEach(stack -> creativeItems.add(stack.getItem()));
                check(creativeItems.containsAll(ModItems.ALL), "The actual creative tab includes all eighteen items");
                for (Item item : ModItems.ALL)
                {
                    BakedModel model = mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0);
                    check(model != mc.getModelManager().getMissingModel(), "Item model loaded: " + BuiltInRegistries.ITEM.getKey(item));
                }
                pending = mc.getSingleplayerServer().submit(() ->
                {
                    var level = mc.getSingleplayerServer().overworld();
                    ArmorStand stand = EntityType.ARMOR_STAND.create(level);
                    stand.moveTo(0.5, -59, 2.5, 180, 0);
                    stand.setShowArms(true);
                    stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.RANDOM_HELMET));
                    stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RANDOM_CHESTPLATE));
                    stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RANDOM_LEGGINGS));
                    stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RANDOM_BOOTS));
                    if (!level.addFreshEntity(stand)) throw new IllegalStateException("Armor stand was rejected");
                    var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.inventoryMenu.broadcastFullState();
                });
                advance(2500);
            }
            case 1 ->
            {
                Object renderer = ArmorRendererRegistryImpl.get(ModItems.RANDOM_CHESTPLATE);
                check(renderer != null && get(renderer, "outerModel") != null && get(renderer, "innerModel") != null,
                        "A real worn-armor render baked both outer and leg layers");
                check(ArmorRendererRegistryImpl.get(Items.DIAMOND_CHESTPLATE) == null,
                        "Vanilla diamond armor keeps its renderer");
                for (String layer : List.of("random_armor_layer_1.png", "random_armor_layer_2.png"))
                {
                    check(mc.getResourceManager().getResource(new ResourceLocation("all_is_random", "textures/models/armor/" + layer)).isPresent(),
                            "Custom worn texture loaded: " + layer);
                }
                capture(mc, "03-worn-armor-and-mobs.png");
                pending = equip(mc, EquipmentSlot.HEAD, ModItems.RANDOM_HELMET);
                advance(2000);
            }
            case 2 ->
            {
                Map<?, ?> disguises = (Map<?, ?>) getStatic(HelmetDisguise.class, "DISGUISES");
                report.put("client_helmet", mc.player.getItemBySlot(EquipmentSlot.HEAD).toString());
                report.put("disguise_count", disguises.size());
                report.put("disguise_keys", disguises.keySet().toString());
                report.put("display_cow_uuid", cowId.toString());
                capture(mc, "04-helmet-disguises.png");
                check(mc.player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.RANDOM_HELMET),
                        "Equipping the helmet on the server reached the real viewing client");
                Object disguise = disguises.get(cowId);
                check(disguise != null, "The real LivingEntityRenderer mixin disguised the displayed cow");
                Method typeAccessor = disguise.getClass().getDeclaredMethod("type");
                typeAccessor.setAccessible(true);
                EntityType<?> disguiseType = (EntityType<?>) typeAccessor.invoke(disguise);
                check(disguiseType != EntityType.COW, "Helmet disguise differs from the real cow type");
                report.put("cow_disguise", EntityType.getKey(disguiseType).toString());
                pending = mc.getSingleplayerServer().submit(() ->
                {
                    var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    player.getInventory().selected = 0;
                    player.getInventory().setItem(0, new ItemStack(ModItems.RANDOM_BOW));
                    player.getInventory().setItem(1, new ItemStack(ModItems.RANDOM_ARROW, 64));
                    player.inventoryMenu.broadcastFullState();
                });
                mc.options.hideGui = false;
                advance(1500);
            }
            case 3 ->
            {
                check(((Map<?, ?>) getStatic(HelmetDisguise.class, "DISGUISES")).isEmpty(),
                        "Removing the helmet clears all disguise instances");
                mc.player.getInventory().selected = 0;
                check(mc.player.getMainHandItem().is(ModItems.RANDOM_BOW), "Random Bow reached the actual client inventory");
                restingBow = mc.getItemRenderer().getModel(mc.player.getMainHandItem(), mc.level, mc.player, 0);
                capture(mc, "05-bow-resting.png");
                mc.options.keyUse.setDown(true);
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                check(mc.player.isUsingItem(), "The actual use action starts drawing the Random Bow");
                checkBowModel(mc, 0);
                verifiedBowTicks.add(0);
                advance(0);
            }
            case 4 ->
            {
                if (bowTicks(mc) < 3) return;
                checkBowModel(mc, 0);
                capture(mc, "06-bow-pulling-0.png");
                advance(0);
            }
            case 5 ->
            {
                if (bowTicks(mc) < 16) return;
                checkBowModel(mc, 1);
                capture(mc, "07-bow-pulling-1.png");
                advance(0);
            }
            case 6 ->
            {
                if (bowTicks(mc) < 23) return;
                checkBowModel(mc, 2);
                capture(mc, "08-bow-pulling-2.png");
                check(bowModels.size() == 3, "All three charged bow models are distinct");
                check(verifiedBowTicks.containsAll(List.of(0, 12, 13, 17, 18)),
                        "Bow model switches at vanilla ticks 13 and 18, with both preceding ticks checked");
                // Stop usage without releasing a potentially destructive random entity into the scene.
                mc.options.keyUse.setDown(false);
                mc.player.stopUsingItem();
                pending = mc.getSingleplayerServer().submit(() ->
                {
                    var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.stopUsingItem();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANDOM_MUSIC));
                    player.inventoryMenu.broadcastFullState();
                });
                advance(1500);
            }
            case 7 ->
            {
                check(mc.player.getMainHandItem().is(ModItems.RANDOM_MUSIC), "Random Music reached the client hand");
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                firstSong = MusicSwitcher.activeSong();
                check(firstSong != null && firstSong.getLocation().getPath().startsWith("music"),
                        "Real music use chooses a registered music event");
                report.put("first_music", firstSong.getLocation().toString());
                advance(1800);
            }
            case 8 ->
            {
                if (mc.player.getCooldowns().isOnCooldown(ModItems.RANDOM_MUSIC)) return;
                boolean musicEnabled = mc.options.getSoundSourceVolume(SoundSource.MASTER) > 0
                        && mc.options.getSoundSourceVolume(SoundSource.MUSIC) > 0;
                report.put("game_music_enabled", musicEnabled);
                if (musicEnabled) check(mc.getSoundManager().isActive(firstSong), "The selected song is active in the real sound engine");
                else assertions.add("Audio activity skipped because the existing game volume is muted");
                capture(mc, "09-random-music-playing.png");
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                SoundInstance secondSong = MusicSwitcher.activeSong();
                check(secondSong != null && secondSong != firstSong, "A second use replaces the current music instance");
                report.put("second_music", secondSong.getLocation().toString());
                pending = equip(mc, EquipmentSlot.MAINHAND, ModItems.RANDOM_WATCH);
                advance(1500);
            }
            case 9 ->
            {
                check(mc.player.getMainHandItem().is(ModItems.RANDOM_WATCH), "Random Watch reached the client hand");
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                check(mc.screen instanceof TimeStopScreen, "Using the watch actually opens TimeStopScreen");
                advance(1200);
            }
            case 10 ->
            {
                check(mc.isPaused(), "The real integrated client/server is paused by the watch");
                pausedTime = mc.getSingleplayerServer().overworld().getGameTime();
                advance(1500);
            }
            case 11 ->
            {
                check(mc.getSingleplayerServer().overworld().getGameTime() == pausedTime,
                        "World game time remains unchanged while the watch is open");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                selectCow(screen);
                openMenu(screen);
                advance(500);
            }
            case 12 ->
            {
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                capture(mc, "10-watch-context-menu.png");
                clickMenuRow(screen, 3); // Adjust.
                int subX = (int) get(screen, "subX");
                int subY = (int) get(screen, "subY");
                screen.mouseClicked(subX + 20, subY + 10, 0); // Health.
                check((boolean) get(screen, "inputOpen"), "Actual Adjust > Health clicks open the numeric editor");
                EditBox input = (EditBox) get(screen, "inputBox");
                screen.mouseClicked(input.getX() + 8, input.getY() + 7, 0);
                for (char value : "75".toCharArray()) screen.charTyped(value, 0);
                check(input.getValue().equals("75"), "The visible numeric edit box accepts real typed input");
                advance(500);
            }
            case 13 ->
            {
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                capture(mc, "11-watch-health-editor.png");
                Button confirm = (Button) get(screen, "confirmButton");
                screen.mouseClicked(confirm.getX() + 12, confirm.getY() + 8, 0);
                check(!(boolean) get(screen, "inputOpen"), "The actual Confirm button closes the editor");
                advance(700);
            }
            case 14 ->
            {
                LivingEntity cow = (LivingEntity) mc.getSingleplayerServer().overworld().getEntity(cowId);
                check(cow != null && cow.getMaxHealth() == 75 && cow.getHealth() == 75,
                        "The watch's real Confirm action changes the authoritative cow health");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                openMenu(screen);
                clickMenuRow(screen, 6); // New.
                check((boolean) get(screen, "spawnOpen"), "The real New menu row opens the spawn picker");
                for (int i = 0; i < 5; i++) screen.mouseScrolled(screen.width / 2.0, screen.height / 2.0, -1);
                check((int) get(screen, "spawnScroll") > 0, "The actual spawn list scrolls");
                EditBox filter = (EditBox) get(screen, "spawnFilterBox");
                screen.mouseClicked(filter.getX() + 8, filter.getY() + 6, 0);
                check((boolean) get(screen, "spawnOpen"), "Clicking the search field keeps the popup open");
                for (char value : EntityType.COW.getDescription().getString().toCharArray()) screen.charTyped(value, 0);
                check((int) get(screen, "spawnScroll") == 0, "Typing a filter resets a previously scrolled list");
                advance(500);
            }
            case 15 ->
            {
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                capture(mc, "12-watch-spawn-search.png");
                Method listMethod = TimeStopScreen.class.getDeclaredMethod("filteredSpawnList");
                listMethod.setAccessible(true);
                List<?> list = (List<?>) listMethod.invoke(screen);
                int cowIndex = list.indexOf(EntityType.COW);
                check(cowIndex >= 0 && cowIndex < 10, "The filtered spawn result includes the actual Cow type");
                cowCount = countCows(mc);
                screen.mouseClicked(screen.width / 2.0, screen.height / 2.0 - 70 + 22 + cowIndex * 12 + 5, 0);
                check(!(boolean) get(screen, "spawnOpen"), "Selecting a real result closes the spawn picker");
                advance(700);
            }
            case 16 ->
            {
                check(countCows(mc) == cowCount + 1, "Clicking the Cow result adds one authoritative world entity");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                screen.mouseClicked(screen.width / 2.0, 18, 0);
                check(mc.screen == null, "The actual Release button closes the time-stop screen");
                advance(1200);
            }
            case 17 ->
            {
                check(!mc.isPaused() && mc.getSingleplayerServer().overworld().getGameTime() > pausedTime,
                        "The world resumes ticking after Release");
                capture(mc, "13-watch-released.png");
                if (Boolean.getBoolean("all_is_random.watchNetworkCheck")) advance(0);
                else complete(mc);
            }
            case 18 ->
            {
                // Exercise real C2S/S2C packets over the existing Netty LocalChannel.
                // Do not call publishServer: that would bind externally and broadcast LAN discovery.
                Field published = mc.getSingleplayerServer().getClass().getDeclaredField("publishedPort");
                published.setAccessible(true);
                published.setInt(mc.getSingleplayerServer(), 0);
                check(mc.getSingleplayerServer().isPublished(),
                        "The isolated in-memory server selects the multiplayer watch path without opening a port");
                report.put("network_transport", "Netty LocalChannel; simulated published state; no TCP listener or LAN broadcast");
                pending = mc.getSingleplayerServer().submit(() ->
                {
                    var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                    player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                            (id, inventory, viewer) -> net.minecraft.world.inventory.ChestMenu.threeRows(id, inventory),
                            net.minecraft.network.chat.Component.literal("Network watch container check")));
                });
                advance(500);
            }
            case 19 ->
            {
                if (mc.player.getCooldowns().isOnCooldown(ModItems.RANDOM_WATCH)) return;
                check(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>,
                        "The client begins the network watch test with a real open container");
                mc.level.setGameTime(mc.getSingleplayerServer().overworld().getGameTime() + 999);
                mc.level.setDayTime(12345);
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                advance(1200);
            }
            case 20 ->
            {
                UUID id = WatchSessions.sessionId(mc.getSingleplayerServer());
                check(id != null && WatchNetworkClient.isFrozen() && mc.screen instanceof TimeStopScreen screen && screen.isSession(id),
                        "A real server watch use sends the owner session and opens the network editor");
                networkScreen = (TimeStopScreen) mc.screen;
                check(mc.player.containerMenu == mc.player.inventoryMenu,
                        "The initial container closes before the network watch screen opens");
                check(mc.level.getGameTime() == mc.getSingleplayerServer().overworld().getGameTime()
                                && mc.level.getDayTime() == mc.getSingleplayerServer().overworld().getDayTime(),
                        "The start time packet corrects a deliberately drifted client world clock");
                check(!mc.isPaused(), "Network freezing works while Minecraft's local pause flag remains false");
                pausedTime = mc.getSingleplayerServer().overworld().getGameTime();
                capture(mc, "14-network-watch-active.png");
                advance(1200);
            }
            case 21 ->
            {
                check(mc.getSingleplayerServer().overworld().getGameTime() == pausedTime,
                        "Multiplayer world ticks stay frozen through the server session");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                selectCow(screen);
                openMenu(screen);
                clickMenuRow(screen, 3);
                screen.mouseClicked((int) get(screen, "subX") + 20, (int) get(screen, "subY") + 10, 0);
                for (char value : "90".toCharArray()) screen.charTyped(value, 0);
                Button confirm = (Button) get(screen, "confirmButton");
                screen.mouseClicked(confirm.getX() + 12, confirm.getY() + 8, 0);
                advance(700);
            }
            case 22 ->
            {
                LivingEntity serverCow = (LivingEntity) mc.getSingleplayerServer().overworld().getEntity(cowId);
                LivingEntity clientCow = null;
                for (Entity entity : mc.level.entitiesForRendering())
                    if (entity.getUUID().equals(cowId)) clientCow = (LivingEntity) entity;
                check(serverCow != null && clientCow != null && serverCow.getMaxHealth() == 90 && clientCow.getMaxHealth() == 90,
                        "Network editing updates both authoritative and displayed health while the world is frozen");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                openMenu(screen);
                clickMenuRow(screen, 1); // Copy: clipboard stays server-owned.
                advance(500);
            }
            case 23 ->
            {
                UUID id = WatchSessions.sessionId(mc.getSingleplayerServer());
                check(WatchNetworkClient.hasCopy(id), "Successful COPY acknowledges paste availability to the actual client");
                check(mc.screen == networkScreen, "COPY state updates preserve the existing screen without closing or reopening it");
                cowCount = countCows(mc);
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                openMenu(screen);
                clickMenuRow(screen, 2);
                advance(700);
            }
            case 24 ->
            {
                check(countCows(mc) == cowCount + 1, "The actual PASTE packet creates one server-owned copy over the memory connection");
                capture(mc, "15-network-edited-and-pasted.png");
                TimeStopScreen screen = (TimeStopScreen) mc.screen;
                expectedRestoredSlot = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID())
                        .getInventory().getItem(8).copy();
                mc.player.getInventory().setItem(8, new ItemStack(Items.DIRT, 64));
                screen.mouseClicked(screen.width / 2.0, 18, 0);
                advance(1000);
            }
            case 25 ->
            {
                check(!WatchSessions.isFrozen(mc.getSingleplayerServer()) && !WatchNetworkClient.isFrozen()
                                && mc.screen == null && mc.getSingleplayerServer().overworld().getGameTime() > pausedTime,
                        "Closing the network editor sends RELEASE and resumes server and client together");
                check(ItemStack.matches(mc.player.getInventory().getItem(8), expectedRestoredSlot),
                        "Release replaces a deliberately wrong local inventory prediction with authoritative server contents");
                capture(mc, "16-network-watch-released.png");
                complete(mc);
            }
            default -> throw new IllegalStateException("Unexpected redraw step " + step);
        }
    }

    private void selectCow(TimeStopScreen screen) throws Exception
    {
        Method pick = TimeStopScreen.class.getDeclaredMethod("pickEntity", double.class, double.class);
        pick.setAccessible(true);
        for (int y = 40; y < screen.height - 24; y += 3)
        {
            for (int x = 3; x < screen.width - 3; x += 3)
            {
                Entity entity = (Entity) pick.invoke(screen, (double) x, (double) y);
                if (entity != null && entity.getUUID().equals(cowId))
                {
                    screen.mouseClicked(x, y, 0);
                    check(cowId.equals(get(screen, "selected")), "A real cursor click selects the visible cow");
                    return;
                }
            }
        }
        throw new IllegalStateException("Displayed cow has no selectable pixel");
    }

    private void openMenu(TimeStopScreen screen) throws Exception
    {
        screen.mouseClicked(screen.width / 2.0 + 10, 65, 1);
        check((boolean) get(screen, "menuOpen"), "Right-click opens the actual watch context menu");
    }

    private void clickMenuRow(TimeStopScreen screen, int row) throws Exception
    {
        screen.mouseClicked((int) get(screen, "menuX") + 16, (int) get(screen, "menuY") + 2 + row * 18 + 8, 0);
    }

    private int countCows(Minecraft mc)
    {
        return mc.getSingleplayerServer().overworld().getEntities(EntityType.COW,
                new AABB(-64, -64, -64, 64, 64, 64), entity -> true).size();
    }

    private int bowTicks(Minecraft mc)
    {
        return mc.player.getUseItem().getUseDuration() - mc.player.getUseItemRemainingTicks();
    }

    private void checkBowModel(Minecraft mc, int state)
    {
        ItemStack bow = mc.player.getMainHandItem();
        BakedModel model = mc.getItemRenderer().getModel(bow, mc.level, mc.player, 0);
        check(model != restingBow && model != mc.getModelManager().getMissingModel(),
                "Real item renderer resolves charged bow state " + state);
        String sprite = model.getParticleIcon().contents().name().toString();
        check(sprite.endsWith("random_bow_pulling_" + state), "Charged bow uses the correct texture: " + sprite);
        bowModels.add(model);
    }

    private CompletableFuture<Void> equip(Minecraft mc, EquipmentSlot slot, Item item)
    {
        UUID id = mc.player.getUUID();
        return mc.getSingleplayerServer().submit(() ->
        {
            var player = mc.getSingleplayerServer().getPlayerList().getPlayer(id);
            player.setItemSlot(slot, new ItemStack(item));
            player.inventoryMenu.broadcastFullState();
        });
    }

    private void advance(long delay)
    {
        step++;
        next = System.currentTimeMillis() + delay;
    }

    private void complete(Minecraft mc) throws Exception
    {
        report.put("passed", true);
        writeReport();
        AllIsRandom.LOGGER.info("REDRAW_CHECK_COMPLETE {}", output);
        finished = true;
        mc.stop();
    }

    private void check(boolean condition, String description)
    {
        if (!condition) throw new IllegalStateException(description);
        assertions.add(description);
        AllIsRandom.LOGGER.info("REDRAW_CHECK_PASS {}", description);
    }

    private void capture(Minecraft mc, String name) throws Exception
    {
        Files.createDirectories(output);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(output.resolve(name)); }
        captures.add(name);
        AllIsRandom.LOGGER.info("REDRAW_CHECK_SAVED {}", name);
    }

    void fail(Throwable error)
    {
        finished = true;
        report.put("passed", false);
        report.put("failed_step", step);
        report.put("failure", error.toString());
        try { writeReport(); }
        catch (Exception ignored) { AllIsRandom.LOGGER.error("Could not write redraw report", ignored); }
    }

    private void writeReport() throws Exception
    {
        report.put("finished_at", Instant.now().toString());
        Files.createDirectories(output);
        String json = new GsonBuilder().setPrettyPrinting().create().toJson(report);
        Files.writeString(output.resolve("report.json"), json);
        Files.writeString(output.getParent().resolve("latest-report.json"), json);
    }

    private static Object get(Object target, String name) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static Object getStatic(Class<?> type, String name) throws Exception
    {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }
}
