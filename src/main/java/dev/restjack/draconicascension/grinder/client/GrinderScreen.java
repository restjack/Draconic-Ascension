package dev.restjack.draconicascension.grinder.client;

import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.InfoPanel;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiItemStack;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.GuiEntityFilter;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.brandon3055.brandonscore.lib.entityfilter.FilterBase;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.grinder.FilterDiff;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.grinder.GrinderMenu;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Mob Grinder tier screen, 316 x 236 (style rule: fits 320 x 240, a tooltip on every control, a status message on
 * every click, the filter's too through {@link FilterWatch}, toggles green when on and grey with a red corner when
 * off). Energy bar and charge slot on the left; the entity filter (Brandon's Core's, as on DE's grinder; a button makes
 * it fill the window); weapon slot, zone size and three toggles under it; the XP tank and the tier's stats bottom left;
 * status line and player inventory bottom right.
 */
public class GrinderScreen extends ContainerGuiProvider<GrinderMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.mob_grinder");
    private static final String LANG = "screen.draconicascension.mob_grinder.";
    /** Take / Store: 1 level, Shift 10, Ctrl all (#104 hint lines). */
    private static final KeyHints XP_HINTS = KeyHints.of().click(LANG + "xp.level", 1).shiftClick(LANG + "xp.levels", 10).ctrlClick(LANG + "xp.all");

    /** {@code tip} followed by its key hint lines (#104). */
    private static List<Component> withHints(List<Component> tip, KeyHints hints) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(ScreenKit.hints(hints));
        return out;
    }
    private static final int W = 316, H = 236;
    private static final int BG = 0xFF1A1A1A, EDGE = 0xFF555555, TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE,
            GREEN = 0xFF80FF20;
    private static final String[] STATE_KEYS = {"idle", "running", "no_power", "off", "disabled"};

    private MobGrinderTile tile;
    private Supplier<Component> flash;
    private long flashUntil;
    private boolean largeView;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    private void show(Component c) {
        show(() -> c);
    }

    /** Redstone control (#98): Brandon's Core's RSMode index is the shared code (0 always on ... 3 always off). */
    private RedstoneControl.Mode rsMode() {
        return RedstoneControl.STANDARD.mode(tile.getRSMode().index);
    }

    /** Sets the mode the way Brandon's Core's own switch did (synced to the server), and says it. */
    private void cycleRs(int step) {
        int next = RedstoneControl.STANDARD.step(tile.getRSMode().index, step);
        tile.setRSMode(IRSSwitchable.RSMode.values()[next]);
        show(RedstoneButton.said(RedstoneControl.STANDARD.mode(next)));
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = System.currentTimeMillis() + 2500;
    }

    private static Component on(boolean v) {
        return TOOLKIT.translate(v ? "on" : "off").withStyle(v ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private String zoneText() {
        int w = GrinderLogic.zoneWidth(tile.size.get());
        return w + "x" + w;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<GrinderMenu> screenAccess) {
        gui.initStandardGui(W, H);
        GrinderMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        InfoPanel info = InfoPanel.create(root);
        info.labeledValue(TOOLKIT.translate("info.zone").withStyle(ChatFormatting.GOLD), () -> {
            int w = GrinderLogic.zoneWidth(tile.maxSize());
            return Component.literal(w + "x" + w + "x" + w).withStyle(ChatFormatting.GRAY);
        });
        info.labeledValue(TOOLKIT.translate("info.looting").withStyle(ChatFormatting.GOLD),
                () -> Component.literal(GrinderLogic.roman(tile.looting())).withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("info.speed").withStyle(ChatFormatting.GOLD),
                () -> TOOLKIT.translate("info.speed.value", tile.tuning().interval()[tile.tier()], tile.tuning().perStrike()[tile.tier()]).withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("info.cost").withStyle(ChatFormatting.GOLD),
                () -> Component.literal(NumberFormat.full(tile.opPerHealth()) + " OP").withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("info.tank").withStyle(ChatFormatting.GOLD),
                () -> Component.literal(NumberFormat.full(tile.tankSize())).withStyle(ChatFormatting.GRAY));

        ButtonRow corner = ButtonRow.topRightInside(root, Direction.LEFT, 3, 3).setSpacing(1);
        corner.addButton(e -> ScreenKit.themeButton(TOOLKIT, e, this::show));
        corner.addButton(e -> ScreenKit.infoButton(TOOLKIT, e, info, this::show));
        corner.addButton(e -> {
            // Redstone control (#98): the shared button; Brandon's Core's RSMode index is the shared code
            GuiButton b = RedstoneButton.create(TOOLKIT, e, this::rsMode, () -> cycleRs(1), () -> cycleRs(-1),
                    () -> RedstoneButton.tooltip(rsMode(), TOOLKIT.translate("redstone.info")));
            Constraints.size(b, 12, 12);
            return b;
        });

        // Player inventory bottom right, the status line above it.
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_RIGHT, -5, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        new StatusLine(root).constrain(LEFT, relative(root.get(LEFT), 147)).constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(BOTTOM, relative(playInv.container().get(TOP), -12)).constrain(HEIGHT, literal(12));

        // Energy bar down the left, charge slot under it.
        GuiSlots charge = GuiSlots.singleSlot(root, screenAccess, menu.charge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(BCGuiTextures.get("slots/energy"))
                .setTooltip(() -> List.of(TOOLKIT.translate("charge"), TOOLKIT.translate("charge.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(TOP, relative(root.get(TOP), 92));
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 16))
                .constrain(LEFT, relative(root.get(LEFT), 7))
                .constrain(BOTTOM, relative(charge.get(TOP), -2))
                .constrain(WIDTH, literal(14));

        // Row under the filter: weapon, zone size, three toggles.
        GuiSlots weapon = GuiSlots.singleSlot(root, screenAccess, menu.weapon, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(BCGuiTextures.get("slots/sword"))
                .setTooltip(() -> List.of(TOOLKIT.translate("weapon"), TOOLKIT.translate("weapon.info", GrinderLogic.roman(tile.looting())).withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 26))
                .constrain(TOP, relative(root.get(TOP), 113));
        GuiButton zone = TOOLKIT.createFlat3DButton(root, () -> Component.literal(zoneText()))
                .setTooltip(() -> withHints(List.of(TOOLKIT.translate("zone", zoneText() + "x" + GrinderLogic.zoneWidth(tile.size.get())),
                        TOOLKIT.translate("zone.max", GrinderLogic.zoneWidth(tile.maxSize())).withStyle(ChatFormatting.GOLD)),
                        KeyHints.of().click(LANG + "zone.bigger").rightClick(LANG + "zone.smaller").shiftClick(LANG + "zone.smaller")))
                .onPress(() -> stepZone(Minecraft.getInstance().hasShiftDown()), GuiButton.LEFT_CLICK)
                .onPress(() -> stepZone(true), GuiButton.RIGHT_CLICK)
                .constrain(LEFT, relative(weapon.get(RIGHT), 2))
                .constrain(TOP, relative(root.get(TOP), 114))
                .constrain(WIDTH, literal(36))
                .constrain(HEIGHT, literal(16));
        GuiButton area = toggle(root, Items.ENDER_EYE, tile.showArea::get, () -> tile.requestSetting(MobGrinderTile.SET_SHOW_AREA, 0), "show_area")
                .constrain(LEFT, relative(zone.get(RIGHT), 2)).constrain(TOP, match(zone.get(TOP)));
        GuiButton pickItems = toggle(root, Items.HOPPER, tile.collectItems::get, () -> tile.requestSetting(MobGrinderTile.SET_ITEMS, 0), "items")
                .constrain(LEFT, relative(area.get(RIGHT), 1)).constrain(TOP, match(zone.get(TOP)));
        toggle(root, Items.EXPERIENCE_BOTTLE, tile.collectXp::get, () -> tile.requestSetting(MobGrinderTile.SET_XP, 0), "xp")
                .constrain(LEFT, relative(pickItems.get(RIGHT), 1)).constrain(TOP, match(zone.get(TOP)));

        // XP tank, then the stats.
        XpPanel xp = new XpPanel(root);
        xp.constrain(LEFT, relative(root.get(LEFT), 5)).constrain(WIDTH, literal(137))
                .constrain(TOP, relative(root.get(TOP), 134)).constrain(HEIGHT, literal(40));
        GuiButton take = TOOLKIT.createFlat3DButton(xp, () -> TOOLKIT.translate("xp.take"))
                .setTooltip(() -> withHints(List.of(TOOLKIT.translate("xp.take.info")), XP_HINTS))
                .onPress(() -> sendXp(MobGrinderTile.XP_TAKE))
                .constrain(LEFT, relative(xp.get(LEFT), 3)).constrain(TOP, relative(xp.get(TOP), 23))
                .constrain(WIDTH, literal(64)).constrain(HEIGHT, literal(14));
        TOOLKIT.createFlat3DButton(xp, () -> TOOLKIT.translate("xp.store"))
                .setTooltip(() -> withHints(List.of(TOOLKIT.translate("xp.store.info")), XP_HINTS))
                .onPress(() -> sendXp(MobGrinderTile.XP_STORE))
                .constrain(LEFT, relative(take.get(RIGHT), 3)).constrain(TOP, match(take.get(TOP)))
                .constrain(RIGHT, relative(xp.get(RIGHT), -3)).constrain(HEIGHT, literal(14));
        new StatsBox(root).constrain(LEFT, relative(root.get(LEFT), 5)).constrain(WIDTH, literal(137))
                .constrain(TOP, relative(root.get(TOP), 177)).constrain(BOTTOM, relative(root.get(BOTTOM), -7));

        // Entity filter (made last so the large view covers everything; its button sits on top of it).
        GuiRectangle filterBG = new GuiRectangle(root)
                .setOpaque(true)
                .shadedRect(Palette.Slot::accentDark, Palette.Slot::accentLight, Palette.Slot::fill)
                .constrain(TOP, relative(root.get(TOP), () -> largeView ? 4D : 16D))
                .constrain(LEFT, relative(root.get(LEFT), () -> largeView ? 4D : 26D))
                .constrain(RIGHT, relative(root.get(RIGHT), () -> largeView ? -4D : -5D))
                .constrain(BOTTOM, relative(root.get(TOP), () -> largeView ? H - 19D : 110D));
        GuiEntityFilter filterUI = new GuiEntityFilter(filterBG, tile.entityFilter)
                .setNodeBgBuilder(e -> new GuiRectangle(e).shadedRect(() -> Palette.Ctrl.accentLight(false), () -> Palette.Ctrl.accentDark(false), () -> Palette.Ctrl.fill(false)))
                .setTitleTextColour(Palette.Slot::text)
                .setScrollBarCustomizer(slider -> Constraints.bind(new GuiRectangle(slider).fill(Palette.SubItem::accentDark), slider.getSlider()))
                .initFilter();
        Constraints.bind(filterUI, filterBG, 2);
        GuiButton resize = TOOLKIT.createResizeButton(root)
                .setTooltip(() -> List.of(TOOLKIT.translate(largeView ? "filter.small" : "filter.large"), TOOLKIT.translate("filter.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    largeView = !largeView;
                    show(TOOLKIT.translate(largeView ? "filter.large.done" : "filter.small.done"));
                });
        resize.constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12))
                .constrain(RIGHT, relative(filterBG.get(RIGHT), -2)).constrain(BOTTOM, relative(filterBG.get(BOTTOM), -2));
        // Brandon's Core's filter has no click hook: this sees clicks over it (and passes them on) and names each change.
        Constraints.bind(new FilterWatch(filterBG, resize), filterBG);
        // In the large view the filter covers the normal status line, so a second one shows under it.
        new StatusLine(root).setEnabled(() -> largeView)
                .constrain(LEFT, relative(root.get(LEFT), 4)).constrain(RIGHT, relative(root.get(RIGHT), -4))
                .constrain(BOTTOM, relative(root.get(BOTTOM), -4)).constrain(HEIGHT, literal(12));
    }

    private GuiButton toggle(GuiElement<?> parent, Item icon, Supplier<Boolean> state, Runnable invert, String key) {
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null)
                .setTooltip(() -> List.of(TOOLKIT.translate(key).append(": ").append(on(state.get())), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    invert.run();
                    show(() -> TOOLKIT.translate(key).append(": ").append(on(state.get())));
                })
                .setToggleMode(state);
        Constraints.size(b, 16, 16);
        new GuiRectangle(b).fill(0xB040C040).setEnabled(state)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        Constraints.bind(new GuiItemStack(b, new ItemStack(icon)).enableStackToolTip(false), b, 1);
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(3)).constrain(HEIGHT, literal(3));
        return b;
    }

    private void stepZone(boolean down) {
        tile.requestSetting(MobGrinderTile.SET_SIZE, GrinderLogic.stepSize(tile.size.get(), tile.maxSize(), down));
        show(() -> TOOLKIT.translate("zone", zoneText() + "x" + GrinderLogic.zoneWidth(tile.size.get())));
    }

    /** Take or store: 1 level, Shift 10, Ctrl all (0). */
    private void sendXp(int op) {
        Minecraft mc = Minecraft.getInstance();
        int levels = mc.hasControlDown() ? 0 : mc.hasShiftDown() ? 10 : 1;
        if (op == MobGrinderTile.XP_TAKE && tile.xp() <= 0) {
            show(TOOLKIT.translate("xp.empty"));
            return;
        }
        if (op == MobGrinderTile.XP_STORE && tile.xp() >= tile.tankSize()) {
            show(TOOLKIT.translate("xp.full"));
            return;
        }
        tile.sendPacketToServer(out -> out.writeByte(op).writeInt(levels), MobGrinderTile.PKT_XP);
        Component amount = levels <= 0 ? TOOLKIT.translate("xp.all") : TOOLKIT.translate(levels == 1 ? "xp.level" : "xp.levels", levels);
        show(TOOLKIT.translate(op == MobGrinderTile.XP_TAKE ? "xp.took" : "xp.stored", amount));
    }

    // ------------------------------------------------------------------ panels

    private abstract static class Panel extends GuiElement<Panel> implements BackgroundRender {
        Panel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        static String fit(Font font, String s, int w) {
            if (font.width(s) <= w) return s;
            while (s.length() > 1 && font.width(s + "...") > w) s = s.substring(0, s.length() - 1);
            return s + "...";
        }
    }

    /** XP tank: level it would give, points, a bar into the next level. Buttons are its children. */
    private class XpPanel extends Panel {
        XpPanel(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(TOOLKIT.translate("xp.tank"), TOOLKIT.translate("xp.tank.info", NumberFormat.full(tile.xp()), NumberFormat.full(tile.tankSize()),
                    NumberFormat.full(GrinderLogic.mb(tile.xp()))).withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            double level = GrinderLogic.levelOf(tile.xp());
            String left = TOOLKIT.translate("xp.level_short", (int) level).getString();
            r.drawString(left, x + 3, y + 3, GREEN, false);
            String right = NumberFormat.shortNum(tile.xp()) + " / " + NumberFormat.shortNum(tile.tankSize());
            r.drawString(fit(font, right, (int) w - 12 - font.width(left)), x + w - 3 - Math.min(font.width(right), w - 12 - font.width(left)), y + 3, TEXT, false);
            r.rect(x + 3, y + 14, w - 6, 5, 0xFF000000);
            r.rect(x + 4, y + 15, (w - 8) * (level - (int) level), 3, GREEN);
        }
    }

    /** What it is doing, zone, Looting, speed, cost, kills. */
    private class StatsBox extends Panel {
        StatsBox(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(TOOLKIT.translate("stats"), TOOLKIT.translate("stats.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            int tw = (int) w - 6;
            int st = GrinderLogic.clamp(tile.status.get(), 0, STATE_KEYS.length - 1);
            r.drawString(fit(font, TOOLKIT.translate("state." + STATE_KEYS[st]).getString(), tw), x + 3, y + 3,
                    st == MobGrinderTile.ST_RUNNING ? 0xFF55E055 : st == MobGrinderTile.ST_IDLE ? DIM : 0xFFE05555, false);
            int zw = GrinderLogic.zoneWidth(tile.size.get());
            r.drawString(fit(font, TOOLKIT.translate("stat.zone", zw + "x" + zw + "x" + zw).getString(), tw), x + 3, y + 12, TEXT, false);
            int weaponLoot = tile.weaponLooting();
            int loot = GrinderLogic.looting(tile.looting(), weaponLoot);
            r.drawString(fit(font, TOOLKIT.translate(weaponLoot > tile.looting() ? "stat.looting.weapon" : "stat.looting", GrinderLogic.roman(loot)).getString(), tw),
                    x + 3, y + 21, AQUA, false);
            r.drawString(fit(font, TOOLKIT.translate("stat.speed", GrinderLogic.rate(tile.killsPerSecond()), NumberFormat.full(tile.opPerHealth())).getString(), tw),
                    x + 3, y + 30, GOLD, false);
            r.drawString(fit(font, TOOLKIT.translate("stat.kills", NumberFormat.full(tile.kills.get())).getString(), tw), x + 3, y + 39, DIM, false);
        }
    }

    /**
     * Status messages for the entity filter. Invisible and never takes a click (the filter under it still gets every
     * one). Each tick it compares the filter with its last look and names the change ("Filter: Hostile Mobs Only",
     * "Filter: added Filter Tamed"); changes come back from the server a tick or two after the click. A click over the
     * filter that changes nothing within half a second (opening the add menu, a text field) says so.
     */
    private class FilterWatch extends GuiElement<FilterWatch> {
        private static final String BC = "mod_gui.brandonscore.entity_filter";
        private final GuiElement<?> skip;
        private Map<Integer, FilterDiff.Node> last;
        private int age, clickWait = -1;

        FilterWatch(@NotNull GuiParent<?> parent, GuiElement<?> skip) {
            super(parent);
            this.skip = skip;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button, boolean consumed) {
            if (GuiRender.isInRect(xMin(), yMin(), xSize(), ySize(), mouseX, mouseY) && !skip.isMouseOver()) clickWait = 10;
            return super.mouseClicked(mouseX, mouseY, button, consumed);
        }

        @Override
        public void tick(double mouseX, double mouseY) {
            super.tick(mouseX, mouseY);
            Map<Integer, FilterDiff.Node> now = snapshot();
            if (now == null) return;
            FilterDiff.Change c = last == null ? null : FilterDiff.diff(last, now);
            last = now;
            // The first second is the server's sync of the filter, not a change.
            if (age++ < 20 || c == null) return;
            if (c.kind() != FilterDiff.Kind.NONE) {
                show(describe(c));
                clickWait = -1;
            } else if (clickWait > 0 && --clickWait == 0) {
                show(TOOLKIT.translate("filter.no_change"));
            }
        }

        private Map<Integer, FilterDiff.Node> snapshot() {
            var level = Minecraft.getInstance().level;
            if (level == null) return null;
            Map<Integer, FilterDiff.Node> m = new HashMap<>();
            for (FilterBase node : tile.entityFilter.nodeMap.values()) {
                CompoundTag tag = node.serializeNBT(level.registryAccess());
                tag.remove("node_id");
                tag.remove("sub_nodes");
                Map<String, String> fields = new TreeMap<>();
                for (String k : tag.keySet()) {
                    Tag t = tag.get(k);
                    fields.put(k, t instanceof StringTag(String v) ? v : t instanceof ByteTag(byte b) ? String.valueOf(b != 0) : String.valueOf(t));
                }
                m.put(node.getNodeId(), new FilterDiff.Node(node.getType().name().toLowerCase(Locale.ROOT), fields));
            }
            return m;
        }

        private Component describe(FilterDiff.Change c) {
            return switch (c.kind()) {
                case ADDED -> TOOLKIT.translate("filter.added", type(c.type()));
                case REMOVED -> TOOLKIT.translate("filter.removed", type(c.type()));
                case CLEARED -> TOOLKIT.translate("filter.cleared");
                case CHANGED -> TOOLKIT.translate("filter.set", setting(c));
                default -> TOOLKIT.translate("filter.changed");
            };
        }

        private Component type(String type) {
            return Component.translatable(BC + "." + type).withStyle(ChatFormatting.GOLD);
        }

        /** "Hostile Mobs Only", "Match All", "Include Tamable", "Filter Entity Type: minecraft:zombie", ... */
        private Component setting(FilterDiff.Change c) {
            String f = c.field(), v = c.value();
            if (f == null) return TOOLKIT.translate("filter.node_changed", type(c.type()));
            String key = switch (f) {
                case "include" -> BC + "." + c.type() + "." + v;
                case "and_group" -> BC + ".and_group.button." + v;
                case "tamable" -> BC + (c.type().equals("adults") ? ".non_ageable." : ".tamable.") + v;
                default -> null;
            };
            if (key != null) return Component.translatable(key).withStyle(ChatFormatting.GOLD);
            if (f.equals("name")) return type(c.type()).copy().append(": ")
                    .append(v == null || v.isEmpty() ? TOOLKIT.translate("filter.any") : Component.literal(v).withStyle(ChatFormatting.WHITE));
            return TOOLKIT.translate("filter.node_changed", type(c.type()));
        }
    }

    /** A click's message for 2.5 s, else a hint. */
    private class StatusLine extends Panel {
        StatusLine(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.borderRect(x, y, w, h, 1, BG, EDGE);
            boolean live = flash != null && System.currentTimeMillis() < flashUntil;
            Component c = live ? flash.get() : TOOLKIT.translate("hint");
            r.drawString(fit(r.font(), c.getString(), (int) w - 6), x + 3, y + 2, live ? TEXT : DIM, false);
        }
    }

    public static class Screen extends ModularGuiContainer<GrinderMenu> {
        public Screen(GrinderMenu menu, Inventory inv, Component title) {
            super(menu, inv, new GrinderScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}
