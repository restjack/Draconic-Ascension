package dev.restjack.draconicascension.monitor;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.StatusBox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * eli.8 Core Monitor screen, laid out like the mockups (artifact EH52817rQQMr5U8Gxmf923, boards Main and Render).
 * <p>
 * The bottom-left panel draws the whole screen (up to 4x4). Coordinates are "mockup pixels": 180 per block, so a 1x1 is
 * 180x180, a 3x3 540x540, and font sizes are the mockup's CSS sizes. Extract builds a list of draw ops (needs the tile
 * and the font); submit replays them. One bezel is drawn over the whole merged face, so panel seams don't show.
 */
public class RenderTileCoreMonitor implements BlockEntityRenderer<TileCoreMonitor, RenderTileCoreMonitor.State> {
    private static final float B = 180F;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final int CYAN = 0xFF55FFFF, GOLD = 0xFFFFAA00, GRAY = 0xFFAAAAAA, GREEN = 0xFF55FF55, RED = 0xFFFF5555,
            YELLOW = 0xFFFFFF55, WHITE = 0xFFE8E6F0, PURPLE = 0xFF8800FF, LILAC = 0xFFD9B3FF;
    // Depth layers in canvas units (1/180 block) toward the viewer.
    private static final float Z_BEZEL = 0.4F, Z_SCREEN = 0.8F, Z_BOX = 1.2F, Z_FILL = 1.6F, Z_LINE = 2.0F, Z_CORE = 2.4F, Z_TEXT = 4.0F;
    // #123: every in-world word is a lang key (was hand-written English).
    private static final String[] RANGE_NAMES = {"screen.draconicascension.core_monitor.world.range.0", "screen.draconicascension.core_monitor.world.range.1",
            "screen.draconicascension.core_monitor.world.range.2"},
            RANGE_CHIPS = {"screen.draconicascension.core_monitor.world.chip.0", "screen.draconicascension.core_monitor.world.chip.1",
                    "screen.draconicascension.core_monitor.world.chip.2"};

    /** A lang line as plain text (the screen draws strings). */
    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    public RenderTileCoreMonitor(BlockEntityRendererProvider.Context context) {
    }

    // ### Draw ops

    private record Rect(float x0, float y0, float x1, float y1, int colour, float z) {}

    private record Txt(FormattedCharSequence text, float x, float y, float size, int colour) {
        Txt(String text, float x, float y, float size, int colour) {
            this(Component.literal(text).getVisualOrderText(), x, y, size, colour);
        }
    }

    private record CoreOp(float cx, float cy, float k) {}

    private record GraphOp(float x0, float y0, float x1, float y1, long[] data, float unitScale, GraphScale sc) {}

    public static class State extends BlockEntityRenderState {
        boolean draw;
        Direction facing;
        int w, h;
        float time;
        float px = B; // canvas units per block: 180, or 135 on 4x4 so it uses the 3x3 design at full mockup size (720 px = Render board)
        List<Object> ops = List.of();
    }

    /**
     * Per tile: the size scan and the built op list. Rebuilt once per {@link #REBUILD_TICKS} game ticks (4 Hz), not every
     * frame; the alarm flash (10-tick period) flips on a bucket edge, so it is unchanged. The core picture still animates
     * every frame (it reads State.time at submit). Render thread only.
     */
    private static final class Cached {
        long bucket = Long.MIN_VALUE;
        boolean draw;
        Direction facing;
        int w, h;
        float px;
        List<Object> ops = List.of();
    }

    private static final int REBUILD_TICKS = 5;
    private static final String K = "screen.draconicascension.core_monitor.world.";
    private final Map<TileCoreMonitor, Cached> cache = new WeakHashMap<>();

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    // The screen spans several blocks (and maybe chunk sections) but only the master panel renders it: skip section
    // occlusion so it never vanishes while part of it is visible. Frustum culling still uses getRenderBoundingBox.
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** The whole merged screen (the bottom-left panel draws all of it), so it stays drawn while any part is in view. */
    @Override
    public AABB getRenderBoundingBox(TileCoreMonitor tile) {
        Cached c = cache.get(tile);
        if (!(tile.getBlockState().getBlock() instanceof CoreMonitor)) return new AABB(tile.getBlockPos());
        Direction right = tile.getBlockState().getValue(CoreMonitor.FACING).getCounterClockWise();
        int w = c == null ? TileCoreMonitor.MAX_SIZE : c.w, h = c == null ? TileCoreMonitor.MAX_SIZE : c.h;
        BlockPos pos = tile.getBlockPos();
        return new AABB(pos).minmax(new AABB(pos.relative(right, Math.max(1, w) - 1).above(Math.max(1, h) - 1))).inflate(0.1);
    }

    private static boolean isPanel(Level level, BlockPos pos, Direction facing) {
        var s = level.getBlockState(pos);
        return s.getBlock() instanceof CoreMonitor && s.getValue(CoreMonitor.FACING) == facing;
    }

    @Override
    public void extractRenderState(TileCoreMonitor tile, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        Level level = tile.getLevel();
        if (level == null) { state.draw = false; state.ops = List.of(); return; }
        state.time = ScreenClock.ticks(level.getGameTime()) + partialTicks;
        state.lightCoords = FULL_BRIGHT;
        Cached c = cache.computeIfAbsent(tile, k -> new Cached());
        long bucket = ScreenClock.ticks(level.getGameTime()) / REBUILD_TICKS;
        if (c.bucket != bucket) {
            c.bucket = bucket;
            rebuild(tile, c, state, level);
        }
        state.draw = c.draw;
        state.facing = c.facing;
        state.w = c.w;
        state.h = c.h;
        state.px = c.px;
        state.ops = c.ops;
    }

    /** Size scan + layout into the cache. */
    private static void rebuild(TileCoreMonitor tile, Cached c, State state, Level level) {
        c.draw = false;
        c.ops = List.of();
        Direction facing = tile.getBlockState().getValue(CoreMonitor.FACING);
        Direction right = facing.getCounterClockWise(); // the viewer's right when looking at the screen
        BlockPos pos = tile.getBlockPos();
        if (isPanel(level, pos.relative(right.getOpposite()), facing) || isPanel(level, pos.below(), facing)) { c.w = c.h = 1; return; }
        int w = 1, h = 1;
        while (w < TileCoreMonitor.MAX_SIZE && isPanel(level, pos.relative(right, w), facing)) w++;
        while (h < TileCoreMonitor.MAX_SIZE && isPanel(level, pos.above(h), facing)) h++;
        rows:
        for (int y = 1; y < h; y++) {
            for (int x = 1; x < w; x++) {
                if (!isPanel(level, pos.relative(right, x).above(y), facing)) { h = y; break rows; }
            }
        }
        c.draw = true;
        c.facing = state.facing = facing;
        c.w = state.w = w;
        c.h = state.h = h;
        c.px = state.px = Math.min(w, h) >= 4 ? 135F : B;
        List<Object> ops = new ArrayList<>();
        new Layout(tile, state, level, ops).build();
        c.ops = List.copyOf(ops);
    }

    // ### Layout

    /** Builds the op list for one screen. All sizes in mockup pixels. */
    private static class Layout {
        final TileCoreMonitor t;
        final State s;
        final Level level;
        final List<Object> ops;
        final Font font = Minecraft.getInstance().font;
        final float W, H;
        final int m;
        float x0, y0, x1, y1; // content box
        String unit, word, title, eta = "", targetEta = "";
        CoreMonitorLogic.Word state = CoreMonitorLogic.Word.ACTIVE;
        long stored, cap, in, out, net;
        double pct;
        boolean live;
        int pctColour, wordColour, frame;

        Layout(TileCoreMonitor t, State s, Level level, List<Object> ops) {
            this.t = t;
            this.s = s;
            this.level = level;
            this.ops = ops;
            W = s.w * s.px;
            H = s.h * s.px;
            m = Math.min(s.w, s.h);
        }

        // --- primitives ---

        void rect(float a, float b, float c, float d, int colour, float z) {
            ops.add(new Rect(a, b, c, d, colour, z));
        }

        float width(String text, float size) {
            return font.width(text) * size / 12F;
        }

        /** Shrinks the font so the text fits maxW. */
        float fit(String text, float size, float maxW) {
            float wd = width(text, size);
            return wd > maxW && wd > 0 ? size * maxW / wd : size;
        }

        /** Left-aligned text whose line box (height = size) starts at y. Returns the x after it. */
        float text(String text, float x, float y, float size, int colour) {
            ops.add(new Txt(text, x, y, size, colour));
            return x + width(text, size);
        }

        void textRight(String text, float xr, float y, float size, int colour) {
            text(text, xr - width(text, size), y, size, colour);
        }

        void textCentre(String text, float cx, float y, float size, int colour) {
            text(text, cx - width(text, size) / 2, y, size, colour);
        }

        /** Several coloured pieces on one line (text, colour, text, colour...), shrunk together to fit maxW. */
        void pieces(float x, float y, float size, float maxW, Object... textColour) {
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < textColour.length; i += 2) all.append(textColour[i]);
            float sz = fit(all.toString(), size, maxW);
            for (int i = 0; i < textColour.length; i += 2) x = text((String) textColour[i], x, y + (size - sz) / 2, sz, (Integer) textColour[i + 1]);
        }

        void bar(float a, float b, float c, float d) {
            rect(a, b, c, d, 0xFF6A3A90, Z_BOX);
            rect(a + 1, b + 1, c - 1, d - 1, 0xFF2A1A33, Z_FILL);
            if (pct > 0) rect(a + 1, b + 1, a + 1 + (c - a - 2) * (float) Math.min(1, pct / 100), d - 1, pctColour, Z_LINE);
        }

        String num(long op) {
            return NumberFormat.shortNum(t.toUnit(op));
        }

        String signed(long op) {
            return (op > 0 ? "+" : "") + num(op);
        }

        int signColour(long v) {
            return v > 0 ? GREEN : v < 0 ? RED : GRAY;
        }

        String percent() {
            if (pct < 0) return num(stored);
            return String.format(Locale.ROOT, pct >= 99.95 && pct < 100 ? "%.2f%%" : "%.1f%%", pct);
        }

        boolean show(int flag) {
            return t.isShown(flag);
        }

        float us() {
            return t.unit.get() == 4 ? 2.5F : 1F;
        }

        int range() {
            return Math.max(0, Math.min(2, t.screenRange.get()));
        }

        /** A graph plus its scale labels (as text ops right after it, the order submit used to draw them in). */
        void graph(float gx0, float gy0, float gx1, float gy1, long[] data) {
            GraphScale sc = GraphScale.of(gx0, gy0, gy1, data);
            GraphOp g = new GraphOp(gx0, gy0, gx1, gy1, data, us(), sc);
            ops.add(g);
            graphLabels(ops, g);
        }

        long max(long[] d) {
            long mx = 0;
            for (long v : d) mx = Math.max(mx, Math.abs(v));
            return mx;
        }

        // --- build ---

        void build() {
            float pad = m >= 3 ? 16 : m == 2 ? 14 : 12;
            bezel();
            readData();
            int bg = (new int[]{0xFF, 0xBF, 0x80}[Math.max(0, Math.min(2, t.bgAlpha.get()))] << 24) | 0x0B0710;
            if (show(TileCoreMonitor.SHOW_FRAME)) {
                rect(pad, pad, W - pad, H - pad, frame, Z_SCREEN);
                rect(pad + 2, pad + 2, W - pad - 2, H - pad - 2, bg, Z_SCREEN + 0.2F);
            } else {
                rect(pad, pad, W - pad, H - pad, bg, Z_SCREEN);
            }
            float px = m >= 3 ? 26 : m == 2 ? 20 : 10, py = m >= 3 ? 22 : m == 2 ? 18 : 10;
            x0 = pad + 2 + px;
            y0 = pad + 2 + py;
            x1 = W - pad - 2 - px;
            y1 = H - pad - 2 - py;

            if (t.switchedOff()) { message(new String[]{tr(K + "off.1"), tr(K + "off.2"), tr(K + "off.3")}, new int[]{CYAN, GRAY, GRAY}); return; }
            if (!t.isLinked() && t.watchesRift()) { // #107: a Monitor set to Rift with no channel
                message(new String[]{tr(K + "rift_unlinked.1"), tr(K + "rift_unlinked.2")}, new int[]{RED, GRAY});
                return;
            }
            if (!t.isLinked()) {
                message(new String[]{tr(K + "unlinked.1"), tr(K + "unlinked.2"), tr(K + "unlinked.3"), tr(K + "unlinked.4")}, new int[]{RED, GRAY, GRAY, GRAY});
                return;
            }
            if (m >= 3 && show(TileCoreMonitor.SHOW_RENDER) && t.watch() == CoreMonitorLogic.WATCH_CORE) renderBoard();
            else if (m >= 3) large();
            else if (m == 2) medium();
            else if (s.h == 1 && s.w >= 2) wide();
            else small();
        }

        /** Grey block bezel with a light top-left and dark bottom-right edge, over the whole merged face. */
        void bezel() {
            rect(0, 0, W, H, 0xFF55555F, Z_BEZEL - 0.2F);
            rect(3, 3, W - 3, H - 3, 0xFF3A3A44, Z_BEZEL);
            rect(3, 3, W - 3, 6, 0xFF6C6C78, Z_BEZEL + 0.1F);
            rect(3, 6, 6, H - 3, 0xFF6C6C78, Z_BEZEL + 0.1F);
            rect(6, H - 6, W - 3, H - 3, 0xFF26262E, Z_BEZEL + 0.1F);
            rect(W - 6, 6, W - 3, H - 6, 0xFF26262E, Z_BEZEL + 0.1F);
        }

        void readData() {
            unit = t.unitName();
            stored = t.stored.get();
            cap = t.capacity.get();
            in = t.input.get();
            out = t.output.get();
            net = in - out;
            live = t.loaded.get();
            pct = t.fillPercent();
            int warn = t.warnAt.get(), alarm = t.alarmAt.get();
            boolean reactor = t.watchesReactor(); // #15: the big number is the field; the alarm is the reactor's own rule
            boolean alarmNow = reactor ? live && t.ringing.get() : live && pct >= 0 && pct < alarm;
            pctColour = !live ? GRAY : pct < 0 ? GOLD : alarmNow ? RED : reactor ? GOLD : pct < warn ? YELLOW : pct >= 100 ? GREEN : GOLD;
            state = t.word(); // #107: every kind's word (a channel: no access, gone, paused ...)
            word = StatusBox.prefixed(tr(state.key), state.state); // #102: the state's icon, not colour alone
            if (reactor && t.isLinked()) word += " \u00B7 " + ReactorWatch.temp(t.reactorTemp.get()); // #15: the temperature beside the state
            wordColour = !live ? GRAY : !t.coreActive.get() || !t.stabilizersOk.get() || alarmNow || t.ringing.get() ? RED : net < 0 && pct < warn ? YELLOW : GREEN;
            boolean flash = ((long) (s.time / 10)) % 2 == 0;
            frame = !live ? 0xFF55555F : alarmNow ? (flash ? RED : 0xFF7A2020) : !reactor && pct >= 0 && pct < warn ? YELLOW : PURPLE;
            title = !t.name.get().isEmpty() ? t.name.get().toUpperCase(Locale.ROOT)
                    : t.watchesRift() ? (t.riftName.get().isEmpty() ? tr(K + "rift_title") : t.riftName.get().toUpperCase(Locale.ROOT))
                    : t.watch() == CoreMonitorLogic.WATCH_COMPACT ? tr(K + "compact_title")
                    : reactor ? tr(K + "reactor_title")
                    : tr(m >= 3 ? K + "tier_energy_core" : K + "tier_core", t.tier.get());
            if (!live) {
                long ago = Math.max(0, (ScreenClock.ticks(level.getGameTime()) - t.seenShown.get()) / 20);
                // #175: a loaded chunk with no core at the linked spot says "Core not built", not "Core not loaded"
                eta = t.missing() == CoreMonitorLogic.Missing.NOT_BUILT ? tr(K + "not_built")
                        : t.seenShown.get() == 0 ? tr(K + "not_loaded") : tr(K + "last_seen", NumberFormat.duration(ago));
            } else if (reactor) {
                eta = ""; // a reactor's net does not fill or empty anything: no "full in" / "empty in"
            } else if (net > 0 && pct >= 0 && pct < 100) {
                eta = tr(K + "full_in", NumberFormat.duration((long) Math.ceil((cap - stored) / (double) net / 20D)));
            } else if (net < 0 && stored > 0) {
                eta = tr(K + "empty_in", NumberFormat.duration((long) Math.ceil(stored / (double) -net / 20D)));
            }
            int tg = t.target.get();
            if (live && !reactor && tg > 0 && pct >= 0 && ((net > 0 && pct < tg) || (net < 0 && pct > tg))) {
                targetEta = tr(K + "target_in", tg, NumberFormat.duration((long) Math.ceil(Math.abs(cap * (tg / 100D) - stored) / Math.abs(net) / 20D)));
            }
        }

        void message(String[] lines, int[] colours) {
            float size = m >= 3 ? 30 : m == 2 ? 26 : 20, gap = size * 0.35F;
            float total = lines.length * size + (lines.length - 1) * gap, y = (y0 + y1 - total) / 2;
            for (int i = 0; i < lines.length; i++) {
                float sz = fit(lines[i], size, x1 - x0);
                textCentre(lines[i], (x0 + x1) / 2, y + (size - sz) / 2, sz, colours[i]);
                y += size + gap;
            }
        }

        void header(float y, float size, String left, String right, int leftColour) {
            float mw = x1 - x0;
            float rw = right.isEmpty() ? 0 : Math.min(width(right, size), mw * 0.6F);
            if (!right.isEmpty()) { float sz = fit(right, size, mw * 0.6F); textRight(right, x1, y + (size - sz) / 2, sz, wordColour); }
            if (!left.isEmpty()) { float sz = fit(left, size, mw - rw - 10); text(left, x0, y + (size - sz) / 2, sz, leftColour); }
        }

        /** 1x1 (and 1x2/1x3): title, big percent, bar, net; taller ones add stored, time and the core. */
        void small() {
            List<Runnable> rows = new ArrayList<>();
            List<Float> heights = new ArrayList<>();
            float cx = (x0 + x1) / 2, mw = x1 - x0;
            float[] y = new float[1];
            boolean bad = state.attention();
            boolean badShown = bad && show(TileCoreMonitor.SHOW_STATUS);
            String head = badShown ? word : t.name.get().isEmpty() ? tr(K + "core") : t.name.get().toUpperCase(Locale.ROOT);
            int headColour = badShown ? wordColour : CYAN;
            if (show(TileCoreMonitor.SHOW_HEADER) || badShown) { heights.add(20F); rows.add(() -> textCentre(head, cx, y[0], fit(head, 20, mw), headColour)); }
            if (show(TileCoreMonitor.SHOW_PERCENT)) {
                heights.add(46F);
                rows.add(() -> { String p = percent(); float sz = fit(p, 52, mw); textCentre(p, cx, y[0] + (46 - sz) / 2, sz, pctColour); });
            }
            if (show(TileCoreMonitor.SHOW_BAR) && pct >= 0) { heights.add(10F); rows.add(() -> bar(x0, y[0], x1, y[0] + 10)); }
            if (s.h >= 2 && show(TileCoreMonitor.SHOW_STORED) && pct >= 0) {
                heights.add(20F);
                rows.add(() -> { String v = num(stored) + "/" + num(cap); textCentre(v, cx, y[0], fit(v, 20, mw), GOLD); });
            }
            if (show(TileCoreMonitor.SHOW_NET)) {
                heights.add(20F);
                rows.add(() -> { String v = signed(net) + " " + unit + "/t"; textCentre(v, cx, y[0], fit(v, 20, mw), signColour(net)); });
            }
            if (s.h >= 2 && show(TileCoreMonitor.SHOW_ETA) && !eta.isEmpty()) { heights.add(20F); rows.add(() -> textCentre(eta, cx, y[0], fit(eta, 20, mw), WHITE)); }
            if (s.h >= 2 && show(TileCoreMonitor.SHOW_RENDER) && t.watch() == CoreMonitorLogic.WATCH_CORE) { heights.add(64F); rows.add(() -> ops.add(new CoreOp(cx, y[0] + 32, 0.22F))); }
            if (rows.isEmpty()) { heights.add(20F); rows.add(() -> textCentre(word, cx, y[0], fit(word, 20, mw), wordColour)); }
            spread(rows, heights, y, s.h == 1);
        }

        /** Places rows top to bottom; spaceBetween spreads them like the 1x1 mockup, else gap 8, centred. */
        void spread(List<Runnable> rows, List<Float> heights, float[] y, boolean spaceBetween) {
            float total = 0;
            for (float hgt : heights) total += hgt;
            float avail = y1 - y0;
            int n = rows.size();
            float gap = n > 1 ? (spaceBetween ? Math.max(4, (avail - total) / (n - 1)) : 8) : 0;
            y[0] = n == 1 ? y0 + (avail - total) / 2 : spaceBetween ? y0 : y0 + Math.max(0, (avail - total - gap * (n - 1)) / 2);
            for (int i = 0; i < n; i++) {
                if (y[0] + heights.get(i) > y1 + 1) break;
                rows.get(i).run();
                y[0] += heights.get(i) + gap;
            }
        }

        /** 2x1 / 3x1: header row, big percent with stored and net beside it, bar. */
        void wide() {
            float y = y0, mw = x1 - x0;
            if (show(TileCoreMonitor.SHOW_HEADER) || show(TileCoreMonitor.SHOW_STATUS)) {
                header(y, 20, show(TileCoreMonitor.SHOW_HEADER) ? title : "", show(TileCoreMonitor.SHOW_STATUS) ? word : "", CYAN);
                y += 28;
            }
            float barH = show(TileCoreMonitor.SHOW_BAR) && pct >= 0 ? 10 : 0;
            float rowH = y1 - y - (barH > 0 ? barH + 8 : 0);
            float bx = x0;
            if (show(TileCoreMonitor.SHOW_PERCENT)) {
                String p = percent();
                float sz = fit(p, Math.min(52, rowH), mw * 0.5F);
                text(p, x0, y + (rowH - sz) / 2, sz, pctColour);
                bx = x0 + width(p, sz) + 14;
            }
            float rw = x1 - bx, ly = y + rowH / 2 - 22;
            if (show(TileCoreMonitor.SHOW_STORED) && pct >= 0) pieces(bx, ly, 20, rw, num(stored), GOLD, " / " + num(cap) + " " + unit, GRAY);
            if (show(TileCoreMonitor.SHOW_NET)) pieces(bx, ly + 24, 20, rw, signed(net), signColour(net), " " + unit + "/t", GRAY);
            if (barH > 0) bar(x0, y1 - barH, x1, y1);
        }

        /** 2x2 (and 3x2/2x3): mockup "2x2 - all lines, no graph"; a small core next to the percent if enabled.
         * 3x2 puts the graph in a column on the right; 2x3 puts it under the lines. */
        void medium() {
            boolean sideGraph = s.w >= 3 && show(TileCoreMonitor.SHOW_GRAPH);
            float fullX1 = x1, y = y0, gap = 8;
            if (sideGraph) {
                float split = x0 + (x1 - x0) * 0.55F;
                long[] data = t.statSeries[range()];
                float gy = y0 + (show(TileCoreMonitor.SHOW_HEADER) || show(TileCoreMonitor.SHOW_STATUS) ? 24 + gap : 0);
                String gl = tr(K + "graph", unit, tr(RANGE_NAMES[range()]));
                text(gl, split + 18, gy, fit(gl, 20, x1 - split - 18), CYAN);
                graph(split + 18, gy + 24, x1, y1, data);
            }
            if (show(TileCoreMonitor.SHOW_HEADER) || show(TileCoreMonitor.SHOW_STATUS)) {
                header(y, 24, show(TileCoreMonitor.SHOW_HEADER) ? title : "", show(TileCoreMonitor.SHOW_STATUS) ? word : "", CYAN);
                y += 24 + gap;
            }
            if (sideGraph) x1 = x0 + (x1 - x0) * 0.55F;
            float mw = x1 - x0;
            boolean core = show(TileCoreMonitor.SHOW_RENDER) && t.watch() == CoreMonitorLogic.WATCH_CORE;
            if (show(TileCoreMonitor.SHOW_PERCENT) || core) {
                float rowH = 64;
                if (show(TileCoreMonitor.SHOW_PERCENT)) {
                    String p = percent();
                    float sz = fit(p, 72, mw - (core ? 80 : 0));
                    text(p, x0, y + (rowH - sz) / 2, sz, pctColour);
                }
                if (core) ops.add(new CoreOp(x1 - 34, y + rowH / 2, 0.21F));
                y += rowH + gap;
            }
            if (show(TileCoreMonitor.SHOW_BAR) && pct >= 0) { bar(x0, y, x1, y + 14); y += 14 + gap; }
            List<Object[]> lines = new ArrayList<>();
            if (show(TileCoreMonitor.SHOW_STORED) && pct >= 0) lines.add(new Object[]{num(stored), GOLD, " / " + num(cap) + " " + unit, GRAY});
            if (show(TileCoreMonitor.SHOW_INOUT)) lines.add(new Object[]{"+" + num(in), GREEN, " / ", GRAY, "-" + num(out), RED, " " + unit + "/t", GRAY});
            if (show(TileCoreMonitor.SHOW_NET)) lines.add(new Object[]{tr(K + "net_colon"), GRAY, signed(net) + " " + unit + "/t", signColour(net)});
            if (show(TileCoreMonitor.SHOW_ETA) && !eta.isEmpty()) lines.add(new Object[]{eta, WHITE});
            if (show(TileCoreMonitor.SHOW_ETA) && !targetEta.isEmpty()) lines.add(new Object[]{targetEta, YELLOW});
            for (Object[] l : lines) {
                if (y + 26 > y1 + 1) break;
                pieces(x0, y, 26, mw, l);
                y += 26 + gap;
            }
            x1 = fullX1;
            if (!sideGraph && s.h >= 3 && show(TileCoreMonitor.SHOW_GRAPH) && y1 - y > 70) {
                long[] data = t.statSeries[range()];
                text(tr(K + "graph_last", unit, tr(RANGE_NAMES[range()])), x0, y, 22, CYAN);
                graph(x0, y + 26, x1, y1, data);
            }
        }

        /** 3x3 without the core picture: mockup "3x3 - all lines + 5-minute graph". */
        void large() {
            float y = y0, mw = x1 - x0, gap = 10;
            if (show(TileCoreMonitor.SHOW_HEADER) || show(TileCoreMonitor.SHOW_STATUS)) {
                header(y, 28, show(TileCoreMonitor.SHOW_HEADER) ? title : "", show(TileCoreMonitor.SHOW_STATUS) ? word : "", CYAN);
                y += 28 + gap;
            }
            if (show(TileCoreMonitor.SHOW_PERCENT)) {
                String p = percent();
                float sz = fit(p, 96, mw * 0.62F), rowH = sz * 0.85F;
                text(p, x0, y - sz * 0.08F, sz, pctColour);
                if (show(TileCoreMonitor.SHOW_STORED) && pct >= 0) {
                    float sx = x0 + width(p, sz) + 22, sw = x1 - sx;
                    String a = num(stored), b = tr(K + "of", num(cap), unit);
                    text(a, sx, y + rowH - 58, fit(a, 28, sw), GOLD);
                    text(b, sx, y + rowH - 30, fit(b, 28, sw), GRAY);
                }
                y += rowH + gap;
            } else if (show(TileCoreMonitor.SHOW_STORED) && pct >= 0) {
                pieces(x0, y, 28, mw, num(stored), GOLD, " / " + num(cap) + " " + unit, GRAY);
                y += 28 + gap;
            }
            if (show(TileCoreMonitor.SHOW_BAR) && pct >= 0) { bar(x0, y, x1, y + 18); y += 18 + gap; }
            if (show(TileCoreMonitor.SHOW_INOUT) || show(TileCoreMonitor.SHOW_NET)) {
                float cw = (mw - 20) / 3;
                String[] labels = {tr(K + "in"), tr(K + "out"), tr(K + "net_unit", unit)};
                String[] values = {"+" + num(in), "-" + num(out), signed(net)};
                int[] colours = {GREEN, RED, signColour(net)};
                for (int i = 0; i < 3; i++) {
                    if ((i < 2 && !show(TileCoreMonitor.SHOW_INOUT)) || (i == 2 && !show(TileCoreMonitor.SHOW_NET))) continue;
                    float cx = x0 + i * (cw + 10);
                    text(labels[i], cx, y, fit(labels[i], 26, cw), GRAY);
                    text(values[i], cx, y + 26, fit(values[i], 26, cw), colours[i]);
                }
                y += 52 + gap;
            }
            if (show(TileCoreMonitor.SHOW_STATS)) y = cards(y, 22, gap);
            boolean footer = show(TileCoreMonitor.SHOW_ETA) && !(eta.isEmpty() && targetEta.isEmpty());
            float footY = y1 - 26;
            long[] data = t.statSeries[range()];
            if (show(TileCoreMonitor.SHOW_GRAPH) && (footer ? footY - gap : y1) - y > 50) {
                text(tr(K + "graph_last", unit, tr(RANGE_NAMES[range()])), x0, y, 22, CYAN);
                graph(x0, y + 26, x1, footer ? footY - gap : y1, data);
            }
            if (footer) {
                String f = eta.isEmpty() ? targetEta : eta;
                text(f, x0, footY, fit(f, 26, mw * 0.65F), eta.isEmpty() ? YELLOW : WHITE);
            }
        }

        /** 3x3 with the core picture: mockup board "Render". */
        void renderBoard() {
            float y = y0, gap = 10;
            if (show(TileCoreMonitor.SHOW_HEADER) || show(TileCoreMonitor.SHOW_STATUS)) {
                String right = show(TileCoreMonitor.SHOW_STATUS) ? word + (live && t.watch() == CoreMonitorLogic.WATCH_CORE ? " \u00B7 " + tr(t.stabilizersOk.get() ? K + "stab_ok" : K + "stab_missing") : "") : "";
                String left = show(TileCoreMonitor.SHOW_HEADER) ? (t.name.get().isEmpty() ? tr(K + "energy_core") : t.name.get().toUpperCase(Locale.ROOT)) : "";
                header(y, 26, left, right, LILAC);
                y += 26 + gap;
            }
            float pic = 210;
            ops.add(new CoreOp(x0 + pic / 2, y + pic / 2, pic / 300F));
            float cx = x0 + pic + 14, cw = x1 - cx, ly = y + 4;
            String tier = tr(K + "tier_energy_core", t.tier.get());
            text(tier, cx, ly, fit(tier, 19.5F, cw), CYAN);
            ly += 22;
            if (show(TileCoreMonitor.SHOW_PERCENT)) {
                String p = percent();
                float sz = fit(p, 66, cw);
                text(p, cx, ly - sz * 0.06F, sz, pctColour);
                ly += sz * 0.85F + 6;
            }
            if (show(TileCoreMonitor.SHOW_STORED) && pct >= 0) { pieces(cx, ly, 21, cw, num(stored), GOLD, " / " + num(cap) + " " + unit, GRAY); ly += 25; }
            if (show(TileCoreMonitor.SHOW_BAR) && pct >= 0) { bar(cx, ly, x1, ly + 12); ly += 18; }
            if (show(TileCoreMonitor.SHOW_NET)) {
                int n = t.pylonCount.get();
                pieces(cx, ly, 19.5F, cw, tr(K + "net_space"), GRAY, signed(net) + " " + unit + "/t", signColour(net), " \u00B7 " + tr(n == 1 ? K + "pylon" : K + "pylons", n), GRAY);
                ly += 23;
            } else if (show(TileCoreMonitor.SHOW_INOUT)) {
                pieces(cx, ly, 19.5F, cw, "+" + num(in), GREEN, " / ", GRAY, "-" + num(out), RED, " " + unit + "/t", GRAY);
                ly += 23;
            }
            if (show(TileCoreMonitor.SHOW_ETA) && !eta.isEmpty()) { text(eta, cx, ly, fit(eta, 19.5F, cw), WHITE); ly += 23; }
            if (show(TileCoreMonitor.SHOW_ETA) && !targetEta.isEmpty() && ly + 20 < y + pic) text(targetEta, cx, ly, fit(targetEta, 19.5F, cw), YELLOW);
            y += pic + gap;
            if (show(TileCoreMonitor.SHOW_STATS)) y = cards(y, 18, gap);
            if (show(TileCoreMonitor.SHOW_GRAPH) && y1 - y > 40) {
                text(tr(K + "net_unit_plain", unit), x0, y, 16.5F, CYAN);
                float rx = x1;
                for (int i = 2; i >= 0; i--) {
                    String chip = "[" + tr(RANGE_CHIPS[i]) + "]";
                    textRight(chip, rx, y, 16.5F, i == range() ? WHITE : 0xFF6A6A78);
                    rx -= width(chip, 16.5F) + 6;
                }
                graph(x0, y + 20, x1, y1, t.statSeries[range()]);
            }
        }

        /** Four stat boxes: AVG 1 H, PEAK DRAW, PEAK IN, LOW 24 H (LOW 45 MIN, LOW 5 H under a day of samples). Returns the y below them. */
        float cards(float y, float size, float gap) {
            float cw = (x1 - x0 - 3 * 8) / 4, ch = size * 2 + 12;
            boolean none = t.statMinutes == 0;
            String low = CoreMonitorLogic.partialDay(t.statMinutes) // #656: under a day of samples, say how far back
                    ? tr(K + "card.low.since", dev.restjack.draconicascension.ui.NumberFormat.durationShort(t.statMinutes * 60L).toUpperCase(Locale.ROOT))
                    : tr(K + "card.low");
            String[] labels = {tr(K + "card.avg"), tr(K + "card.peak_draw"), tr(K + "card.peak_in"), low};
            String[] values = {none ? "-" : signed(t.statAvg) + " " + unit + "/t", none ? "-" : "-" + num(t.statPeakOut),
                    none ? "-" : "+" + num(t.statPeakIn), t.statLow < 0 ? "-" : String.format(Locale.ROOT, "%.1f%%", t.statLow)};
            int[] colours = {signColour(t.statAvg), RED, GREEN, GOLD};
            for (int i = 0; i < 4; i++) {
                float cx = x0 + i * (cw + 8);
                rect(cx, y, cx + cw, y + ch, 0xFF3A2450, Z_BOX);
                rect(cx + 1, y + 1, cx + cw - 1, y + ch - 1, 0xFF120A18, Z_FILL);
                text(labels[i], cx + 8, y + 6, fit(labels[i], size, cw - 16), GRAY);
                text(values[i], cx + 8, y + 6 + size, fit(values[i], size, cw - 16), none && i < 3 ? GRAY : colours[i]);
            }
            return y + ch + gap;
        }
    }

    // ### Submit
    // All shapes of one screen go into a single geometry submission (a 4x4 with the core picture is ~150 shapes);
    // text goes through submitText separately. Everything is opaque, so depth sorts the layers.

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.draw) return;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot())); // local +Z = facing, +X = viewer's right
        pose.translate(-0.5, state.h - 0.5, 0.5015);
        pose.scale(1F / state.px, -1F / state.px, 1F / state.px); // canvas: x right, y down, mockup pixels
        List<Object> ops = state.ops; // immutable, shared with the cache
        float time = state.time;
        collector.submitCustomGeometry(pose, RenderTypes.textBackground(), (p, vc) -> {
            for (Object op : ops) {
                if (op instanceof Rect r) quad(p, vc, r.x0, r.y0, r.x1, r.y1, r.z, r.colour);
                else if (op instanceof CoreOp c) drawCore(p, vc, c.cx, c.cy, c.k, time);
                else if (op instanceof GraphOp g) drawGraph(p, vc, g);
            }
        });
        for (Object op : ops) {
            if (op instanceof Txt tx) text(pose, collector, tx.text, tx.x, tx.y, tx.size, tx.colour); // graph labels are Txt ops too
        }
        pose.popPose();
    }

    private static void text(PoseStack pose, SubmitNodeCollector collector, FormattedCharSequence s, float x, float y, float size, int colour) {
        float sc = size / 12F; // MC glyphs are 8 px tall; size/12 matches the mockup font's visible height
        pose.pushPose();
        pose.translate(x, y + size * 0.17F, Z_TEXT);
        pose.scale(sc, sc, sc);
        // Argument order: ..., displayMode, light, colour, background, outline (light first; swapped = invisible text).
        collector.submitText(pose, 0, 0, s, false, Font.DisplayMode.POLYGON_OFFSET,
                FULL_BRIGHT, colour, 0, 0);
        pose.popPose();
    }

    // ### Graph: bars (green in, red out) with 15 % headroom and the scale written on the left

    /** Shared layout of a graph: value range, zero line and plot area. */
    private record GraphScale(long maxPos, long maxNeg, double up, double down, float labelSize, float gx0, float top, float hgt, float zero) {
        static GraphScale of(float x0, float y0, float y1, long[] data) {
            long maxPos = 0, maxNeg = 0;
            for (long v : data) { maxPos = Math.max(maxPos, v); maxNeg = Math.max(maxNeg, -v); }
            // Headroom, and a little room on the empty side so a one-way flow does not glue the zero line to the edge.
            double up = maxPos > 0 ? maxPos * 1.15 : maxNeg > 0 ? maxNeg * 0.15 : 1;
            double down = maxNeg > 0 ? maxNeg * 1.15 : maxPos > 0 ? maxPos * 0.15 : 1;
            float labelSize = Math.max(12, Math.min(16, (y1 - y0) / 6));
            float gx0 = x0 + 6 + Minecraft.getInstance().font.width("-888.8k") * labelSize / 12F;
            float top = y0 + 4, hgt = y1 - 4 - top;
            return new GraphScale(maxPos, maxNeg, up, down, labelSize, gx0, top, hgt, (float) (top + hgt * up / (up + down)));
        }
    }

    private static void drawGraph(PoseStack.Pose p, VertexConsumer vc, GraphOp g) {
        GraphScale sc = g.sc;
        quad(p, vc, g.x0, g.y0, g.x1, g.y1, Z_BOX, 0xFF3A2450);
        quad(p, vc, g.x0 + 1, g.y0 + 1, g.x1 - 1, g.y1 - 1, Z_FILL, 0xFF120A18);
        quad(p, vc, sc.gx0, sc.zero, g.x1 - 2, sc.zero + 1, Z_CORE - 0.2F, 0xFF5A5A66);
        quad(p, vc, sc.gx0 - 1, sc.top, sc.gx0, sc.top + sc.hgt, Z_CORE - 0.2F, 0xFF3A2450);
        long[] d = g.data;
        if (d.length == 0) return;
        int slots = 60;
        float bw = (g.x1 - sc.gx0 - 4) / slots;
        int n = Math.min(slots, d.length), off = slots - n;
        for (int i = 0; i < n; i++) {
            long v = d[d.length - n + i];
            float bx = sc.gx0 + 2 + (off + i) * bw;
            float bh = (float) (Math.abs(v) / (sc.up + sc.down) * sc.hgt);
            if (v > 0) quad(p, vc, bx, sc.zero - bh, bx + bw * 0.72F, sc.zero, Z_CORE, 0xFF55FF55);
            else if (v < 0) quad(p, vc, bx, sc.zero + 1, bx + bw * 0.72F, sc.zero + 1 + bh, Z_CORE, 0xFFFF5555);
        }
    }

    /** The scale numbers: the largest value each way and zero, added as text ops. */
    private static void graphLabels(List<Object> ops, GraphOp g) {
        GraphScale sc = g.sc;
        Font font = Minecraft.getInstance().font;
        float ls = sc.labelSize;
        // Labels are dropped when they would overlap: the max labels win over "0" (a small value right by the zero
        // line, e.g. +2k on a draining core, would otherwise print on top of it).
        float zeroY = sc.zero - ls / 2;
        boolean zeroFree = true;
        if (sc.maxPos > 0) {
            String s = NumberFormat.shortNum((long) (sc.maxPos * g.unitScale));
            float y = Math.max(g.y0 + 1, (float) (sc.zero - sc.maxPos / (sc.up + sc.down) * sc.hgt) - ls / 2);
            ops.add(new Txt(s, sc.gx0 - 4 - font.width(s) * ls / 12F, y, ls, GREEN));
            if (Math.abs(y - zeroY) < ls) zeroFree = false;
        }
        if (sc.maxNeg > 0) {
            String s = NumberFormat.shortNum((long) (-sc.maxNeg * g.unitScale));
            float y = Math.min(g.y1 - ls - 1, (float) (sc.zero + sc.maxNeg / (sc.up + sc.down) * sc.hgt) - ls / 2);
            ops.add(new Txt(s, sc.gx0 - 4 - font.width(s) * ls / 12F, y, ls, RED));
            if (Math.abs(y - zeroY) < ls) zeroFree = false;
        }
        if (zeroFree) ops.add(new Txt("0", sc.gx0 - 4 - font.width("0") * ls / 12F, zeroY, ls, GRAY));
    }

    // ### Core picture (mockup board "Render": svg 300x300, sphere r70, halo r110, orbs r13 at 134, beams 130 -> 80)

    private static final float[][] ICO_V;
    private static final int[][] ICO_E;

    static {
        float p = (float) ((1 + Math.sqrt(5)) / 2);
        float[][] v = {{-1, p, 0}, {1, p, 0}, {-1, -p, 0}, {1, -p, 0}, {0, -1, p}, {0, 1, p}, {0, -1, -p}, {0, 1, -p},
                {p, 0, -1}, {p, 0, 1}, {-p, 0, -1}, {-p, 0, 1}};
        float len = (float) Math.sqrt(1 + p * p);
        for (float[] a : v) for (int i = 0; i < 3; i++) a[i] /= len;
        ICO_V = v;
        List<int[]> edges = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            for (int j = i + 1; j < 12; j++) {
                float dx = v[i][0] - v[j][0], dy = v[i][1] - v[j][1], dz = v[i][2] - v[j][2];
                if (Math.abs(dx * dx + dy * dy + dz * dz - 1.1056F) < 0.05F) edges.add(new int[]{i, j}); // neighbours (edge 1.0515)
            }
        }
        ICO_E = edges.toArray(new int[0][]);
    }

    /**
     * Every layer is opaque on purpose: the screen's quads write depth, so a see-through piece drawn before the shape
     * behind it leaves a hole (the dark smears and block-texture holes restjack saw). Glows are blended into BG by hand.
     */
    private static void drawCore(PoseStack.Pose p, VertexConsumer vc, float cx, float cy, float k, float time) {
        float pulse = 0.775F + 0.225F * (float) Math.sin(time * Math.PI / 30); // 3 s cycle
        for (int[] d : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            line(p, vc, cx + d[0] * 130 * k, cy + d[1] * 130 * k, cx + d[0] * 72 * k, cy + d[1] * 72 * k, 3 * k + 0.5F, Z_FILL + 0.2F,
                    mix(BG, 0x55FFFF, 0.8F * pulse));
        }
        // halo: a ring outside the sphere only, fading into the background
        disc(p, vc, cx, cy, 71 * k, 110 * k, mix(BG, 0x8800FF, 0.45F * pulse), 0xFF000000 | BG, Z_FILL);
        // sphere with a baked-in highlight: fan from the hot spot to the rim, orange half way
        float hx = cx - 14 * k, hy = cy - 18 * k, r = 70 * k;
        int seg = 40;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            float rx0 = cx + (float) Math.cos(a0) * r, ry0 = cy + (float) Math.sin(a0) * r;
            float rx1 = cx + (float) Math.cos(a1) * r, ry1 = cy + (float) Math.sin(a1) * r;
            float mx0 = hx + (rx0 - hx) * 0.55F, my0 = hy + (ry0 - hy) * 0.55F, mx1 = hx + (rx1 - hx) * 0.55F, my1 = hy + (ry1 - hy) * 0.55F;
            quad4(p, vc, Z_LINE, hx, hy, 0xFFFFD27A, mx0, my0, 0xFFFF7A1A, mx1, my1, 0xFFFF7A1A, hx, hy, 0xFFFFD27A);
            quad4(p, vc, Z_LINE, mx0, my0, 0xFFFF7A1A, rx0, ry0, 0xFF7A1200, rx1, ry1, 0xFF7A1200, mx1, my1, 0xFFFF7A1A);
        }
        // Shell: icosahedron wireframe, one turn per 18 s, tilted 25 degrees toward the viewer.
        double a = time / 360D * Math.PI * 2, tilt = Math.toRadians(25);
        float[][] pr = new float[12][3];
        for (int i = 0; i < 12; i++) {
            float x = ICO_V[i][0], y = ICO_V[i][1], z = ICO_V[i][2];
            float x1 = (float) (x * Math.cos(a) + z * Math.sin(a)), z1 = (float) (-x * Math.sin(a) + z * Math.cos(a));
            float y2 = (float) (y * Math.cos(tilt) - z1 * Math.sin(tilt)), z2 = (float) (y * Math.sin(tilt) + z1 * Math.cos(tilt));
            pr[i] = new float[]{cx + x1 * r * 0.96F, cy - y2 * r * 0.96F, z2}; // just inside the rim
        }
        // Every edge is drawn; its colour slides smoothly from faint purple-on-orange at the back to full purple at the
        // front, so edges never pop in or out as they turn past the rim. Depth also orders them (front edges on top).
        for (int[] e : ICO_E) {
            float depth = (pr[e[0]][2] + pr[e[1]][2]) / 2; // -1 back .. 1 front
            float t = Math.max(0, Math.min(1, (depth + 0.35F) / 0.9F));
            t = t * t * (3 - 2 * t);
            line(p, vc, pr[e[0]][0], pr[e[0]][1], pr[e[1]][0], pr[e[1]][1], 1.6F * k + 0.4F, Z_CORE + 0.15F * t,
                    mix(0xFF7A1A, 0xB066FF, 0.22F + 0.78F * t));
        }
        disc(p, vc, cx, cy, 69.5F * k, 71.5F * k + 0.3F, 0xFFD9B3FF, 0xFFD9B3FF, Z_CORE + 0.2F);
        for (int[] d : new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}}) {
            float ox = cx + d[0] * 134 * k, oy = cy + d[1] * 134 * k;
            disc(p, vc, ox, oy, 0, 7.8F * k, 0xFFE8FFFF, 0xFF3FD4FF, Z_CORE);
            disc(p, vc, ox, oy, 7.8F * k, 13 * k, 0xFF3FD4FF, 0xFF0A5A7A, Z_CORE);
        }
    }

    private static final int BG = 0x0B0710;

    /** colour blended over a background by alpha a, as an opaque colour. */
    private static int mix(int bg, int colour, float a) {
        a = Math.max(0, Math.min(1, a));
        int r = (int) (((bg >> 16) & 255) * (1 - a) + ((colour >> 16) & 255) * a);
        int g = (int) (((bg >> 8) & 255) * (1 - a) + ((colour >> 8) & 255) * a);
        int b = (int) ((bg & 255) * (1 - a) + (colour & 255) * a);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** One quad with a colour per corner, both windings (so face culling can't hide it). */
    private static void quad4(PoseStack.Pose p, VertexConsumer vc, float z, float ax, float ay, int ac, float bx, float by, int bc,
                              float cx, float cy, int cc, float dx, float dy, int dc) {
        vc.addVertex(p, ax, ay, z).setColor(ac).setLight(FULL_BRIGHT);
        vc.addVertex(p, bx, by, z).setColor(bc).setLight(FULL_BRIGHT);
        vc.addVertex(p, cx, cy, z).setColor(cc).setLight(FULL_BRIGHT);
        vc.addVertex(p, dx, dy, z).setColor(dc).setLight(FULL_BRIGHT);
        vc.addVertex(p, dx, dy, z).setColor(dc).setLight(FULL_BRIGHT);
        vc.addVertex(p, cx, cy, z).setColor(cc).setLight(FULL_BRIGHT);
        vc.addVertex(p, bx, by, z).setColor(bc).setLight(FULL_BRIGHT);
        vc.addVertex(p, ax, ay, z).setColor(ac).setLight(FULL_BRIGHT);
    }

    /** A ring (or a disc when r0 = 0) from r0 to r1, colour fading from c0 inside to c1 outside. */
    private static void disc(PoseStack.Pose p, VertexConsumer vc, float cx, float cy, float r0, float r1, int c0, int c1, float z) {
        int seg = 32;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg, a1 = (i + 1) * Math.PI * 2 / seg;
            float ax = (float) Math.cos(a0), ay = (float) Math.sin(a0), bx = (float) Math.cos(a1), by = (float) Math.sin(a1);
            quad4(p, vc, z, cx + ax * r0, cy + ay * r0, c0, cx + ax * r1, cy + ay * r1, c1, cx + bx * r1, cy + by * r1, c1,
                    cx + bx * r0, cy + by * r0, c0);
        }
    }

    private static void line(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float x1, float y1, float width, float z, int colour) {
        float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1.0E-4F) return;
        float nx = -dy / len * width / 2, ny = dx / len * width / 2;
        quad4(p, vc, z, x0 + nx, y0 + ny, colour, x1 + nx, y1 + ny, colour, x1 - nx, y1 - ny, colour, x0 - nx, y0 - ny, colour);
    }

    /** A flat colour rectangle at canvas depth z. */
    private static void quad(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float x1, float y1, float z, int colour) {
        quad4(p, vc, z, x0, y0, colour, x0, y1, colour, x1, y1, colour, x1, y0, colour);
    }
}
