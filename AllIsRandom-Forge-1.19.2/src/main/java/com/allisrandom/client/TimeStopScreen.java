package com.allisrandom.client;

import com.allisrandom.util.EntityAttributeReset;
import com.allisrandom.watch.WatchAction;
import com.allisrandom.watch.WatchNetwork;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// Private worlds use the vanilla singleplayer pause. Shared worlds keep
// networking active and route edits through the server-owned watch session.
// Both paths preserve rendering and mouse input while simulation is frozen.
// The local clipboard is separate from the shared session's server clipboard.
//
// Creature picking is pure geometry: the cursor position is unprojected
// through the camera FOV/basis into a world-space ray, and the nearest
// living (non-player) creature whose bounding box the ray touches is the
// hover target. Left-click selects. Right-click opens a desktop-style
// context menu ANYWHERE (no selection needed): options that operate on a
// creature are grayed out while none is selected. Menu features:
// delete (real kill), adjust health/armor/attack via a numeric field,
// copy (selected creature into a session clipboard as NBT), paste (spawn
// the clipboard creature at the right-clicked world position) and new
// (searchable list of every creature type, spawned at the clicked spot).
// The top-center button releases the time stop.
public class TimeStopScreen extends Screen
{
    private static final double PICK_RANGE = 64.0D;

    private enum AdjustType { HEALTH, ARMOR, ATTACK }

    private enum MenuOption
    {
        DELETE("gui.all_is_random.timestop_delete_menu", 0xFFFF6060),
        COPY("gui.all_is_random.timestop_copy", 0xFFE8E8E8),
        PASTE("gui.all_is_random.timestop_paste", 0xFFE8E8E8),
        ADJUST("gui.all_is_random.timestop_adjust", 0xFFE8E8E8),
        RELATION("gui.all_is_random.timestop_relation", 0xFFE8E8E8),
        REFRESH("gui.all_is_random.timestop_refresh", 0xFFE8E8E8),
        NEW("gui.all_is_random.timestop_new", 0xFFE8E8E8),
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

    // Cascading submenu entries (Windows desktop style): each entry belongs
    // to a parent row of the context menu and opens in a panel beside it.
    private enum SubOption
    {
        KILL(MenuOption.DELETE, "gui.all_is_random.timestop_delete", 0xFFFF6060),
        NOAI(MenuOption.DELETE, "gui.all_is_random.timestop_delete_ai", 0xFFFF6060),
        HEALTH(MenuOption.ADJUST, "gui.all_is_random.timestop_health", 0xFFE8E8E8),
        ARMOR(MenuOption.ADJUST, "gui.all_is_random.timestop_armor", 0xFFE8E8E8),
        ATTACK(MenuOption.ADJUST, "gui.all_is_random.timestop_attack", 0xFFE8E8E8),
        HOSTILE(MenuOption.RELATION, "gui.all_is_random.timestop_relation_hostile", 0xFFFF8080),
        FRIENDLY(MenuOption.RELATION, "gui.all_is_random.timestop_relation_friendly", 0xFF80FF80),
        TAME(MenuOption.RELATION, "gui.all_is_random.timestop_relation_tame", 0xFFE8E8E8);

        private final MenuOption parent;
        private final String key;
        private final int color;

        SubOption(MenuOption parent, String key, int color)
        {
            this.parent = parent;
            this.key = key;
            this.color = color;
        }

        private Component label()
        {
            return Component.translatable(this.key);
        }
    }

    private static final SubOption[] SUBMENU = SubOption.values();
    private static final int SUB_W = 110;

    // Scoreboard team used to make a creature allied with the player. Vanilla
    // combat targeting (TargetingConditions.test) refuses any target that
    // isAlliedTo the attacker - and that check also runs for the revenge path
    // (HurtByTargetGoal) - so a shared team reliably stops a hostile mob from
    // acquiring (or retaliating against) the player.
    private static final String FRIEND_TEAM = "all_is_random_friendly";

    // Spawn popup geometry.
    private static final int SPAWN_W = 170;
    private static final int SPAWN_H = 150;
    private static final int SPAWN_ROW_H = 12;
    private static final int SPAWN_VISIBLE = (SPAWN_H - 30) / SPAWN_ROW_H;

    private static final int DISABLED_COLOR = 0xFF606060;

    // Session creature clipboard (integrated server shares this JVM).
    private static CompoundTag clipboard;
    private static String clipboardName = "";
    private static List<EntityType<?>> spawnTypes;

    private UUID selected;
    private String selectedName = "";
    private boolean menuOpen;
    private int menuX;
    private int menuY;
    private Vec3 menuWorldPos;

    // Open cascading submenu state: the parent row it belongs to plus the
    // panel anchor. Null while the plain context menu is showing.
    private MenuOption openSubmenu;
    private int subX;
    private int subY;

    // Numeric adjust popup state.
    private boolean inputOpen;
    private AdjustType adjustType;
    private String adjustCurrent = "";
    private EditBox inputBox;
    private Button confirmButton;
    private Button cancelButton;

    // Spawn popup state.
    private boolean spawnOpen;
    private EditBox spawnFilterBox;
    private int spawnScroll;

    private final UUID session;
    private boolean canPaste;

    public TimeStopScreen()
    {
        this(null);
    }

    public TimeStopScreen(UUID session)
    {
        super(Component.translatable("gui.all_is_random.timestop_title"));
        this.session = session;
    }

    boolean matches(UUID id) { return id.equals(session); }
    void setCanPaste(boolean value) { canPaste = value; }

    private boolean send(WatchAction action)
    {
        return send(action, "", 0);
    }

    private boolean send(WatchAction action, String typeId, double value)
    {
        if (session == null) return false;
        if (WatchClientActions.owns(session) && this.minecraft.getConnection() != null)
            WatchNetwork.request(new WatchNetwork.Request(session, action, selected, menuWorldPos, typeId, value));
        return true;
    }

    @Override
    public void removed()
    {
        send(WatchAction.RELEASE);
        super.removed();
    }

    @Override
    public boolean isPauseScreen()
    {
        return session == null; // Shared mode must keep server and network tasks running.
    }

    @Override
    protected void init()
    {
        // A resize removes widgets. Avoid leaving an open modal with no controls.
        this.inputOpen = this.spawnOpen = this.menuOpen = false;
        this.openSubmenu = null;
        int bw = 120;
        this.addRenderableWidget(new Button(this.width / 2 - bw / 2, 8, bw, 20,
                Component.translatable("gui.all_is_random.timestop_release"), b -> this.minecraft.setScreen(null)));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (this.menuOpen)
        {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE)
            {
                if (this.openSubmenu != null)
                {
                    this.openSubmenu = null;
                }
                else
                {
                    this.menuOpen = false;
                }
            }
            return true;
        }
        if (this.spawnOpen)
        {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE)
            {
                this.closeSpawnPopup();
                return true;
            }
            if (this.spawnFilterBox != null && this.spawnFilterBox.keyPressed(keyCode, scanCode, modifiers))
            {
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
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
        if (session != null && keyCode == GLFW.GLFW_KEY_ESCAPE) this.minecraft.setScreen(null);
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers)
    {
        if (this.spawnOpen && this.spawnFilterBox != null && this.spawnFilterBox.charTyped(codePoint, modifiers))
        {
            return true;
        }
        if (this.inputOpen && this.inputBox != null && this.inputBox.charTyped(codePoint, modifiers))
        {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta)
    {
        if (this.spawnOpen && isOverSpawnList(mouseX, mouseY))
        {
            int maxScroll = Math.max(0, filteredSpawnList().size() - SPAWN_VISIBLE);
            this.spawnScroll = Math.max(0, Math.min(maxScroll, this.spawnScroll - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private boolean isOverSpawnList(double mouseX, double mouseY)
    {
        int px = this.width / 2 - SPAWN_W / 2;
        int py = this.height / 2 - 70;
        return mouseX >= px && mouseX <= px + SPAWN_W && mouseY >= py + 22 && mouseY < py + 22 + SPAWN_VISIBLE * SPAWN_ROW_H;
    }

    private boolean optionEnabled(MenuOption option)
    {
        return switch (option)
        {
            case DELETE, COPY, ADJUST, REFRESH -> this.selected != null;
            case PASTE -> session == null ? clipboard != null : canPaste;
            case RELATION ->
            {
                Entity e = this.findSelected();
                yield e instanceof Mob;
            }
            case NEW, CANCEL -> true;
        };
    }

    @Override
    public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick)
    {
        // Gray veil over the frozen world.
        fill(graphics, 0, 0, this.width, this.height, 0x90707078);

        // Hover feedback: creature name right at the cursor (always correct).
        if (!this.menuOpen && !this.inputOpen && !this.spawnOpen)
        {
            Entity hovered = this.pickEntity(mouseX, mouseY);
            if (hovered != null)
            {
                drawString(graphics, this.font, hovered.getName().getString(),
                        mouseX + 10, Math.max(2, mouseY - 8), 0xFFFFFF55);
            }
        }

        // Selected creature line under the release button.
        if (this.selected != null)
        {
            String line = Component.translatable("gui.all_is_random.timestop_selected",
                    this.selectedName).getString();
            drawCenteredString(graphics, this.font, line, this.width / 2, 34, 0xFF55FF55);
        }

        drawCenteredString(graphics, this.font,
                Component.translatable("gui.all_is_random.timestop_hint"),
                this.width / 2, this.height - 35, 0xFFE0E0E0);

        // Numeric adjust popup.
        if (this.inputOpen)
        {
            int pw = 180;
            int px = this.width / 2 - pw / 2;
            int py = this.height / 2 - 50;
            fill(graphics, px, py, px + pw, py + 62, 0xF0181818);
            renderOutline(graphics, px, py, pw, 62, 0xFF909090);
            drawString(graphics, this.font,
                    Component.translatable(this.adjustTitleKey(), this.adjustCurrent),
                    px + 8, py + 8, 0xFFE8E8E8);
        }

        // Spawn popup: filter box (widget) + scrollable creature list.
        if (this.spawnOpen)
        {
            int px = this.width / 2 - SPAWN_W / 2;
            int py = this.height / 2 - 70;
            fill(graphics, px, py, px + SPAWN_W, py + SPAWN_H, 0xF0181818);
            renderOutline(graphics, px, py, SPAWN_W, SPAWN_H, 0xFF909090);
            List<EntityType<?>> filtered = filteredSpawnList();
            int listTop = py + 22;
            for (int row = 0; row < SPAWN_VISIBLE; row++)
            {
                int index = this.spawnScroll + row;
                if (index >= filtered.size())
                {
                    break;
                }
                int y0 = listTop + row * SPAWN_ROW_H;
                boolean hovered = mouseX >= px + 2 && mouseX <= px + SPAWN_W - 2
                        && mouseY >= y0 && mouseY < y0 + SPAWN_ROW_H;
                if (hovered)
                {
                    fill(graphics, px + 2, y0, px + SPAWN_W - 2, y0 + SPAWN_ROW_H, 0x40FFFFFF);
                }
                drawString(graphics, this.font, filtered.get(index).getDescription().getString(),
                        px + 6, y0 + 2, 0xFFE8E8E8);
            }
            int maxScroll = Math.max(0, filtered.size() - SPAWN_VISIBLE);
            drawString(graphics, this.font, (this.spawnScroll + 1) + "/" + (maxScroll + 1),
                    px + SPAWN_W - 30, py + SPAWN_H - 12, 0xFF808080);
        }

        // Draw the text fields and confirmation buttons above the popup fill.

        if (this.menuOpen)
        {
            fill(graphics, this.menuX, this.menuY, this.menuX + MENU_W, this.menuY + MENU_H, 0xF0181818);
            for (int i = 0; i < MENU.length; i++)
            {
                int y0 = this.menuY + 2 + i * 18;
                boolean enabled = optionEnabled(MENU[i]);
                boolean hovered = enabled && mouseX >= this.menuX + 2 && mouseX <= this.menuX + MENU_W - 2
                        && mouseY >= y0 && mouseY < y0 + 18;
                if (hovered)
                {
                    fill(graphics, this.menuX + 2, y0, this.menuX + MENU_W - 2, y0 + 18, 0x40FFFFFF);
                }
                drawString(graphics, this.font, MENU[i].label(), this.menuX + 6, y0 + 5,
                        enabled ? MENU[i].color : DISABLED_COLOR);
                if (hasSubmenu(MENU[i]))
                {
                    // Desktop-style hint: this row opens a cascading submenu.
                    drawString(graphics, this.font, ">", this.menuX + MENU_W - 12, y0 + 5,
                            enabled ? 0xFF909090 : DISABLED_COLOR);
                }
            }
            renderOutline(graphics, this.menuX, this.menuY, MENU_W, MENU_H, 0xFF909090);
        }

        if (this.menuOpen && this.openSubmenu != null)
        {
            int rows = 0;
            for (SubOption s : SUBMENU)
            {
                if (s.parent == this.openSubmenu)
                {
                    rows++;
                }
            }
            int subH = rows * 18 + 4;
            fill(graphics, this.subX, this.subY, this.subX + SUB_W, this.subY + subH, 0xF0181818);
            int row = 0;
            for (SubOption s : SUBMENU)
            {
                if (s.parent != this.openSubmenu)
                {
                    continue;
                }
                int y0 = this.subY + 2 + row * 18;
                boolean enabled = this.subEnabled(s);
                boolean hovered = enabled && mouseX >= this.subX + 2 && mouseX <= this.subX + SUB_W - 2
                        && mouseY >= y0 && mouseY < y0 + 18;
                if (hovered)
                {
                    fill(graphics, this.subX + 2, y0, this.subX + SUB_W - 2, y0 + 18, 0x40FFFFFF);
                }
                drawString(graphics, this.font, s.label(), this.subX + 6, y0 + 5,
                        enabled ? s.color : DISABLED_COLOR);
                row++;
            }
            renderOutline(graphics, this.subX, this.subY, SUB_W, subH, 0xFF909090);
        }
        // Draw widgets over the panel, or its nearly opaque fill covers them.
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static void renderOutline(PoseStack stack, int x, int y, int width, int height, int color)
    {
        fill(stack, x, y, x + width, y + 1, color);
        fill(stack, x, y + height - 1, x + width, y + height, color);
        fill(stack, x, y + 1, x + 1, y + height - 1, color);
        fill(stack, x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    private List<EntityType<?>> filteredSpawnList()
    {
        if (spawnTypes == null)
        {
            List<EntityType<?>> list = new ArrayList<>();
            for (EntityType<?> type : Registry.ENTITY_TYPE)
            {
                if (type.getCategory() != MobCategory.MISC && type.canSummon())
                {
                    list.add(type);
                }
            }
            list.sort(Comparator.comparing((EntityType<?> t) -> t.getDescription().getString()));
            spawnTypes = list;
        }
        String filter = this.spawnFilterBox == null ? "" : this.spawnFilterBox.getValue().trim();
        List<EntityType<?>> out = new ArrayList<>();
        for (EntityType<?> type : spawnTypes)
        {
            if (filter.isEmpty() || type.getDescription().getString().contains(filter))
            {
                out.add(type);
            }
        }
        return out;
    }

    private void openSpawnPopup()
    {
        this.spawnOpen = true;
        this.spawnScroll = 0;
        this.spawnFilterBox = new EditBox(this.font, this.width / 2 - SPAWN_W / 2 + 5,
                this.height / 2 - 70 + 5, SPAWN_W - 10, 14, Component.empty());
        this.spawnFilterBox.setMaxLength(32);
        String hint = Component.translatable("gui.all_is_random.timestop_filter").getString();
        this.spawnFilterBox.setSuggestion(hint);
        this.spawnFilterBox.setResponder(text -> {
            this.spawnScroll = 0;
            this.spawnFilterBox.setSuggestion(text.isEmpty() ? hint : null);
        });
        this.spawnFilterBox.setFocus(true);
        this.addRenderableWidget(this.spawnFilterBox);
        this.setFocused(this.spawnFilterBox);
    }

    private void closeSpawnPopup()
    {
        this.spawnOpen = false;
        if (this.spawnFilterBox != null)
        {
            this.removeWidget(this.spawnFilterBox);
            this.spawnFilterBox = null;
        }
        this.setFocused(null);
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

    private int menuRow(double mouseX, double mouseY)
    {
        for (int i = 0; i < MENU.length; i++)
        {
            int y0 = this.menuY + 2 + i * 18;
            if (mouseX >= this.menuX && mouseX <= this.menuX + MENU_W && mouseY >= y0 && mouseY < y0 + 18)
            {
                return i;
            }
        }
        return -1;
    }

    private static boolean hasSubmenu(MenuOption option)
    {
        for (SubOption s : SUBMENU)
        {
            if (s.parent == option)
            {
                return true;
            }
        }
        return false;
    }

    /** Submenu entry under the cursor, or null when outside the panel. */
    private SubOption subOptionAt(double mouseX, double mouseY)
    {
        int row = 0;
        for (SubOption s : SUBMENU)
        {
            if (s.parent != this.openSubmenu)
            {
                continue;
            }
            int y0 = this.subY + 2 + row * 18;
            if (mouseX >= this.subX && mouseX <= this.subX + SUB_W && mouseY >= y0 && mouseY < y0 + 18)
            {
                return s;
            }
            row++;
        }
        return null;
    }

    /** Anchor the submenu panel beside the clicked parent row (desktop style). */
    private void openSubmenuFor(MenuOption option, int rowIndex)
    {
        int rows = 0;
        for (SubOption s : SUBMENU)
        {
            if (s.parent == option)
            {
                rows++;
            }
        }
        int subH = rows * 18 + 4;
        int x = this.menuX + MENU_W - 2;
        if (x + SUB_W > this.width - 2)
        {
            x = this.menuX - SUB_W + 2; // near the right screen edge: flip left
        }
        int y = this.menuY + 2 + rowIndex * 18;
        y = Math.min(y, this.height - 2 - subH);
        y = Math.max(y, 2);
        this.subX = x;
        this.subY = y;
        this.openSubmenu = option;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (this.spawnOpen)
        {
            if (this.spawnFilterBox != null && this.spawnFilterBox.isMouseOver(mouseX, mouseY))
            {
                this.setFocused(this.spawnFilterBox);
                this.spawnFilterBox.mouseClicked(mouseX, mouseY, button);
                return true;
            }
            if (isOverSpawnList(mouseX, mouseY) && button == 0)
            {
                List<EntityType<?>> filtered = filteredSpawnList();
                int index = this.spawnScroll + (int) ((mouseY - (this.height / 2 - 70 + 22)) / SPAWN_ROW_H);
                if (index >= 0 && index < filtered.size())
                {
                    this.spawnCreature(filtered.get(index));
                }
                this.closeSpawnPopup();
                return true;
            }
            this.closeSpawnPopup();
            return true;
        }
        if (this.menuOpen)
        {
            // Submenu rows win over everything else.
            if (this.openSubmenu != null)
            {
                SubOption sub = this.subOptionAt(mouseX, mouseY);
                if (sub != null)
                {
                    this.menuOpen = false;
                    this.openSubmenu = null;
                    if (this.subEnabled(sub))
                    {
                        this.runSubOption(sub);
                    }
                    return true;
                }
            }
            boolean insideMenu = mouseX >= this.menuX && mouseX <= this.menuX + MENU_W
                    && mouseY >= this.menuY && mouseY <= this.menuY + MENU_H;
            if (!insideMenu)
            {
                // Click outside both panels: desktop menus close.
                this.menuOpen = false;
                this.openSubmenu = null;
                return true;
            }
            int row = this.menuRow(mouseX, mouseY);
            if (row < 0)
            {
                // Click on the panel padding: also closes.
                this.menuOpen = false;
                this.openSubmenu = null;
                return true;
            }
            MenuOption option = MENU[row];
            if (hasSubmenu(option))
            {
                // Parent row: toggle its cascading submenu, menu stays open.
                if (this.openSubmenu == option)
                {
                    this.openSubmenu = null;
                }
                else if (optionEnabled(option))
                {
                    this.openSubmenuFor(option, row);
                }
                return true;
            }
            this.menuOpen = false;
            this.openSubmenu = null;
            if (optionEnabled(option))
            {
                switch (option)
                {
                    case COPY -> this.copySelected();
                    case PASTE -> this.pasteClipboard();
                    case REFRESH -> this.resetSelected();
                    case NEW -> this.openSpawnPopup();
                    default -> { }
                }
            }
            return true;
        }
        if (this.inputOpen)
        {
            // Confirm / cancel buttons are normal widgets; everything else is swallowed.
            super.mouseClicked(mouseX, mouseY, button);
            return true;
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
        if (button == 1)
        {
            this.menuX = (int) Math.min(mouseX, this.width - MENU_W - 2);
            this.menuY = (int) Math.min(mouseY, this.height - MENU_H - 2);
            this.menuWorldPos = this.rayWorldPos(mouseX, mouseY);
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
        boolean shared = send(WatchAction.KILL);
        this.selected = null;
        this.selectedName = "";
        if (shared) return;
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

    private void deleteAI()
    {
        if (send(WatchAction.NOAI)) return;
        UUID target = this.selected;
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
            if (entity instanceof Mob mob && mob.isAlive())
            {
                // Vanilla NoAI flag: no movement, no targeting, no look
                // control - and it persists through the "NoAI" NBT tag.
                mob.setNoAi(true);
            }
        });
    }

    private void resetSelected()
    {
        if (send(WatchAction.REFRESH)) return;
        UUID target = this.selected;
        Minecraft mc = this.minecraft;
        MinecraftServer server = mc.getSingleplayerServer();
        ClientLevel level = mc.level;
        if (target == null || server == null || level == null)
        {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        UUID playerId = mc.player.getUUID();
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
            // Attributes (base values plus every modifier) back to the type's
            // fresh-spawn defaults, across the whole attribute registry.
            EntityAttributeReset.reset(living);
            // Full health (max health itself was just reset above).
            living.setHealth(living.getMaxHealth());
            // Clean body: no potion effects, no fire, no freeze, no fall.
            living.removeAllEffects();
            living.clearFire();
            living.setTicksFrozen(0);
            living.setAirSupply(living.getMaxAirSupply());
            living.setInvulnerable(false);
            living.fallDistance = 0.0F;
            // Clean mind: AI restored, no target, no anger, no revenge, no team.
            if (living instanceof Mob mob)
            {
                mob.setNoAi(false);
                if (mob instanceof NeutralMob neutral)
                {
                    neutral.stopBeingAngry();
                }
                else
                {
                    mob.setTarget(null);
                    mob.setLastHurtByMob(null);
                }
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (player != null)
                {
                    leaveFriendlyTeam(mob, player, serverLevel.getScoreboard());
                }
            }
            showMessage(mc, server, level, Component.translatable(
                    "gui.all_is_random.timestop_refreshed",
                    living.getName().getString()));
        });
    }

    // ----- copy / paste -----

    private void copySelected()
    {
        if (send(WatchAction.COPY)) return;
        UUID target = this.selected;
        String name = this.selectedName;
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
            if (entity == null)
            {
                return;
            }
            CompoundTag tag = new CompoundTag();
            entity.saveWithoutId(tag);
            tag.putString("id", EntityType.getKey(entity.getType()).toString());
            // saveWithoutId always writes "UUID" and the source entity keeps it
            // reserved: addFreshEntity silently returns false ("UUID of added
            // entity already exists") when a pasted copy reuses it. The paste
            // must mint a fresh identity instead.
            tag.remove("UUID");
            runOnClient(mc, server, level, () ->
            {
                clipboard = tag;
                clipboardName = name;
                mc.player.displayClientMessage(Component.translatable(
                        "gui.all_is_random.timestop_copied", name), true);
            });
        });
    }

    private void pasteClipboard()
    {
        if (send(WatchAction.PASTE)) return;
        CompoundTag tag = clipboard;
        Vec3 pos = this.menuWorldPos;
        if (tag == null || pos == null)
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
        String id = tag.getString("id");
        String name = clipboardName;
        // The saved position must never win over the ray-cast placement.
        CompoundTag copy = tag.copy();
        copy.remove("Pos");
        copy.remove("UUID"); // fresh identity - a live source would collide
        ResourceKey<Level> dimension = level.dimension();
        server.execute(() ->
        {
            ServerLevel serverLevel = server.getLevel(dimension);
            if (serverLevel == null)
            {
                return;
            }
            try
            {
                Optional<EntityType<?>> type = Registry.ENTITY_TYPE
                        .getOptional(new ResourceLocation(id));
                if (type.isEmpty())
                {
                    throw new IllegalStateException("unknown entity type " + id);
                }
                // Fully deterministic path: create, load our own NBT, place
                // at the ray position, add exactly once.
                Entity entity = type.get().create(serverLevel);
                if (entity == null)
                {
                    throw new IllegalStateException("entity type cannot be created");
                }
                entity.load(copy);
                entity.moveTo(pos.x, pos.y, pos.z, entity.getYRot(), entity.getXRot());
                if (!serverLevel.addFreshEntity(entity))
                {
                    // The level refused the entity (e.g. duplicate UUID) -
                    // surface it instead of failing silently.
                    throw new IllegalStateException("level rejected the entity");
                }
                showMessage(mc, server, level, Component.translatable(
                        "gui.all_is_random.timestop_pasted", name));
            }
            catch (Exception e)
            {
                showMessage(mc, server, level, Component.translatable(
                        "gui.all_is_random.timestop_paste_failed"));
            }
        });
    }

    // ----- cascading submenu actions -----

    private boolean subEnabled(SubOption option)
    {
        Entity e = this.findSelected();
        return switch (option)
        {
            case KILL -> this.selected != null;
            case NOAI -> e instanceof Mob;
            case HEALTH, ARMOR, ATTACK -> this.selected != null;
            case HOSTILE, FRIENDLY -> e instanceof Mob;
            case TAME -> e instanceof TamableAnimal tameable && !tameable.isTame();
        };
    }

    private void runSubOption(SubOption option)
    {
        switch (option)
        {
            case KILL -> this.killSelected();
            case NOAI -> this.deleteAI();
            case HEALTH -> this.openInput(AdjustType.HEALTH);
            case ARMOR -> this.openInput(AdjustType.ARMOR);
            case ATTACK -> this.openInput(AdjustType.ATTACK);
            case HOSTILE, FRIENDLY, TAME -> this.applyRelation(option);
        }
    }

    private void applyRelation(SubOption option)
    {
        if (send(WatchAction.valueOf(option.name()))) return;
        UUID target = this.selected;
        Minecraft mc = this.minecraft;
        MinecraftServer server = mc.getSingleplayerServer();
        ClientLevel level = mc.level;
        if (target == null || server == null || level == null)
        {
            return;
        }
        String name = this.selectedName;
        ResourceKey<Level> dimension = level.dimension();
        UUID playerId = mc.player.getUUID();
        server.execute(() ->
        {
            ServerLevel serverLevel = server.getLevel(dimension);
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (serverLevel == null || player == null)
            {
                return;
            }
            Entity entity = serverLevel.getEntity(target);
            if (!(entity instanceof Mob mob) || !mob.isAlive())
            {
                return;
            }
            boolean changed = false;
            switch (option)
            {
                case HOSTILE ->
                {
                    leaveFriendlyTeam(mob, player, serverLevel.getScoreboard());
                    mob.setTarget(player);
                    changed = true;
                }
                case FRIENDLY ->
                {
                    // stopBeingAngry clears target, revenge memory and the
                    // persistent anger timer in one call; the shared team then
                    // blocks both target acquisition and retaliation.
                    if (mob instanceof NeutralMob neutral)
                    {
                        neutral.stopBeingAngry();
                    }
                    else
                    {
                        mob.setTarget(null);
                        mob.setLastHurtByMob(null);
                    }
                    joinFriendlyTeam(mob, player, serverLevel.getScoreboard());
                    changed = true;
                }
                case TAME ->
                {
                    if (mob instanceof TamableAnimal tameable && !tameable.isTame())
                    {
                        tameable.tame(player);
                        changed = true;
                    }
                }
                default -> { }
            }
            if (changed)
            {
                String key = switch (option)
                {
                    case HOSTILE -> "gui.all_is_random.timestop_relation_hostile_done";
                    case FRIENDLY -> "gui.all_is_random.timestop_relation_friendly_done";
                    default -> "gui.all_is_random.timestop_relation_tame_done";
                };
                showMessage(mc, server, level, Component.translatable(key, name));
            }
        });
    }

    private static void joinFriendlyTeam(Mob mob, ServerPlayer player, Scoreboard scoreboard)
    {
        // Prefer the player's existing team (never yank them out of a custom
        // one); otherwise create our own team and put the player on it.
        PlayerTeam team = scoreboard.getPlayersTeam(player.getScoreboardName());
        if (team == null)
        {
            team = scoreboard.getPlayerTeam(FRIEND_TEAM);
            if (team == null)
            {
                team = scoreboard.addPlayerTeam(FRIEND_TEAM);
            }
            scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        }
        scoreboard.addPlayerToTeam(mob.getScoreboardName(), team);
    }

    private static void leaveFriendlyTeam(Mob mob, ServerPlayer player, Scoreboard scoreboard)
    {
        PlayerTeam team = scoreboard.getPlayersTeam(mob.getScoreboardName());
        if (team == null)
        {
            return;
        }
        PlayerTeam playerTeam = scoreboard.getPlayersTeam(player.getScoreboardName());
        if (FRIEND_TEAM.equals(team.getName()) || team == playerTeam)
        {
            scoreboard.removePlayerFromTeam(mob.getScoreboardName(), team);
        }
    }

    private void spawnCreature(EntityType<?> type)
    {
        if (send(WatchAction.SPAWN, EntityType.getKey(type).toString(), 0)) return;
        Vec3 pos = this.menuWorldPos;
        if (pos == null)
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
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(type).toString());
        ResourceKey<Level> dimension = level.dimension();
        server.execute(() ->
        {
            ServerLevel serverLevel = server.getLevel(dimension);
            if (serverLevel == null)
            {
                return;
            }
            try
            {
                Entity spawned = EntityType.loadEntityRecursive(tag, serverLevel, entity ->
                {
                    entity.moveTo(pos.x, pos.y, pos.z, entity.getYRot(), entity.getXRot());
                    return entity;
                });
                if (spawned != null && serverLevel.addFreshEntity(spawned))
                {
                    showMessage(mc, server, level, Component.translatable(
                            "gui.all_is_random.timestop_spawned",
                            type.getDescription()));
                }
            }
            catch (Exception ignored)
            {
                // Some abstract entity types cannot be constructed - skip.
            }
        });
    }

    private static void runOnClient(Minecraft minecraft, MinecraftServer server,
                                    ClientLevel level, Runnable action)
    {
        minecraft.execute(() ->
        {
            // A callback can finish after the player disconnects or changes worlds.
            if (minecraft.getSingleplayerServer() == server && minecraft.level == level
                    && minecraft.player != null)
            {
                action.run();
            }
        });
    }

    private static void showMessage(Minecraft minecraft, MinecraftServer server,
                                    ClientLevel level, Component message)
    {
        runOnClient(minecraft, server, level,
                () -> minecraft.player.displayClientMessage(message, true));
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
        this.inputBox.setFocus(true);
        this.addRenderableWidget(this.inputBox);
        this.confirmButton = new Button(this.width / 2 - 80, this.height / 2 - 10, 76, 18,
                Component.translatable("gui.all_is_random.timestop_confirm"), b -> this.confirmInput());
        this.cancelButton = new Button(this.width / 2 + 4, this.height / 2 - 10, 76, 18,
                Component.translatable("gui.all_is_random.timestop_cancel"), b -> this.closeInput());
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
        if (!Double.isFinite(value))
        {
            return; // NaN and infinity must never enter saved entity attributes.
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
        if (send(WatchAction.valueOf(type.name()), "", value)) return;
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

    // ----- world-space ray helpers -----

    /**
     * World-space direction of the cursor ray. Primary source: the render
     * matrices captured from the actual frame - the inverse projection
     * encodes the true FOV/aspect/zoom/modifiers, so the ray matches the
     * pixels exactly. Sanity-checked against the vanilla look vector at the
     * screen center; falls back to the FOV-basis approximation if the
     * capture is unavailable or nonsensical.
     */
    private Vec3 cursorWorldDir(double mouseX, double mouseY)
    {
        Minecraft mc = this.minecraft;
        if (mc.player == null)
        {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        double nx = mouseX / this.width * 2.0D - 1.0D;   // -1 left .. +1 right
        double ny = 1.0D - mouseY / this.height * 2.0D;  // -1 bottom .. +1 top
        if (TimeStopCapture.valid())
        {
            Vec3 matrixCenter = TimeStopCapture.rayFromNdc(0.0D, 0.0D);
            Vec3 look = new Vec3(mc.gameRenderer.getMainCamera().getLookVector()).normalize();
            if (matrixCenter != null && matrixCenter.dot(look) > 0.98D)
            {
                Vec3 dir = TimeStopCapture.rayFromNdc(nx, ny);
                if (dir != null)
                {
                    return dir;
                }
            }
        }
        return this.legacyRayDir(nx, ny);
    }

    /** FOV-basis fallback (approximate): used only if matrix capture fails. */
    private Vec3 legacyRayDir(double nx, double ny)
    {
        Minecraft mc = this.minecraft;
        Vec3 forward = new Vec3(mc.gameRenderer.getMainCamera().getLookVector()).normalize();
        Vec3 worldUp = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-4D)
        {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        double halfH = Math.tan(Math.toRadians(mc.options.fov().get().floatValue()) / 2.0D);
        double halfW = halfH * ((double) mc.getWindow().getWidth() / (double) mc.getWindow().getHeight());
        return forward
                .add(right.scale(nx * halfW))
                .add(up.scale(ny * halfH))
                .normalize();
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

        Vec3 from = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 dir = this.cursorWorldDir(mouseX, mouseY);
        Vec3 to = from.add(dir.scale(PICK_RANGE));

        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering())
        {
            if (e instanceof Player || !(e instanceof LivingEntity) || !e.isAlive())
            {
                continue;
            }
            AABB box = e.getBoundingBox().inflate(0.4D);
            double d = box.contains(from) ? 0.0D
                    : box.clip(from, to).map(from::distanceToSqr).orElse(Double.POSITIVE_INFINITY);
            if (d < bestDist)
            {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    /**
     * World position under the cursor: ray-cast the cursor ray into the
     * terrain; if nothing is hit, use a point 8 blocks along the ray.
     */
    private Vec3 rayWorldPos(double mouseX, double mouseY)
    {
        Minecraft mc = this.minecraft;
        if (mc.level == null || mc.player == null)
        {
            return null;
        }
        Vec3 from = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 dir = this.cursorWorldDir(mouseX, mouseY);
        Vec3 to = from.add(dir.scale(PICK_RANGE));
        BlockHitResult hit = mc.level.clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS)
        {
            return hit.getLocation();
        }
        return from.add(dir.scale(8.0D));
    }
}
