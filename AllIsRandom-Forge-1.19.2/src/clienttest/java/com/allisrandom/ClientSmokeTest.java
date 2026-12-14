package com.allisrandom;

import com.allisrandom.client.ClientEvents;
import com.allisrandom.client.WatchClientActions;
import com.allisrandom.watch.WatchAction;
import com.allisrandom.watch.WatchNetwork;
import com.allisrandom.watch.WatchSessions;
import com.allisrandom.client.ClientItemRandomizer;
import com.allisrandom.client.MusicSwitcher;
import com.allisrandom.client.TimeStopScreen;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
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
import net.minecraft.world.level.DataPackConfig;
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
    private static final Path OUT = Path.of("screenshots", "test-" + System.currentTimeMillis());
    private static int stage;
    private static long next;
    private static volatile UUID villager;
    private static volatile UUID rightStand;
    private static volatile boolean ready;
    private static String originalName;
    private static ResourceLocation originalModel;
    private static long pausedAt;
    private static long clientTime;
    private static int simulationTicks;
    private static int connectionTicks;
    private static UUID session;
    private static int originalTimeout;
    private static boolean sharedMode;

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
                var registry = RegistryAccess.builtinCopy();
                var preset = registry.registryOrThrow(Registry.WORLD_PRESET_REGISTRY).getOrThrow(WorldPresets.FLAT);
                var rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel("air-smoke-" + System.currentTimeMillis(),
                        new LevelSettings("All Is Random", GameType.CREATIVE, false, Difficulty.NORMAL,
                                true, rules, DataPackConfig.DEFAULT), registry, preset.createWorldGenSettings(201L, false, false));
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
                    verifyModels(mc);
                    mc.getToasts().clear();
                    var screen = new CreativeModeInventoryScreen(mc.player)
                    {
                        @Override public void render(PoseStack stack, int x, int y, float partialTick)
                        {
                            super.render(stack, -2000, -2000, partialTick);
                        }
                    };
                    mc.setScreen(screen);
                    var page = CreativeModeInventoryScreen.class.getDeclaredField("tabPage");
                    page.setAccessible(true);
                    page.setInt(null, ModCreativeTabs.ALL_IS_RANDOM_TAB.getTabPage());
                    var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                    select.setAccessible(true);
                    select.invoke(screen, ModCreativeTabs.ALL_IS_RANDOM_TAB);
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
                    // Resource reload may take seconds while very few player ticks run.
                    if (onCooldown(mc) || mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get())) return;
                    check(originalModel.equals(sprite(mc, Items.APPLE)), "item models restored");
                    setSharedMode(mc, true);
                    // Even a client with a stale predicted time must line up with the server.
                    mc.level.setGameTime(mc.level.getGameTime() + 500);
                    beginShared(mc);
                    advance(600);
                }
                case 15 -> {
                    check(mc.screen instanceof TimeStopScreen && WatchClientActions.frozen()
                            && WatchSessions.frozen(mc.getSingleplayerServer()) && !mc.isPaused(), "shared mode opened");
                    session = (UUID) field(TimeStopScreen.class, mc.screen, "session");
                    check(session != null, "session token");
                    var server = mc.getSingleplayerServer();
                    pausedAt = server.overworld().getGameTime();
                    clientTime = mc.level.getGameTime();
                    check(clientTime == pausedAt, "clock aligned to the frozen server at start");
                    check(onCooldown(mc) && mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()),
                            "right click applied the watch cooldown on both ends");
                    simulationTicks = mc.player.tickCount;
                    connectionTicks = server.getTickCount();
                    WatchNetwork.request(new WatchNetwork.Request(UUID.randomUUID(), WatchAction.RELEASE,
                            null, null, "", 0));
                    check(!server.submit(() -> WatchSessions.begin(server.getPlayerList().getPlayers().get(0))).join(),
                            "concurrent session denied");
                    check(server.submit(() -> {
                        var level = server.overworld();
                        var other = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "air_observer"));
                        other.moveTo(0.5, -59, -3.5, 0, 0);
                        other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_WATCH.get()));
                        WatchSessions.handle(other, new WatchNetwork.Request(session, WatchAction.HEALTH,
                                villager, null, "", 9));
                        WatchSessions.handle(other, new WatchNetwork.Request(session, WatchAction.RELEASE,
                                null, null, "", 0));
                        return WatchSessions.frozen(server) && level.getEntity(villager)
                                instanceof net.minecraft.world.entity.LivingEntity living && living.getHealth() == 42;
                    }).join(), "another holder cannot use the owner's token to edit or release");
                    advance(550);
                }
                case 16 -> {
                    var server = mc.getSingleplayerServer();
                    check(WatchSessions.frozen(mc.getSingleplayerServer()) && server.getTickCount() > connectionTicks, "bad session rejected, server live");
                    check(pausedAt == server.overworld().getGameTime() && clientTime == mc.level.getGameTime()
                            && simulationTicks == mc.player.tickCount, "server and client simulation both stopped");
                    var screen = (TimeStopScreen) mc.screen;
                    screen.mouseClicked(screen.width / 2.0, screen.height / 2.0, 0);
                    check(villager.equals(field(TimeStopScreen.class, screen, "selected")), "shared villager selection");
                    screen.mouseClicked(40, 62, 1);
                    screen.mouseClicked(50, 62 + 18 + 6, 0);
                    advance(400);
                }
                case 17 -> {
                    var screen = (TimeStopScreen) mc.screen;
                    check((boolean) field(TimeStopScreen.class, screen, "canPaste"), "copy acknowledged by server");
                    screen.mouseClicked(40, 62, 1);
                    screen.mouseClicked(50, 62 + 3 * 18 + 6, 0);
                    screen.mouseClicked(158, 62 + 3 * 18 + 9, 0);
                    screen.charTyped('3', 0);
                    screen.charTyped('7', 0);
                    screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                    advance(450);
                }
                case 18 -> {
                    var server = mc.getSingleplayerServer();
                    check(server.submit(() -> server.overworld().getEntity(villager)
                            instanceof net.minecraft.world.entity.LivingEntity living && living.getHealth() == 37).join(),
                            "watch edit reached the frozen server");
                    var visible = mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                            mc.player.getBoundingBox().inflate(16), entity -> villager.equals(entity.getUUID()));
                    check(visible.size() == 1 && visible.get(0).getHealth() == 37 && visible.get(0).getMaxHealth() == 37,
                            "health and max health synced to client while still frozen");
                    check(WatchClientActions.frozen() && pausedAt == server.overworld().getGameTime(),
                            "simulation still stopped after edit");
                    check(pausedAt == mc.level.getGameTime(), "clock stayed aligned across vanilla time sync");
                    check(onCooldown(mc) && mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()),
                            "watch cooldown stays frozen even after 30 real-time ticks");
                    capture(mc, "07-shared-watch.png");
                    mc.screen.mouseClicked(mc.screen.width / 2.0, 17, 0);
                    advance(650);
                }
                case 19 -> {
                    check(!WatchSessions.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen() && mc.screen == null,
                            "close releases shared watch");
                    check(mc.getSingleplayerServer().overworld().getGameTime() > pausedAt
                            && mc.level.getGameTime() > clientTime && mc.player.tickCount > simulationTicks,
                            "server and client both resumed");
                    check(onCooldown(mc) && mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()),
                            "watch is still cooling down after release");
                    check(!mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction(),
                            "right click during cooldown did not activate the watch");
                    advance(300);
                }
                case 20 -> {
                    check(!WatchSessions.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen(),
                            "right click during cooldown did not start a session");
                    if (onCooldown(mc) || mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get())) return;
                    beginShared(mc);
                    advance(400);
                }
                case 21 -> {
                    check(WatchSessions.frozen(mc.getSingleplayerServer()) && WatchClientActions.frozen(), "reopen shared watch");
                    var server = mc.getSingleplayerServer();
                    server.execute(() -> server.getPlayerList().getPlayers().get(0)
                            .setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
                    advance(650);
                }
                case 22 -> {
                    check(!WatchSessions.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen() && mc.screen == null,
                            "losing the watch auto-releases both ends");
                    if (onCooldown(mc) || mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get())) return;
                    originalTimeout = Config.WATCH_TIMEOUT_SECONDS.get();
                    Config.WATCH_TIMEOUT_SECONDS.set(5);
                    beginShared(mc);
                    advance(450);
                }
                case 23 -> {
                    check(WatchSessions.frozen(mc.getSingleplayerServer()) && WatchClientActions.frozen(),
                            "short session started");
                    advance(5250);
                }
                case 24 -> {
                    restoreSettings(mc);
                    check(!mc.getSingleplayerServer().isPublished(), "test flag restored");
                    check(!WatchSessions.frozen(mc.getSingleplayerServer()) && !WatchClientActions.frozen()
                            && mc.screen == null, "real-time timeout automatically releases both ends");
                    LOG.info("AIR_SHARED_WATCH_PASS useItem packet, clock sync, cooldown and retry, live network, token, non-owner, concurrency, copy, live HP sync=37, release, item loss, timeout");
                    LOG.info("AIR_CLIENT_TEST_PASS models=30 bow=4 helmet music names watch textures");
                    stage = -1;
                    mc.stop();
                }
            }
        }
        catch (Throwable error)
        {
            try { restoreSettings(mc); }
            catch (Exception failure) { error.addSuppressed(failure); }
            LOG.error("AIR_CLIENT_TEST_FAILED stage=" + stage, error);
            stage = -1;
            mc.stop();
        }
    }

    private static void restoreSettings(Minecraft mc) throws Exception
    {
        if (originalTimeout > 0)
        {
            Config.WATCH_TIMEOUT_SECONDS.set(originalTimeout);
            originalTimeout = 0;
        }
        if (sharedMode && mc.getSingleplayerServer() != null) setSharedMode(mc, false);
    }

    /** Change only the isPublished() predicate in the disposable test world.
     * Never call publishServer(), start a LAN pinger, or bind a network port. */
    private static void setSharedMode(Minecraft mc, boolean value) throws Exception
    {
        var server = mc.getSingleplayerServer();
        var publishedPort = server.getClass().getDeclaredField("publishedPort");
        publishedPort.setAccessible(true);
        server.submit(() -> {
            try
            {
                check(publishedPort.getInt(server) == (value ? -1 : 0), "unexpected LAN flag");
                publishedPort.setInt(server, value ? 0 : -1);
            }
            catch (IllegalAccessException e) { throw new AssertionError(e); }
        }).join();
        sharedMode = value;
        check(server.isPublished() == value, "integrated server publication flag");
    }

    private static boolean onCooldown(Minecraft mc)
    {
        var server = mc.getSingleplayerServer();
        UUID owner = mc.player.getUUID();
        return server.submit(() -> server.getPlayerList().getPlayer(owner)
                .getCooldowns().isOnCooldown(RANDOM_WATCH.get())).join();
    }

    private static void beginShared(Minecraft mc)
    {
        var server = mc.getSingleplayerServer();
        UUID owner = mc.player.getUUID();
        check(!onCooldown(mc) && !mc.player.getCooldowns().isOnCooldown(RANDOM_WATCH.get()),
                "watch cooldown expired on both ends");
        server.submit(() -> {
            var player = server.getPlayerList().getPlayer(owner);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_WATCH.get()));
            return null;
        }).join();
        mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RANDOM_WATCH.get()));
        check(mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction(),
                "client sent a real use-item request");
        check(mc.screen == null, "no client-side pause before server confirmation");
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
                .getParticleIcon().getName();
    }

    private static void verifyModels(Minecraft mc)
    {
        var entries = NonNullList.<ItemStack>create();
        ModCreativeTabs.ALL_IS_RANDOM_TAB.fillItemList(entries);
        check(entries.size() == 30, "30 creative entries, got " + entries.size());
        for (var stack : entries)
        {
            BakedModel model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
            check(model != mc.getModelManager().getMissingModel(), "model " + stack);
            check(!model.getParticleIcon().getName().getPath().equals("missingno"), "sprite " + stack);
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
            var name = model.getParticleIcon().getName();
            check(name.getNamespace().equals(AllIsRandom.MODID) && name.getPath().equals(expected),
                    "bow frame at tick " + tick + " got " + name);
            for (var hand : new TransformType[]{TransformType.FIRST_PERSON_LEFT_HAND, TransformType.FIRST_PERSON_RIGHT_HAND,
                    TransformType.THIRD_PERSON_LEFT_HAND, TransformType.THIRD_PERSON_RIGHT_HAND})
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
