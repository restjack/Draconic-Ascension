package dev.restjack.draconicascension.enchanter.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import dev.restjack.draconicascension.enchanter.EnchantText;
import dev.restjack.draconicascension.enchanter.EnchanterLogic;
import dev.restjack.draconicascension.enchanter.EnchanterMenu;
import dev.restjack.draconicascension.enchanter.EnchanterRules;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.DropPicker;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.XpMath;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Draconic Enchanter screen (#422), 236 wide, flat look (the Soul Spawner's layout): the energy bar on the left; the
 * Item, Book and Battery slots; the enchantment picker ({@code <} name {@code >}; #433: a click on the name opens a
 * {@link DropPicker} list with a search box, every enchantment the item can hold, grey with the reason when it can't
 * be raised here, and a tooltip on each: what it does, vanilla max, rarity, the cost per level here, its mod) and the
 * level stepper ({@code -}
 * level {@code +}, from one above the item's level to the tier's cap); a card with the price in OP and XP, your XP and
 * what merging the book does; the Enchant and Merge book buttons; the status box (what to do next, or the server's
 * reply for a few seconds); the player inventory. Side column: Settings (theme) and Info (the tier's caps and prices,
 * the Guide row).
 * <p>
 * The screen only asks: the server checks every request again ({@link EnchanterRules}) and replies in the status box.
 */
public class EnchanterScreen extends ContainerGuiProvider<EnchanterMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.enchanter");
    private static final int CARD_X = 26, SLOTS_Y = 18, PICK_Y = 40, LEVEL_Y = 58, CARD_Y = 76, CARD_ROWS = 3,
            BUTTONS_Y = CARD_Y + StatRows.height(CARD_ROWS) + 2, STATUS_Y = BUTTONS_Y + 18, INVENTORY_H = 15 + 76 + 7;
    static final int W = 236, H = STATUS_Y + 14 + INVENTORY_H;
    /** How long a server reply stays in the status box. */
    private static final long REPLY_MS = 4000;

    private final EnchanterView.Source source;
    private EnchanterTile tile;
    private String pickedId = "";
    /** The picked level; 0 = one above the item's level. */
    private int pickedLevel;
    private Component flash;
    private long flashUntil;
    private int seenSeq = -1;
    /** #433: the drop-down list of the enchantments (rows from {@link #entries}). */
    private final DropPicker picker = DropPicker.of(W - 5 - CARD_X - 15, 7);
    private List<EnchanterView.Pick> lastPicks;
    private List<DropPicker.Entry> entries = List.of();
    /** Tooltip text width (px): the description wraps here. */
    private static final int TIP_W = 170;
    /** At most this many per-level cost rows in a tooltip. */
    private static final int COST_ROWS = 6;

    public EnchanterScreen(@Nullable EnchanterView.Source source) {
        this.source = source;
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return FlatWindow.root(gui);
    }

    private EnchanterView.Source source() {
        return source;
    }

    private void show(Component c) {
        flash = c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    // ------------------------------------------------------------------ picks

    /** Every enchantment the item can hold, usable ones first (#433). */
    private List<EnchanterView.Pick> picks() {
        return source().picks();
    }

    /** The ones that can be picked. */
    private List<EnchanterView.Pick> usable() {
        List<EnchanterView.Pick> out = new ArrayList<>();
        for (EnchanterView.Pick k : picks()) if (k.usable()) out.add(k);
        return out;
    }

    private @Nullable EnchanterView.Pick picked() {
        List<EnchanterView.Pick> p = usable();
        if (p.isEmpty()) return null;
        for (EnchanterView.Pick k : p) if (k.id().equals(pickedId)) return k;
        return p.getFirst();
    }

    private void step(int dir) {
        List<EnchanterView.Pick> p = usable();
        if (p.isEmpty()) return;
        int i = p.indexOf(picked());
        EnchanterView.Pick next = p.get(Math.floorMod(i + dir, p.size()));
        pickedId = next.id();
        pickedLevel = 0;
    }

    private int level(EnchanterView.Pick k) {
        int lo = k.current() + 1;
        return EnchanterLogic.clamp(pickedLevel <= 0 ? lo : pickedLevel, lo, k.cap());
    }

    private void stepLevel(int dir) {
        EnchanterView.Pick k = picked();
        if (k == null) return;
        int lo = k.current() + 1;
        int v = level(k) + dir;
        pickedLevel = v > k.cap() ? lo : v < lo ? k.cap() : v; // wraps, as the picker does
    }

    private EnchanterLogic.Cost cost(EnchanterView.Pick k) {
        return EnchanterLogic.enchantCost(tile.tuning(), k.current(), level(k), k.vanillaMax(), k.weight());
    }

    private static MutableComponent levelText(int level) {
        return EnchanterRules.levelName(level).copy();
    }

    /** Points the player has now; -1 with no player (the export). */
    private static long playerPoints() {
        var p = Minecraft.getInstance().player;
        return p == null ? -1 : XpMath.playerPoints(p.experienceLevel, p.experienceProgress);
    }

    private static boolean freeXp() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getAbilities().instabuild;
    }

    // ------------------------------------------------------------------ build

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<EnchanterMenu> screenAccess) {
        gui.initStandardGui(W, H);
        EnchanterMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(root.get(TOP), 18))
                .constrain(LEFT, relative(root.get(LEFT), 6))
                .constrain(BOTTOM, relative(root.get(TOP), STATUS_Y - 4))
                .constrain(WIDTH, literal(14));

        // the slots: Item, Book, and the Battery on the right
        FlatSlots flatSlots = FlatSlots.under(root);
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        slot(root, flatSlots, screenAccess, menu.target, CARD_X, "item");
        label(root, CARD_X + 20, "item");
        slot(root, flatSlots, screenAccess, menu.book, CARD_X + 76, "book");
        label(root, CARD_X + 96, "book");
        slot(root, flatSlots, screenAccess, menu.battery, W - 5 - 18, "battery");

        // the picker: < name >
        place(FlatButton.create(root, () -> UiFont.pixel("<")).setTooltip(() -> tip("prev"))
                .onPress(() -> step(-1)), root, CARD_X, PICK_Y, 14, 16);
        place(picker.button(root, this::pickLabel).setTooltip(this::pickTip), root, CARD_X + 15, PICK_Y, W - 5 - CARD_X - 30, 16);
        place(FlatButton.create(root, () -> UiFont.pixel(">")).setTooltip(() -> tip("next"))
                .onPress(() -> step(1)), root, W - 5 - 14, PICK_Y, 14, 16);

        // the level: - level +
        place(FlatButton.create(root, () -> UiFont.pixel("-")).setTooltip(() -> tip("less"))
                .onPress(() -> stepLevel(-1)), root, CARD_X, LEVEL_Y, 14, 16);
        place(FlatButton.create(root, this::levelLabel).setTooltip(this::levelTip).onPress(() -> stepLevel(1)), root, CARD_X + 15, LEVEL_Y, 80, 16);
        place(FlatButton.create(root, () -> UiFont.pixel("+")).setTooltip(() -> tip("more"))
                .onPress(() -> stepLevel(1)), root, CARD_X + 96, LEVEL_Y, 14, 16);
        place(new GuiText(root, this::capText).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(this::levelTip), root, CARD_X + 114, LEVEL_Y + 4, W - 5 - CARD_X - 114, 9);

        // the price card
        place(StatRows.create(root, this::cardRows).setTooltip(() -> List.of(TOOLKIT.translate("card"),
                TOOLKIT.translate("card.info").withStyle(ChatFormatting.GRAY))), root, CARD_X, CARD_Y, W - 5 - CARD_X, StatRows.height(CARD_ROWS));

        // Enchant and Merge book
        int half = (W - 5 - CARD_X - 2) / 2;
        place(FlatButton.create(root, () -> TOOLKIT.translate("enchant")).setTooltip(this::enchantTip).setDisabled(() -> picked() == null)
                .onPress(this::enchant), root, CARD_X, BUTTONS_Y, half, 16);
        place(FlatButton.create(root, () -> TOOLKIT.translate("merge")).setTooltip(this::mergeTip).setDisabled(() -> {
            EnchanterView.MergeView m = source().merge();
            return m == null || m.changes() == 0;
        }).onPress(this::merge), root, CARD_X + half + 2, BUTTONS_Y, W - 5 - CARD_X - half - 2, 16);

        place(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, CARD_X, STATUS_Y, W - 5 - CARD_X, 14);

        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.stats(this::infoStats).guide("enchanter")
                .info(TOOLKIT, root, 200, 0, this::infoLines, GuiToolkit.Palette.BG::text, this::show);

        // #433: the drop-down list, last so it lies over everything
        picker.entries(this::entries).picked(() -> {
                    EnchanterView.Pick k = picked();
                    return k == null ? "" : k.id();
                }).title(() -> TOOLKIT.translate("list")).emptyText(() -> TOOLKIT.translate("list.empty"))
                .tooltip(e -> {
                    EnchanterView.Pick k = byId(e.id());
                    if (k == null) return List.of(e.name());
                    List<Component> t = enchTip(k);
                    t.add(TOOLKIT.translate(k.usable() ? "list.click" : "list.click_grey").withStyle(ChatFormatting.DARK_GRAY));
                    return t;
                })
                .onPick(e -> {
                    pickedId = e.id();
                    pickedLevel = 0;
                })
                .onRefused(e -> {
                    EnchanterView.Pick k = byId(e.id());
                    if (k != null) show(StatusBox.paint(why(k), StatusState.WAITING));
                })
                .attach(TOOLKIT, root);
    }

    // ------------------------------------------------------------------ the drop-down list (#433)

    private @Nullable EnchanterView.Pick byId(String id) {
        for (EnchanterView.Pick k : picks()) if (k.id().equals(id)) return k;
        return null;
    }

    /** The list's rows, made again only when the view's list changes. */
    private List<DropPicker.Entry> entries() {
        List<EnchanterView.Pick> p = picks();
        if (p != lastPicks) {
            lastPicks = p;
            List<DropPicker.Entry> out = new ArrayList<>(p.size());
            for (EnchanterView.Pick k : p) {
                Component note = !k.usable() ? TOOLKIT.translate(whyKey(k) + ".short") : k.current() > 0 ? levelText(k.current()) : null;
                out.add(new DropPicker.Entry(k.id(), k.name(), note, k.usable(), List.of(modName(k.id()))));
            }
            entries = out;
        }
        return entries;
    }

    /** The lang key (under the screen's) of why a grey row can't be raised. */
    private static String whyKey(EnchanterView.Pick k) {
        String w = k.why() == null ? "" : k.why();
        return switch (w) {
            case EnchanterRules.CONFLICT -> "why.conflict";
            case EnchanterRules.AT_CAP -> "why.at_cap";
            case EnchanterRules.BLOCKED -> "why.blocked";
            default -> "why.not_offered";
        };
    }

    /** Why a grey row can't be raised, in full. */
    private static MutableComponent why(EnchanterView.Pick k) {
        String key = whyKey(k);
        return switch (key) {
            case "why.conflict" -> TOOLKIT.translate(key, k.clash() == null ? Component.literal("?") : k.clash());
            case "why.at_cap" -> TOOLKIT.translate(key, levelText(k.cap()));
            case "why.blocked" -> TOOLKIT.translate(key, levelText(k.vanillaMax()));
            default -> TOOLKIT.translate(key);
        };
    }

    /** The name of the mod an enchantment comes from ("Minecraft"); its namespace when the mod list can't say. */
    static String modName(String id) {
        String ns = EnchantText.namespace(id);
        try {
            ModList mods = ModList.get();
            if (mods == null) return ns;
            return mods.getModContainerById(ns).map(m -> m.getModInfo().getDisplayName()).orElse(ns);
        } catch (RuntimeException e) {
            return ns;
        }
    }

    /** What the enchantment does: DA's own text, else the common key a mod gives, else "No description". */
    static Component description(String id) {
        Language lang = Language.getInstance();
        String own = EnchantText.ownKey(id), common = EnchantText.commonKey(id);
        if (lang.has(own)) return Component.translatable(own);
        if (lang.has(common)) return Component.translatable(common);
        return TOOLKIT.translate("desc.none");
    }

    /** {@code c} split to lines {@link #TIP_W} px wide, in {@code style}. */
    private static List<Component> wrap(Component c, ChatFormatting style) {
        List<Component> out = new ArrayList<>();
        for (FormattedText line : UiFont.current().getSplitter().splitLines(c, TIP_W, Style.EMPTY))
            out.add(Component.literal(line.getString()).withStyle(style));
        return out;
    }

    /**
     * An enchantment's tooltip (a list row and the picked name): the name, what it does, why it can't be raised here
     * (grey rows), the level on the item, the vanilla max and this tier's cap, the rarity, the cost of each level still
     * to come on this tier, and the mod it comes from.
     */
    private List<Component> enchTip(EnchanterView.Pick k) {
        List<Component> t = new ArrayList<>();
        t.add(k.name());
        t.addAll(wrap(description(k.id()), ChatFormatting.GRAY));
        if (!k.usable()) t.add(why(k).withStyle(ChatFormatting.RED));
        if (k.current() > 0) t.add(TOOLKIT.translate("tip.on", levelText(k.current())).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.max", levelText(k.vanillaMax()), levelText(k.cap())).withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("tip.rarity", TOOLKIT.translate("rarity." + EnchantText.rarity(k.weight())), k.weight())
                .withStyle(ChatFormatting.GRAY));
        int from = k.current() + 1;
        if (from > k.cap()) t.add(TOOLKIT.translate("tip.cost.none").withStyle(ChatFormatting.GRAY));
        else {
            t.add(TOOLKIT.translate("tip.cost").withStyle(ChatFormatting.GRAY));
            EnchanterLogic.Tuning u = tile.tuning();
            int last = Math.min(k.cap(), from + COST_ROWS - 1);
            for (int l = from; l <= last; l++) {
                EnchanterLogic.Cost c = EnchanterLogic.enchantCost(u, l - 1, l, k.vanillaMax(), k.weight());
                t.add(TOOLKIT.translate("tip.cost.row", levelText(l), NumberFormat.shortNum(c.op()), NumberFormat.shortNum(c.xp()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            if (last < k.cap()) t.add(TOOLKIT.translate("tip.cost.more", levelText(k.cap())).withStyle(ChatFormatting.DARK_GRAY));
        }
        t.add(TOOLKIT.translate("tip.mod", modName(k.id())).withStyle(ChatFormatting.BLUE));
        return t;
    }

    private void slot(GuiElement<?> root, FlatSlots flat, ContainerScreenAccess<EnchanterMenu> access,
                      com.brandon3055.brandonscore.client.gui.modular.lib.container.SlotGroup group, int x, String name) {
        GuiSlots s = flat.add(GuiSlots.singleSlot(root, access, group, 0)).setTooltip(() -> tip(name));
        Constraints.placeInside(s, root, Constraints.LayoutPos.TOP_LEFT, x, SLOTS_Y);
    }

    private void label(GuiElement<?> root, int x, String name) {
        place(new GuiText(root, () -> TOOLKIT.translate(name)).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true).setTooltip(() -> tip(name)), root, x, SLOTS_Y + 5, 52, 9);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> root, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** A control's tooltip: its name, then what it does in grey. */
    private static List<Component> tip(String name) {
        return List.of(TOOLKIT.translate(name), TOOLKIT.translate(name + ".info").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ labels

    private Component pickLabel() {
        EnchanterView.Pick k = picked();
        return k == null ? TOOLKIT.translate("pick.none") : k.name();
    }

    private List<Component> pickTip() {
        EnchanterView.Pick k = picked();
        List<Component> t = k == null ? new ArrayList<>(tip("pick")) : enchTip(k);
        if (k != null) t.add(TOOLKIT.translate("pick.info").withStyle(ChatFormatting.GRAY));
        t.add(TOOLKIT.translate("pick.count", usable().size()).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private Component levelLabel() {
        EnchanterView.Pick k = picked();
        if (k == null) return Component.literal("-");
        return k.current() > 0 ? TOOLKIT.translate("level.from", levelText(k.current()), levelText(level(k))) : levelText(level(k));
    }

    private Component capText() {
        EnchanterView.Pick k = picked();
        return k == null ? Component.empty() : TOOLKIT.translate("level.cap", levelText(k.cap()));
    }

    private List<Component> levelTip() {
        List<Component> t = new ArrayList<>(tip("level"));
        EnchanterView.Pick k = picked();
        if (k != null) t.add(TOOLKIT.translate("level.limits", levelText(k.vanillaMax()), levelText(k.cap())).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private List<StatRows.Row> cardRows() {
        List<StatRows.Row> rows = new ArrayList<>();
        EnchanterView.Pick k = picked();
        if (k == null) {
            rows.add(StatRows.row(TOOLKIT.translate("row.cost"), TOOLKIT.translate("cost.none")));
        } else {
            EnchanterLogic.Cost c = cost(k);
            rows.add(StatRows.row(TOOLKIT.translate("row.cost"), TOOLKIT.translate("cost.value", NumberFormat.shortNum(c.op()),
                    freeXp() ? TOOLKIT.translate("xp.free") : TOOLKIT.translate("xp.value", NumberFormat.shortNum(c.xp())))));
        }
        long pts = playerPoints();
        rows.add(StatRows.row(TOOLKIT.translate("row.xp"), pts < 0 ? Component.literal("-")
                : TOOLKIT.translate("xp.have", NumberFormat.shortNum(pts), XpMath.wholeLevels(pts))));
        EnchanterView.MergeView m = source().merge();
        rows.add(StatRows.row(TOOLKIT.translate("row.merge"), m == null ? TOOLKIT.translate("merge.none")
                : m.changes() == 0 ? TOOLKIT.translate("merge.nothing")
                : TOOLKIT.translate("merge.value", m.changes(), NumberFormat.shortNum(m.cost().op()), NumberFormat.shortNum(m.cost().xp()))));
        return rows;
    }

    private List<Component> enchantTip() {
        List<Component> t = new ArrayList<>(tip("enchant"));
        EnchanterView.Pick k = picked();
        if (k != null) {
            EnchanterLogic.Cost c = cost(k);
            t.add(TOOLKIT.translate("enchant.what", k.name().copy().append(" ").append(levelText(level(k))),
                    NumberFormat.shortNum(c.op()), NumberFormat.shortNum(c.xp())).withStyle(ChatFormatting.DARK_GRAY));
        }
        return t;
    }

    private List<Component> mergeTip() {
        List<Component> t = new ArrayList<>(tip("merge"));
        EnchanterView.MergeView m = source().merge();
        if (m != null && m.skipped() > 0) t.add(TOOLKIT.translate("merge.skipped", m.skipped()).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    // ------------------------------------------------------------------ actions

    private void enchant() {
        EnchanterView.Pick k = picked();
        if (k == null) return;
        tile.requestEnchant(k.id(), level(k));
        pickedLevel = 0;
    }

    private void merge() {
        tile.requestMerge();
    }

    // ------------------------------------------------------------------ status

    /** What to do next, or the server's last reply for a few seconds after it arrives. */
    private Component statusRow() {
        int seq = tile.statusSeq.get();
        if (seq != seenSeq) {
            if (seenSeq != -1 && !tile.status.get().getString().isEmpty()) {
                flash = StatusBox.paint(tile.status.get(), tile.statusOk.get() ? StatusState.WORKING : StatusState.STOPPED);
                flashUntil = ScreenClock.millis() + REPLY_MS;
            }
            seenSeq = seq;
        }
        if (flash != null && ScreenClock.millis() < flashUntil) return flash;
        return hint();
    }

    private MutableComponent hint() {
        if (tile.items.getStackInSlot(EnchanterTile.TARGET_SLOT).isEmpty())
            return StatusBox.paint(TOOLKIT.translate("state.no_item"), StatusState.WAITING);
        EnchanterView.Pick k = picked();
        if (k == null) {
            EnchanterView.MergeView m = source().merge();
            if (m != null && m.changes() > 0) return StatusBox.paint(TOOLKIT.translate("state.merge_ready"), StatusState.WORKING);
            return StatusBox.paint(TOOLKIT.translate("state.nothing"), StatusState.WAITING);
        }
        EnchanterLogic.Cost c = cost(k);
        if (c.op() > tile.opStorage.getMaxOPStored()) return StatusBox.paint(TOOLKIT.translate("state.too_big"), StatusState.STOPPED);
        if (c.op() > tile.opStorage.getOPStored()) return StatusBox.paint(TOOLKIT.translate("state.no_power"), StatusState.WAITING);
        long pts = playerPoints();
        if (!freeXp() && pts >= 0 && pts < c.xp()) return StatusBox.paint(TOOLKIT.translate("state.no_xp"), StatusState.WAITING);
        return StatusBox.paint(TOOLKIT.translate("state.ready"), StatusState.WORKING);
    }

    private List<Component> statusTip() {
        return List.of(statusRow(), TOOLKIT.translate("hint").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ Info

    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.enchanter.what"), TOOLKIT.translate("info.text"));
    }

    private List<StatRows.Row> infoStats() {
        EnchanterLogic.Tuning u = tile.tuning();
        int t = tile.tier();
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(TOOLKIT.translate("info.cap"), u.bonus()[t] > 0 ? TOOLKIT.translate("info.cap.value", u.bonus()[t])
                : TOOLKIT.translate("info.cap.vanilla")));
        rows.add(StatRows.row(TOOLKIT.translate("info.unit"), TOOLKIT.translate("info.unit.value", NumberFormat.shortNum(u.opPerUnit()),
                NumberFormat.shortNum(u.xpPerUnit()))));
        rows.add(StatRows.row(TOOLKIT.translate("info.steep"), TOOLKIT.translate("info.steep.value", u.steep())));
        rows.add(StatRows.row(TOOLKIT.translate("info.merge"), TOOLKIT.translate("info.merge.value", u.mergePercent())));
        rows.add(StatRows.row(TOOLKIT.translate("info.treasure"), TOOLKIT.translate(u.allowTreasure() ? "info.yes" : "info.no")));
        rows.add(StatRows.row(TOOLKIT.translate("info.buffer"), Component.literal(NumberFormat.op(u.buffer()[t]))));
        rows.add(StatRows.row(TOOLKIT.translate("info.input"), Component.literal(NumberFormat.opt(u.input()[t]))));
        return rows;
    }

    public static class Screen extends DaContainerScreen<EnchanterMenu> {
        public Screen(EnchanterMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, EnchanterView.live(menu.tile));
        }

        private final EnchanterScreen provider;

        public Screen(EnchanterMenu menu, Inventory inv, Component title, EnchanterView.Source source) {
            this(menu, inv, title, new EnchanterScreen(source));
        }

        private Screen(EnchanterMenu menu, Inventory inv, Component title, EnchanterScreen provider) {
            super(menu, inv, provider);
            this.provider = provider;
            getModularGui().setGuiTitle(title);
        }

        /** #433, screen export only: the drop-down list open under the name, {@code search} typed in its box. */
        public void exportPicker(String search) {
            provider.picker.exportOpen(CARD_X + 15, PICK_Y + 17, search);
        }
    }
}
