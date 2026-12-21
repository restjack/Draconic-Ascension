package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.IntegerProperty;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillLink;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.laserdrill.LaserDrillRestore;
import dev.restjack.draconicascension.laserdrill.LaserDrillTank;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserFilters;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.LaserRestoreArea;
import dev.restjack.draconicascension.laserdrill.LaserStrip;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LiveItemIcon;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.TextTrim;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.ValueChip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * The Laser Drill's settings strip (#473; it replaced the #375 V wheel): hold the settings key (V) with a drill in a
 * hand. A strip just above the hotbar (never over the crosshair), the world not darkened, the game not paused; letting
 * go of the key closes it. Tabs, tiles and layout: {@link LaserStrip}.
 * <ul>
 *   <li>Top row: five numbered tabs with icons (the open one with its name), and at the right the energy a swing and,
 *       with a Restore module, the store's block count.</li>
 *   <li>Under it, a tile per setting: icon (the real module where one is fitted; Mode and Size draw their pattern and
 *       square), name, and a value chip ({@link ValueChip}: green on, grey off or none, purple a choice). A setting the
 *       drill can't use now is dimmed; one its tier can't use (437c) also shows a lock.</li>
 *   <li>Under the tiles, the info line: "Name: value." and what the setting does; for 2 s after a change, what changed.</li>
 * </ul>
 * Scroll moves along the tiles (the mouse on a tile picks it too), a click changes the picked tile (on / off, or the next
 * choice), a right-click goes back a choice. Shift + scroll or the number keys 1 to 5 switch tabs; the strip remembers
 * the tab and tile. Every change goes to the server at once ({@link LaserDrillNet.Set}, {@link LaserDrillNet.Toggle},
 * {@link LaserDrillNet.Undo}, {@link LaserDrillNet.TakeOut}, {@link LaserDrillNet.OpenFilter}); the server checks and
 * keeps it, and the item comes back with it. Carried over from the wheel: Filter Shift + click opens the filter screen
 * (part 4); a module switched off (#404) shows dimmed and a click switches it back on (#471 "Restore off" too); Undo asks
 * once and undoes on the second click (#418); the Restore options with their tier locks (437b, 437c) and Take out (#467).
 * #478: with Restore on, the Restore tab shows the server's preview ({@link RestorePlanView}): top right what the next
 * fill needs ("Fills 42", red "10 short"), and the Restore tile's info line and tooltip the whole line.
 */
public final class LaserDrillStrip implements GuiProvider {
    static final String T = "screen.draconicascension.laser_drill_wheel.";
    /** #418: a second click on Undo within this long (ms) undoes; after it, the first click asks again. */
    static final long UNDO_CONFIRM = 3000;
    /** #418: what the server last said: digs the undo can put back, and the newest one's blocks ({@link LaserDrillNet.UndoInfo}). */
    static int undoDigs, undoBlocks;
    /** The tab and each tab's picked and first-shown tile, kept between openings (this game session). */
    private static int lastTab = LaserStrip.DIG;
    private static final int[] LAST_PICK = new int[LaserStrip.TABS], LAST_FIRST = new int[LaserStrip.TABS];
    /** The key help shows once a session, the first time the strip opens. */
    private static boolean helped;

    /** #418: the server's count for the Undo tile (the client handler; reset on leaving a world). */
    static void undoInfo(LaserDrillNet.UndoInfo info) {
        undoDigs = Math.max(0, info.digs());
        undoBlocks = Math.max(0, info.blocks());
    }

    private static final String[] MODE = {T + "mode.area", T + "mode.ore", T + "mode.vein", T + "mode.tunnel"};
    private static final String[] TANK = {T + "value.off", T + "value.fluids", T + "value.fluids_xp"};
    // Items, not ItemStacks: this class loads on the LoggingOut event, which also fires when Join is clicked on the title
    // screen, before item components are bound; a static ItemStack there failed the class and blocked joining.
    private static final Item[] TAB_ICON = {Items.IRON_PICKAXE, Items.HOPPER, Items.GRASS_BLOCK, Items.COMPARATOR, Items.NOTE_BLOCK};
    /** Restore option icons, by {@code LaserRestore.OPT_*}. */
    private static final Item[] RESTORE_ICON = {Items.GRASS_BLOCK, Items.DIRT, Items.LADDER, Items.POPPY, Items.OAK_SAPLING,
            Items.WATER_BUCKET, Items.IRON_ORE, Items.MAP, Items.BUNDLE}; // #479: Keep fill

    private final InteractionHand hand;
    /** Dev screen export only ({@link LaserShots}): the drill to show (no player there); null in play. */
    private final @Nullable Supplier<ItemStack> held;
    private final boolean export;
    /** #478, dev screen export only: the Restore preview to show (no server there). */
    private final LaserDrillNet.@Nullable Plan exportPlan;
    private int tab;
    private final int[] pick, first;
    /** #418: when Undo was clicked once (ms; 0 = not asked). */
    private long undoAsked;
    /** The last change or refusal, shown for a while on the info line. */
    private String said;
    private int saidColour;
    private long saidAt;
    private double lastMouseX = Double.NaN, lastMouseY = Double.NaN;
    private Strip strip;

    LaserDrillStrip(InteractionHand hand) {
        this.hand = hand;
        this.held = null;
        this.export = false;
        this.exportPlan = null;
        this.tab = lastTab;
        this.pick = LAST_PICK;
        this.first = LAST_FIRST;
        if (!helped) {
            helped = true;
            say(help(), ChatFormatting.GRAY);
        }
    }

    /** Dev screen export only ({@link LaserShots}): the strip for {@code held}, on tab {@code tab} with tile {@code picked} picked. */
    LaserDrillStrip(Supplier<ItemStack> held, int tab, int picked) {
        this(held, tab, picked, null);
    }

    /** #478, dev screen export only: as above, with this Restore preview as if the server had sent it. */
    LaserDrillStrip(Supplier<ItemStack> held, int tab, int picked, LaserDrillNet.@Nullable Plan plan) {
        this.hand = InteractionHand.MAIN_HAND;
        this.held = held;
        this.export = true;
        this.exportPlan = plan;
        this.tab = tab;
        this.pick = new int[LaserStrip.TABS];
        this.first = new int[LaserStrip.TABS];
        this.pick[tab] = picked;
    }

    /** Opens the strip for the drill in {@code hand}. */
    static void open(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new Screen(new LaserDrillStrip(hand)));
    }

    // ------------------------------------------------------------------ the drill

    private ItemStack stack() {
        if (held != null) return held.get();
        LocalPlayer p = Minecraft.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getItemInHand(hand);
    }

    private int tier() {
        return stack().getItem() instanceof LaserDrillItem d ? d.tier : 0;
    }

    private boolean creative() {
        return stack().getItem() instanceof LaserDrillItem d && d.everything;
    }

    private LaserDrillMath.Settings settings() {
        return LaserDrills.settings(stack());
    }

    /** Draconic's "Mining AOE" setting: {value, max}, or null without an AOE module. */
    private int[] size() {
        try (ModuleHost host = DECapabilities.getHost(stack())) {
            if (host == null || !host.hasInt(LaserDrillItem.SIZE_PROP)) return null;
            IntegerProperty prop = host.getInt(LaserDrillItem.SIZE_PROP);
            return new int[]{prop.getValue(), prop.getMax()};
        }
    }

    private ItemStack readOf;
    private long readAt = Long.MIN_VALUE;
    private LaserModules.Fitted fitted = LaserModules.Fitted.NONE, active = LaserModules.Fitted.NONE;
    private List<LaserModules.Kind> kinds = List.of(), switchable = List.of();
    private long perBlock;

    /** The drill's modules, read at most every 50 ms (the strip asks for them many times a frame). */
    private void refresh() {
        ItemStack s = stack();
        long now = ScreenClock.millis() / 50;
        if (s != readOf || now != readAt) {
            fitted = LaserModules.fitted(s);
            active = LaserModules.active(s);
            kinds = LaserModules.kinds(s);
            switchable = kinds.stream().filter(LaserModules.Kind::switchable).toList();
            var lvl = Minecraft.getInstance().level;
            perBlock = s.getItem() instanceof LaserDrillItem d ? LaserModules.perBlock(s, d.tier, false, lvl == null ? null : lvl.dimension().identifier().toString()) : 0;
            readOf = s;
            readAt = now;
        }
    }

    private LaserModules.Fitted fitted() {
        refresh();
        return fitted;
    }

    private LaserModules.Fitted active() {
        refresh();
        return active;
    }

    /** The module kinds the drill can switch, in page order: the Modules tab's tiles. */
    private List<LaserModules.Kind> switchable() {
        refresh();
        return switchable;
    }

    /** The fitted kind of a module type name, or null. */
    private @Nullable LaserModules.Kind kind(@Nullable String type) {
        refresh();
        if (type != null) for (LaserModules.Kind k : kinds) if (k.type().equals(type)) return k;
        return null;
    }

    private @Nullable LaserModules.Kind moduleOf(int tile) {
        int i = LaserStrip.moduleIndex(tile);
        if (i >= 0) return i < switchable().size() ? switchable().get(i) : null;
        return kind(LaserStrip.needsModule(tile));
    }

    // ------------------------------------------------------------------ tabs and tiles

    private List<Integer> tiles(int tab) {
        return LaserStrip.tiles(tab, settings().mode() == LaserDrillMath.TUNNEL, fitted().restore(), switchable().size(), LaserDrillConfig.undoDigs() > 0);
    }

    private List<Integer> tiles() {
        return tiles(tab);
    }

    /** The picked tile's place in the tab (kept in range as tiles come and go). */
    private int picked() {
        int n = tiles().size();
        pick[tab] = LaserStrip.keep(pick[tab], n);
        first[tab] = LaserStrip.first(first[tab], pick[tab], n);
        return pick[tab];
    }

    /** The picked tile's id, or -1 on an empty tab. */
    private int pickedTile() {
        List<Integer> t = tiles();
        return t.isEmpty() ? -1 : t.get(picked());
    }

    // ------------------------------------------------------------------ what a tile shows

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /** The text of {@code key}, then its {@code .short} and {@code .shorter} forms when the lang has them (longest first). */
    static List<String> ladder(String key, Object... args) {
        List<String> out = new ArrayList<>();
        out.add(tr(key, args).getString());
        for (String s : new String[]{".short", ".shorter"}) if (Language.getInstance().has(key + s)) out.add(tr(key + s, args).getString());
        return out;
    }

    /** A tile's name, longest first. */
    private List<String> names(int tile) {
        LaserModules.Kind k = LaserStrip.moduleIndex(tile) >= 0 ? moduleOf(tile) : null;
        if (k != null) {
            String key = T + "module." + k.type();
            return Language.getInstance().has(key) ? ladder(key) : List.of(kindName(k).getString());
        }
        String n = nameKey(tile);
        return n == null ? List.of("") : ladder(n);
    }

    private Component fullName(int tile) {
        LaserModules.Kind k = LaserStrip.moduleIndex(tile) >= 0 ? moduleOf(tile) : null;
        if (k != null) return kindName(k);
        String n = nameKey(tile);
        return n == null ? Component.empty() : tr(n);
    }

    /** A tile's name key (as {@link LaserStrip#name}); null for a module kind (Draconic's or the lang's own name). */
    private static @Nullable String nameKey(int tile) {
        int o = LaserStrip.option(tile);
        if (o >= 0) return T + "restore." + LaserRestore.OPTION_KEYS[o];
        return switch (tile) {
            case LaserStrip.MODE -> T + "mode";
            case LaserStrip.SIZE -> T + "size";
            case LaserStrip.LENGTH -> T + "length";
            case LaserStrip.FLOOR -> T + "floor";
            case LaserStrip.FILTER -> T + "filter";
            case LaserStrip.MAGNET -> T + "magnet";
            case LaserStrip.CHEST -> T + "chest";
            case LaserStrip.TANK -> T + "tank";
            case LaserStrip.FILL -> T + "fill";
            case LaserStrip.LIGHT -> T + "light";
            case LaserStrip.RESTORE_ON -> T + "restore";
            case LaserStrip.TAKE_OUT -> T + "take_out";
            case LaserStrip.HUM -> T + "hum";
            case LaserStrip.VOLUME -> T + "volume";
            case LaserStrip.SOUNDS -> T + "sounds";
            case LaserStrip.UNDO -> T + "undo";
            default -> null;
        };
    }

    private static Component kindName(LaserModules.Kind k) {
        return tr("module_type.draconicevolution." + k.type() + ".name");
    }

    private static String onOff(boolean on) {
        return T + (on ? "value.on" : "value.off");
    }

    /** A tile's value as lang key and arguments: the chip shows its first form that fits. */
    private record Value(String key, Object[] args, ValueChip.Kind kind) {
        Value(String key, ValueChip.Kind kind, Object... args) {
            this(key, args, kind);
        }
    }

    private Value value(int tile) {
        LaserDrillMath.Settings s = settings();
        LaserRestore.Settings r = LaserDrillRestore.settings(stack());
        int o = LaserStrip.option(tile);
        if (o >= 0) return switch (o) {
            case LaserRestore.OPT_MATERIAL -> new Value(T + "value." + LaserRestore.MATERIAL_KEYS[r.material()], ValueChip.Kind.CHOICE);
            case LaserRestore.OPT_LAYERS -> new Value(T + "value.layers", ValueChip.Kind.CHOICE, r.layers());
            default -> new Value(onOff(LaserRestore.on(r, o)), ValueChip.of(LaserRestore.on(r, o)));
        };
        LaserModules.Kind mk = LaserStrip.moduleIndex(tile) >= 0 ? moduleOf(tile) : null;
        if (mk != null) return new Value(onOff(mk.on()), ValueChip.of(mk.on()));
        return switch (tile) {
            case LaserStrip.MODE -> new Value(MODE[s.mode()], ValueChip.Kind.CHOICE);
            case LaserStrip.SIZE -> {
                if (s.mode() == LaserDrillMath.VEIN) yield new Value(T + "value.vein", ValueChip.Kind.CHOICE, LaserDrillMath.veinLimit(LaserDrillConfig.tuning(), tier()));
                int[] sz = size();
                if (sz == null) yield new Value(T + "value.size", ValueChip.Kind.CHOICE, 1, 1);
                yield new Value(T + "value.size_max", ValueChip.Kind.CHOICE, 2 * sz[0] + 1, 2 * sz[1] + 1); // #412: "5x5 (max 9)"
            }
            case LaserStrip.LENGTH -> new Value(T + "value.length", ValueChip.Kind.CHOICE, s.length());
            case LaserStrip.FLOOR -> new Value(onOff(s.keepFloor()), ValueChip.of(s.keepFloor()));
            case LaserStrip.FILTER -> fitted().filter() ? new Value(onOff(LaserFilters.filter(stack()).on()), ValueChip.of(LaserFilters.filter(stack()).on()))
                    : none();
            case LaserStrip.MAGNET -> fitted().magnet() ? new Value(onOff(s.magnet()), ValueChip.of(s.magnet())) : none();
            case LaserStrip.LIGHT -> fitted().light() ? new Value(onOff(s.light()), ValueChip.of(s.light())) : none();
            case LaserStrip.CHEST -> !fitted().riftLink() ? none() : LaserDrillLink.link(stack()) == null ? new Value(T + "value.unlinked", ValueChip.Kind.OFF)
                    : new Value(onOff(s.chest()), ValueChip.of(s.chest()));
            case LaserStrip.TANK -> !fitted().tankLink() ? none() : LaserDrillTank.link(stack()) == null ? new Value(T + "value.unlinked", ValueChip.Kind.OFF)
                    : new Value(TANK[s.tank()], s.tank() == LaserDrillMath.TANK_OFF ? ValueChip.Kind.OFF : ValueChip.Kind.CHOICE);
            case LaserStrip.FILL -> !fitted().fill() ? none() : LaserDrillMath.fillBlock(s.fill()) == null ? new Value(T + "value.off", ValueChip.Kind.OFF)
                    : new Value(T + "value.on", ValueChip.Kind.CHOICE); // the tile's icon is the block
            case LaserStrip.RESTORE_ON -> new Value(onOff(active().restore()), ValueChip.of(active().restore())); // #471
            case LaserStrip.TAKE_OUT -> {
                long total = LaserDrillRestore.store(stack()).total();
                yield total == 0 ? none() : new Value(T + "value.blocks", ValueChip.Kind.CHOICE, NumberFormat.full(total));
            }
            case LaserStrip.HUM -> s.muted() ? new Value(T + "value.muted", ValueChip.Kind.OFF) : new Value(T + "value.volume", ValueChip.Kind.CHOICE, s.hum());
            case LaserStrip.VOLUME -> s.muted() ? new Value(T + "value.muted", ValueChip.Kind.OFF) : new Value(T + "value.volume", ValueChip.Kind.CHOICE, s.volume());
            case LaserStrip.SOUNDS -> new Value(onOff(!s.muted()), ValueChip.of(!s.muted()));
            // #418: "Sure?" after the first click, else the digs that can be undone
            case LaserStrip.UNDO -> undoAsked() ? new Value(T + "value.sure", ValueChip.Kind.CHOICE)
                    : undoDigs == 0 ? none() : new Value(T + "value.digs", ValueChip.Kind.CHOICE, undoDigs);
            default -> none();
        };
    }

    private static Value none() {
        return new Value(T + "value.none", ValueChip.Kind.OFF);
    }

    /** The full value text (the info line). The Fill tile names its block. */
    private Component valueText(int tile) {
        if (tile == LaserStrip.FILL && fitted().fill()) {
            ItemStack b = fillItem(settings().fill());
            if (!b.isEmpty()) return b.getHoverName();
        }
        Value v = value(tile);
        return tr(v.key(), v.args());
    }

    /** The tile can change now (its module fitted, its mode uses it, there is something to undo or take out). */
    private boolean usable(int tile) {
        String need = LaserStrip.needsModule(tile);
        if (need != null && kind(need) == null) return false;
        int mode = settings().mode();
        return switch (tile) {
            case LaserStrip.SIZE -> mode != LaserDrillMath.VEIN && size() != null;
            case LaserStrip.UNDO -> undoDigs > 0;
            case LaserStrip.TAKE_OUT -> LaserDrillRestore.store(stack()).total() > 0;
            default -> {
                int o = LaserStrip.option(tile);
                yield o < 0 || LaserRestore.used(LaserDrillRestore.settings(stack()), o);
            }
        };
    }

    private boolean locked(int tile) {
        return LaserStrip.locked(tile, tier(), creative());
    }

    /** #404: the tile's module is fitted but switched off (on the Modules tab): drawn dimmer, a click switches it on. */
    private boolean switchedOff(int tile) {
        if (LaserStrip.moduleIndex(tile) >= 0) return false;
        LaserModules.Kind k = kind(LaserStrip.needsModule(tile));
        return k != null && k.switchable() && !k.on();
    }

    private boolean dimmed(int tile) {
        return locked(tile) || !usable(tile) || switchedOff(tile);
    }

    /** 437c: the line a locked tile shows: the tier it needs ("Needs a Draconic drill or better."). */
    private Component lockedLine(int tile) {
        return tr(LaserStrip.lockedKey(tile));
    }

    /** Why a tile can't change now. */
    private Component why(int tile) {
        return tr(LaserStrip.whyKey(tile, settings().mode()));
    }

    /** What the tile does: its .info text (the tooltip shows it whole). */
    private Component info(int tile) {
        return tr(LaserStrip.infoKey(tile, settings().mode()));
    }

    /** #474: the lang key of the end of the picked tile's info line: why it is locked, off or dimmed, else what it does. */
    private String whatKey(int tile) {
        int mode = settings().mode();
        return locked(tile) ? LaserStrip.lockedKey(tile) : switchedOff(tile) ? T + "why.switched_off" : !usable(tile) ? LaserStrip.whyKey(tile, mode) : LaserStrip.infoKey(tile, mode);
    }

    /**
     * The info line: what was said for 2 s, else "Name: value." and the reason it is dimmed or what it does. #474: the
     * end text's {@code .short} or {@code .shorter} form when the full one needs more than {@link LaserStrip#INFO_LINES}.
     */
    private String infoLine(Font font, int[] colour) {
        colour[0] = ListColours.text();
        if (undoAsked()) {
            colour[0] = 0xFFFFAA00;
            return tr(T + "undo.ask", undoBlocks).getString(); // #418
        }
        if (said != null && ScreenClock.millis() - saidAt < 2000) {
            colour[0] = saidColour;
            return said;
        }
        int tile = pickedTile();
        if (tile < 0) {
            colour[0] = ListColours.dim();
            if (tab == LaserStrip.RESTORE) return tr(T + "why.no_restore").getString();
            KeyMapping k = com.brandon3055.draconicevolution.client.keybinding.KeyBindings.toolModules;
            return tr(T + "status.no_modules", k == null ? Component.literal("Shift + C") : k.getTranslatedKeyMessage()).getString();
        }
        LaserDrillNet.Plan plan = tile == LaserStrip.RESTORE_ON ? plan() : null;
        if (plan != null) { // #478: the Restore tile's line is the preview: what the next fill puts down, and the blocks you have
            colour[0] = planColour(plan);
            List<String> forms = planTexts(plan);
            for (String f : forms) if (TextTrim.lineCount(font::width, f, LaserStrip.INFO_ROOM) <= LaserStrip.INFO_LINES) return f;
            return forms.getLast();
        }
        Component name = fullName(tile), value = valueText(tile);
        String line = "";
        for (String what : ladder(whatKey(tile))) {
            line = tr(T + "info.line", name, value, what).getString();
            if (TextTrim.lineCount(font::width, line, LaserStrip.INFO_ROOM) <= LaserStrip.INFO_LINES) break;
        }
        return line;
    }

    // ------------------------------------------------------------------ #478: Restore's preview

    /**
     * #478: the Restore preview for this drill (the server's, {@link RestorePlanView}): the area box's in Area mode,
     * else the grid's where it aims; null while Restore is off or there is none.
     */
    private LaserDrillNet.@Nullable Plan plan() {
        if (export) return exportPlan;
        if (!active().restore()) return null;
        return RestorePlanView.current(LaserRestoreArea.on(stack()));
    }

    /** A block's shown name from its id ("Grass Block"); the id itself when it is not known. */
    private static String blockName(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) return id;
        return BuiltInRegistries.BLOCK.getValue(rl).getName().getString();
    }

    /** #478: the preview line's forms, longest first ({@link LaserStrip#planLadder}). */
    private static List<String> planTexts(LaserDrillNet.Plan p) {
        return LaserStrip.planLadder(p.result(), p.area(), p.percent(), (k, a) -> tr(k, a).getString(), LaserDrillStrip::blockName, NumberFormat::full);
    }

    /** #478: red when the player lacks blocks, grey while the box is still being counted, else green. */
    private static int planColour(LaserDrillNet.Plan p) {
        if (p.area() && p.percent() < 100) return ListColours.dim();
        return p.result().isShort() ? 0xFFFF5555 : 0xFF55FF55;
    }

    /** The key help as one row: "Click: change · Scroll: move; Shift + scroll or 1-5 for tabs". */
    private static Component help() {
        return Component.literal(String.join(KeyHints.ROW_SEPARATOR, KeyHints.of().click(T + "hint.change").scroll(T + "hint.move")
                .lines((k, a) -> tr(k, a).getString())));
    }

    // ------------------------------------------------------------------ changing

    private void say(Component line, ChatFormatting colour) {
        said = line.getString();
        Integer c = colour.getColor();
        saidColour = c == null ? ListColours.text() : 0xFF000000 | c;
        saidAt = ScreenClock.millis();
    }

    private int handNo() {
        return hand == InteractionHand.MAIN_HAND ? 0 : 1;
    }

    private static boolean canSend(net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<?> type) {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(type);
    }

    /** Sends one setting; shown at once on our copy, the server's copy comes back with the item. */
    private void send(int key, int value, int tile) {
        if (export) return;
        ItemStack stack = stack();
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return;
        LaserDrillNet.set(stack, drill.tier, key, value);
        if (canSend(LaserDrillNet.Set.TYPE)) ClientPacketDistributor.sendToServer(new LaserDrillNet.Set(handNo(), key, value));
        say(tr(T + "changed", fullName(tile), valueText(tile)), ChatFormatting.GREEN);
    }

    /** #400: switches a module kind on or off; the server checks it and the item comes back. */
    private void toggle(LaserModules.Kind k) {
        if (export) return;
        if (!k.switchable()) {
            say(tr(T + "why.always_on", kindName(k)), ChatFormatting.GOLD);
            return;
        }
        boolean on = !k.on();
        LaserModules.setOn(stack(), k.type(), on); // shown at once on our copy
        readAt = Long.MIN_VALUE;
        if (canSend(LaserDrillNet.Toggle.TYPE)) ClientPacketDistributor.sendToServer(new LaserDrillNet.Toggle(handNo(), k.type(), on));
        say(tr(T + "changed", kindName(k), tr(onOff(on))), ChatFormatting.GREEN);
    }

    /** A click ({@code dir} 1) or right-click (-1) on a tile; {@code shift} for Filter's filter screen. */
    void change(int tile, int dir, boolean shift) {
        if (tile < 0) return;
        if (tile == LaserStrip.UNDO) {
            undo(dir);
            return;
        }
        if (locked(tile)) { // 437c: the tier table
            say(lockedLine(tile), ChatFormatting.GOLD);
            return;
        }
        LaserModules.Kind mk = LaserStrip.moduleIndex(tile) >= 0 ? moduleOf(tile) : null;
        if (mk != null) {
            toggle(mk);
            return;
        }
        if (tile == LaserStrip.RESTORE_ON) { // #471: Restore on / off is the module's switch
            LaserModules.Kind k = kind(LaserModules.RESTORE);
            if (k != null) toggle(k);
            return;
        }
        if (tile == LaserStrip.FILTER && shift && dir > 0) {
            openFilter();
            return;
        }
        if (switchedOff(tile) && dir > 0) { // #404: a dimmed tile: a click switches its module back on
            toggle(kind(LaserStrip.needsModule(tile)));
            return;
        }
        if (tile == LaserStrip.TAKE_OUT) {
            takeOut();
            return;
        }
        if (!usable(tile)) {
            say(why(tile), ChatFormatting.GOLD);
            return;
        }
        int o = LaserStrip.option(tile);
        if (o >= 0) {
            stepOption(o, dir, tile);
            return;
        }
        LaserDrillMath.Settings s = settings();
        int value = switch (tile) {
            case LaserStrip.MODE -> LaserDrillMath.nextMode(s.mode(), dir);
            case LaserStrip.SIZE -> {
                int[] sz = size();
                yield LaserStrip.cycle(sz[0], 0, sz[1], 1, dir);
            }
            case LaserStrip.LENGTH -> LaserStrip.cycle(s.length(), LaserDrillMath.MIN_LENGTH, LaserDrillMath.MAX_LENGTH, LaserDrillMath.LENGTH_STEP, dir);
            case LaserStrip.FLOOR -> s.keepFloor() ? 0 : 1;
            case LaserStrip.FILTER -> LaserFilters.filter(stack()).on() ? 0 : 1;
            case LaserStrip.MAGNET -> s.magnet() ? 0 : 1;
            case LaserStrip.CHEST -> s.chest() ? 0 : 1;
            case LaserStrip.LIGHT -> s.light() ? 0 : 1;
            case LaserStrip.FILL -> LaserDrillMath.stepFill(s.fill(), dir);
            case LaserStrip.TANK -> LaserDrillMath.stepTank(s.tank(), dir);
            case LaserStrip.HUM -> LaserStrip.cycle(s.hum(), 0, LaserDrillMath.MAX_VOLUME, LaserDrillMath.VOLUME_STEP, dir);
            case LaserStrip.VOLUME -> LaserStrip.cycle(s.volume(), 0, LaserDrillMath.MAX_VOLUME, LaserDrillMath.VOLUME_STEP, dir);
            case LaserStrip.SOUNDS -> s.muted() ? 0 : 1;
            default -> -1;
        };
        int key = LaserStrip.key(tile);
        if (key >= 0 && value >= 0) send(key, value, tile);
    }

    /** Steps a Restore option and sends the drill's whole Restore settings (the server checks them). */
    private void stepOption(int option, int dir, int tile) {
        if (export) return;
        LaserRestore.Settings next = LaserRestore.step(LaserDrillRestore.settings(stack()), option, dir);
        ItemStack stack = stack();
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return;
        LaserDrillNet.set(stack, drill.tier, LaserDrillMath.K_RESTORE, next.pack()); // shown at once on our copy
        if (canSend(LaserDrillNet.Set.TYPE)) ClientPacketDistributor.sendToServer(new LaserDrillNet.Set(handNo(), LaserDrillMath.K_RESTORE, next.pack()));
        say(tr(T + "changed", fullName(tile), valueText(tile)), ChatFormatting.GREEN);
    }

    /** #467: Take out: the server moves the store into the inventory (what doesn't fit stays) and says in chat how it went. */
    private void takeOut() {
        if (LaserDrillRestore.store(stack()).total() == 0) {
            say(tr(T + "restore.store.empty"), ChatFormatting.GOLD);
            return;
        }
        if (export || !canSend(LaserDrillNet.TakeOut.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.TakeOut(handNo()));
        say(tr(T + "restore.take_out.sent"), ChatFormatting.GREEN);
    }

    /** Part 4: the filter screen for this drill (Shift + click on the Filter tile); the server opens it. */
    private void openFilter() {
        if (!usable(LaserStrip.FILTER)) {
            say(why(LaserStrip.FILTER), ChatFormatting.GOLD);
            return;
        }
        if (export || !canSend(LaserDrillNet.OpenFilter.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.OpenFilter(handNo()));
    }

    /** #418: the first Undo click is still waiting for its second. */
    private boolean undoAsked() {
        return undoAsked != 0 && ScreenClock.millis() - undoAsked < UNDO_CONFIRM;
    }

    /** #418: a click asks, a second click within {@link #UNDO_CONFIRM} undoes; a right-click takes the question back. */
    private void undo(int dir) {
        if (dir < 0) {
            if (undoAsked()) say(tr(T + "undo.cancelled"), ChatFormatting.GRAY);
            undoAsked = 0;
            return;
        }
        if (!usable(LaserStrip.UNDO)) {
            say(why(LaserStrip.UNDO), ChatFormatting.GOLD);
            return;
        }
        if (!undoAsked()) {
            undoAsked = ScreenClock.millis();
            return;
        }
        undoAsked = 0;
        if (export || !canSend(LaserDrillNet.Undo.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.Undo(handNo()));
        say(tr(T + "undo.sent"), ChatFormatting.GREEN);
    }

    // ------------------------------------------------------------------ input (from the screen)

    /** The mouse wheel: 1 = turned down (next). With Shift, the tab. */
    void scroll(int dir, boolean shift) {
        if (shift) {
            openTab(LaserStrip.tab(tab, dir));
            return;
        }
        int n = tiles().size();
        if (n == 0) return;
        pick[tab] = LaserStrip.move(picked(), n, dir);
        picked();
        UiSounds.Client.click();
    }

    void openTab(int t) {
        if (t < 0 || t >= LaserStrip.TABS || t == tab) return;
        tab = t;
        if (!export) lastTab = t;
        picked();
        UiSounds.Client.click();
    }

    /** A click at screen point (x, y): a tab opens it, a tile is picked and changed, anywhere else changes the picked tile. */
    void click(double x, double y, int button) {
        if (button > 1) return;
        double rx = x - strip.xMin(), ry = y - strip.yMin();
        int t = tabAt(rx, ry);
        if (t >= 0) {
            openTab(t);
            return;
        }
        int at = LaserStrip.tileAt(rx, ry);
        List<Integer> tiles = tiles();
        if (at >= 0) {
            int i = first[tab] + at;
            if (i >= tiles.size()) return;
            pick[tab] = i;
        }
        UiSounds.Client.click();
        change(pickedTile(), button == 1 ? -1 : 1, Minecraft.getInstance().hasShiftDown());
    }

    /** The mouse moved onto a tile: that tile is picked. */
    void mouseMoved(double x, double y) {
        if (x == lastMouseX && y == lastMouseY) return;
        lastMouseX = x;
        lastMouseY = y;
        int at = LaserStrip.tileAt(x - strip.xMin(), y - strip.yMin());
        if (at >= 0 && first[tab] + at < tiles().size()) pick[tab] = first[tab] + at;
    }

    // ------------------------------------------------------------------ the screen

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return new GuiElement<>(gui);
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initFullscreenGui();
        gui.setPauseScreen(false);
        gui.renderScreenBackground(false);
        GuiElement<?> root = gui.getRoot();
        strip = new Strip(root);
        strip.constrain(LEFT, dynamic(() -> (double) LaserStrip.left(gui.scaledScreenWidth())))
                .constrain(TOP, dynamic(() -> (double) LaserStrip.top(gui.scaledScreenHeight())))
                .constrain(WIDTH, literal(LaserStrip.W)).constrain(HEIGHT, literal(LaserStrip.H));
    }

    /** Tab {@code i}'s left edge and width on the tab row (the open tab is wider: it shows its name). */
    private int[] tabBox(Font font, int i) {
        int x = LaserStrip.PAD;
        for (int k = 0; k < i; k++) x += tabWidth(font, k) + 1;
        return new int[]{x, tabWidth(font, i)};
    }

    private int tabWidth(Font font, int i) {
        return LaserStrip.tabWidth(i == tab, font.width(tr(T + "tab." + LaserStrip.TAB_NAMES[i]).getString()));
    }

    private int tabAt(double rx, double ry) {
        if (ry < LaserStrip.PAD || ry >= LaserStrip.PAD + LaserStrip.TAB_H) return -1;
        Font font = strip.font();
        for (int i = 0; i < LaserStrip.TABS; i++) {
            int[] b = tabBox(font, i);
            if (rx >= b[0] && rx < b[0] + b[1]) return i;
        }
        return -1;
    }

    /** A tab with nothing to show (Restore without the module, Modules with none to switch) is drawn grey. */
    private boolean emptyTab(int i) {
        return tiles(i).isEmpty();
    }

    /** The energy a swing now (Vein: a block), or "free" for the Creative drill (#401). */
    private List<String> energyTexts() {
        refresh();
        if (LaserDrillBuiltIn.is(stack())) return List.of(tr(T + "value.free").getString());
        LaserDrillMath.Settings s = settings();
        int[] sz = size();
        int width = s.mode() == LaserDrillMath.VEIN || sz == null ? 1 : 2 * sz[0] + 1;
        String amount = NumberFormat.full(perBlock * LaserStrip.swingBlocks(s.mode(), width));
        return ladder(s.mode() == LaserDrillMath.VEIN ? T + "energy.block" : T + "energy.swing", amount);
    }

    private List<Component> tooltip(int tile) {
        List<Component> tip = new ArrayList<>();
        if (tile < 0) return tip;
        LaserModules.Kind mk = LaserStrip.moduleIndex(tile) >= 0 ? moduleOf(tile) : null;
        tip.add(mk != null && mk.count() > 1 ? tr(T + "modules.count", kindName(mk), mk.count()) : fullName(tile));
        tip.add(valueText(tile).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(info(tile).copy().withStyle(ChatFormatting.GRAY));
        if (mk != null && LaserModules.SOULBOUND.equals(mk.type())) tip.add(tr(T + "modules.soulbound.info").withStyle(ChatFormatting.GOLD));
        int o = LaserStrip.option(tile);
        if (tile == LaserStrip.SIZE) { // #412: the drill's own limit (the tier's, or the Creative drill's 15x15)
            int cap = LaserDrillMath.maxWidth(LaserDrillConfig.tuning(), tier(), LaserDrillBuiltIn.is(stack()));
            tip.add(tr(T + "size.limit", cap, cap).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (tile == LaserStrip.CHEST && LaserDrillLink.link(stack()) instanceof LaserDrillLink.Link l) {
            var lvl = Minecraft.getInstance().level;
            tip.add(tr(T + "chest.linked", l.describe(lvl == null ? null : lvl.dimension().identifier().toString())).withStyle(ChatFormatting.DARK_AQUA));
            // #608: the reach, and whether the link is reachable from here now
            tip.add(dev.restjack.draconicascension.laserdrill.LaserLinkLine.line(LaserDrillConfig.extras(), tier(), l, Minecraft.getInstance().player)
                    .copy().withStyle(ChatFormatting.DARK_AQUA));
        } else if (tile == LaserStrip.CHEST && fitted().riftLink()) tip.add(tr(T + "chest.how").withStyle(ChatFormatting.DARK_GRAY));
        if (tile == LaserStrip.TANK && LaserDrillTank.link(stack()) instanceof LaserDrillTank.TankLink t)
            tip.add(tr(T + "tank.linked", t.describe()).withStyle(ChatFormatting.DARK_AQUA));
        else if (tile == LaserStrip.TANK && fitted().tankLink()) tip.add(tr(T + "tank.how").withStyle(ChatFormatting.DARK_GRAY));
        if (tile == LaserStrip.FILTER && fitted().filter()) {
            LaserFilter.Filter f = LaserFilters.filter(stack());
            int slots = LaserFilter.slots(tier());
            tip.add(tr(T + "filter.boxes", f.count(slots), slots).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (tile == LaserStrip.HUM || tile == LaserStrip.VOLUME || tile == LaserStrip.SOUNDS) {
            LaserDrillMath.Settings s = settings();
            tip.add(tr(T + "volume.levels", s.volume(), s.hum()).withStyle(ChatFormatting.DARK_AQUA));
            if (active().muffler()) { // #419: a Muffler that is on turns both down for everyone
                int pct = LaserDrillConfig.mufflerPercent();
                tip.add(tr(T + "volume.muffled", pct, LaserDrillMath.muffled(s.breakLevel(), true, pct),
                        LaserDrillMath.muffled(s.humLevel(), true, pct)).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        if (tile == LaserStrip.UNDO) { // #418
            if (undoDigs > 0) tip.add(tr(T + "undo.newest", undoBlocks).withStyle(ChatFormatting.DARK_AQUA));
            tip.add((LaserDrillConfig.undoMinutes() > 0 ? tr(T + "undo.kept", LaserDrillConfig.undoDigs(), NumberFormat.duration(LaserDrillConfig.undoMinutes() * 60L))
                    : tr(T + "undo.kept.logout", LaserDrillConfig.undoDigs())).withStyle(ChatFormatting.DARK_GRAY));
        }
        if (o == LaserRestore.OPT_MATERIAL || o == LaserRestore.OPT_KEEP || tile == LaserStrip.TAKE_OUT || tile == LaserStrip.RESTORE_ON)
            tip.addAll(storeLines()); // 437c; #479 Keep fill
        if (o == LaserRestore.OPT_AREA) tip.addAll(areaLines()); // #438
        if (tile == LaserStrip.RESTORE_ON && plan() instanceof LaserDrillNet.Plan pl) // #478: the preview in full
            tip.add(Component.literal(planTexts(pl).getFirst()).withColor(planColour(pl) & 0xFFFFFF));
        if (locked(tile)) tip.add(lockedLine(tile).copy().withStyle(ChatFormatting.GOLD));
        else if (switchedOff(tile)) tip.add(tr(T + "why.switched_off").withStyle(ChatFormatting.GOLD));
        else if (!usable(tile)) tip.add(why(tile).copy().withStyle(ChatFormatting.GOLD));
        KeyHints keys = KeyHints.of();
        if (tile == LaserStrip.UNDO) keys.click(T + "hint.undo").rightClick(T + "hint.undo_cancel");
        else if (tile == LaserStrip.TAKE_OUT) keys.click(T + "hint.take_out");
        else if (value(tile).kind() == ValueChip.Kind.CHOICE && !locked(tile)) keys.click(T + "hint.next").rightClick(T + "hint.back_value");
        else if (!locked(tile)) keys.click(T + "hint.toggle");
        if (tile == LaserStrip.FILTER && fitted().filter()) keys.shiftClick(T + "hint.edit_filter");
        tip.addAll(ScreenKit.hints(keys));
        tip.add(help().copy().withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    /** 437c: the Restore store's lines: blocks in it of the most, then each kind. */
    private List<Component> storeLines() {
        List<Component> out = new ArrayList<>();
        LaserRestore.Store st = LaserDrillRestore.store(stack());
        out.add(tr(T + "restore.store", NumberFormat.full(st.total()), NumberFormat.full(LaserDrillConfig.restoreStore())).withStyle(ChatFormatting.DARK_AQUA));
        for (var e : st.counts().entrySet())
            out.add(tr(T + "restore.store.item", NumberFormat.full(e.getValue()),
                    new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()))).getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }

    /** #438: the drill's area restore lines: a first corner, or how far the job is; how to use it. */
    private List<Component> areaLines() {
        List<Component> out = new ArrayList<>();
        LaserRestore.Area a = LaserDrillRestore.area(stack());
        String k = "tooltip.draconicascension.laser_drill.area.";
        if (a != null && !a.running()) out.add(tr(k + "first", a.a().x(), a.a().y(), a.a().z()).withStyle(ChatFormatting.DARK_AQUA));
        else if (a != null) out.add(tr(k + "progress", a.percent(), NumberFormat.full(a.placed())).withStyle(ChatFormatting.DARK_AQUA));
        out.add(tr(T + "restore.area.how").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** Part 3b: the Fill tile's block as an item (empty when off). */
    private static ItemStack fillItem(int fill) {
        String id = LaserDrillMath.fillBlock(fill);
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    /** The tile's icon, or empty for Mode and Size (they draw their pattern and square). */
    private ItemStack icon(int tile) {
        LaserModules.Kind mk = moduleOf(tile);
        int o = LaserStrip.option(tile);
        if (o >= 0) return new ItemStack(RESTORE_ICON[o]);
        if (tile == LaserStrip.FILL && !fillItem(settings().fill()).isEmpty()) return fillItem(settings().fill());
        if (mk != null && tile != LaserStrip.SIZE) return new ItemStack(mk.item()); // the real module
        return switch (tile) {
            case LaserStrip.LENGTH -> new ItemStack(Items.RAIL);
            case LaserStrip.FLOOR -> new ItemStack(Items.SMOOTH_STONE_SLAB);
            case LaserStrip.FILTER -> new ItemStack(Items.HOPPER);
            case LaserStrip.MAGNET -> new ItemStack(Items.LODESTONE);
            case LaserStrip.CHEST -> new ItemStack(Items.CHEST);
            case LaserStrip.TANK -> new ItemStack(Items.BUCKET);
            case LaserStrip.FILL -> new ItemStack(Items.COBBLESTONE);
            case LaserStrip.LIGHT -> new ItemStack(Items.TORCH);
            case LaserStrip.RESTORE_ON -> new ItemStack(Items.GRASS_BLOCK);
            case LaserStrip.TAKE_OUT -> new ItemStack(Items.BARREL);
            case LaserStrip.HUM -> new ItemStack(Items.AMETHYST_CLUSTER);
            case LaserStrip.VOLUME -> new ItemStack(Items.NOTE_BLOCK);
            case LaserStrip.SOUNDS -> new ItemStack(Items.JUKEBOX);
            case LaserStrip.UNDO -> new ItemStack(Items.RECOVERY_COMPASS); // #382: drawn with LiveItemIcon (a fixed frame in the export)
            default -> ItemStack.EMPTY;
        };
    }

    /** The first text of {@code ladder} that fits {@code room}, else the last one trimmed. */
    private static String fit(Font font, List<String> ladder, int room) {
        for (String s : ladder) if (font.width(s) <= room) return s;
        return TextTrim.trim(font::width, ladder.getLast(), room);
    }

    /** The strip itself: draws the tabs, tiles and info line; its tooltip is the tile under the mouse. */
    private final class Strip extends GuiElement<Strip> implements BackgroundRender {
        Strip(GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                var gui = getModularGui();
                int at = LaserStrip.tileAt(gui.computeMouseX() - xMin(), gui.computeMouseY() - yMin());
                List<Integer> t = tiles();
                return at < 0 || first[tab] + at >= t.size() ? List.of() : tooltip(t.get(first[tab] + at));
            });
            setTooltipDelay(10);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            Font font = r.font();
            double x0 = xMin(), y0 = yMin();
            int bg = ListColours.bg(), edge = ListColours.edge(), text = ListColours.text(), dim = ListColours.dim();
            int tierRgb = 0xFF000000 | TierColours.rgb(tier());
            r.borderRect(x0, y0, LaserStrip.W, LaserStrip.H, 1, (bg & 0xFFFFFF) | 0xE0000000, edge);
            // tabs
            for (int i = 0; i < LaserStrip.TABS; i++) {
                int[] b = tabBox(font, i);
                double tx = x0 + b[0], ty = y0 + LaserStrip.PAD;
                boolean open = i == tab;
                if (open) r.borderRect(tx, ty, b[1], LaserStrip.TAB_H, 1, ListColours.hover(), tierRgb);
                int colour = emptyTab(i) && !open ? dim : text;
                r.drawString(String.valueOf(i + 1), tx + 3, ty + 5, colour, false);
                LiveItemIcon.draw(r, new ItemStack(TAB_ICON[i]), tx + 11, ty + 1);
                if (open) r.drawString(tr(T + "tab." + LaserStrip.TAB_NAMES[i]).getString(), tx + LaserStrip.TAB_W, ty + 5, colour, false);
            }
            // top right: energy a swing, and the Restore store
            int[] nameBox = tabBox(font, tab);
            int room = LaserStrip.W - LaserStrip.PAD - 2 - (LaserStrip.TABS > 0 ? tabBox(font, LaserStrip.TABS - 1)[0] + tabBox(font, LaserStrip.TABS - 1)[1] : nameBox[0]) - 4;
            double right = x0 + LaserStrip.W - LaserStrip.PAD - 2;
            String energy = fit(font, energyTexts(), room);
            int energyColour = 0xFFFFAA00;
            LaserDrillNet.Plan plan = tab == LaserStrip.RESTORE ? plan() : null;
            if (plan != null) { // #478: on the Restore tab, what the next fill needs ("Fills 42", red "10 short")
                energy = fit(font, List.of(LaserStrip.planTop(plan.result(), plan.area(), plan.percent(), (k, a) -> tr(k, a).getString(), NumberFormat::full)), room);
                energyColour = planColour(plan);
            }
            boolean store = fitted().restore();
            double ey = y0 + LaserStrip.PAD + (store ? 0 : 5);
            r.drawString(energy, right - font.width(energy), ey, energyColour, false);
            if (store) {
                String st = fit(font, ladder(T + "store.count", NumberFormat.full(LaserDrillRestore.store(stack()).total())), room);
                r.drawString(st, right - font.width(st), ey + 9, 0xFF55FFFF, false);
            }
            // tiles
            List<Integer> tiles = tiles();
            int sel = picked(), from = first[tab];
            for (int k = 0; k < LaserStrip.SHOWN && from + k < tiles.size(); k++)
                tile(r, font, tiles.get(from + k), x0 + LaserStrip.TILES_X + k * LaserStrip.PITCH, y0 + LaserStrip.TILES_Y, from + k == sel, tierRgb);
            if (from > 0) r.drawString("<", x0 + 1, y0 + LaserStrip.TILES_Y + 15, text, false);
            if (from + LaserStrip.SHOWN < tiles.size()) r.drawString(">", x0 + LaserStrip.W - 6, y0 + LaserStrip.TILES_Y + 15, text, false);
            // info line(s)
            int[] colour = new int[1];
            List<String> lines = TextTrim.lines(font::width, infoLine(font, colour), LaserStrip.INFO_ROOM, LaserStrip.INFO_LINES);
            for (int k = 0; k < lines.size(); k++)
                r.drawString(lines.get(k), x0 + LaserStrip.PAD + 1, y0 + LaserStrip.INFO_Y + k * LaserStrip.LINE, colour[0], false);
        }

        private void tile(GuiRender r, Font font, int tile, double x, double y, boolean picked, int tierRgb) {
            boolean dimmed = dimmed(tile), locked = locked(tile);
            r.borderRect(x, y, LaserStrip.TILE_W, LaserStrip.TILE_H, 1, picked ? ListColours.hover() : (ListColours.bg() & 0xFFFFFF) | 0xC0000000,
                    picked ? tierRgb : ListColours.edge());
            double cx = x + LaserStrip.TILE_W / 2.0, iy = y + LaserStrip.ICON_Y;
            if (tile == LaserStrip.MODE) modePicture(r, cx - 8, iy);
            else if (tile == LaserStrip.SIZE) sizePicture(r, cx - 8, iy, tierRgb);
            else {
                ItemStack icon = icon(tile);
                if (!icon.isEmpty()) LiveItemIcon.draw(r, icon, cx - 8, iy);
            }
            if (dimmed) r.rect(x + 1, y + 1, LaserStrip.TILE_W - 2, LaserStrip.TILE_H - 2, UiIcons.OFF_DIM);
            if (locked) r.texRect(UiIcons.Client.material(UiIcons.LOCK), x + LaserStrip.TILE_W - 10, y + 2, 8, 8);
            int text = dimmed ? ListColours.dim() : ListColours.text();
            String name = fit(font, names(tile), LaserStrip.NAME_ROOM);
            r.drawString(name, cx - font.width(name) / 2.0, y + LaserStrip.NAME_Y, text, false);
            Value v = value(tile);
            List<String> values = tile == LaserStrip.FILL && fitted().fill() && LaserDrillMath.fillBlock(settings().fill()) != null
                    ? List.of(valueText(tile).getString(), tr(T + "value.on").getString()) : ladder(v.key(), v.args());
            String value = fit(font, values, LaserStrip.CHIP_ROOM);
            int cw = ValueChip.width(font.width(value), LaserStrip.CHIP_PAD, LaserStrip.TILE_W - 2);
            r.rect(cx - cw / 2.0, y + LaserStrip.CHIP_Y, cw, LaserStrip.CHIP_H, ValueChip.fill(v.kind(), dimmed));
            r.drawString(value, cx - font.width(value) / 2.0, y + LaserStrip.CHIP_Y + 1, dimmed ? ValueChip.DIM_TEXT : ValueChip.TEXT, false);
        }

        /** #474: the Mode tile's picture ({@link LaserStrip#modePicture}): 5 x 5 cells of 3 px, on whole pixels. */
        private void modePicture(GuiRender r, double x, double y) {
            int[] cells = LaserStrip.modePicture(settings().mode());
            int g = LaserStrip.MODE_GRID, c = LaserStrip.MODE_CELL;
            for (int i = 0; i < cells.length; i++) {
                int colour = LaserStrip.CELL_COLOURS[cells[i]];
                if (colour != 0) r.rect(x + (i % g) * c, y + (i / g) * c, c, c, colour);
            }
        }

        /** #474: the Size tile's picture ({@link LaserStrip#sizePicture}): the square it digs as a grid of cells, in the tier colour. */
        private void sizePicture(GuiRender r, double x, double y, int tierRgb) {
            int[] sz = size();
            int w = sz == null || settings().mode() == LaserDrillMath.VEIN ? 1 : 2 * sz[0] + 1;
            int[] px = LaserStrip.sizePicture(w);
            int dark = 0xFF000000 | ((tierRgb >> 1) & 0x7F7F7F) + ((tierRgb >> 2) & 0x3F3F3F); // three quarters as bright
            int box = LaserStrip.SIZE_BOX;
            for (int row = 0; row < box; row++) // one rect per run of a shade, so 1 px cells stay cheap
                for (int col = 0; col < box; ) {
                    int v = px[row * box + col], end = col + 1;
                    while (end < box && px[row * box + end] == v) end++;
                    if (v != 0) r.rect(x + col, y + row, end - col, 1, v == 1 ? tierRgb : dark);
                    col = end;
                }
        }
    }

    /** The strip's screen: closes when the key comes up or the drill leaves the hand; takes the scroll, clicks and number keys. */
    static final class Screen extends DaScreen {
        private final LaserDrillStrip view;

        Screen(LaserDrillStrip view) {
            super(view);
            this.view = view;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            int n = event.key() >= GLFW.GLFW_KEY_1 && event.key() <= GLFW.GLFW_KEY_9 ? event.key() - GLFW.GLFW_KEY_0 : -1;
            int t = LaserStrip.tabOfNumber(n);
            if (t >= 0) {
                view.openTab(t);
                return true;
            }
            return super.keyPressed(event);
        }

        @Override
        public boolean keyReleased(KeyEvent event) {
            if (LaserDrillClient.WHEEL.matches(event)) {
                onClose();
                return true;
            }
            return super.keyReleased(event);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (scrollY == 0) return false;
            view.scroll(scrollY < 0 ? 1 : -1, Minecraft.getInstance().hasShiftDown());
            return true;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            view.click(event.x(), event.y(), event.button());
            return true;
        }

        @Override
        public void mouseMoved(double mouseX, double mouseY) {
            view.mouseMoved(mouseX, mouseY);
            super.mouseMoved(mouseX, mouseY);
        }

        @Override
        public void tick() {
            super.tick();
            if (!(view.stack().getItem() instanceof LaserDrillItem) || !down(LaserDrillClient.WHEEL)) onClose();
        }

        /** The key as it is on the keyboard now (it may come up while the game has no focus). */
        static boolean down(KeyMapping key) {
            Minecraft mc = Minecraft.getInstance();
            InputConstants.Key k = key.getKey();
            if (k.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(mc.getWindow().handle(), k.getValue()) == GLFW.GLFW_PRESS;
            if (k.getType() == InputConstants.Type.KEYSYM && k.getValue() != InputConstants.UNKNOWN.getValue()) return InputConstants.isKeyDown(mc.getWindow(), k.getValue());
            return true;
        }
    }
}
