package com.allisrandom.client;

import com.allisrandom.watch.WatchAction;
import com.allisrandom.watch.WatchEditor;
import com.allisrandom.watch.WatchNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

// Time-stop screen for the Random Pocket Watch. isPauseScreen() == true
// engages the vanilla singleplayer pause: level ticks, the player and the
// integrated server all freeze while this screen is open, but rendering and
// mouse input stay alive.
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

    // Spawn popup geometry.
    private static final int SPAWN_W = 170;
    private static final int SPAWN_H = 150;
    private static final int SPAWN_ROW_H = 12;
    private static final int SPAWN_VISIBLE = (SPAWN_H - 30) / SPAWN_ROW_H;

    private static final int DISABLED_COLOR = 0xFF606060;

    private final UUID session;
    private final WatchEditor localEditor;
    private boolean hasCopy;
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

    public TimeStopScreen()
    {
        this(null);
    }

    public TimeStopScreen(UUID session)
    {
        super(Component.translatable("gui.all_is_random.timestop_title"));
        this.session = session;
        this.localEditor = session == null ? new WatchEditor() : null;
    }

    boolean isSession(UUID other) { return other.equals(session); }
    void copied() { hasCopy = true; }

    @Override
    public void removed()
    {
        if (session != null && WatchClientActions.frozen() && minecraft.getConnection() != null)
            submit(WatchAction.RELEASE, "", 0);
        super.removed();
    }

    @Override
    public boolean isPauseScreen()
    {
        return session == null; // shared sessions are controlled by the server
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
        return true; // swallow every key - release only via the button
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
        return mouseX >= px && mouseX <= px + SPAWN_W && mouseY >= py + 22 && mouseY <= py + SPAWN_H;
    }

    private boolean optionEnabled(MenuOption option)
    {
        return switch (option)
        {
            case DELETE, COPY, ADJUST, REFRESH -> this.selected != null;
            case PASTE -> hasCopy;
            case RELATION ->
            {
                Entity e = this.findSelected();
                yield e instanceof Mob;
            }
            case NEW, CANCEL -> true;
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        // Gray veil over the frozen world.
        graphics.fill(0, 0, this.width, this.height, 0x90707078);

        // Hover feedback: creature name right at the cursor (always correct).
        if (!this.menuOpen && !this.inputOpen && !this.spawnOpen)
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

        // Spawn popup: filter box (widget) + scrollable creature list.
        if (this.spawnOpen)
        {
            int px = this.width / 2 - SPAWN_W / 2;
            int py = this.height / 2 - 70;
            graphics.fill(px, py, px + SPAWN_W, py + SPAWN_H, 0xF0181818);
            graphics.renderOutline(px, py, SPAWN_W, SPAWN_H, 0xFF909090);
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
                    graphics.fill(px + 2, y0, px + SPAWN_W - 2, y0 + SPAWN_ROW_H, 0x40FFFFFF);
                }
                graphics.drawString(this.font, filtered.get(index).getDescription().getString(),
                        px + 6, y0 + 2, 0xFFE8E8E8);
            }
            int maxScroll = Math.max(0, filtered.size() - SPAWN_VISIBLE);
            graphics.drawString(this.font, (this.spawnScroll + 1) + "/" + (maxScroll + 1),
                    px + SPAWN_W - 30, py + SPAWN_H - 12, 0xFF808080);
        }

        // Draw the text fields and confirmation buttons above the popup fill.
        super.render(graphics, mouseX, mouseY, partialTick);

        if (this.menuOpen)
        {
            graphics.fill(this.menuX, this.menuY, this.menuX + MENU_W, this.menuY + MENU_H, 0xF0181818);
            for (int i = 0; i < MENU.length; i++)
            {
                int y0 = this.menuY + 2 + i * 18;
                boolean enabled = optionEnabled(MENU[i]);
                boolean hovered = enabled && mouseX >= this.menuX + 2 && mouseX <= this.menuX + MENU_W - 2
                        && mouseY >= y0 && mouseY <= y0 + 18;
                if (hovered)
                {
                    graphics.fill(this.menuX + 2, y0, this.menuX + MENU_W - 2, y0 + 18, 0x40FFFFFF);
                }
                graphics.drawString(this.font, MENU[i].label(), this.menuX + 6, y0 + 5,
                        enabled ? MENU[i].color : DISABLED_COLOR);
                if (hasSubmenu(MENU[i]))
                {
                    // Desktop-style hint: this row opens a cascading submenu.
                    graphics.drawString(this.font, ">", this.menuX + MENU_W - 12, y0 + 5,
                            enabled ? 0xFF909090 : DISABLED_COLOR);
                }
            }
            graphics.renderOutline(this.menuX, this.menuY, MENU_W, MENU_H, 0xFF909090);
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
            graphics.fill(this.subX, this.subY, this.subX + SUB_W, this.subY + subH, 0xF0181818);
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
                        && mouseY >= y0 && mouseY <= y0 + 18;
                if (hovered)
                {
                    graphics.fill(this.subX + 2, y0, this.subX + SUB_W - 2, y0 + 18, 0x40FFFFFF);
                }
                graphics.drawString(this.font, s.label(), this.subX + 6, y0 + 5,
                        enabled ? s.color : DISABLED_COLOR);
                row++;
            }
            graphics.renderOutline(this.subX, this.subY, SUB_W, subH, 0xFF909090);
        }
    }

    private List<EntityType<?>> filteredSpawnList()
    {
        if (spawnTypes == null)
        {
            List<EntityType<?>> list = new ArrayList<>();
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE)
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
        this.spawnFilterBox.setResponder(text -> this.spawnScroll = 0);
        this.spawnFilterBox.setHint(Component.translatable("gui.all_is_random.timestop_filter"));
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
            if (mouseX >= this.menuX && mouseX <= this.menuX + MENU_W && mouseY >= y0 && mouseY <= y0 + 18)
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
            if (mouseX >= this.subX && mouseX <= this.subX + SUB_W && mouseY >= y0 && mouseY <= y0 + 18)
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

    private void submit(WatchAction action, String typeId, double value)
    {
        UUID target = selected;
        Vec3 pos = menuWorldPos;
        if (session != null)
        {
            WatchNetwork.submit(new WatchNetwork.Request(session, action, target, pos, typeId, value));
            return;
        }
        var mc = minecraft;
        var server = mc.getSingleplayerServer();
        if (server == null || mc.level == null || mc.player == null || server.isPublished()) return;
        var playerId = mc.player.getUUID();
        var dimension = mc.level.dimension();
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(playerId);
            if (player == null || server.isPublished() || player.level().dimension() != dimension) return;
            boolean ok = localEditor.apply(player, action, target, pos, typeId, value);
            mc.execute(() -> {
                if (mc.screen != this || mc.player == null) return;
                if (ok && action == WatchAction.COPY) copied();
                if (!ok) mc.player.displayClientMessage(Component.translatable("message.all_is_random.watch_rejected"), true);
            });
        });
    }

    private void killSelected()
    {
        submit(WatchAction.KILL, "", 0);
        selected = null;
        selectedName = "";
    }

    private void deleteAI() { submit(WatchAction.NOAI, "", 0); }
    private void resetSelected() { submit(WatchAction.REFRESH, "", 0); }
    private void copySelected() { submit(WatchAction.COPY, "", 0); }
    private void pasteClipboard() { submit(WatchAction.PASTE, "", 0); }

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
        submit(WatchAction.valueOf(option.name()), "", 0);
    }

    private void spawnCreature(EntityType<?> type)
    {
        submit(WatchAction.SPAWN, EntityType.getKey(type).toString(), 0);
    }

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
        submit(WatchAction.valueOf(type.name()), "", value);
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
            if (e instanceof net.minecraft.world.entity.player.Player || !(e instanceof LivingEntity) || !e.isAlive())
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
