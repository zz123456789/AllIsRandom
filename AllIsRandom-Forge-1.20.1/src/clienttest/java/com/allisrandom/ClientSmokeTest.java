package com.allisrandom;

import com.allisrandom.client.ClientEvents;
import com.allisrandom.client.WatchClientActions;
import com.allisrandom.watch.ServerWatch;
import com.allisrandom.watch.WatchNetwork;
import com.allisrandom.watch.WatchAction;
import com.allisrandom.client.ClientItemRandomizer;
import com.allisrandom.client.MusicSwitcher;
import com.allisrandom.client.TimeStopScreen;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModEntities;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

import static com.allisrandom.registry.ModItems.*;

/** Opt-in development test. Runs only with runClient -PclientTest in a disposable world. */
@Mod.EventBusSubscriber(modid = AllIsRandom.MODID, value = Dist.CLIENT)
public final class ClientSmokeTest
{
    private static final Logger LOG = LogUtils.getLogger();
    private static final long DEADLINE = System.currentTimeMillis() + 240_000L;
    private static final Path OUT = Path.of("../../../verification/redraw/forge-1.20.1");
    private static int stage;
    private static long next;
    private static volatile UUID villager;
    private static volatile UUID rightStand;
    private static volatile boolean ready;
    private static String originalName;
    private static ResourceLocation originalModel;
    private static long pausedAt, clientTime;
    private static int connectionTicks, simulationTicks;
    private static UUID session;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END || stage < 0) return;
        Minecraft mc = Minecraft.getInstance();
        try
        {
            if (System.currentTimeMillis() > DEADLINE) throw new IllegalStateException("Timeout in stage " + stage);
            if (System.currentTimeMillis() < next || mc.getOverlay() != null) return;
            if (stage == 0)
            {
                if (mc.screen == null) return;
                advance(500);
                mc.options.pauseOnLostFocus = false;
                mc.options.guiScale().set(3);
                mc.options.renderDistance().set(7);
                mc.options.simulationDistance().set(5);
                mc.options.fov().set(60);
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                var rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel("air-smoke-" + System.currentTimeMillis(),
                        new LevelSettings("All Is Random", GameType.CREATIVE, false, Difficulty.NORMAL,
                                true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(201L, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
                return;
            }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
            switch (stage)
            {
                case 1 -> {
                    advance(6000);
                    mc.setScreen(null);
                    var server = mc.getSingleplayerServer();
                    var id = mc.player.getUUID();
                    server.execute(() -> {
                        var level = server.overworld();
                        var player = server.getPlayerList().getPlayer(id);
                        level.setDayTime(6000L);
                        for (int x = -5; x <= 5; x++) for (int z = -6; z <= 3; z++)
                            level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.SMOOTH_QUARTZ.defaultBlockState());
                        for (int x : new int[]{-2, 2})
                            level.setBlockAndUpdate(new BlockPos(x, -59, 0), ModBlocks.RANDOM_BLOCK.get().defaultBlockState());
                        var trader = ModEntities.RANDOM_VILLAGER.get().create(level);
                        trader.setNoAi(true);
                        trader.moveTo(0.5, -59, 0.5, 180, 0);
                        trader.setYHeadRot(180);
                        trader.setYBodyRot(180);
                        trader.lockProfession();
                        trader.rollTrades();
                        level.addFreshEntity(trader);
                        for (int x : new int[]{-1, 1})
                        {
                            var stand = new ArmorStand(level, 0.5 + x * 3.3, -59, 0.5);
                            stand.setYRot(x < 0 ? 0 : 180);
                            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RANDOM_HELMET.get()));
                            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RANDOM_CHESTPLATE.get()));
                            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RANDOM_LEGGINGS.get()));
                            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(RANDOM_BOOTS.get()));
                            level.addFreshEntity(stand);
                            if (x < 0) rightStand = stand.getUUID();
                        }
                        villager = trader.getUUID();
                        player.setGameMode(GameType.CREATIVE);
                        player.teleportTo(level, 0.5, -59, -4.5, 0, 8);
                        ready = true;
                    });
                }
                case 2 -> {
                    if (!ready) return;
                    mc.getToasts().clear();
                    var screen = new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true)
                    {
                        @Override public void render(GuiGraphics stack, int x, int y, float partialTick)
                        {
                            super.render(stack, -2000, -2000, partialTick);
                        }
                    };
                    mc.setScreen(screen);
                    verifyModels(mc);
                    var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                    select.setAccessible(true);
                    select.invoke(screen, ModCreativeTabs.ALL_IS_RANDOM_TAB.get());
                    advance(1200);
                }
                case 3 -> {
                    capture(mc, "01-creative-tab.png");
                    mc.setScreen(null);
                    mc.options.hideGui = true;
                    advance(1200);
                }
                case 4 -> {
                    capture(mc, "02-random-block-villager.png");
                    mc.player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RANDOM_HELMET.get()));
                    advance(900);
                }
                case 5 -> {
                    var disguises = (Map<?, ?>) field(ClientEvents.class, null, "DISGUISES");
                    check(disguises.containsKey(villager), "helmet disguise");
                    capture(mc, "03-random-helmet.png");
                    mc.player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    use(mc, RANDOM_MUSIC.get());
                    check(MusicSwitcher.activeSong() != null, "music started");
                    advance(1200);
                }
                case 6 -> {
                    var song = MusicSwitcher.activeSong();
                    check(song != null && mc.getSoundManager().isActive(song), "active music");
                    use(mc, RANDOM_MUSIC.get());
                    check(MusicSwitcher.activeSong() != null && song != MusicSwitcher.activeSong(), "second music pick");
                    originalName = new ItemStack(Items.APPLE).getHoverName().getString();
                    use(mc, RANDOM_NAME.get());
                    check(!originalName.equals(new ItemStack(Items.APPLE).getHoverName().getString()), "names shuffled");
                    use(mc, RANDOM_NAME.get());
                    check(originalName.equals(new ItemStack(Items.APPLE).getHoverName().getString()), "names restored");
                    mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_WATCH.get()));
                    advance(1400);
                }
                case 7 -> {
                    use(mc, RANDOM_WATCH.get());
                    advance(1100);
                }
                case 8 -> {
                    check(mc.isPaused() && mc.screen instanceof TimeStopScreen, "watch pauses integrated server");
                    var screen = (TimeStopScreen) mc.screen;
                    pausedAt = mc.getSingleplayerServer().overworld().getGameTime();
                    screen.mouseClicked(screen.width * 0.85, screen.height / 2.0, 0);
                    check(rightStand.equals(field(TimeStopScreen.class, screen, "selected")), "off-center cursor ray");
                    screen.mouseClicked(screen.width / 2.0, screen.height / 2.0, 0);
                    String label = (String) field(TimeStopScreen.class, screen, "selectedName");
                    check(!label.startsWith("entity."), "untranslated villager name " + label);
                    check(villager.equals(field(TimeStopScreen.class, screen, "selected")), "watch selects visible villager");
                    screen.mouseClicked(screen.width / 2.0 + 33, 62, 1);
                    advance(900);
                }
                case 9 -> {
                    var screen = (TimeStopScreen) mc.screen;
                    check(pausedAt == mc.getSingleplayerServer().overworld().getGameTime(), "world time frozen");
                    capture(mc, "04-watch.png");
                    screen.mouseClicked(screen.width / 2.0 + 44, 62 + 6 * 18 + 6, 0);
                    var filter = (EditBox) field(TimeStopScreen.class, screen, "spawnFilterBox");
                    check(filter != null, "spawn menu open");
                    screen.mouseClicked(screen.width / 2.0, screen.height / 2.0 - 60, 0);
                    screen.charTyped('C', 0);
                    check("C".equals(filter.getValue()), "spawn filter receives text after click");
                    advance(900);
                }
                case 10 -> {
                    capture(mc, "05-watch-filter.png");
                    var screen = (TimeStopScreen) mc.screen;
                    screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE, 0, 0);
                    screen.mouseClicked(40, 62, 1);
                    screen.mouseClicked(50, 62 + 3 * 18 + 6, 0);
                    screen.mouseClicked(158, 62 + 3 * 18 + 9, 0);
                    check(field(TimeStopScreen.class, screen, "inputBox") != null, "adjust health input");
                    screen.charTyped('4', 0);
                    screen.charTyped('2', 0);
                    advance(800);
                }
                case 11 -> {
                    capture(mc, "06-watch-adjust.png");
                    mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                    mc.screen.mouseClicked(mc.screen.width / 2.0, 17, 0);
                    check(mc.screen == null, "release time stop");
                    advance(900);
                }
                case 12 -> {
                    var server = mc.getSingleplayerServer();
                    check(server.submit(() -> {
                        var trader = server.overworld().getEntity(villager);
                        return trader instanceof net.minecraft.world.entity.LivingEntity living && living.getHealth() == 42;
                    }).join(), "applied health adjustment");
                    originalModel = sprite(mc, Items.APPLE);
                    use(mc, RANDOM_TEXTURE.get());
                    advance(1800);
                }
                case 13 -> {
                    if (!reloadReady()) return;
                    check(!originalModel.equals(sprite(mc, Items.APPLE)), "item models shuffled");
                    use(mc, RANDOM_TEXTURE.get());
                    advance(1800);
                }
                case 14 -> {
                    if (!reloadReady()) return;
                    check(originalModel.equals(sprite(mc, Items.APPLE)), "item models restored");
                    var server = mc.getSingleplayerServer();
                    var player = server.getPlayerList().getPlayer(mc.player.getUUID());
                    server.execute(() -> {
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_BOW.get()));
                        player.getInventory().setItem(8, new ItemStack(RANDOM_ARROW.get(), 32));
                    });
                    mc.options.hideGui = false;
                    advance(3500);
                }
                case 15 -> {
                    if (mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get())) return;
                    check(mc.player.getMainHandItem().is(RANDOM_BOW.get()), "synced bow");
                    capture(mc, "07-bow-idle.png");
                    mc.options.keyUse.setDown(true);
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    advance(1450);
                }
                case 16 -> {
                    check(mc.player.isUsingItem() && mc.player.getTicksUsingItem() >= 20, "actual held bow draw");
                    capture(mc, "08-bow-drawn.png");
                    mc.player.stopUsingItem();
                    mc.options.keyUse.setDown(false);
                    // Test shared mode through Forge's actual in-process connection.
                    // No OS network port is opened for the test.
                    // Exercise the real right-click route locally. Only the in-memory
                    // flag changes: no publishServer call, listening socket or LAN ad.
                    var server = mc.getSingleplayerServer();
                    var port = net.minecraft.client.server.IntegratedServer.class.getDeclaredField("publishedPort");
                    port.setAccessible(true);
                    port.setInt(server, 0);
                    UUID owner = mc.player.getUUID();
                    server.execute(() -> {
                        var player = server.getPlayerList().getPlayer(owner);
                        player.stopUsingItem();
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_WATCH.get()));
                        player.inventoryMenu.broadcastChanges();
                    });
                    advance(800);
                }
                case 17 -> {
                    check(mc.getSingleplayerServer().isPublished() && mc.player.isHolding(RANDOM_WATCH.get()), "shared mode held item");
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    advance(1100);
                }
                case 18 -> {
                    check(mc.screen instanceof TimeStopScreen && WatchClientActions.frozen()
                            && ServerWatch.frozen(mc.getSingleplayerServer()) && !mc.isPaused(), "shared mode opened");
                    session = (UUID) field(TimeStopScreen.class, mc.screen, "session");
                    check(session != null, "session token");
                    var server = mc.getSingleplayerServer();
                    pausedAt = server.overworld().getGameTime();
                    clientTime = mc.level.getGameTime();
                    simulationTicks = mc.player.tickCount;
                    connectionTicks = server.getTickCount();
                    WatchNetwork.submit(new WatchNetwork.Request(UUID.randomUUID(), WatchAction.RELEASE,
                            null, null, "", 0));
                    check(!server.submit(() -> ServerWatch.begin(server.getPlayerList().getPlayers().get(0))).join(),
                            "concurrent session denied");
                    advance(550);
                }
                case 19 -> {
                    var server = mc.getSingleplayerServer();
                    check(ServerWatch.frozen(mc.getSingleplayerServer()) && server.getTickCount() > connectionTicks, "bad session rejected, server live");
                    LOG.info("AIR_FROZEN server={}=>{} client={}=>{} player={}=>{}", pausedAt,
                            server.overworld().getGameTime(), clientTime, mc.level.getGameTime(), simulationTicks, mc.player.tickCount);
                    check(pausedAt == server.overworld().getGameTime() && clientTime == mc.level.getGameTime()
                            && simulationTicks == mc.player.tickCount, "server and client simulation both stopped");
                    var screen = (TimeStopScreen) mc.screen;
                    screen.mouseClicked(screen.width / 2.0, screen.height / 2.0, 0);
                    check(villager.equals(field(TimeStopScreen.class, screen, "selected")), "shared villager selection");
                    screen.mouseClicked(40, 62, 1);
                    screen.mouseClicked(50, 62 + 18 + 6, 0);
                    advance(400);
                }
                case 20 -> {
                    var screen = (TimeStopScreen) mc.screen;
                    check((boolean) field(TimeStopScreen.class, screen, "hasCopy"), "copy acknowledged by server");
                    screen.mouseClicked(40, 62, 1);
                    screen.mouseClicked(50, 62 + 3 * 18 + 6, 0);
                    screen.mouseClicked(158, 62 + 3 * 18 + 9, 0);
                    screen.charTyped('3', 0);
                    screen.charTyped('7', 0);
                    screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                    advance(450);
                }
                case 21 -> {
                    var server = mc.getSingleplayerServer();
                    check(server.submit(() -> server.overworld().getEntity(villager)
                            instanceof net.minecraft.world.entity.LivingEntity living && living.getHealth() == 37).join(),
                            "watch edit reached the frozen server");
                    check(pausedAt == server.overworld().getGameTime(), "simulation still stopped after edit");
                    var shown = mc.level.entitiesForRendering().iterator();
                    boolean synced = false;
                    while (shown.hasNext()) {
                        var e = shown.next();
                        if (e.getUUID().equals(villager) && e instanceof net.minecraft.world.entity.LivingEntity living)
                            synced = living.getHealth() == 37;
                    }
                    check(synced, "shared edit synchronized while paused");
                    capture(mc, "09-shared-watch.png");
                    mc.screen.mouseClicked(mc.screen.width / 2.0, 17, 0);
                    advance(650);
                }
                case 22 -> {
                    check(!ServerWatch.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen() && mc.screen == null,
                            "close releases shared watch");
                    check(mc.getSingleplayerServer().overworld().getGameTime() > pausedAt
                            && mc.level.getGameTime() > clientTime && mc.player.tickCount > simulationTicks,
                            "server and client both resumed");
                    check(mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()), "cooldown persists across pause");
                    advance(2000);
                }
                case 23 -> {
                    if (mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get())) return;
                    check(!mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()), "watch cooldown expires");
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    advance(550);
                }
                case 24 -> {
                    check(ServerWatch.frozen(mc.getSingleplayerServer()) && WatchClientActions.frozen(), "reopen shared watch");
                    var server = mc.getSingleplayerServer();
                    server.execute(() -> server.getPlayerList().getPlayers().get(0)
                            .setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
                    advance(650);
                }
                case 25 -> {
                    check(!ServerWatch.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen() && mc.screen == null,
                            "losing the watch auto-releases both ends");
                    var port = net.minecraft.client.server.IntegratedServer.class.getDeclaredField("publishedPort");
                    port.setAccessible(true);
                    port.setInt(mc.getSingleplayerServer(), -1);
                    LOG.info("AIR_SHARED_WATCH_PASS actual use, server+client paused, live network, token, concurrency, copy, edit, release, cooldown, item loss");
                    var server = mc.getSingleplayerServer();
                    var id = mc.player.getUUID();
                    server.execute(() -> {
                        var player = server.getPlayerList().getPlayer(id);
                        var level = server.overworld();
                        for (int x = 12; x <= 20; x++)
                            for (int z = -8; z <= 8; z++)
                                level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.SMOOTH_QUARTZ.defaultBlockState());
                        for (int x : new int[]{14, 18}) for (int z : new int[]{-2, 2})
                            level.setBlockAndUpdate(new BlockPos(x, -59, z), ModBlocks.RANDOM_BLOCK.get().defaultBlockState());
                        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RANDOM_HELMET.get()));
                        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(RANDOM_CHESTPLATE.get()));
                        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(RANDOM_LEGGINGS.get()));
                        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(RANDOM_BOOTS.get()));
                        player.getInventory().setItem(8, new ItemStack(RANDOM_ARROW.get(), 32));
                        // Hover just off the platform to avoid triggering the boots
                        // and randomly replacing the floor during the exposure.
                        player.teleportTo(level, 16.5D, -58.97D, 0.5D, 0, -9);
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                        player.inventoryMenu.broadcastFullState();
                    });
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.options.fov().set(52);
                    mc.options.hideGui = true;
                    advance(2000);
                }
                case 26 -> {
                    LOG.info("AIR_WORN_SLOTS {}", mc.player.getInventory().armor);
                    check(mc.player.getItemBySlot(EquipmentSlot.CHEST).is(RANDOM_CHESTPLATE.get())
                            && mc.player.getItemBySlot(EquipmentSlot.HEAD).is(RANDOM_HELMET.get())
                            && mc.player.getItemBySlot(EquipmentSlot.LEGS).is(RANDOM_LEGGINGS.get())
                            && mc.player.getItemBySlot(EquipmentSlot.FEET).is(RANDOM_BOOTS.get()), "all four armor slots");
                    capture(mc, "10-player-front.png");
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    mc.player.setXRot(9);
                    advance(1000);
                }
                case 27 -> {
                    capture(mc, "11-player-back.png");
                    var server = mc.getSingleplayerServer();
                    server.execute(() -> {
                        var player = server.getPlayerList().getPlayers().get(0);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_BOW.get()));
                        player.inventoryMenu.broadcastFullState();
                    });
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.player.setXRot(-9);
                    advance(850);
                }
                case 28 -> {
                    mc.options.keyUse.setDown(true);
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    advance(1400);
                }
                case 29 -> {
                    if (mc.player.getTicksUsingItem() < 20) return;
                    check(mc.player.getUseItem().is(RANDOM_BOW.get()), "third person bow pose");
                    capture(mc, "12-player-drawn.png");
                    mc.player.stopUsingItem();
                    mc.options.keyUse.setDown(false);
                    mc.options.fov().set(60);
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    LOG.info("AIR_WORN_PASS full player armor front/back and third-person drawn bow");
                    LOG.info("AIR_CLIENT_TEST_PASS models=30 bow=4 helmet music names watch textures");
                    stage = -1;
                    mc.stop();
                }
            }
        }
        catch (Throwable error)
        {
            LOG.error("AIR_CLIENT_TEST_FAILED stage=" + stage, error);
            stage = -1;
            mc.stop();
        }
    }

    private static boolean reloadReady() throws Exception
    {
        return !((boolean) field(ClientItemRandomizer.class, null, "textureReloading"))
                && (boolean) field(ClientItemRandomizer.class, null, "textureToggleArmed");
    }

    private static void use(Minecraft mc, Item item)
    {
        var stack = new ItemStack(item);
        mc.player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(mc.level, mc.player, InteractionHand.MAIN_HAND);
    }

    private static ResourceLocation sprite(Minecraft mc, Item item)
    {
        return mc.getItemRenderer().getModel(new ItemStack(item), mc.level, mc.player, 0)
                .getParticleIcon().contents().name();
    }

    private static void verifyModels(Minecraft mc)
    {
        var entries = ModCreativeTabs.ALL_IS_RANDOM_TAB.get().getDisplayItems();
        check(entries.size() == 30, "30 creative entries, got " + entries.size());
        for (var stack : entries)
        {
            BakedModel model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
            check(model != mc.getModelManager().getMissingModel(), "model " + stack);
            check(!model.getParticleIcon().contents().name().getPath().equals("missingno"), "sprite " + stack);
        }
        var frames = new HashSet<ResourceLocation>();
        var bow = new ItemStack(RANDOM_BOW.get());
        var vanilla = mc.getItemRenderer().getModel(new ItemStack(Items.BOW), mc.level, mc.player, 0);
        for (int tick : new int[] {-1, 0, 12, 13, 17, 18, 20})
        {
            var archer = new Zombie(mc.level)
            {
                @Override public boolean isUsingItem() { return tick >= 0; }
                @Override public ItemStack getUseItem() { return tick < 0 ? ItemStack.EMPTY : bow; }
                @Override public int getTicksUsingItem() { return Math.max(0, tick); }
            };
            var model = mc.getItemRenderer().getModel(bow, mc.level, archer, 0);
            String expected = "item/random_bow" + (tick < 0 ? "" : "_pulling_" + (tick < 13 ? 0 : tick < 18 ? 1 : 2));
            var name = model.getParticleIcon().contents().name();
            check(name.getNamespace().equals(AllIsRandom.MODID) && name.getPath().equals(expected),
                    "bow frame at tick " + tick + " got " + name);
            for (var hand : new ItemDisplayContext[]{ItemDisplayContext.FIRST_PERSON_LEFT_HAND, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                    ItemDisplayContext.THIRD_PERSON_LEFT_HAND, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND})
            {
                check(model.getTransforms().getTransform(hand).equals(vanilla.getTransforms().getTransform(hand)),
                        "vanilla bow transform " + hand + " at tick " + tick);
            }
            LOG.info("AIR_BOW_FRAME tick={} sprite={} vanilla-hand-transforms=4", tick, name);
            frames.add(name);
        }
        check(frames.size() == 4, "four bow frames " + frames);
    }

    private static void advance(int delayMs)
    {
        LOG.info("AIR_CLIENT_TEST_STAGE {} passed", stage++);
        next = System.currentTimeMillis() + delayMs;
    }

    private static void capture(Minecraft mc, String name) throws Exception
    {
        Files.createDirectories(OUT);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget()))
        {
            image.writeToFile(OUT.resolve(name));
        }
    }

    private static Object field(Class<?> owner, Object object, String name) throws Exception
    {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static void check(boolean valid, String message)
    {
        if (!valid) throw new AssertionError(message);
    }
}
