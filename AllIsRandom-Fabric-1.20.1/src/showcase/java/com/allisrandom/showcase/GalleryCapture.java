package com.allisrandom.showcase;

import com.allisrandom.AllIsRandom;
import com.allisrandom.client.TimeStopScreen;
import com.allisrandom.registry.ModBlocks;
import com.allisrandom.registry.ModCreativeTabs;
import com.allisrandom.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.impl.client.itemgroup.CreativeGuiExtensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Development-only renderer smoke test. Never included in release jars. */
public final class GalleryCapture implements ClientModInitializer
{
    private int stage;
    private long next;
    private UUID displayCow;
    private final boolean redrawCheck = Boolean.getBoolean("all_is_random.redrawCheck");
    private final long deadline = System.currentTimeMillis() + (redrawCheck ? 600_000L : 240_000L);
    private Path output;
    private RedrawCheck redraw;

    @Override
    public void onInitializeClient()
    {
        output = Path.of(System.getProperty("all_is_random.gallery"));
        if (redrawCheck) output = output.resolve("run-" + System.currentTimeMillis());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc)
    {
        try
        {
            if (System.currentTimeMillis() > deadline) throw new IllegalStateException("Gallery capture timed out at stage " + stage);
            if (stage == 100)
            {
                redraw.tick(mc);
                return;
            }
            if (System.currentTimeMillis() < next) return;
            if (stage == 0 && mc.screen != null && mc.getOverlay() == null)
            {
                AllIsRandom.LOGGER.info("GALLERY_CAPTURE_CREATING_WORLD from {}", mc.screen.getClass().getSimpleName());
                stage++;
                mc.options.pauseOnLostFocus = false;
                mc.options.guiScale().set(3);
                mc.options.renderDistance().set(8);
                mc.options.simulationDistance().set(5);
                mc.options.fov().set(50);
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                mc.getToasts().clear();
                mc.options.bobView().set(false);
                mc.options.entityShadows().set(true);
                mc.options.hideGui = false;
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                mc.createWorldOpenFlows().createFreshLevel("all-is-random-gallery-" + System.currentTimeMillis(),
                        new LevelSettings("All Is Random Gallery", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                                rules, WorldDataConfiguration.DEFAULT), new WorldOptions(1200L, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions());
                return;
            }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
            if (stage == 1)
            {
                stage++;
                mc.setScreen(null);
                var id = mc.player.getUUID();
                mc.getSingleplayerServer().execute(() -> buildScene(mc, id));
                next = System.currentTimeMillis() + 12_000L;
            }
            else if (stage == 2)
            {
                stage++;
                mc.player.setYRot(0);
                mc.player.setXRot(10);
                mc.getToasts().clear();
                CreativeModeInventoryScreen screen = new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true)
                {
                    @Override
                    public void render(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
                    {
                        super.render(graphics, -1000, -1000, partialTick);
                    }
                };
                mc.setScreen(screen);
                ((CreativeGuiExtensions) screen).fabric_nextPage();
                var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
                select.setAccessible(true);
                select.invoke(screen, ModCreativeTabs.ALL_IS_RANDOM_TAB);
                next = System.currentTimeMillis() + 3000L;
            }
            else if (stage == 3)
            {
                capture(mc, "01-creative-inventory.png");
                mc.setScreen(null);
                mc.options.hideGui = true;
                stage++;
                next = System.currentTimeMillis() + 3000L;
            }
            else if (stage == 4)
            {
                capture(mc, "02-items-and-random-block.png");
                if (redrawCheck)
                {
                    redraw = new RedrawCheck(output, displayCow);
                    stage = 100;
                    redraw.tick(mc);
                    return;
                }
                var id = mc.player.getUUID();
                mc.getSingleplayerServer().execute(() -> transformScene(mc, id));
                stage++;
                next = System.currentTimeMillis() + 3000L;
            }
            else if (stage == 5)
            {
                capture(mc, "03-random-shell-results.png");
                mc.options.hideGui = false;
                TimeStopScreen screen = new TimeStopScreen();
                mc.setScreen(screen);
                field(screen, "selected", displayCow);
                field(screen, "selectedName", "Cow");
                field(screen, "menuOpen", true);
                field(screen, "menuX", screen.width / 2 + 40);
                field(screen, "menuY", 65);
                field(screen, "menuWorldPos", new Vec3(0, -59, 1));
                stage++;
                next = System.currentTimeMillis() + 3000L;
            }
            else if (stage == 6)
            {
                capture(mc, "04-pocket-watch-interface.png");
                AllIsRandom.LOGGER.info("GALLERY_CAPTURE_COMPLETE {}", output);
                stage++;
                mc.stop();
            }
        }
        catch (Throwable e)
        {
            if (redraw != null) redraw.fail(e);
            AllIsRandom.LOGGER.error("GALLERY_CAPTURE_FAILED stage=" + stage, e);
            mc.stop();
        }
    }

    private void buildScene(Minecraft mc, UUID id)
    {
        var server = mc.getSingleplayerServer();
        var level = server.overworld();
        var player = server.getPlayerList().getPlayer(id);
        level.setDayTime(6000L);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++)
            level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int x = -5; x <= 5; x++) for (int z = -2; z <= 7; z++)
            level.setBlockAndUpdate(new BlockPos(x, -60, z), Blocks.SMOOTH_QUARTZ.defaultBlockState());
        for (int x = -5; x <= 5; x++) for (int y = -59; y <= -54; y++)
            level.setBlockAndUpdate(new BlockPos(x, y, 6),
                    (x == -5 || x == 5 || y == -54 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
        // A physical display wall contains the actual item models/textures.
        for (int i = 0; i < ModItems.ALL.size(); i++)
        {
            int x = (i % 9) - 4;
            int y = -55 - (i / 9);
            level.setBlockAndUpdate(new BlockPos(x, y, 6), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            ItemFrame frame = new ItemFrame(level, new BlockPos(x, y, 5), Direction.NORTH);
            frame.setItem(new ItemStack(ModItems.ALL.get(i)), false);
            level.addFreshEntity(frame);
        }
        for (int x = -2; x <= 2; x += 2)
            level.setBlockAndUpdate(new BlockPos(x, -59, 1), ModBlocks.RANDOM_BLOCK.defaultBlockState());
        ModBlocks.RANDOM_BLOCK.playerDestroy(level, player, new BlockPos(0, -58, -1),
                ModBlocks.RANDOM_BLOCK.defaultBlockState(), null, ItemStack.EMPTY);
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(-8, -60, -8, 8, -50, 8)))
        {
            drop.setNeverPickUp();
            drop.setUnlimitedLifetime();
        }
        Mob cow = EntityType.COW.create(level);
        cow.moveTo(-3.5, -59, 3, 180, 0);
        cow.setNoAi(true);
        level.addFreshEntity(cow);
        displayCow = cow.getUUID();
        Mob pig = EntityType.PIG.create(level);
        pig.moveTo(3.5, -59, 3, 180, 0);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        player.setGameMode(GameType.CREATIVE);
        player.getInventory().clearContent();
        for (int i = 0; i < 9; i++) player.getInventory().setItem(i, new ItemStack(ModItems.ALL.get(i)));
        player.teleportTo(level, 0.5, -58.0, -7.0, 0, 10);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    private void transformScene(Minecraft mc, UUID id)
    {
        var server = mc.getSingleplayerServer();
        var level = server.overworld();
        var player = server.getPlayerList().getPlayer(id);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.RANDOM_WAND));
        for (int x = -4; x <= 4; x++)
        {
            BlockPos pos = new BlockPos(x, -59, -2);
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            ModItems.RANDOM_WAND.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        }
    }

    private void capture(Minecraft mc, String filename) throws Exception
    {
        Files.createDirectories(output);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget()))
        {
            image.writeToFile(output.resolve(filename));
        }
        AllIsRandom.LOGGER.info("GALLERY_CAPTURE_SAVED {}", filename);
    }

    private static void field(Object object, String name, Object value) throws Exception
    {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }
}
