package com.allisrandom.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

// Time-stop screen for the Random Pocket Watch. isPauseScreen() == true
// engages the vanilla singleplayer pause: level ticks, the player and the
// integrated server all freeze while this screen is open, but rendering and
// mouse input stay alive.
//
// Creature picking is pure geometry: the cursor position is unprojected
// through the camera FOV/basis into a world-space ray, and the nearest
// living (non-player) creature whose bounding box the ray touches is the
// hover target. Left-click selects, right-click opens a desktop-style
// context menu: delete (a real kill) or adjust health / armor / attack via
// a numeric text field applied on the integrated server thread. The
// top-center button releases the time stop; keys are swallowed so freezing
// cannot be escaped accidentally (except while typing in the input box).
public class TimeStopScreen extends Screen
{
    private static final double PICK_RANGE = 64.0D;

    private enum AdjustType { HEALTH, ARMOR, ATTACK }

    private enum MenuOption
    {
        DELETE("gui.all_is_random.timestop_delete", 0xFFFF6060),
        HEALTH("gui.all_is_random.timestop_health", 0xFFE8E8E8),
        ARMOR("gui.all_is_random.timestop_armor", 0xFFE8E8E8),
        ATTACK("gui.all_is_random.timestop_attack", 0xFFE8E8E8),
        CANCEL("gui.all_is_random.timestop_cancel", 0xFFB0B0B0);

        private final String key;
        private final int color;

        MenuOption(String key, int color)
        {
            this.key = key;
            this.color = color;
        }

        private Component label()
        {
            return Component.translatable(this.key);
        }
    }

    private static final MenuOption[] MENU = MenuOption.values();
    private static final int MENU_W = 110;
    private static final int MENU_H = MENU.length * 18 + 4;

    private UUID selected;
    private String selectedName = "";
    private boolean menuOpen;
    private int menuX;
    private int menuY;

    // Numeric adjust popup state.
    private boolean inputOpen;
    private AdjustType adjustType;
    private String adjustCurrent = "";
    private EditBox inputBox;
    private Button confirmButton;
    private Button cancelButton;

    public TimeStopScreen()
    {
        super(Component.translatable("gui.all_is_random.timestop_title"));
    }

    @Override
    public boolean isPauseScreen()
    {
        return true; // freezes the singleplayer world while open
    }

    @Override
    protected void init()
    {
        int bw = 120;
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.all_is_random.timestop_release"),
                        b -> this.minecraft.setScreen(null))
                .bounds(this.width / 2 - bw / 2, 8, bw, 20)
                .build());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (this.inputOpen)
        {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
            {
                this.confirmInput();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE)
            {
                this.closeInput();
                return true;
            }
            if (this.inputBox != null && this.inputBox.keyPressed(keyCode, scanCode, modifiers))
            {
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true; // swallow every key - release only via the button
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers)
    {
        if (this.inputOpen && this.inputBox != null && this.inputBox.charTyped(codePoint, modifiers))
        {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        // Gray veil over the frozen world.
        graphics.fill(0, 0, this.width, this.height, 0x90707078);
        super.render(graphics, mouseX, mouseY, partialTick);

        // Hover feedback: creature name right at the cursor (always correct).
        if (!this.menuOpen && !this.inputOpen)
        {
            Entity hovered = this.pickEntity(mouseX, mouseY);
            if (hovered != null)
            {
                graphics.drawString(this.font, hovered.getName().getString(),
                        mouseX + 10, Math.max(2, mouseY - 8), 0xFFFFFF55);
            }
        }

        // Selected creature line under the release button.
        if (this.selected != null)
        {
            String line = Component.translatable("gui.all_is_random.timestop_selected",
                    this.selectedName).getString();
            graphics.drawCenteredString(this.font, line, this.width / 2, 34, 0xFF55FF55);
        }

        graphics.drawCenteredString(this.font,
                Component.translatable("gui.all_is_random.timestop_hint"),
                this.width / 2, this.height - 22, 0xFFE0E0E0);

        // Numeric adjust popup.
        if (this.inputOpen)
        {
            int pw = 180;
            int px = this.width / 2 - pw / 2;
            int py = this.height / 2 - 50;
            graphics.fill(px, py, px + pw, py + 62, 0xF0181818);
            graphics.renderOutline(px, py, pw, 62, 0xFF909090);
            graphics.drawString(this.font,
                    Component.translatable(this.adjustTitleKey(), this.adjustCurrent),
                    px + 8, py + 8, 0xFFE8E8E8);
        }

        if (this.menuOpen)
        {
            for (int i = 0; i < MENU.length; i++)
            {
                int y0 = this.menuY + 2 + i * 18;
                boolean hovered = mouseX >= this.menuX + 2 && mouseX <= this.menuX + MENU_W - 2
                        && mouseY >= y0 && mouseY <= y0 + 18;
                if (hovered)
                {
                    graphics.fill(this.menuX + 2, y0, this.menuX + MENU_W - 2, y0 + 18, 0x40FFFFFF);
                }
                graphics.drawString(this.font, MENU[i].label(), this.menuX + 6, y0 + 5, MENU[i].color);
            }
            graphics.renderOutline(this.menuX, this.menuY, MENU_W, MENU_H, 0xFF909090);
        }
    }

    private String adjustTitleKey()
    {
        return switch (this.adjustType)
        {
            case HEALTH -> "gui.all_is_random.timestop_input_health";
            case ARMOR -> "gui.all_is_random.timestop_input_armor";
            case ATTACK -> "gui.all_is_random.timestop_input_attack";
        };
    }

    private boolean isOverDelete(double mouseX, double mouseY)
    {
        return this.menuRow(mouseX, mouseY) == 0;
    }

    private int menuRow(double mouseX, double mouseY)
    {
        for (int i = 0; i < MENU.length; i++)
        {
            int y0 = this.menuY + 2 + i * 18;
            if (mouseX >= this.menuX && mouseX <= this.menuX + MENU_W && mouseY >= y0 && mouseY <= y0 + 18)
            {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (this.menuOpen)
        {
            int row = this.menuRow(mouseX, mouseY);
            this.menuOpen = false;
            if (row >= 0)
            {
                switch (MENU[row])
                {
                    case DELETE -> this.killSelected();
                    case HEALTH -> this.openInput(AdjustType.HEALTH);
                    case ARMOR -> this.openInput(AdjustType.ARMOR);
                    case ATTACK -> this.openInput(AdjustType.ATTACK);
                    default -> { }
                }
            }
            return true;
        }
        if (this.inputOpen)
        {
            // Confirm / cancel buttons are normal widgets; everything else is swallowed.
            return super.mouseClicked(mouseX, mouseY, button) || true;
        }
        // Widgets first - the release button must receive its click before
        // the world-picking logic swallows everything.
        if (super.mouseClicked(mouseX, mouseY, button))
        {
            return true;
        }
        if (button == 0)
        {
            Entity e = this.pickEntity(mouseX, mouseY);
            if (e != null)
            {
                this.selected = e.getUUID();
                this.selectedName = e.getName().getString();
            }
            else
            {
                this.selected = null;
                this.selectedName = "";
            }
            return true;
        }
        if (button == 1 && this.selected != null)
        {
            this.menuX = (int) Math.min(mouseX, this.width - MENU_W - 2);
            this.menuY = (int) Math.min(mouseY, this.height - MENU_H - 2);
            this.menuOpen = true;
            return true;
        }
        return true; // time-stopped: swallow every other click
    }

    private Entity findSelected()
    {
        if (this.selected == null || this.minecraft.level == null)
        {
            return null;
        }
        for (Entity e : this.minecraft.level.entitiesForRendering())
        {
            if (this.selected.equals(e.getUUID()) && e instanceof LivingEntity)
            {
                return e;
            }
        }
        return null;
    }

    private void killSelected()
    {
        UUID target = this.selected;
        this.selected = null;
        this.selectedName = "";
        Minecraft mc = this.minecraft;
        MinecraftServer server = mc.getSingleplayerServer();
        ClientLevel level = mc.level;
        if (target == null || server == null || level == null)
        {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        server.execute(() ->
        {
            ServerLevel serverLevel = server.getLevel(dimension);
            if (serverLevel == null)
            {
                return;
            }
            Entity entity = serverLevel.getEntity(target);
            if (entity instanceof LivingEntity living && living.isAlive())
            {
                living.kill(); // a real death: drops, XP and death events all fire
            }
        });
    }

    // ----- numeric adjust popup -----

    private void openInput(AdjustType type)
    {
        Entity e = this.findSelected();
        if (!(e instanceof LivingEntity living))
        {
            return;
        }
        if (type == AdjustType.ATTACK && living.getAttribute(Attributes.ATTACK_DAMAGE) == null)
        {
            this.minecraft.player.displayClientMessage(
                    Component.translatable("gui.all_is_random.timestop_no_attack"), true);
            return;
        }
        this.adjustType = type;
        this.adjustCurrent = switch (type)
        {
            case HEALTH -> String.format("%.1f", living.getMaxHealth());
            case ARMOR -> String.valueOf(living.getArmorValue());
            case ATTACK ->
            {
                AttributeInstance attr = living.getAttribute(Attributes.ATTACK_DAMAGE);
                yield attr == null ? "0" : String.format("%.1f", attr.getBaseValue());
            }
        };
        this.inputOpen = true;
        this.inputBox = new EditBox(this.font, this.width / 2 - 80, this.height / 2 - 32, 160, 16,
                Component.literal("value"));
        this.inputBox.setMaxLength(16);
        this.inputBox.setValue("");
        this.inputBox.setFocused(true);
        this.addRenderableWidget(this.inputBox);
        this.confirmButton = Button.builder(Component.translatable("gui.all_is_random.timestop_confirm"),
                        b -> this.confirmInput())
                .bounds(this.width / 2 - 80, this.height / 2 - 10, 76, 18).build();
        this.cancelButton = Button.builder(Component.translatable("gui.all_is_random.timestop_cancel"),
                        b -> this.closeInput())
                .bounds(this.width / 2 + 4, this.height / 2 - 10, 76, 18).build();
        this.addRenderableWidget(this.confirmButton);
        this.addRenderableWidget(this.cancelButton);
        this.setFocused(this.inputBox);
    }

    private void closeInput()
    {
        this.inputOpen = false;
        if (this.inputBox != null)
        {
            this.removeWidget(this.inputBox);
            this.inputBox = null;
        }
        if (this.confirmButton != null)
        {
            this.removeWidget(this.confirmButton);
            this.confirmButton = null;
        }
        if (this.cancelButton != null)
        {
            this.removeWidget(this.cancelButton);
            this.cancelButton = null;
        }
        this.setFocused(null);
    }

    private void confirmInput()
    {
        String text = this.inputBox == null ? "" : this.inputBox.getValue().trim();
        AdjustType type = this.adjustType;
        this.closeInput();
        double value;
        try
        {
            value = Double.parseDouble(text);
        }
        catch (NumberFormatException e)
        {
            return; // not a number - ignore
        }
        if (type == AdjustType.HEALTH)
        {
            value = Math.min(1024.0D, Math.max(0.5D, value));
        }
        else
        {
            value = Math.min(1024.0D, Math.max(0.0D, value));
        }
        this.applyAdjust(type, value);
    }

    private void applyAdjust(AdjustType type, double value)
    {
        UUID target = this.selected;
        if (target == null)
        {
            return;
        }
        Minecraft mc = this.minecraft;
        MinecraftServer server = mc.getSingleplayerServer();
        ClientLevel level = mc.level;
        if (server == null || level == null)
        {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        server.execute(() ->
        {
            ServerLevel serverLevel = server.getLevel(dimension);
            if (serverLevel == null)
            {
                return;
            }
            Entity entity = serverLevel.getEntity(target);
            if (!(entity instanceof LivingEntity living) || !living.isAlive())
            {
                return;
            }
            switch (type)
            {
                case HEALTH ->
                {
                    AttributeInstance attr = living.getAttribute(Attributes.MAX_HEALTH);
                    if (attr != null)
                    {
                        attr.setBaseValue(value);
                        living.setHealth((float) Math.min(value, living.getMaxHealth()));
                    }
                }
                case ARMOR ->
                {
                    AttributeInstance attr = living.getAttribute(Attributes.ARMOR);
                    if (attr != null)
                    {
                        attr.setBaseValue(value);
                    }
                }
                case ATTACK ->
                {
                    AttributeInstance attr = living.getAttribute(Attributes.ATTACK_DAMAGE);
                    if (attr != null)
                    {
                        attr.setBaseValue(value);
                    }
                }
            }
        });
    }

    /**
     * Ray picking: build the world-space ray through the cursor using the
     * vanilla look vector as the camera basis (no hand-rolled rotation
     * signs), then return the nearest living (non-player) creature whose
     * bounding box the ray touches.
     */
    private Entity pickEntity(double mouseX, double mouseY)
    {
        Minecraft mc = this.minecraft;
        if (mc.level == null || mc.player == null)
        {
            return null;
        }

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 from = camera.getPosition();

        // Camera basis from vanilla's own look vector: no sign mistakes.
        Vec3 forward = mc.player.getViewVector(1.0F).normalize();
        Vec3 worldUp = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-4D)
        {
            right = new Vec3(1.0D, 0.0D, 0.0D); // looking straight up/down
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();

        // Cursor -> NDC -> ray direction through the FOV frustum.
        double nx = mouseX / this.width * 2.0D - 1.0D;   // -1 left .. +1 right
        double ny = 1.0D - mouseY / this.height * 2.0D;  // -1 bottom .. +1 top
        double halfH = Math.tan(Math.toRadians(mc.options.fov().get().floatValue()) / 2.0D);
        double halfW = halfH * ((double) mc.getWindow().getWidth() / (double) mc.getWindow().getHeight());

        Vec3 dir = forward
                .add(right.scale(nx * halfW))
                .add(up.scale(ny * halfH))
                .normalize();
        Vec3 to = from.add(dir.scale(PICK_RANGE));

        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering())
        {
            if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive())
            {
                continue;
            }
            double d = e.distanceToSqr(mc.player);
            if (d >= bestDist)
            {
                continue;
            }
            AABB box = e.getBoundingBox().inflate(0.4D);
            if (box.contains(from) || box.clip(from, to).isPresent())
            {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }
}
