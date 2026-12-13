package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.IntegerProperty;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.client.RadialWheel;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserFilters;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillLink;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.laserdrill.LaserDrillTank;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.laserdrill.LaserDrillRestore;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.pedestal.WheelGeo;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.ui.WheelLabels;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * The Laser Drill's settings wheel (#375 part 2): hold the wheel key (V) with a drill in a hand. No window, the world
 * darkened behind, the game not paused; letting go of the key closes it. Outer ring, clockwise from the top, the 11
 * slices Mode / Size / Depth / Range / Filter / Magnet / Chest / Floor and (part 3b) Light / Fill / Tank: a click or the mouse wheel up changes a slice
 * one step on, a right-click or the mouse wheel down one step back. Inner ring (the Mode pop-up): the four modes, a
 * click picks one, the current one glows. The middle: the volume (mouse wheel; #403 the laser hum), a click closes.
 * <p>
 * Part 4: Filter turns on with the Filter module (on / off; Shift + click opens the filter screen,
 * {@link LaserFilterScreen}). Part 3: Magnet and Chest turn on with the Magnet and Rift Link
 * modules (Chest shows "not linked" until a container is linked). Part 3b: Light (on / off), Fill (off or the block
 * that fills tunnel walls) and Tank (off, fluids, fluids and XP; "not linked" until a Rift Tank is) with their modules; Range goes up to the tier's range plus Range modules. Size is Draconic's "Mining AOE" grid
 * setting (there only with an AOE module). Every change goes to the server at once ({@link LaserDrillNet.Set}); the
 * server checks and keeps it, and the item comes back with it. A status line under the wheel says what changed.
 * <p>
 * #400: a 12th slice, Modules, turns the wheel into the module page: one slice per fitted module kind (pages of
 * {@link LaserDrillMath#PAGE_SIZE}, the mouse wheel turns the page), a click switches that kind on or off
 * ({@link LaserDrillNet.Toggle}), the middle shows the energy a block and a click there goes back. A kind DA can't
 * switch (Energy storage, modules it doesn't read) shows "always on".
 * <p>
 * #403: a 13th slice, Volume (a note block): a click mutes or unmutes every drill sound, the mouse wheel sets the break
 * sounds. The middle is the Laser hum now (the mouse wheel sets it; the fizzle and the pings follow it).
 * <p>
 * #404: the outer ring shows only what the drill can do now ({@link LaserDrillMath#wheelSlices}): Mode, Depth, Range,
 * Floor and Volume always, each module slice only with its module fitted. A module switched off on the module page keeps
 * its slice, drawn dimmer; a click on it switches it back on. With no modules a line under the wheel says how to fit
 * them. #398: every slice shows its name and value ("Range" / "44"), shortened where the slice is narrow
 * ({@link WheelLabels}); the icon above them when every slice has room for one.
 * <p>
 * #407: the module page's slices show the kind's short name over its on / off ("Range" / "on"), fitted the same way
 * (names in the lang, {@code module.<type>} and its {@code .short}).
 */
public final class LaserDrillWheel implements GuiProvider {
    /** #404: 2 px taller than before for the no-modules line; the wheel sits 2 px higher. */
    static final int W = 240, H = 234, CX = W / 2, CY = 102;
    private static final String T = "screen.draconicascension.laser_drill_wheel.";
    /** Slice names and what each does, by {@code LaserDrillMath.K_*}. */
    private static final String[] NAME = {T + "mode", T + "size", T + "depth", T + "range", T + "filter", T + "magnet", T + "chest", T + "floor", T + "volume",
            T + "light", T + "fill", T + "tank", T + "modules", T + "hum", T + "volume", T + "undo", T + "restore"};
    private static final String[] INFO = {T + "mode.info", T + "size.info", T + "depth.info", T + "range.info", T + "filter.info", T + "magnet.info",
            T + "chest.info", T + "floor.info", T + "volume.info", T + "light.info", T + "fill.info", T + "tank.info", T + "modules.info", T + "hum.info",
            T + "volume.info", T + "undo.info", T + "restore.info"};
    /** Part 3b: the Tank slice's values, by {@code LaserDrillMath.TANK_*}. */
    private static final String[] TANK = {T + "value.off", T + "value.fluids", T + "value.fluids_xp"};
    private static final String[] MODE = {T + "mode.area", T + "mode.ore", T + "mode.vein", T + "mode.tunnel"};
    private static final String[] MODE_INFO = {T + "mode.area.info", T + "mode.ore.info", T + "mode.vein.info", T + "mode.tunnel.info"};
    private static final ItemStack[] MODE_ICON = {new ItemStack(Items.STONE), new ItemStack(Items.DIAMOND_ORE), new ItemStack(Items.RAW_IRON), new ItemStack(Items.RAIL)};
    private static final ItemStack[] ICON = {ItemStack.EMPTY, new ItemStack(Items.STONE_BRICKS), new ItemStack(Items.LADDER), new ItemStack(Items.SPYGLASS),
            new ItemStack(Items.HOPPER), new ItemStack(Items.LODESTONE), new ItemStack(Items.CHEST), new ItemStack(Items.SMOOTH_STONE_SLAB), new ItemStack(Items.NOTE_BLOCK),
            new ItemStack(Items.TORCH), new ItemStack(Items.COBBLESTONE), new ItemStack(Items.BUCKET), new ItemStack(Items.LEVER), ItemStack.EMPTY, ItemStack.EMPTY,
            new ItemStack(Items.RECOVERY_COMPASS), new ItemStack(Items.GRASS_BLOCK)}; // #382: RadialWheel draws it with LiveItemIcon (a fixed frame in the export)
    /** #418: a second click on Undo within this long (ms) undoes; after it, the first click asks again. */
    static final long UNDO_CONFIRM = 3000;
    /** #418: what the server last said: digs the undo can put back, and the newest one's blocks ({@link LaserDrillNet.UndoInfo}). */
    static int undoDigs, undoBlocks;

    /** #418: the server's count for the Undo slice (the client handler; reset on leaving a world). */
    static void undoInfo(LaserDrillNet.UndoInfo info) {
        undoDigs = Math.max(0, info.digs());
        undoBlocks = Math.max(0, info.blocks());
    }

    private final InteractionHand hand;
    /** #390: the dev screen export's drill (no player there); null in play, where the drill is read from the hand. */
    private final java.util.function.Supplier<ItemStack> held;
    private RadialWheel wheel;
    /** #400: the module page is showing, and which page of it. */
    private boolean modulePage;
    private int pageNo;
    /** #437 (437b): the Restore page is showing (a click on the Restore slice opens it). */
    private boolean restorePage;
    /** #418: when Undo was clicked once (ms; 0 = not asked). */
    private long undoAsked;
    /** The last change or refusal, shown for a while in the status line. */
    private Component said;
    private long saidAt;

    LaserDrillWheel(InteractionHand hand) {
        this(hand, null);
    }

    /** #390, dev screen export only ({@link LaserShots}): the wheel drawn for {@code held} instead of the player's hand. */
    LaserDrillWheel(InteractionHand hand, java.util.function.Supplier<ItemStack> held) {
        this(hand, held, -1);
    }

    /** #400, dev screen export only: opens on page {@code page} (0 = the first) of the module page; below 0 the settings. */
    LaserDrillWheel(InteractionHand hand, java.util.function.Supplier<ItemStack> held, int page) {
        this.hand = hand;
        this.held = held;
        this.modulePage = page >= 0;
        this.pageNo = Math.max(0, page);
    }

    /** #467, dev screen export only ({@link LaserShots}): the wheel opened on the Restore page. */
    static LaserDrillWheel restorePage(InteractionHand hand, java.util.function.Supplier<ItemStack> held) {
        LaserDrillWheel w = new LaserDrillWheel(hand, held, -1);
        w.restorePage = true;
        return w;
    }

    /** Opens the wheel for the drill in {@code hand}. */
    static void open(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new Screen(new LaserDrillWheel(hand)));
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

    private LaserDrillMath.Settings settings() {
        return LaserDrills.settings(stack());
    }

    /** Draconic's "Mining AOE" setting: {value, max}, or null without an AOE module. */
    private int[] size() {
        return size(stack());
    }

    private static int[] size(ItemStack stack) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null || !host.hasInt(LaserDrillItem.SIZE_PROP)) return null;
            IntegerProperty prop = host.getInt(LaserDrillItem.SIZE_PROP);
            return new int[]{prop.getValue(), prop.getMax()};
        }
    }

    private ItemStack fittedOf;
    private long fittedAt = Long.MIN_VALUE;
    private LaserModules.Fitted fitted = LaserModules.Fitted.NONE;

    private LaserModules.Fitted active = LaserModules.Fitted.NONE;
    private List<LaserModules.Kind> kinds = List.of();
    private long perBlock;
    /** #404: the outer ring's slices now ({@code K_*}). */
    private int[] keys = LaserDrillMath.BASIC_SLICES;

    /** The drill's DA modules, read at most every 50 ms (the wheel asks for them many times a frame). */
    private LaserModules.Fitted fitted() {
        refresh();
        return fitted;
    }

    private void refresh() {
        ItemStack s = stack();
        long now = dev.restjack.draconicascension.ui.ScreenClock.millis() / 50;
        if (s != fittedOf || now != fittedAt) {
            fitted = LaserModules.fitted(s);
            active = LaserModules.active(s);
            kinds = LaserModules.kinds(s);
            var lvl = Minecraft.getInstance().level;
            perBlock = s.getItem() instanceof LaserDrillItem d ? LaserModules.perBlock(s, d.tier, false, lvl == null ? null : lvl.dimension().identifier().toString()) : 0;
            keys = LaserModules.wheelSlices(size(s) != null, fitted, active, !kinds.isEmpty(), LaserDrillConfig.undoDigs() > 0);
            fittedOf = s;
            fittedAt = now;
        }
    }

    /** #400: the fitted module kinds, in page order. */
    private List<LaserModules.Kind> kinds() {
        refresh();
        return kinds;
    }

    /** #400: the kinds on the page shown now. */
    private List<LaserModules.Kind> pageKinds() {
        List<LaserModules.Kind> all = kinds();
        int pages = LaserDrillMath.pages(all.size());
        pageNo = Math.max(0, Math.min(pages - 1, pageNo));
        int from = pageNo * LaserDrillMath.PAGE_SIZE;
        return all.subList(Math.min(from, all.size()), Math.min(from + LaserDrillMath.PAGE_SIZE, all.size()));
    }

    /** #404: the setting ({@code K_*}) of outer slice {@code i} now. */
    private int key(int i) {
        refresh();
        return i >= 0 && i < keys.length ? keys[i] : LaserDrillMath.K_MODE;
    }

    /** #404: the fitted module kind behind a module slice, or null (a basic slice). */
    private LaserModules.Kind kindOf(int key) {
        String type = LaserDrillMath.sliceModule(key);
        if (type != null) for (LaserModules.Kind k : kinds()) if (k.type().equals(type)) return k;
        return null;
    }

    /** #404: the slice's module is fitted but switched off (on the module page, or its own on / off): drawn dimmer. */
    private boolean switchedOff(int key) {
        LaserModules.Kind k = kindOf(key);
        return k != null && k.switchable() && !k.on();
    }

    /** The beam's longest range: the tier's plus Range modules that are on. */
    private int rangeBonus() {
        refresh();
        return active.rangeBonus();
    }

    /**
     * The slice can change now (Size only with an AOE module, Filter, Magnet and Chest only with their modules,
     * nothing that the mode ignores).
     */
    private boolean usable(int key) {
        if (key == LaserDrillMath.K_FILTER) return fitted().filter();
        if (key == LaserDrillMath.K_MAGNET) return fitted().magnet();
        if (key == LaserDrillMath.K_CHEST) return fitted().riftLink();
        if (key == LaserDrillMath.K_LIGHT) return fitted().light();
        if (key == LaserDrillMath.K_FILL) return fitted().fill();
        if (key == LaserDrillMath.K_TANK) return fitted().tankLink();
        if (key == LaserDrillMath.K_MODULES) return !kinds().isEmpty();
        if (key == LaserDrillMath.K_UNDO) return undoDigs > 0; // #418
        if (key == LaserDrillMath.K_RESTORE) return fitted().restore(); // #437
        int mode = settings().mode();
        if (key == LaserDrillMath.K_SIZE) return mode != LaserDrillMath.VEIN && size() != null;
        if (key == LaserDrillMath.K_DEPTH) return mode != LaserDrillMath.VEIN;
        return true;
    }

    // ------------------------------------------------------------------ values as text

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    private Component value(int key) {
        LaserDrillMath.Settings s = settings();
        return switch (key) {
            case LaserDrillMath.K_MODE -> tr(MODE[s.mode()]);
            case LaserDrillMath.K_SIZE -> {
                if (s.mode() == LaserDrillMath.VEIN) yield tr(T + "value.vein", LaserDrillMath.veinLimit(LaserDrillConfig.tuning(), tier()));
                int[] sz = size();
                if (sz == null) yield tr(T + "value.size", 1, 1);
                yield tr(T + "value.size_max", 2 * sz[0] + 1, 2 * sz[1] + 1); // #412: "5x5 (max 9)"
            }
            case LaserDrillMath.K_DEPTH -> s.mode() == LaserDrillMath.TUNNEL ? tr(T + "value.length", s.length())
                    : s.mode() == LaserDrillMath.VEIN ? tr(T + "value.none") : tr(T + "value.depth", s.depth());
            case LaserDrillMath.K_RANGE -> tr(T + "value.range", LaserDrillMath.range(LaserDrillConfig.tuning(), tier(), s.range(), rangeBonus()));
            case LaserDrillMath.K_FLOOR -> tr(s.keepFloor() ? T + "value.on" : T + "value.off");
            case LaserDrillMath.K_FILTER -> fitted().filter() ? tr(LaserFilters.filter(stack()).on() ? T + "value.on" : T + "value.off") : tr(T + "value.none");
            case LaserDrillMath.K_MAGNET -> fitted().magnet() ? tr(s.magnet() ? T + "value.on" : T + "value.off") : tr(T + "value.none");
            case LaserDrillMath.K_CHEST -> !fitted().riftLink() ? tr(T + "value.none")
                    : LaserDrillLink.link(stack()) == null ? tr(T + "value.unlinked") : tr(s.chest() ? T + "value.on" : T + "value.off");
            // #403: the Volume slice shows the break sounds, or "muted"; the middle the hum
            case LaserDrillMath.K_VOLUME, LaserDrillMath.K_MUTE -> s.muted() ? tr(T + "value.muted") : tr(T + "value.volume", s.volume());
            case LaserDrillMath.K_HUM -> s.muted() ? tr(T + "value.muted") : tr(T + "value.volume", s.hum());
            case LaserDrillMath.K_LIGHT -> fitted().light() ? tr(s.light() ? T + "value.on" : T + "value.off") : tr(T + "value.none");
            case LaserDrillMath.K_FILL -> !fitted().fill() ? tr(T + "value.none") : LaserDrillMath.fillBlock(s.fill()) == null ? tr(T + "value.off")
                    : fillItem(s.fill()).getHoverName();
            case LaserDrillMath.K_TANK -> !fitted().tankLink() ? tr(T + "value.none")
                    : LaserDrillTank.link(stack()) == null ? tr(T + "value.unlinked") : tr(TANK[s.tank()]);
            case LaserDrillMath.K_MODULES -> kinds().isEmpty() ? tr(T + "value.none")
                    : tr(T + "value.modules", kinds().stream().filter(LaserModules.Kind::on).count(), kinds().size());
            // #418: "Sure?" after the first click, else the digs that can be undone
            case LaserDrillMath.K_UNDO -> undoAsked() ? tr(T + "value.sure") : undoDigs == 0 ? tr(T + "value.none") : tr(T + "value.digs", undoDigs);
            // #437: the Restore module's material; #471: "off" while the module is switched off
            case LaserDrillMath.K_RESTORE -> !fitted().restore() ? tr(T + "value.none") : !restoreOn() ? tr(T + "value.off") : tr(restoreKey());
            default -> tr(T + "value.none");
        };
    }

    /** #471: the Restore module is fitted and switched on. */
    private boolean restoreOn() {
        refresh();
        return active.restore();
    }

    /** #437: the lang key of the drill's Restore material ("Dirt & stone", "Original"). */
    private String restoreKey() {
        return T + "value." + LaserRestore.MATERIAL_KEYS[LaserDrillRestore.settings(stack()).material()];
    }

    // ------------------------------------------------------------------ #437 (437b): the Restore page

    /** The page's slice icons, by {@code LaserRestore.OPT_*}. */
    private static final ItemStack[] RESTORE_ICON = {new ItemStack(Items.GRASS_BLOCK), new ItemStack(Items.DIRT), new ItemStack(Items.LADDER),
            new ItemStack(Items.POPPY), new ItemStack(Items.OAK_SAPLING), new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.IRON_ORE), new ItemStack(Items.MAP)};

    private LaserRestore.Settings restoreSettings() {
        return LaserDrillRestore.settings(stack());
    }

    /** A page slice's name key ("Topsoil"). */
    private static String optionName(int option) {
        return T + "restore." + LaserRestore.OPTION_KEYS[option];
    }

    /** A page slice's value key and its argument ("Dirt & stone", "on", "4 layers"). */
    private Component optionValue(int option) {
        return tr(optionValueKey(option), optionArg(option));
    }

    private String optionValueKey(int option) {
        LaserRestore.Settings r = restoreSettings();
        return switch (option) {
            case LaserRestore.OPT_MATERIAL -> restoreKey();
            case LaserRestore.OPT_LAYERS -> T + "value.layers";
            default -> LaserRestore.on(r, option) ? T + "value.on" : T + "value.off";
        };
    }

    private Object optionArg(int option) {
        return restoreSettings().layers();
    }

    /** 437c: is a page slice locked for this drill's tier (the Creative drill has every one). */
    private boolean locked(int option) {
        boolean creative = stack().getItem() instanceof LaserDrillItem d && d.everything;
        return !LaserRestore.allowed(tier(), creative, option);
    }

    /** 437c: the line a locked slice shows: the tier it needs ("Needs a Draconic drill or better."). */
    private Component lockedLine(int option) {
        return tr(LaserRestore.needs(option) >= LaserRestore.CHAOTIC ? T + "restore.locked.chaotic" : T + "restore.locked.draconic");
    }

    /** 437c: the Restore store's lines: blocks in it of the most, then each kind. */
    private List<Component> storeLines() {
        List<Component> out = new ArrayList<>();
        LaserRestore.Store st = LaserDrillRestore.store(stack());
        out.add(tr(T + "restore.store", dev.restjack.draconicascension.ui.NumberFormat.full(st.total()),
                dev.restjack.draconicascension.ui.NumberFormat.full(LaserDrillConfig.restoreStore())).withStyle(ChatFormatting.DARK_AQUA));
        for (var e : st.counts().entrySet())
            out.add(tr(T + "restore.store.item", dev.restjack.draconicascension.ui.NumberFormat.full(e.getValue()),
                    new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()))).getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }

    /** #438: the drill's area restore lines: a first corner, or how far the job is; how to use it. */
    private List<Component> areaLines() {
        List<Component> out = new ArrayList<>();
        LaserRestore.Area a = LaserDrillRestore.area(stack());
        String k = "tooltip.draconicascension.laser_drill.area.";
        if (a != null && !a.running()) out.add(tr(k + "first", a.a().x(), a.a().y(), a.a().z()).withStyle(ChatFormatting.DARK_AQUA));
        else if (a != null) out.add(tr(k + "progress", a.percent(), dev.restjack.draconicascension.ui.NumberFormat.full(a.placed())).withStyle(ChatFormatting.DARK_AQUA));
        out.add(tr(T + "restore.area.how").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** Steps a page slice and sends the drill's whole Restore settings (the server checks them). */
    private void stepOption(int option, int dir) {
        if (option < 0 || option >= LaserRestore.OPTIONS) return;
        if (locked(option)) { // 437c: the tier table
            say(lockedLine(option).copy().withStyle(ChatFormatting.GOLD));
            return;
        }
        LaserRestore.Settings next = LaserRestore.step(restoreSettings(), option, dir);
        ItemStack stack = stack();
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return;
        int h = hand == InteractionHand.MAIN_HAND ? 0 : 1;
        LaserDrillNet.set(stack, drill.tier, LaserDrillMath.K_RESTORE, next.pack()); // shown at once on our copy
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(LaserDrillNet.Set.TYPE))
            ClientPacketDistributor.sendToServer(new LaserDrillNet.Set(h, LaserDrillMath.K_RESTORE, next.pack()));
        say(tr(T + "changed", tr(optionName(option)), optionValue(option)).withStyle(ChatFormatting.GREEN));
    }

    /**
     * #467: Take out. Sends {@link LaserDrillNet.TakeOut}; the server moves the store into the inventory (what doesn't
     * fit stays in the store) and says in chat how it went. An empty store is told here, nothing sent.
     */
    private void takeOut() {
        if (LaserDrillRestore.store(stack()).total() == 0) {
            say(tr(T + "restore.store.empty").withStyle(ChatFormatting.GOLD));
            return;
        }
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(LaserDrillNet.TakeOut.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.TakeOut(hand == InteractionHand.MAIN_HAND ? 0 : 1));
        say(tr(T + "restore.take_out.sent").withStyle(ChatFormatting.GREEN));
    }

    /** Part 3b: the Fill slice's block as an item (empty when off). */
    private static ItemStack fillItem(int fill) {
        String id = LaserDrillMath.fillBlock(fill);
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    /** The Depth slice is the tunnel length in Tunnel mode. */
    private String name(int key) {
        if (key == LaserDrillMath.K_DEPTH && settings().mode() == LaserDrillMath.TUNNEL) return T + "length";
        return NAME[key];
    }

    /** Why a slice can't change now. */
    private Component why(int key) {
        if (key == LaserDrillMath.K_FILTER) return tr(T + "why.no_filter");
        if (key == LaserDrillMath.K_MAGNET) return tr(T + "why.no_magnet");
        if (key == LaserDrillMath.K_CHEST) return tr(T + "why.no_link");
        if (key == LaserDrillMath.K_LIGHT) return tr(T + "why.no_light");
        if (key == LaserDrillMath.K_FILL) return tr(T + "why.no_fill");
        if (key == LaserDrillMath.K_TANK) return tr(T + "why.no_tank");
        if (key == LaserDrillMath.K_MODULES) return tr(T + "why.no_modules");
        if (key == LaserDrillMath.K_UNDO) return tr(T + "why.no_undo");
        if (key == LaserDrillMath.K_RESTORE) return tr(T + "why.no_restore");
        if (settings().mode() == LaserDrillMath.VEIN) return tr(T + "why.vein");
        return tr(T + "why.no_aoe");
    }

    // ------------------------------------------------------------------ changing

    /** One step of a setting ({@code dir} 1 on, -1 back). */
    private void step(int key, int dir) {
        if (key == LaserDrillMath.K_UNDO) return; // #418: an action, not a setting: the mouse wheel does nothing there
        if (!usable(key)) {
            say(why(key).copy().withStyle(ChatFormatting.GOLD));
            return;
        }
        if (key == LaserDrillMath.K_MODULES) {
            modulePage = true;
            pageNo = 0;
            return;
        }
        if (key == LaserDrillMath.K_RESTORE && locked(LaserRestore.OPT_MATERIAL)) { // 437c: Original needs a Draconic drill
            say(lockedLine(LaserRestore.OPT_MATERIAL).copy().withStyle(ChatFormatting.GOLD));
            return;
        }
        LaserDrillMath.Settings s = settings();
        int value = switch (key) {
            case LaserDrillMath.K_MODE -> LaserDrillMath.nextMode(s.mode(), dir);
            case LaserDrillMath.K_SIZE -> {
                int[] sz = size();
                yield Math.max(0, Math.min(sz[1], sz[0] + dir));
            }
            case LaserDrillMath.K_DEPTH -> s.mode() == LaserDrillMath.TUNNEL ? LaserDrillMath.stepLength(s.length(), dir)
                    : Math.max(LaserDrillMath.MIN_DEPTH, Math.min(LaserDrillMath.MAX_DEPTH, s.depth() + dir));
            case LaserDrillMath.K_RANGE -> LaserDrillMath.stepRange(LaserDrillConfig.tuning(), tier(), rangeBonus(),
                    LaserDrillMath.range(LaserDrillConfig.tuning(), tier(), s.range(), rangeBonus()), dir);
            case LaserDrillMath.K_FLOOR -> s.keepFloor() ? 0 : 1;
            case LaserDrillMath.K_FILTER -> LaserFilters.filter(stack()).on() ? 0 : 1;
            case LaserDrillMath.K_MAGNET -> s.magnet() ? 0 : 1;
            case LaserDrillMath.K_CHEST -> s.chest() ? 0 : 1;
            case LaserDrillMath.K_VOLUME -> LaserDrillMath.stepVolume(s.volume(), dir);
            case LaserDrillMath.K_HUM -> LaserDrillMath.stepVolume(s.hum(), dir);
            case LaserDrillMath.K_LIGHT -> s.light() ? 0 : 1;
            case LaserDrillMath.K_FILL -> LaserDrillMath.stepFill(s.fill(), dir);
            case LaserDrillMath.K_TANK -> LaserDrillMath.stepTank(s.tank(), dir);
            case LaserDrillMath.K_RESTORE -> LaserRestore.step(restoreSettings(), LaserRestore.OPT_MATERIAL, dir).pack(); // 437b: the rest kept
            default -> 0;
        };
        send(key, value);
    }

    private void send(int key, int value) {
        ItemStack stack = stack();
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return;
        int h = hand == InteractionHand.MAIN_HAND ? 0 : 1;
        // shown at once on our copy; the server's copy comes back with the item
        LaserDrillNet.set(stack, drill.tier, key, value);
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(LaserDrillNet.Set.TYPE)) ClientPacketDistributor.sendToServer(new LaserDrillNet.Set(h, key, value));
        say(tr(T + "changed", tr(name(key)), value(key)).withStyle(ChatFormatting.GREEN));
    }

    /** #400: the module page's name of a kind (Draconic's module type name, "Laser Range", "Speed"). */
    private static Component kindName(LaserModules.Kind k) {
        return tr("module_type.draconicevolution." + k.type() + ".name");
    }

    /** #407: a module page slice's name ("Range", "Smelt"), longest first; Draconic's own name for a kind without one. */
    private static List<String> kindNames(LaserModules.Kind k) {
        String key = T + "module." + k.type();
        return Language.getInstance().has(key) ? ladder(key) : List.of(kindName(k).getString());
    }

    /** #400: a kind's state on the module page: on, off, or always on (one DA can't switch). */
    private static String stateKey(LaserModules.Kind k) {
        return T + (!k.switchable() ? "value.always_on" : k.on() ? "value.on" : "value.off");
    }

    /** #400: switches a kind on the module page on or off; the server checks it and the item comes back. */
    private void toggle(LaserModules.Kind k) {
        if (!k.switchable()) {
            say(tr(T + "why.always_on", kindName(k)).withStyle(ChatFormatting.GOLD));
            return;
        }
        ItemStack stack = stack();
        boolean on = !k.on();
        LaserModules.setOn(stack, k.type(), on); // shown at once on our copy
        fittedAt = Long.MIN_VALUE;
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(LaserDrillNet.Toggle.TYPE))
            ClientPacketDistributor.sendToServer(new LaserDrillNet.Toggle(hand == InteractionHand.MAIN_HAND ? 0 : 1, k.type(), on));
        say(tr(T + "changed", kindName(k), tr(on ? T + "value.on" : T + "value.off")).withStyle(ChatFormatting.GREEN));
    }

    /** #400: the energy a block now, as the module page's middle and status show it. */
    private Component perBlockText() {
        refresh();
        if (dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn.is(stack())) return tr(T + "value.free"); // #401: no energy
        return tr(T + "value.per_block", dev.restjack.draconicascension.ui.NumberFormat.full(perBlock));
    }

    /** Part 4: the filter screen for this drill (Shift + click on the Filter slice); the server opens it. */
    private void openFilter() {
        if (!usable(LaserDrillMath.K_FILTER)) {
            say(why(LaserDrillMath.K_FILTER).copy().withStyle(ChatFormatting.GOLD));
            return;
        }
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(LaserDrillNet.OpenFilter.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.OpenFilter(hand == InteractionHand.MAIN_HAND ? 0 : 1));
    }

    /** #418: the first Undo click is still waiting for its second. */
    private boolean undoAsked() {
        return undoAsked != 0 && dev.restjack.draconicascension.ui.ScreenClock.millis() - undoAsked < UNDO_CONFIRM;
    }

    /**
     * #418: Undo. A click asks ("Click again to undo..."), a second click within {@link #UNDO_CONFIRM} sends
     * {@link LaserDrillNet.Undo}; a right-click takes the question back. The server checks everything and says in chat
     * what came back.
     */
    private void undo(int button) {
        if (button == 1) {
            if (undoAsked()) say(tr(T + "undo.cancelled").withStyle(ChatFormatting.GRAY));
            undoAsked = 0;
            return;
        }
        if (!usable(LaserDrillMath.K_UNDO)) {
            say(why(LaserDrillMath.K_UNDO).copy().withStyle(ChatFormatting.GOLD));
            return;
        }
        if (!undoAsked()) {
            undoAsked = dev.restjack.draconicascension.ui.ScreenClock.millis();
            return;
        }
        undoAsked = 0;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(LaserDrillNet.Undo.TYPE)) return;
        ClientPacketDistributor.sendToServer(new LaserDrillNet.Undo(hand == InteractionHand.MAIN_HAND ? 0 : 1));
        say(tr(T + "undo.sent").withStyle(ChatFormatting.GREEN));
    }

    private void say(Component line) {
        said = line;
        saidAt = dev.restjack.draconicascension.ui.ScreenClock.millis();
    }

    // ------------------------------------------------------------------ status line

    /** What the mouse is on, or the last change for 2 s, or how to use the wheel. */
    private Component status() {
        if (undoAsked()) return tr(T + "undo.ask", undoBlocks).withStyle(ChatFormatting.GOLD); // #418
        if (said != null && dev.restjack.draconicascension.ui.ScreenClock.millis() - saidAt < 2000) return said;
        WheelGeo.Hit h = wheel == null ? WheelGeo.Hit.MISS : wheel.hover();
        if (restorePage) { // #437 (437b)
            if (h.ring() == WheelGeo.OUTER_RING && h.index() < LaserRestore.OPTIONS)
                return tr(T + "status.slice", tr(optionName(h.index())), optionValue(h.index()));
            if (h.ring() == WheelGeo.CENTRE) return tr(T + "status.restore_centre"); // #467: Shift + click takes the store out
            return tr(LaserDrillMath.restoreHelpKey(LaserDrillRestore.store(stack()).total()));
        }
        if (modulePage) {
            List<LaserModules.Kind> page = pageKinds();
            if (h.ring() == WheelGeo.OUTER_RING && h.index() < page.size()) {
                LaserModules.Kind k = page.get(h.index());
                return tr(T + "status.slice", kindName(k), tr(!k.switchable() ? T + "value.always_on" : k.on() ? T + "value.on" : T + "value.off"));
            }
            if (h.ring() == WheelGeo.CENTRE) return tr(T + "status.back", perBlockText());
            return tr(T + "status.modules", perBlockText());
        }
        if (h.ring() == WheelGeo.OUTER_RING) {
            int key = key(h.index());
            return tr(T + "status.slice", tr(name(key)), value(key));
        }
        if (h.ring() == WheelGeo.INNER_RING) return tr(T + "status.mode", tr(MODE[h.index()]));
        if (h.ring() == WheelGeo.CENTRE) return tr(T + "status.centre", value(LaserDrillMath.K_HUM));
        return tr(T + "status.hint", LaserDrillClient.WHEEL.getTranslatedKeyMessage());
    }

    /** #400 (#404 fold-in: the old sentence was cut in the pixel font): the module page's key hints as one row. */
    private static MutableComponent moduleKeys() {
        return Component.literal(String.join(KeyHints.ROW_SEPARATOR, KeyHints.of().click(T + "hint.toggle").scroll(T + "hint.page")
                .lines((k, a) -> tr(k, a).getString())));
    }

    /** #404: with no modules, how to fit them; else nothing. */
    private Component noModules() {
        if (restorePage) return storeLines().getFirst(); // #467: the store under the Restore page
        if (modulePage || !kinds().isEmpty()) return Component.empty();
        KeyMapping k = com.brandon3055.draconicevolution.client.keybinding.KeyBindings.toolModules;
        return tr(T + "status.no_modules", k == null ? Component.literal("Shift + C") : k.getTranslatedKeyMessage());
    }

    // ------------------------------------------------------------------ #398: slice labels

    /** The text of {@code key}, then its {@code .short} and {@code .shorter} forms when the lang has them (longest first). */
    private static List<String> ladder(String key, Object... args) {
        List<String> out = new ArrayList<>();
        out.add(tr(key, args).getString());
        for (String s : new String[]{".short", ".shorter"}) if (Language.getInstance().has(key + s)) out.add(tr(key + s, args).getString());
        return out;
    }

    /** The slice's value texts, longest first ({@link #value} and shorter forms). */
    private List<String> valueTexts(int key) {
        LaserDrillMath.Settings s = settings();
        String full = value(key).getString();
        return switch (key) {
            case LaserDrillMath.K_MODE -> ladder(MODE[s.mode()]);
            case LaserDrillMath.K_SIZE -> {
                if (s.mode() == LaserDrillMath.VEIN) yield ladder(T + "value.vein", LaserDrillMath.veinLimit(LaserDrillConfig.tuning(), tier()));
                int[] sz = size();
                if (sz == null) yield ladder(T + "value.size", 1, 1);
                yield ladder(T + "value.size_max", 2 * sz[0] + 1, 2 * sz[1] + 1); // #412: then "5x5", "5"
            }
            case LaserDrillMath.K_CHEST -> fitted().riftLink() && LaserDrillLink.link(stack()) == null ? ladder(T + "value.unlinked") : List.of(full);
            case LaserDrillMath.K_TANK -> !fitted().tankLink() ? List.of(full)
                    : LaserDrillTank.link(stack()) == null ? ladder(T + "value.unlinked") : ladder(TANK[s.tank()]);
            case LaserDrillMath.K_FILL -> LaserDrillMath.fillBlock(s.fill()) == null ? List.of(full) : List.of(full, tr(T + "value.on").getString());
            case LaserDrillMath.K_MODULES -> kinds().isEmpty() ? List.of(full)
                    : ladder(T + "value.modules", kinds().stream().filter(LaserModules.Kind::on).count(), kinds().size());
            case LaserDrillMath.K_VOLUME -> s.muted() ? ladder(T + "value.muted") : List.of(full);
            case LaserDrillMath.K_UNDO -> undoAsked() ? ladder(T + "value.sure") : undoDigs == 0 ? List.of(full) : ladder(T + "value.digs", undoDigs);
            case LaserDrillMath.K_RESTORE -> !fitted().restore() ? List.of(full) : !restoreOn() ? ladder(T + "value.off") : ladder(restoreKey()); // #471
            default -> List.of(full);
        };
    }

    // ------------------------------------------------------------------ the screen

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        return new GuiElement<>(gui);
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initStandardGui(W, H);
        gui.setPauseScreen(false);
        GuiElement<?> root = gui.getRoot();
        wheel = new RadialWheel(root, new Model());
        place(wheel, root, CX - 100, CY - 100, 200, 200);
        place(new GuiText(root, this::noModules).setShadow(true).setAlignment(Align.CENTER).setTrim(true), root, 4, H - 30, W - 8, 9);
        place(new GuiText(root, this::status).setShadow(true).setAlignment(Align.CENTER).setTrim(true), root, 4, H - 20, W - 8, 9);
        place(new GuiText(root, () -> (modulePage ? moduleKeys() : tr(T + "status.keys")).withStyle(ChatFormatting.GRAY)).setShadow(true)
                        .setAlignment(Align.CENTER).setTrim(true),
                root, 4, H - 10, W - 8, 9);
    }

    static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private final class Model implements RadialWheel.Model {
        @Override
        public int outer() {
            if (restorePage) return LaserRestore.OPTIONS;
            if (modulePage) return Math.max(1, pageKinds().size());
            refresh();
            return keys.length;
        }

        @Override
        public int inner() {
            return modulePage || restorePage ? 0 : LaserDrillMath.MODES;
        }

        /** #400: the module page's kind on outer slice {@code i}, or null (an empty page). */
        private LaserModules.Kind kind(int ring, int i) {
            if (!modulePage || ring != WheelGeo.OUTER_RING) return null;
            List<LaserModules.Kind> page = pageKinds();
            return i >= 0 && i < page.size() ? page.get(i) : null;
        }

        @Override
        public int pages() {
            return modulePage ? LaserDrillMath.pages(kinds().size()) : 1;
        }

        @Override
        public int page() {
            return modulePage ? pageNo : 0;
        }

        @Override
        public ItemStack icon(int ring, int i) {
            if (restorePage) return ring == WheelGeo.OUTER_RING && i >= 0 && i < LaserRestore.OPTIONS ? RESTORE_ICON[i] : ItemStack.EMPTY;
            if (modulePage) {
                LaserModules.Kind k = kind(ring, i);
                return k == null ? ItemStack.EMPTY : new ItemStack(k.item());
            }
            if (ring == WheelGeo.INNER_RING) return MODE_ICON[i];
            if (ring != WheelGeo.OUTER_RING) return ItemStack.EMPTY;
            i = key(i);
            if (i == LaserDrillMath.K_FILL && !fillItem(settings().fill()).isEmpty()) return fillItem(settings().fill());
            if (i == LaserDrillMath.K_MODE) return MODE_ICON[settings().mode()];
            if (i == LaserDrillMath.K_DEPTH && settings().mode() == LaserDrillMath.TUNNEL) return MODE_ICON[LaserDrillMath.TUNNEL];
            return ICON[i];
        }

        @Override
        public String label(int ring, int i) {
            if (restorePage) return ring == WheelGeo.OUTER_RING ? tr(optionName(i)).getString() + " " + optionValue(i).getString() : "";
            if (modulePage) {
                LaserModules.Kind k = kind(ring, i);
                return k == null ? "" : tr(stateKey(k)).getString();
            }
            if (ring == WheelGeo.INNER_RING) return "";
            int key = key(i);
            return tr(name(key)).getString() + " " + value(key).getString();
        }

        /** #398: name and value lines on every settings slice; #407: on the module page the kind's name over its on / off. */
        @Override
        public WheelLabels.Text labelText(int i) {
            if (restorePage) return i >= 0 && i < LaserRestore.OPTIONS ? new WheelLabels.Text(ladder(optionName(i)), ladder(optionValueKey(i), optionArg(i))) : null;
            if (modulePage) {
                LaserModules.Kind k = kind(WheelGeo.OUTER_RING, i);
                return k == null ? null : new WheelLabels.Text(kindNames(k), ladder(stateKey(k)));
            }
            int key = key(i);
            return new WheelLabels.Text(ladder(name(key)), valueTexts(key));
        }

        @Override
        public int labelColour(int ring, int i) {
            if (restorePage) return LaserRestore.used(restoreSettings(), i) && !locked(i) ? 0xFFFFFFFF : 0xFFA0A0AC; // 437c: locked greyed
            if (modulePage) {
                LaserModules.Kind k = kind(ring, i);
                return k != null && (k.on() || !k.switchable()) ? 0xFFFFFFFF : 0xFFA0A0AC;
            }
            return ring == WheelGeo.OUTER_RING && (!usable(key(i)) || mutedSlice(i) || switchedOff(key(i))) ? 0xFFA0A0AC : 0xFFFFFFFF;
        }

        @Override
        public boolean filled(int ring, int i) {
            if (restorePage) return ring == WheelGeo.OUTER_RING && LaserRestore.on(restoreSettings(), i) && !locked(i);
            if (modulePage) {
                LaserModules.Kind k = kind(ring, i);
                return k != null && k.on();
            }
            if (ring == WheelGeo.INNER_RING) return true;
            return usable(key(i)) && !mutedSlice(i);
        }

        /** #403: the Volume slice of a muted drill looks off, like a module switched off. */
        private boolean mutedSlice(int i) {
            return key(i) == LaserDrillMath.K_VOLUME && settings().muted();
        }

        @Override
        public boolean glow(int ring, int i) {
            if (restorePage) return false;
            if (ring == WheelGeo.OUTER_RING && !modulePage) return key(i) == LaserDrillMath.K_UNDO && undoAsked(); // #418: asking
            return ring == WheelGeo.INNER_RING && settings().mode() == i;
        }

        @Override
        public int colour(int ring, int i) {
            int rgb = TierColours.rgb(tier());
            // #404: the inner ring, and a slice whose module is switched off, at half brightness
            boolean dim = ring == WheelGeo.INNER_RING || (!modulePage && ring == WheelGeo.OUTER_RING && switchedOff(key(i)));
            return dim ? (rgb >> 1) & 0x7F7F7F : rgb;
        }

        @Override
        public List<Component> tooltip(int ring, int i) {
            List<Component> tip = new ArrayList<>();
            if (restorePage) { // #437 (437b)
                if (ring == WheelGeo.CENTRE) {
                    tip.add(tr(NAME[LaserDrillMath.K_RESTORE]));
                    tip.addAll(storeLines()); // 437c
                    tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.back_settings").shiftClick(T + "hint.take_out"))); // #467
                    return tip;
                }
                if (ring != WheelGeo.OUTER_RING || i < 0 || i >= LaserRestore.OPTIONS) return tip;
                tip.add(tr(optionName(i)));
                tip.add(optionValue(i).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
                tip.add(tr(optionName(i) + ".info").withStyle(ChatFormatting.GRAY));
                if (locked(i)) tip.add(lockedLine(i).copy().withStyle(ChatFormatting.GOLD)); // 437c: the tier it needs
                else if (!LaserRestore.used(restoreSettings(), i)) tip.add(tr(T + "restore.why." + LaserRestore.OPTION_KEYS[i]).withStyle(ChatFormatting.GOLD));
                if (i == LaserRestore.OPT_MATERIAL) tip.addAll(storeLines()); // 437c: what the drill has to fill with
                if (i == LaserRestore.OPT_AREA) tip.addAll(areaLines()); // #438: the job on this drill
                if (!locked(i)) tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.next").rightClick(T + "hint.back_value")));
                return tip;
            }
            if (modulePage) {
                if (ring == WheelGeo.CENTRE) {
                    tip.add(tr(T + "modules"));
                    tip.add(perBlockText().copy().withStyle(ChatFormatting.LIGHT_PURPLE));
                    tip.add(tr(T + "modules.back").withStyle(ChatFormatting.GRAY));
                    return tip;
                }
                LaserModules.Kind k = kind(ring, i);
                if (k == null) return tip;
                tip.add(k.count() > 1 ? tr(T + "modules.count", kindName(k), k.count()) : kindName(k));
                tip.add(tr(stateKey(k)).withStyle(ChatFormatting.LIGHT_PURPLE));
                if (!k.switchable()) tip.add(tr(T + "modules.always_on.info").withStyle(ChatFormatting.GRAY));
                else {
                    tip.add(tr(T + "modules.off.info").withStyle(ChatFormatting.GRAY));
                    if (LaserModules.SOULBOUND.equals(k.type())) tip.add(tr(T + "modules.soulbound.info").withStyle(ChatFormatting.GOLD));
                    tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.toggle")));
                }
                return tip;
            }
            if (ring == WheelGeo.CENTRE) {
                tip.add(tr(NAME[LaserDrillMath.K_HUM]));
                tip.add(value(LaserDrillMath.K_HUM).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
                tip.add(tr(INFO[LaserDrillMath.K_HUM]).withStyle(ChatFormatting.GRAY));
                tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.close").scroll(T + "hint.hum")));
                return tip;
            }
            if (ring == WheelGeo.INNER_RING) {
                tip.add(tr(MODE[i]));
                tip.add(tr(MODE_INFO[i]).withStyle(ChatFormatting.GRAY));
                if (settings().mode() == i) tip.add(tr(T + "mode.current").withStyle(ChatFormatting.GREEN));
                return tip;
            }
            i = key(i);
            tip.add(tr(name(i)));
            tip.add(value(i).copy().withStyle(ChatFormatting.LIGHT_PURPLE));
            tip.add(tr(i == LaserDrillMath.K_DEPTH && settings().mode() == LaserDrillMath.TUNNEL ? T + "length.info" : INFO[i]).withStyle(ChatFormatting.GRAY));
            if (i == LaserDrillMath.K_SIZE) {
                // #412: the drill's own limit (the tier's, or the Creative drill's 15x15)
                int cap = LaserDrillMath.maxWidth(LaserDrillConfig.tuning(), tier(), dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn.is(stack()));
                tip.add(tr(T + "size.limit", cap, cap).withStyle(ChatFormatting.DARK_AQUA));
            }
            if (i == LaserDrillMath.K_CHEST && LaserDrillLink.link(stack()) instanceof LaserDrillLink.Link l) {
                var lvl = Minecraft.getInstance().level;
                tip.add(tr(T + "chest.linked", l.describe(lvl == null ? null : lvl.dimension().identifier().toString())).withStyle(ChatFormatting.DARK_AQUA));
            } else if (i == LaserDrillMath.K_CHEST && fitted().riftLink()) tip.add(tr(T + "chest.how").withStyle(ChatFormatting.DARK_GRAY));
            if (i == LaserDrillMath.K_TANK && LaserDrillTank.link(stack()) instanceof LaserDrillTank.TankLink t)
                tip.add(tr(T + "tank.linked", t.describe()).withStyle(ChatFormatting.DARK_AQUA));
            else if (i == LaserDrillMath.K_TANK && fitted().tankLink()) tip.add(tr(T + "tank.how").withStyle(ChatFormatting.DARK_GRAY));
            if (i == LaserDrillMath.K_FILTER && fitted().filter()) {
                LaserFilter.Filter f = LaserFilters.filter(stack());
                int slots = LaserFilter.slots(tier());
                tip.add(tr(T + "filter.boxes", f.count(slots), slots).withStyle(ChatFormatting.DARK_AQUA));
                tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.toggle").shiftClick(T + "hint.edit_filter")));
            }
            if (i == LaserDrillMath.K_MODULES && usable(i)) tip.add(perBlockText().copy().withStyle(ChatFormatting.DARK_AQUA));
            if (i == LaserDrillMath.K_VOLUME) {
                LaserDrillMath.Settings s = settings();
                tip.add(tr(T + "volume.levels", s.volume(), s.hum()).withStyle(ChatFormatting.DARK_AQUA));
                // #419: a Muffler that is on turns both down for everyone; say what they really play at
                refresh();
                if (active.muffler()) {
                    int pct = dev.restjack.draconicascension.laserdrill.LaserDrillConfig.mufflerPercent();
                    tip.add(tr(T + "volume.muffled", pct, LaserDrillMath.muffled(s.breakLevel(), true, pct),
                            LaserDrillMath.muffled(s.humLevel(), true, pct)).withStyle(ChatFormatting.DARK_AQUA));
                }
                tip.addAll(ScreenKit.hints(KeyHints.of().click(s.muted() ? T + "hint.unmute" : T + "hint.mute").scroll(T + "hint.breaks")));
            }
            if (i == LaserDrillMath.K_RESTORE && fitted().restore()) // #437 (437b)
                tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.restore_page").scroll(T + "hint.material")));
            if (i == LaserDrillMath.K_UNDO) { // #418
                if (undoDigs > 0) tip.add(tr(T + "undo.newest", undoBlocks).withStyle(ChatFormatting.DARK_AQUA));
                tip.add((LaserDrillConfig.undoMinutes() > 0 ? tr(T + "undo.kept", LaserDrillConfig.undoDigs(), dev.restjack.draconicascension.ui.NumberFormat.duration(LaserDrillConfig.undoMinutes() * 60L))
                        : tr(T + "undo.kept.logout", LaserDrillConfig.undoDigs())).withStyle(ChatFormatting.DARK_GRAY));
                if (undoDigs > 0) tip.addAll(ScreenKit.hints(KeyHints.of().click(T + "hint.undo").rightClick(T + "hint.undo_cancel")));
            }
            if (switchedOff(i)) tip.add(tr(T + "why.switched_off").withStyle(ChatFormatting.GOLD));
            if (!usable(i)) tip.add(why(i).copy().withStyle(ChatFormatting.GOLD));
            return tip;
        }

        @Override
        public void click(int ring, int i, int button) {
            if (restorePage) { // #437 (437b): a slice steps, the middle goes back
                if (ring == WheelGeo.OUTER_RING) stepOption(i, button == 1 ? -1 : 1);
                else if (ring == WheelGeo.CENTRE && button == 0 && Minecraft.getInstance().hasShiftDown()) takeOut(); // #467
                else if (ring == WheelGeo.CENTRE) restorePage = false;
                return;
            }
            if (modulePage) {
                LaserModules.Kind k = kind(ring, i);
                if (k != null) toggle(k);
                else if (ring == WheelGeo.CENTRE) modulePage = false;
                return;
            }
            int key = ring == WheelGeo.OUTER_RING ? key(i) : -1;
            boolean shift = Minecraft.getInstance().hasShiftDown();
            if (key == LaserDrillMath.K_FILTER && button == 0 && shift) openFilter();
            else if (button == 0 && switchedOff(key)) { // #404: a dimmed slice: a click switches its module back on
                toggle(kindOf(key));
                if (key == LaserDrillMath.K_RESTORE) restorePage = true; // #471: "Restore off": on, and straight to its page
            }
            else if (key == LaserDrillMath.K_VOLUME) send(LaserDrillMath.K_MUTE, settings().muted() ? 0 : 1); // #403: a click mutes or unmutes
            else if (key == LaserDrillMath.K_UNDO) undo(button); // #418: click twice to undo, right-click to take it back
            else if (key == LaserDrillMath.K_RESTORE && button == 0 && fitted().restore()) restorePage = true; // #437 (437b): its page
            else if (ring == WheelGeo.OUTER_RING) step(key, button == 1 ? -1 : 1);
            else if (ring == WheelGeo.INNER_RING) send(LaserDrillMath.K_MODE, i);
            else Minecraft.getInstance().setScreen(null);
        }

        @Override
        public void scroll(int dir) {
            if (restorePage) { // #437 (437b)
                WheelGeo.Hit h = wheel.hover();
                if (h.ring() == WheelGeo.OUTER_RING) stepOption(h.index(), -dir);
                return;
            }
            if (modulePage) { // #400: the mouse wheel turns the module page
                pageNo = Math.floorMod(pageNo + dir, LaserDrillMath.pages(kinds().size()));
                return;
            }
            WheelGeo.Hit h = wheel.hover();
            // RadialWheel: 1 = the mouse wheel turned down; up is "more"
            if (h.ring() == WheelGeo.OUTER_RING) step(key(h.index()), -dir);
            else if (h.ring() == WheelGeo.INNER_RING) send(LaserDrillMath.K_MODE, LaserDrillMath.nextMode(settings().mode(), -dir));
            else if (h.ring() == WheelGeo.CENTRE) step(LaserDrillMath.K_HUM, -dir); // #403: the middle is the laser hum
        }

        @Override
        public void centre(GuiRender r, double cx, double cy, double radius, WheelGeo.Hit hover) {
            r.renderItem(stack(), cx - 8, cy - 14);
            // #400: the module page shows the energy a block in the middle; #437 (437b) the Restore page its name
            String text = restorePage ? tr(NAME[LaserDrillMath.K_RESTORE]).getString() : modulePage ? perBlockText().getString()
                    : tr(T + "value.hum", value(LaserDrillMath.K_HUM)).getString();
            r.drawCenteredString(text, cx, cy + 4, 0xFFFFFFFF, true);
        }
    }

    /** The wheel's screen: closes when the key comes up or the drill leaves the hand. */
    static final class Screen extends DaScreen {
        private final LaserDrillWheel view;

        Screen(LaserDrillWheel view) {
            super(view);
            this.view = view;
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
