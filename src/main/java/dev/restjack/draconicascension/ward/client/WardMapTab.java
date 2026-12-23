package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.client.WardView.Wrap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The Ward Crystal screen's Map page (#667: moved out of {@link WardView}): the chunk map ({@code MapView}) with its
 * paint tools, zoom and pan, the other crystals, and the map's cached picture layers ({@code Layer}).
 */
final class WardMapTab {
    private final WardView view;

    WardMapTab(WardView view) {
        this.view = view;
    }

    void buildMap(GuiElement<?> root) {
        Supplier<Boolean> on = () -> WardView.tab == 0;
        GuiElement<?> page = view.page(root, on);
        WardView.place(new MapView(page), page, WardView.MAP_X - 0, WardView.MAP_Y, WardView.MAP_S, WardView.MAP_S);

        GuiElement<?> box = FlatButton.box(page); // #211: the flat box
        WardView.place(box, page, WardView.BX, 36, 99, 40);
        box.setTooltip(() -> List.of(WardView.tr("limits"), WardView.tr(ChatFormatting.GRAY, "limits.reach", view.range(), 2 * view.range() + 1, 2 * view.range() + 1),
                WardView.tr(ChatFormatting.GRAY, "limits.max", view.budget(), view.loadCap()), WardView.tr(ChatFormatting.GRAY, "limits.server", view.tu.serverLoadedCap(), view.s.get("srv").getAsInt())));
        view.label(box, 3, 2, 93, () -> WardView.tr("chunks", view.warded.size(), view.budget()), () -> view.warded.size() >= view.budget() ? ListColours.on(WardView.AMBER_D) : ListColours.text(), 0);
        view.label(box, 3, 11, 93, () -> WardView.tr("reach", view.range(), 2 * view.range() + 1, 2 * view.range() + 1), ListColours::text, 0);
        view.label(box, 3, 20, 93, () -> view.loading() ? WardView.tr("loaded", view.loadedSet.size(), view.loadCap()) : WardView.tr("loading_off"), () -> view.loading() ? ListColours.text() : ListColours.dim(), 0);
        view.label(box, 3, 29, 93, () -> WardView.tr("server", view.s.get("srv").getAsInt(), view.tu.serverLoadedCap()), ListColours::dim, 0);

        // #211: the paint tools are a pick-one: a strip with words (Load greyed while chunk loading is off)
        List<Supplier<Component>> tools = List.of(() -> WardView.tr("tool.ward.short"), () -> WardView.tr("tool.load.short"), () -> WardView.tr("tool.erase.short"));
        SegmentStrip tools0 = new SegmentStrip(page, tools, () -> WardView.tool, t -> {
            WardView.tool = t;
            view.say("good", "msg.tool", WardView.str("tool." + WardView.TOOLS[t]).toLowerCase(Locale.ROOT));
        }, t -> {
            List<Component> l = new ArrayList<>(List.of(WardView.tr("tool." + WardView.TOOLS[t]), WardView.tr(ChatFormatting.GRAY, "tool." + WardView.TOOLS[t] + ".info")));
            if (t == 1 && !view.loading()) l.add(WardView.tr(ChatFormatting.RED, "tool.load.needs"));
            // #176: the mouse keys as key hints, not prose in the description
            KeyHints h = KeyHints.of().click(WardView.P + "tool.hint.click");
            if (t == 2) h.rightClick(WardView.P + "tool.hint.right");
            return WardView.withHints(l, h.drag(WardView.P + "tool.hint.drag"));
        }).usable(t -> t != 1 || view.loading());
        WardView.place(tools0, page, WardView.BX, 80, 99, 15);
        view.action(page, WardView.BX, 98, "fill", this::fill, () -> List.of(WardView.tr("fill"), WardView.tr(ChatFormatting.GRAY, "fill.info1"), WardView.tr(ChatFormatting.GRAY, "fill.info2")));
        view.action(page, WardView.BX + 17, 98, UiIcons.CLEAR.sprite(), this::clearMap, () -> WardView.withHints(List.of(WardView.tr("clear")),
                KeyHints.of().click(WardView.P + "clear.info1").rightClick(WardView.P + "clear.info2")));
        // #211: the view switches beside the actions (a gap between the two groups)
        view.optToggle(page, WardView.BX + 56, 98, "claims", WardLogic.OV_CLAIMS, "ov_claims", null);
        view.optToggle(page, WardView.BX + 73, 98, "heat", WardLogic.OV_HEAT, "ov_heat", null);
        view.optToggle(page, WardView.BX + 90, 98, "anchor", WardLogic.LOADING, "loading", null);
        view.action(page, WardView.BX + 34, 98, "zoom_reset", this::resetZoom, () -> {
            List<Component> l = WardView.withHints(List.of(WardView.tr("zoom"), WardView.tr(ChatFormatting.YELLOW, "zoom.now", view.zoom)), KeyHints.of().scroll(WardView.P + "zoom.hint_map"));
            l.add(WardView.tr(ChatFormatting.DARK_GRAY, "zoom.hint_pan")); // #176: middle-drag has no key hint; same line as the map's
            return l;
        });

        int[] sw = {WardView.ROSE, WardView.LOADC, WardView.TEAM, WardView.OTHER, WardView.HEAT};
        String[] lg = {"legend.warded", "legend.loaded", "legend.team", "legend.other", "legend.heat"};
        for (int i = 0; i < 5; i++) {
            int c = sw[i];
            WardView.place(new GuiRectangle(page).rectangle(c, FlatButton.darker(c)), page, WardView.BX, 120 + i * 10, 7, 7); // #211: no black outline
            view.plain(page, WardView.BX + 10, 119 + i * 10, 89, lg[i]);
        }
        GuiElement<?> hb = FlatButton.box(page);
        WardView.place(hb, page, WardView.BX, 171, 99, 33);
        // the hovered chunk's first lines, wrapped; the map tooltip has all of them
        WardView.place(new Wrap(hb, this::hoverLines, ListColours::dim, 9.5), hb, 3, 2, 92, 28);
    }


    // ---------------------------------------------------------------- map drawing + painting

    private int n() {
        return 2 * view.vr + 1;
    }

    private int cell() {
        return WardView.MAP_S / n();
    }

    private int ox() {
        return (WardView.MAP_S - cell() * n()) / 2;
    }

    /** Chunk under the mouse; zoom / pan undone first, so painting, erasing and hover all hit the cell drawn there. */
    private long cellAt(double mx, double my, double x0, double y0) {
        double lx = (mx - x0 + view.panX) / view.zoom, ly = (my - y0 + view.panY) / view.zoom;
        return WardLogic.cellAt(lx, ly, cell(), ox(), view.vr);
    }

    // ---------------------------------------------------------------- zoom + pan

    private void clampPan() {
        double max = WardView.MAP_S * (view.zoom - 1);
        view.panX = Math.max(0, Math.min(max, view.panX));
        view.panY = Math.max(0, Math.min(max, view.panY));
    }

    /** Wheel: 1x / 2x / 3x, the point under the cursor stays put. */
    private void zoomAt(double mx, double my, double x0, double y0, int step) {
        int z = WardLogic.clamp(view.zoom + step, 1, 3);
        if (z == view.zoom) {
            view.say("amber", z == 3 ? "msg.zoom_max" : "msg.zoom_min");
            return;
        }
        double lx = (mx - x0 + view.panX) / view.zoom, ly = (my - y0 + view.panY) / view.zoom;
        view.zoom = z;
        view.panX = lx * view.zoom - (mx - x0);
        view.panY = ly * view.zoom - (my - y0);
        clampPan();
        view.say("good", "msg.zoom", view.zoom);
    }

    private void resetZoom() {
        if (view.zoom == 1) {
            view.say("amber", "msg.zoom_already");
            return;
        }
        view.zoom = 1;
        view.panX = view.panY = 0;
        view.say("good", "msg.zoom_reset");
    }

    private void pan(double dx, double dy) {
        view.panX += dx;
        view.panY += dy;
        clampPan();
    }

    // ---------------------------------------------------------------- other crystals

    private boolean mine(JsonObject o) {
        return o.get("mine").getAsBoolean();
    }

    private static BlockPos posOf(JsonObject o) {
        return new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
    }

    static String at(JsonObject o) {
        return o.get("x").getAsInt() + ", " + o.get("y").getAsInt() + ", " + o.get("z").getAsInt();
    }

    static String stateWord(int st) {
        return WardView.str("ostate." + WardLogic.clamp(st, 0, 3));
    }

    /** #243: the Wards list's short state word ("Low" for Low power) with the state's icon in front, so it fits its column. */
    static String stateWordShort(int st) {
        return StatusBox.prefixed(WardView.str("ostate.short." + WardLogic.clamp(st, 0, 3)), WardLogic.statusState(st, false));
    }

    /** "Draconic Ward Crystal at 120, 64, -30", or "another team's ward" (no position for other teams). */
    private String otherName(JsonObject o) {
        return mine(o) ? WardView.str("other.named", WardView.tierOf(o), at(o)) : WardView.str("other.private");
    }

    JsonObject focusCrystal() {
        return view.focus >= 0 && view.focus < view.others.size() ? view.others.get(view.focus) : null;
    }

    boolean focusLit() {
        JsonObject o = focusCrystal();
        return o != null && mine(o) && LocateButton.isOn(posOf(o));
    }

    boolean lit(JsonObject o) {
        return o.has("x") && LocateButton.isOn(posOf(o));
    }

    /** Locate a crystal (shared Locate, #91: 30 s, outline through walls + a line from this crystal, waypoint in chat), or stop. */
    void locate(JsonObject o) {
        if (o == null) {
            view.say("amber", "msg.locate_none");
            return;
        }
        if (!o.has("x")) {
            view.say("bad", "msg.locate_private");
            return;
        }
        BlockPos p = posOf(o);
        if (p.equals(view.pos)) {
            view.say("amber", "msg.locate_self");
            return;
        }
        int t = Math.max(0, Math.min(WardView.TIER_IDS.length - 1, o.get("t").getAsInt()));
        view.say(LocateButton.click(view.pos, p, Component.translatable(dev.restjack.draconicascension.ui.CreativeTier.blockKey(o.has("cr"), WardView.TIER_IDS[t], "ward_crystal")))); // #193
    }

    List<Component> locateTip() {
        JsonObject o = focusCrystal();
        Component which = o == null ? WardView.tr(ChatFormatting.YELLOW, "locate.none")
                : !mine(o) ? WardView.tr(ChatFormatting.RED, "locate.private")
                : Component.literal(otherName(o)).withStyle(ChatFormatting.LIGHT_PURPLE);
        return LocateButton.tooltip(focusLit(), which);
    }

    /** Hover lines for the other crystals covering a chunk: name + state, then position + owner (same team only). */
    private void otherLines(long k, List<Component> l) {
        for (int i : view.otherAt.getOrDefault(k, List.of())) {
            JsonObject o = view.others.get(i);
            if (!mine(o)) {
                l.add(WardView.tr(ChatFormatting.LIGHT_PURPLE, "other.team_ward"));
                continue;
            }
            l.add(WardView.tr(ChatFormatting.LIGHT_PURPLE, "other.line1", WardView.tierOf(o), stateWord(o.get("st").getAsInt())));
            l.add(WardView.tr(ChatFormatting.GRAY, "other.line2", at(o), o.get("o").getAsString()));
        }
    }

    private int claimAt(int dx, int dz) {
        int i = (dz + view.vr) * n() + dx + view.vr;
        return i >= 0 && i < view.claims.length ? view.claims[i] & 0xFF : 0;
    }

    /** 1 = your team, 2 = other team, 0 = none. */
    private int claimKind(int dx, int dz) {
        int c = claimAt(dx, dz) & 0x7F;
        return c == 0 ? 0 : c == view.ownClaim ? 1 : 2;
    }

    private boolean otherWard(int dx, int dz) {
        return (claimAt(dx, dz) & 0x80) != 0;
    }

    private double heat(int dx, int dz) {
        return view.heatAt.get(WardLogic.key(dx, dz));
    }

    String biomeName(int dx, int dz) {
        int i = (dz + view.vr) * n() + dx + view.vr;
        int b = i >= 0 && i < view.biomes.length ? view.biomes[i] & 0xFF : 255;
        if (b == 255 || b >= view.biomePalette.size()) return WardView.str("biome.unknown");
        Identifier id = Identifier.tryParse(view.biomePalette.get(b));
        if (id == null) return view.biomePalette.get(b);
        String k = "biome." + id.getNamespace() + "." + id.getPath();
        return I18n.exists(k) ? I18n.get(k) : id.getPath();
    }

    private List<Component> chunkLines(long k) {
        int dx = WardLogic.dx(k), dz = WardLogic.dz(k), cx = view.s.get("cx").getAsInt() + dx, cz = view.s.get("cz").getAsInt() + dz;
        List<Component> l = new ArrayList<>();
        l.add(WardView.tr("chunk", cx, cz));
        otherLines(k, l);
        l.add(Component.literal(biomeName(dx, dz)).withStyle(ChatFormatting.GRAY));
        if (!WardLogic.inRange(dx, dz, view.range())) l.add(WardView.tr(ChatFormatting.RED, "out_of_range"));
        if (view.warded.contains(k)) l.add(view.running() ? WardView.tr(ChatFormatting.GREEN, "warded_rate", NumberFormat.decimal(heat(dx, dz)))
                : WardView.tr(ChatFormatting.RED, "warded_down"));
        else l.add(WardView.tr(ChatFormatting.GRAY, "not_warded"));
        if (dx == 0 && dz == 0) l.add(WardView.tr(ChatFormatting.YELLOW, view.loading() ? "crystal_here_loaded" : "crystal_here"));
        if (view.loadedSet.contains(k)) l.add(WardView.tr(ChatFormatting.YELLOW, "kept_loaded", NumberFormat.full(view.tu.scaled(view.tu.extraChunkLoad()))));
        int c = claimAt(dx, dz) & 0x7F;
        if (c > 0 && c < view.claimNames.size()) l.add(WardView.tr(ChatFormatting.GRAY, c == view.ownClaim ? "claim_yours" : "claim_other", view.claimNames.get(c)));
        if (otherWard(dx, dz)) l.add(WardView.tr(ChatFormatting.GRAY, view.tu.allowOverlap() ? "other_ward" : "other_ward_no"));
        return l;
    }

    /** Hover box lines, in the mockup's colours: first line white, then green / red / purple / light grey. */
    private List<Component> hoverLines() {
        List<Component> l = view.hover == Long.MIN_VALUE ? WardView.withHints(List.of(WardView.tr("hover.1")), KeyHints.of().rightClick(WardView.P + "hover.3").drag(WardView.P + "hover.2")) : chunkLines(view.hover);
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(l.get(i).copy().withColor(hoverColour(l.get(i), i) & 0xFFFFFF));
        return out;
    }

    private int hoverColour(Component c, int line) {
        // #111: on the list box, so the list colours (the light theme's box is light grey)
        if (line == 0) return ListColours.text();
        if (view.hover == Long.MIN_VALUE) return ListColours.dim();
        var col = c.getStyle().getColor();
        if (col == null) return ListColours.dim();
        int v = col.getValue();
        if (v == 0x55FF55) return WardView.th("good");
        if (v == 0xFF5555) return WardView.th("bad");
        if (v == 0xFF55FF) return ListColours.on(WardView.OTHER_CRYSTAL);
        return ListColours.dim();
    }

    private void paintStart(long k, int button) {
        if (!view.editable()) return;
        view.dragTool = button == 1 ? 2 : WardView.tool;
        view.dragAdd = view.dragTool == 0 ? !view.warded.contains(k) : view.dragTool == 1 && !view.loadedSet.contains(k);
        view.dragging = true;
        view.dragCount = 0;
        view.dragCells.clear();
        view.dragLast = k;
        paint(k);
    }

    /** The mockup's tryPaint: same checks and messages, applied to the local copy; the server checks again. */
    private void paint(long k) {
        int dx = WardLogic.dx(k), dz = WardLogic.dz(k);
        String tn = view.tierName();
        boolean ok = false;
        if (!WardLogic.inRange(dx, dz, view.range())) {
            view.say("bad", dev.restjack.draconicascension.ui.Plural.key("msg.out_of_range", view.range()), tn, view.range(), 2 * view.range() + 1, 2 * view.range() + 1);
            return;
        }
        if (claimKind(dx, dz) == 2 && view.dragAdd && view.dragTool != 2 && view.tu.respectClaims()) {
            view.say("bad", "msg.other_claim", view.claimNames.get(claimAt(dx, dz) & 0x7F));
            return;
        }
        switch (view.dragTool) {
            case 0 -> {
                if (view.dragAdd) {
                    var r = WardLogic.canWard(view.tu, view.tier(), dx, dz, view.warded.size(), view.warded.contains(k), false, view.otherAt.containsKey(k));
                    if (r == WardLogic.Paint.OTHER_WARD) {
                        view.say("bad", "msg.other_ward", otherName(view.others.get(view.otherAt.get(k).get(0))));
                        return;
                    }
                    if (r == WardLogic.Paint.NO_BUDGET) {
                        view.say("bad", "msg.no_budget", view.budget(), view.budget());
                        return;
                    }
                    ok = r == WardLogic.Paint.OK && view.warded.add(k);
                } else {
                    if (dx == 0 && dz == 0) {
                        view.say("bad", "msg.own_chunk");
                        return;
                    }
                    ok = view.warded.remove(k);
                    view.loadedSet.remove(k);
                }
            }
            case 1 -> {
                var r = view.dragAdd ? WardLogic.canLoad(view.tu, view.tier(), dx, dz, view.loading(), view.warded.contains(k), view.loadedSet.contains(k), view.loadedSet.size(), view.s.get("srv").getAsInt())
                        : WardLogic.Paint.OK;
                switch (r) {
                    case LOADING_OFF -> view.say("bad", "msg.loading_off_tool");
                    case OWN_CHUNK -> view.say("bad", "msg.own_load", NumberFormat.full(view.tu.scaled(view.tu.ownChunkLoad())));
                    case NOT_WARDED -> view.say("bad", "msg.ward_first");
                    case NO_LOAD_TIER -> view.say("bad", "msg.no_load_tier", tn);
                    case LOAD_CAP -> view.say("bad", "msg.load_cap", view.loadCap(), view.loadCap(), tn);
                    case SERVER_CAP -> view.say("bad", "msg.server_cap", view.tu.serverLoadedCap());
                    default -> {}
                }
                if (r != WardLogic.Paint.OK) return;
                ok = view.dragAdd ? view.loadedSet.add(k) : view.loadedSet.remove(k);
            }
            default -> {
                if (dx == 0 && dz == 0) {
                    view.say("bad", "msg.own_chunk");
                    return;
                }
                ok = view.warded.remove(k);
                view.loadedSet.remove(k);
            }
        }
        view.ovVer++;
        if (!ok) return;
        view.dragCount++;
        view.dragCells.add(dx);
        view.dragCells.add(dz);
        String word = WardView.str(view.dragTool == 1 ? (view.dragAdd ? "w.loaded" : "w.unloaded") : view.dragTool == 2 || !view.dragAdd ? "w.removed" : "w.warded");
        boolean minus = view.dragTool == 2 || !view.dragAdd;
        view.say(minus ? "amber" : "good", "msg.painted", word, view.dragCount, view.dragCount > 1 ? "s" : "", view.warded.size(), view.budget(), view.loadedSet.size(), view.loadCap(), NumberFormat.shortNum(view.cost()));
    }

    void paintEnd() {
        if (!view.dragging) return;
        view.dragging = false;
        if (view.dragCells.isEmpty()) return;
        JsonObject m = new JsonObject();
        m.addProperty("tool", WardView.TOOLS[view.dragTool]);
        m.addProperty("add", view.dragTool != 2 && view.dragAdd);
        JsonArray c = new JsonArray();
        view.dragCells.forEach(c::add);
        m.add("c", c);
        view.send("paint", m);
        view.dragCells.clear();
    }

    private void fill() {
        if (!view.editable()) return;
        List<long[]> cand = new ArrayList<>();
        int r = view.range();
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                long k = WardLogic.key(dx, dz);
                if (!view.warded.contains(k) && !(view.tu.respectClaims() && claimKind(dx, dz) == 2) && !(!view.tu.allowOverlap() && view.otherAt.containsKey(k))) cand.add(new long[]{(long) dx * dx + (long) dz * dz, k});
            }
        cand.sort(Comparator.comparingLong(v -> v[0]));
        view.ovVer++;
        int added = 0;
        for (long[] v : cand) {
            if (view.warded.size() >= view.budget()) break;
            view.warded.add(v[1]);
            added++;
        }
        if (added > 0) view.say("good", "msg.filled", added, added > 1 ? "s" : "", view.warded.size(), view.budget());
        else view.say("amber", "msg.fill_none", view.warded.size(), view.budget());
        view.send("fill");
    }

    private void clearMap() {
        if (!view.editable()) return;
        view.warded.clear();
        view.warded.add(WardLogic.key(0, 0));
        view.loadedSet.clear();
        view.ovVer++;
        view.say("amber", "msg.cleared");
        view.send("clear");
    }

    /** FTB-Chunks style map: terrain, claims, wards, heat, loaded stripes, range square, crystal marker. */
    private final class MapView extends GuiElement<MapView> implements BackgroundRender {
        MapView(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                if (view.hover == Long.MIN_VALUE) return List.of();
                List<Component> l = new ArrayList<>(chunkLines(view.hover));
                // #111: what each mouse key does here, with the selected tool's name
                KeyHints h = switch (WardView.tool) {
                    case 1 -> KeyHints.of().click(WardView.P + "hint.tool.load");
                    case 2 -> KeyHints.of().click(WardView.P + "hint.tool.erase");
                    default -> KeyHints.of().click(WardView.P + "hint.tool.ward");
                };
                l.addAll(ScreenKit.hints(h.rightClick(WardView.P + "hover.3").scroll(WardView.P + "zoom.hint").drag(WardView.P + "hover.2")));
                if (view.zoom > 1) l.add(WardView.tr(ChatFormatting.DARK_GRAY, "zoom.hint_pan"));
                return l;
            });
            setTooltipDelay(2);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver()) return false;
            if (!view.loaded) {
                WardView.click();
                view.say(ScreenKit.loading());
                return true;
            }
            if (button == 2) {
                WardView.click();
                if (view.zoom == 1) view.say("amber", "msg.pan_needs_zoom");
                else {
                    view.panning = true;
                    view.panLastX = mx;
                    view.panLastY = my;
                    view.say("good", "msg.panning");
                }
                return true;
            }
            if (button != 0 && button != 1) return false;
            long k = cellAt(mx, my, xMin(), yMin());
            WardView.click();
            if (k == WardLogic.NO_CELL) {
                // #111: the map's margin, outside any chunk, says so instead of doing nothing
                view.say("amber", "msg.map_margin");
                return true;
            }
            paintStart(k, button);
            return true;
        }

        @Override
        public void mouseMoved(double mx, double my) {
            if (view.panning) {
                pan(view.panLastX - mx, view.panLastY - my);
                view.panLastX = mx;
                view.panLastY = my;
            }
            long k = isMouseOver() ? cellAt(mx, my, xMin(), yMin()) : Long.MIN_VALUE;
            view.hover = k;
            if (k != Long.MIN_VALUE) {
                List<Integer> at = view.otherAt.get(k);
                if (at != null) view.focus = at.stream().filter(i -> mine(view.others.get(i))).findFirst().orElse(at.get(0));
            }
            if (view.dragging && k != Long.MIN_VALUE && k != view.dragLast) {
                view.dragLast = k;
                paint(k);
            }
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            if (button == 2) view.panning = false;
            paintEnd();
            return false;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            zoomAt(mx, my, xMin(), yMin(), scrollY > 0 ? 1 : -1);
            return true;
        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            if (WardView.tab != 0 || view.zoom == 1) return false;
            double step = WardView.MAP_S / 8.0;
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> pan(-step, 0);
                case GLFW.GLFW_KEY_RIGHT -> pan(step, 0);
                case GLFW.GLFW_KEY_UP -> pan(0, -step);
                case GLFW.GLFW_KEY_DOWN -> pan(0, step);
                default -> {
                    return false;
                }
            }
            return true;
        }

        /**
         * Terrain as one texture: rebuilt only when the server sends a new map. Drawing it as 4 x 4 rectangles per
         * chunk (thousands of draw states every frame) dropped the game to ~13 fps on larger crystals.
         */
        private void terrain(GuiRender r, int sp, int x, int y, int size) {
            if (WardView.terrainFrom != view.colours) {
                var img = WardView.TERRAIN.image(sp, sp);
                for (int j = 0; j < sp; j++)
                    for (int i = 0; i < sp; i++) {
                        int packed = view.colours[j * sp + i] & 0xFF;
                        img.setPixel(i, j, packed == 0 ? 0xFF2A2A2A : 0xFF000000 | MapColor.getColorFromPackedId(packed));
                    }
                WardView.TERRAIN.upload();
                WardView.terrainFrom = view.colours;
            }
            WardView.TERRAIN.draw(r, x, y, size, size);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x0 = xMin(), y0 = yMin();
            int n = n(), c = cell(), ox = ox();
            r.rect(x0, y0, WardView.MAP_S, WardView.MAP_S, 0xFF101010);
            r.pushScissorRect(x0, y0, WardView.MAP_S, WardView.MAP_S);
            // zoom: everything below is drawn in unzoomed map coordinates, scaled about the map corner and shifted by the pan
            var pose = r.pose();
            pose.pushPose();
            pose.translate(x0 - view.panX, y0 - view.panY, 0);
            pose.scale(view.zoom, view.zoom, 1);
            pose.translate(-x0, -y0, 0);
            // terrain: 4 x 4 samples per chunk
            int sp = n * 4;
            if (view.colours.length == sp * sp) terrain(r, sp, (int) (x0 + ox), (int) (y0 + ox), n * c);
            // claims, wards, heat, loaded stripes, edges, grid, range square: one texture, redrawn only when they change
            boolean run = view.running(), claimsOn = view.has(WardLogic.OV_CLAIMS), heatOn = view.has(WardLogic.OV_HEAT);
            int rg = view.range();
            if (view.ovBuilt != view.ovVer || view.ovX != x0 || view.ovY != y0 || view.ovVr != view.vr || view.ovRun != run || view.ovClaims != claimsOn || view.ovHeat != heatOn || view.ovRange != rg) {
                view.ovBuilt = view.ovVer;
                view.ovX = x0;
                view.ovY = y0;
                view.ovVr = view.vr;
                view.ovRun = run;
                view.ovClaims = claimsOn;
                view.ovHeat = heatOn;
                view.ovRange = rg;
                overlay(WardView.OVERLAY.begin((int) x0, (int) y0, WardView.MAP_S + 1, WardView.MAP_S + 1), x0, y0, run, claimsOn, heatOn, rg);
                WardView.OVERLAY.upload();
            }
            WardView.OVERLAY.draw(r, (int) x0, (int) y0, WardView.MAP_S + 1, WardView.MAP_S + 1);
            // crystal: diamond at its block position, black outline
            double cx = x0 + ox + view.vr * c, cy = y0 + ox + view.vr * c;
            double bx = cx + (view.s.get("bx").getAsInt() + 0.5) / 16 * c, by = cy + (view.s.get("bz").getAsInt() + 0.5) / 16 * c, rr = Math.max(2.2, c / 9.0);
            diamond(r, bx, by, rr + 1, 0xFF000000);
            diamond(r, bx, by, rr, WardView.ROSE);
            if (view.loading()) r.rect(cx + 1, cy + 1, Math.max(2, c / 7.0), Math.max(2, c / 7.0), WardView.LOADC);
            // other crystals of your team: their diamond where it sits; off the visible part an edge arrow (below)
            List<double[]> offView = new ArrayList<>();
            for (JsonObject o : view.others) {
                if (!mine(o)) continue;
                int x = o.get("x").getAsInt(), z = o.get("z").getAsInt();
                double lx = ox + ((x >> 4) - view.s.get("cx").getAsInt() + view.vr) * c + ((x & 15) + 0.5) / 16 * c;
                double ly = ox + ((z >> 4) - view.s.get("cz").getAsInt() + view.vr) * c + ((z & 15) + 0.5) / 16 * c;
                double sx = lx * view.zoom - view.panX, sy = ly * view.zoom - view.panY;
                int col = WardLogic.pays(o.get("st").getAsInt()) ? WardView.OTHER_CRYSTAL : 0xFF9A9A9A;
                if (sx >= 0 && sy >= 0 && sx < WardView.MAP_S && sy < WardView.MAP_S) {
                    diamond(r, x0 + lx, y0 + ly, rr + 1, lit(o) ? 0xFFFFFFFF : 0xFF000000);
                    diamond(r, x0 + lx, y0 + ly, rr, col);
                } else offView.add(new double[]{sx, sy, col});
            }
            long hl = view.hover != Long.MIN_VALUE ? view.hover : view.marked;
            if (hl != Long.MIN_VALUE) {
                double hx = x0 + ox + (WardLogic.dx(hl) + view.vr) * c, hy = y0 + ox + (WardLogic.dz(hl) + view.vr) * c;
                r.borderRect(hx, hy, c, c, 1.0, 0, 0xFFFFFFFF);
            }
            pose.popPose();
            double mid = WardView.MAP_S / 2.0;
            for (double[] a : offView) {
                double dx = a[0] - mid, dy = a[1] - mid, len = Math.hypot(dx, dy);
                if (len < 1) continue;
                double ux = dx / len, uy = dy / len, t = Math.min((mid - 6) / Math.max(1e-6, Math.abs(dx)), (mid - 6) / Math.max(1e-6, Math.abs(dy)));
                double px = x0 + mid + dx * t, py = y0 + mid + dy * t;
                arrow(r, px, py, ux, uy, 4.6, 0xFF000000);
                arrow(r, px, py, ux, uy, 3.6, (int) a[2]);
            }
            if (view.zoom > 1) {
                // "2x" corner label and the mini outline of the part in view
                String zl = view.zoom + "x";
                r.rect(x0 + WardView.MAP_S - r.font().width(zl) - 5, y0 + 1, r.font().width(zl) + 4, 10, 0xB0000000);
                r.drawString(zl, x0 + WardView.MAP_S - r.font().width(zl) - 3, y0 + 2, 0xFFFFFFFF, false);
                double m = 28, mx = x0 + WardView.MAP_S - m - 2, my = y0 + WardView.MAP_S - m - 2;
                r.borderRect(mx, my, m, m, 1, 0xA0000000, 0xFF8A8A8A);
                double w = m / view.zoom;
                r.borderRect(mx + view.panX / (WardView.MAP_S * view.zoom) * m, my + view.panY / (WardView.MAP_S * view.zoom) * m, w, w, 1, 0x40FFFFFF, 0xFFFFFFFF);
            }
            if (!view.mapLoaded) r.drawString(WardView.str("map_loading"), x0 + 4, y0 + 4, 0xFFFFFFFF, true);
            r.popScissor();
        }

        /** The overlay layers, drawn into the cached texture with the same rects (and pixel snapping) as on screen. */
        private void overlay(Layer r, double x0, double y0, boolean run, boolean claimsOn, boolean heatOn, int rg) {
            int n = n(), c = cell(), ox = ox(), side = n * c;
            for (int j = 0; j < n; j++)
                for (int i = 0; i < n; i++) {
                    int dx = i - view.vr, dz = j - view.vr;
                    long k = WardLogic.key(dx, dz);
                    double x = x0 + ox + i * c, y = y0 + ox + j * c;
                    int ck = claimKind(dx, dz);
                    if (claimsOn && ck != 0) r.rect(x, y, c, c, ck == 1 ? 0x473FBF5A : 0x574A8CFF);
                    if (otherWard(dx, dz)) dashed(r, x + 1, y + 1, c - 2, c - 2, 0xCCFF6FB0);
                    if (view.warded.contains(k)) {
                        r.rect(x, y, c, c, run ? 0x57FF6FB0 : 0x59787878);
                        if (heatOn && run) {
                            int a = (int) Math.round(Math.min(0.55, heat(dx, dz) / 22) * 255);
                            if (a > 0) r.rect(x, y, c, c, a << 24 | 0xFF2814);
                        }
                    }
                    if (view.loadedSet.contains(k)) stripes(r, x, y, c, WardView.LOADC);
                }
            double lw = Math.max(0.8, c / 14.0);
            if (claimsOn) {
                edges(r, x0, y0, (dx, dz) -> claimKind(dx, dz) == 1, WardView.TEAM, lw);
                edges(r, x0, y0, (dx, dz) -> claimKind(dx, dz) == 2, WardView.OTHER, lw);
            }
            edges(r, x0, y0, (dx, dz) -> view.warded.contains(WardLogic.key(dx, dz)), run ? WardView.ROSE : 0xFF9A9A9A, lw);
            for (int i = 0; i <= n; i++) {
                r.rect(x0 + ox + i * c - 0.25, y0 + ox, 0.5, side, 0x38000000);
                r.rect(x0 + ox, y0 + ox + i * c - 0.25, side, 0.5, 0x38000000);
            }
            // range square (dashed white)
            double rx = x0 + ox + (view.vr - rg) * c, ry = y0 + ox + (view.vr - rg) * c, rs = (2 * rg + 1) * c;
            dashed(r, rx + 0.5, ry + 0.5, rs - 1, rs - 1, 0xFFFFFFFF);
        }

        /**
         * Small filled triangle pointing along (ux, uy), centred near (px, py): base 0.7 size behind, tip 1 size ahead,
         * base half width 0.8 size. Drawn as 1 px strips across the turned axis (was ~150 one-pixel dots, whose half
         * pixel overhang the 0.5 margin keeps).
         */
        private void arrow(GuiRender r, double px, double py, double ux, double uy, double size, int colour) {
            float a = (float) Math.atan2(uy, ux);
            double from = -size * 0.7 - 0.5, len = size * 1.7 + 1, half = size * 0.8;
            int k = (int) Math.ceil(len);
            for (int i = 0; i < k; i++) {
                double hw = half * (1 - (i + 0.5) / k) + 0.5;
                turned(r, px, py, a, from + i * len / k, -hw, len / k, hw * 2, colour);
            }
        }

        private void edges(Layer r, double x0, double y0, CellTest in, int colour, double lw) {
            int n = n(), c = cell(), ox = ox();
            for (int j = 0; j < n; j++)
                for (int i = 0; i < n; i++) {
                    int dx = i - view.vr, dz = j - view.vr;
                    if (!in.test(dx, dz)) continue;
                    double x = x0 + ox + i * c, y = y0 + ox + j * c;
                    if (!in.test(dx, dz - 1)) r.rect(x, y - lw / 2, c, lw, colour);
                    if (!in.test(dx, dz + 1)) r.rect(x, y + c - lw / 2, c, lw, colour);
                    if (!in.test(dx - 1, dz)) r.rect(x - lw / 2, y, lw, c, colour);
                    if (!in.test(dx + 1, dz)) r.rect(x + c - lw / 2, y, lw, c, colour);
                }
        }

        private void dashed(Layer r, double x, double y, double w, double h, int colour) {
            for (double d = 0; d < w; d += 5) r.rect(x + d, y, Math.min(3, w - d), 1, colour);
            for (double d = 0; d < w; d += 5) r.rect(x + d, y + h - 1, Math.min(3, w - d), 1, colour);
            for (double d = 0; d < h; d += 5) r.rect(x, y + d, 1, Math.min(3, h - d), colour);
            for (double d = 0; d < h; d += 5) r.rect(x + w - 1, y + d, 1, Math.min(3, h - d), colour);
        }

        private void stripes(Layer r, double x, double y, int c, int colour) {
            double step = Math.max(3, c / 4.0), w = Math.max(1.0, c / 12.0);
            for (double sOff = -c; sOff < c; sOff += step)
                for (int t = 0; t < c; t++) {
                    double px = x + sOff + t;
                    if (px >= x && px < x + c) r.rect(px, y + t, w, 1, colour);
                }
        }

        /** Diamond of radius rr (centre to corner): one square turned 45 degrees. */
        private void diamond(GuiRender r, double cx, double cy, double rr, int colour) {
            double h = rr / Math.sqrt(2);
            turned(r, cx, cy, (float) (Math.PI / 4), -h, -h, h * 2, h * 2, colour);
        }
    }

    /**
     * One rect of any size in a frame turned by {@code a} radians about (cx, cy). The size comes from the pose, so
     * GuiRender's whole-pixel rounding of rect corners does not touch it.
     */
    private static void turned(GuiRender r, double cx, double cy, float a, double x, double y, double w, double h, int colour) {
        if (w <= 0 || h <= 0) return;
        var pose = r.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotation(a));
        pose.translate(x, y, 0);
        pose.scale((float) w, (float) h, 1);
        r.rect(0, 0, 1, 1, colour);
        pose.popPose();
    }

    /**
     * A cached GUI picture: drawn once in software with the same rects (corners cast to int, colours alpha blended,
     * same order) GuiRender would draw every frame, uploaded to a texture and then drawn with one blit per frame.
     */
    static final class Layer {
        private final Identifier id;
        private net.minecraft.client.renderer.texture.DynamicTexture tex;
        // premultiplied RGBA canvas; (ox, oy) = the GUI pixel at its top left
        private float[] px = new float[0];
        int w, h, ox, oy;

        Layer(String path) {
            id = Identifier.fromNamespaceAndPath("draconicascension", "dynamic/" + path);
        }

        /** The texture's image, a new texture when the size changed (registering it closes the old one). */
        com.mojang.blaze3d.platform.NativeImage image(int width, int height) {
            var img = tex == null ? null : tex.getPixels();
            if (img == null || img.getWidth() != width || img.getHeight() != height) {
                tex = new net.minecraft.client.renderer.texture.DynamicTexture(() -> "draconicascension " + id.getPath(), width, height, false);
                Minecraft.getInstance().getTextureManager().register(id, tex);
            }
            return tex.getPixels();
        }

        /** Start a clear canvas of width x height GUI pixels with GUI pixel (x, y) at its top left. */
        Layer begin(int x, int y, int width, int height) {
            ox = x;
            oy = y;
            w = width;
            h = height;
            if (px.length < w * h * 4) px = new float[w * h * 4];
            else java.util.Arrays.fill(px, 0, w * h * 4, 0F);
            return this;
        }

        /** Same as {@link GuiRender#rect(double, double, double, double, int)} (screen coordinates). */
        void rect(double x, double y, double width, double height, int argb) {
            double x1 = x + width, y1 = y + height;
            int l = Math.max(0, (int) Math.min(x, x1) - ox), r = Math.min(w, (int) Math.max(x, x1) - ox);
            int t = Math.max(0, (int) Math.min(y, y1) - oy), b = Math.min(h, (int) Math.max(y, y1) - oy);
            float a = (argb >>> 24) / 255F, keep = 1 - a;
            float cr = (argb >> 16 & 255) / 255F * a, cg = (argb >> 8 & 255) / 255F * a, cb = (argb & 255) / 255F * a;
            for (int j = t; j < b; j++)
                for (int i = l; i < r; i++) {
                    int o = (j * w + i) * 4;
                    px[o] = cr + px[o] * keep;
                    px[o + 1] = cg + px[o + 1] * keep;
                    px[o + 2] = cb + px[o + 2] * keep;
                    px[o + 3] = a + px[o + 3] * keep;
                }
        }

        /** Canvas (from {@link #begin}) to the texture. */
        void upload() {
            if (w > 0 && px.length >= w * h * 4) {
                var img = image(w, h);
                for (int j = 0; j < h; j++)
                    for (int i = 0; i < w; i++) {
                        int o = (j * w + i) * 4;
                        float a = px[o + 3];
                        img.setPixel(i, j, a <= 0 ? 0 : Math.round(a * 255) << 24 | channel(px[o], a) << 16 | channel(px[o + 1], a) << 8 | channel(px[o + 2], a));
                    }
            }
            tex.upload();
        }

        private static int channel(float premultiplied, float a) {
            return Math.min(255, Math.round(premultiplied / a * 255));
        }

        /** One blit at (x, y), width x height GUI pixels, under the current pose (zoom / pan live in r.pose()). */
        void draw(GuiRender r, int x, int y, int width, int height) {
            if (tex == null) return;
            r.flush(); // own strata, so the GUI renderer keeps painter order between this blit and the rects around it
            var g = r.guiGraphicsWrapper();
            var m = r.pose().last().pose();
            g.pose().pushMatrix();
            try {
                g.pose().mul(new org.joml.Matrix3x2f(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31()));
                g.blit(id, x, y, x + width, y + height, 0F, 1F, 0F, 1F);
            } finally {
                g.pose().popMatrix();
            }
            r.flush();
        }
    }

    @FunctionalInterface
    private interface CellTest {
        boolean test(int dx, int dz);
    }
}
