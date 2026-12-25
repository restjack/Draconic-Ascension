package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * A Weave crystal's screen clicks (#667: moved out of {@link WeaveTile}): {@link #action} reads one click and changes
 * the side, thread or direction it names.
 */
final class WeaveActions {
    private final WeaveTile tile;

    WeaveActions(WeaveTile tile) {
        this.tile = tile;
    }

    private static final Set<String> ACTIONS = Set.of("mode", "col", "inv", "th", "tog", "pu", "de", "take", "auto", "name", "cname", "cmp", "lock", "unlink",
            "pr", "rr", "sk", "fmo", "fadd", "fdel", "fclr", "face", "sp", "pw", "keep", "paste", "cut", "dcopy", "dpaste", "dkeep",
            "lsave", "lpaste", "lren", "ldel", "lcard", "lfrom", "red", "bon", "bcol", "bunlink",
            "ggate", "ga", "gb", "gout", "gn", "gop", "gtake");

    /** A screen action the weave knows ("get" aside). */
    static boolean knows(String a) {
        return ACTIONS.contains(a);
    }

    /**
     * A click from the screen. Rows: {@code i} 0..5 a side, then the threads (#189). A row's message also names the type
     * ({@code t}: 0 redstone, 1 items, 2 fluids) and the direction ({@code dir}: 0 In, 1 Out). A step goes by {@code d}
     * (1 or -1); a picked value comes as {@code m} (mode), {@code c} (colour) or {@code v}.
     */
    void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return;
        if (a.equals("lock")) {
            if (player.getUUID().equals(tile.owner) || TeamAccess.isOp(player)) {
                tile.locked = !tile.locked;
                tile.setChanged();
            }
            return;
        }
        if (a.equals("dcopy") || a.equals("dpaste") || a.equals("dkeep")) { // #81: designs (Paste checks the edit rights itself)
            tile.designs.designAction(player, a);
            return;
        }
        if (a.startsWith("l") && !a.equals("lock")) { // #318: the Binder's saved designs (Save and Paste check their own rights)
            tile.designs.listAction(player, a, msg);
            return;
        }
        if (!tile.mayEdit(player)) return;
        if (tile.owner == null) {
            tile.owner = player.getUUID();
            tile.ownerName = player.getGameProfile().name();
        }
        int d = msg.has("d") && msg.get("d").getAsInt() < 0 ? -1 : 1;
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        boolean big = msg.has("big") && msg.get("big").getAsBoolean();
        WeaveLogic.Tuning u = tile.tuning();
        switch (a) {
            case "name" -> {
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(tile)) {
                    t.name = v;
                    t.setChanged();
                }
                return;
            }
            case "cname" -> {
                if (i < 0 || i >= WeaveLogic.COLOURS) return;
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(tile)) {
                    t.chanNames[i] = v;
                    t.setChanged();
                }
                return;
            }
            case "red" -> { // #487: the Control (a panel pick is several steps)
                if (!tile.io) return;
                tile.redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.step(tile.redstone, msg.has("d") ? msg.get("d").getAsInt() : 1);
                tile.setChanged();
                return;
            }
            case "cmp" -> {
                tile.cmpColour = WeaveLogic.nextColour(u, tile.tier, tile.cmpColour, d);
                tile.setChanged();
                tile.lastCmp = -1;
                tile.refresh(tile.getLevel().getGameTime());
                return;
            }
            case "bon", "bcol", "bunlink" -> { // #669: a built-in block's ports on a Relay
                builtInAction(a, msg, d);
                return;
            }
            case "ggate", "ga", "gb", "gout", "gn", "gop", "gtake" -> { // #670: a logic card in this I/O
                tile.logic.action(player, a, msg, d, big);
                return;
            }
            case "unlink" -> {
                if (i < 0 || i >= tile.links.size()) return;
                BlockPos p = tile.links.get(i);
                tile.unlink(p);
                if (tile.getLevel().isLoaded(p) && tile.getLevel().getBlockEntity(p) instanceof WeaveTile t) t.unlink(tile.getBlockPos());
                return;
            }
            default -> {}
        }
        if (!tile.io || i < 0 || i >= tile.rowCount()) return;
        if (i >= 6 && a.equals("cut")) {
            tile.threadOps.cut(i - 6);
            return;
        }
        if (i < 6 && !tile.sideUsable(i)) return; // a Tap's other sides do nothing
        int type = msg.has("t") ? Math.clamp(msg.get("t").getAsInt(), 0, WeaveSides.TYPES - 1) : WeaveSides.REDSTONE;
        switch (a) {
            case "mode" -> {
                int now = i < 6 ? tile.sideMode(type, i) : tile.threads.get(i - 6).mode(type);
                int m = msg.has("m") ? WeaveSides.mode(msg.get("m").getAsInt()) : WeaveSides.step(now, d);
                setMode(type, i, m);
                return;
            }
            case "auto" -> {
                if (type != WeaveSides.REDSTONE || i >= 6) return;
                for (Slot sl : tile.parts[type][i]) sl.set = false;
                tile.guess(Direction.values()[i]);
                tile.changed();
                return;
            }
            case "face" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k > 5 || type == WeaveSides.REDSTONE) return;
                for (Slot sl : tile.dirs(i, type)) sl.face = k; // one face for both directions
                tile.changed();
                return;
            }
            default -> {}
        }
        int dir = msg.has("dir") && msg.get("dir").getAsInt() == WeaveSides.OUT ? WeaveSides.OUT : WeaveSides.IN;
        dirAction(tile.dirs(i, type)[dir], a, msg, d, big);
    }

    /**
     * #669: built-in block {@code id} on this Relay: {@code bunlink} unlinks it (both ends); {@code bon} turns port
     * {@code k} on or off ({@code v}, else a flip; turned on without a picked colour it gets a free one); {@code bcol}
     * picks its colour ({@code c}, else a step by {@code d}). #685: the block is named by its row id, not its place in
     * the list, so a click after another player's change can't hit another block; an id that is gone is dropped.
     */
    private void builtInAction(String a, JsonObject msg, int d) {
        int id = msg.has("id") ? msg.get("id").getAsInt() : -1;
        WeaveTile.BuiltInLink b = null;
        for (WeaveTile.BuiltInLink x : tile.builtIns) if (x.id == id) b = x;
        if (b == null) return;
        if (a.equals("bunlink")) {
            tile.cutBuiltIn(b);
            return;
        }
        int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
        if (k < 0 || k >= b.ports.length) return;
        Slot sl = b.ports[k];
        WeaveCard.Settings s = sl.s;
        boolean red = !sl.moves();
        if (a.equals("bon")) {
            boolean want = msg.has("v") ? msg.get("v").getAsBoolean() : !sl.on;
            if (want && !sl.on && !sl.cset) {
                s = s.with(s.target(), s.out(), tile.freeColour());
                sl.cset = true;
            }
            boolean was = sl.on;
            sl.on = want;
            if (want && !was) sl.reading = 0;
            if (red) tile.setSlot(sl, s, was != want);
            else {
                sl.s = s;
                tile.changed();
            }
            return;
        }
        int c = msg.has("c") ? msg.get("c").getAsInt() : WeaveLogic.nextColour(tile.tuning(), tile.tier, s.colour(), d);
        if (!WeaveLogic.colourAllowed(tile.tuning(), tile.tier, c)) return;
        sl.cset = true;
        if (red) tile.setSlot(sl, s.with(s.target(), s.out(), c));
        else {
            sl.s = s.with(s.target(), s.out(), c);
            tile.changed();
        }
    }

    /**
     * #187: row {@code side}'s {@code type} to mode {@code m}: a direction turned on without a picked colour gets a free
     * one. #189: a thread's redstone is Off or In only (it can't power a block).
     */
    void setMode(int type, int side, int m) {
        if (side >= 6 && !WeaveThreads.modeAllowed(type, m)) return;
        for (int dir = 0; dir < 2; dir++) {
            Slot sl = tile.dirs(side, type)[dir];
            boolean want = WeaveSides.has(m, dir);
            WeaveCard.Settings s = sl.s;
            if (want && !sl.on && !sl.cset) {
                s = s.with(s.target(), s.out(), tile.freeColour());
                sl.cset = true;
            }
            boolean was = sl.on;
            sl.on = want;
            sl.set = true;
            if (type == WeaveSides.REDSTONE) tile.setSlot(sl, s, was != want);
            else sl.s = s;
            if (want && !was) sl.reading = 0;
        }
        tile.changed();
    }

    /** #187: one direction's own settings. */
    private void dirAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Settings s = sl.s;
        boolean red = !sl.moves(), out = sl.dir == WeaveSides.OUT;
        switch (a) {
            case "col" -> {
                int c = msg.has("c") ? msg.get("c").getAsInt() : WeaveLogic.nextColour(tile.tuning(), tile.tier, s.colour(), d);
                if (!WeaveLogic.colourAllowed(tile.tuning(), tile.tier, c)) return;
                sl.cset = true;
                if (red) tile.setSlot(sl, s.with(s.target(), s.out(), c));
                else {
                    sl.s = s.with(s.target(), s.out(), c);
                    tile.changed();
                }
                return;
            }
            case "inv" -> {
                if (!red) return;
                tile.setSlot(sl, new WeaveCard.Settings(s.target(), s.out(), s.colour(), msg.has("v") ? msg.get("v").getAsBoolean() : !s.invert(),
                        s.threshold(), s.toggle(), s.pulse(), s.delay()));
                return;
            }
            case "th", "tog", "pu", "de" -> {
                if (!red || !out) return;
                tile.setSlot(sl, switch (a) {
                    case "th" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), Math.floorMod(s.threshold() + d, 16), s.toggle(), s.pulse(), s.delay());
                    case "tog" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), !s.toggle(), s.pulse(), s.delay());
                    case "pu" -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(),
                            Math.clamp(s.pulse() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_PULSE), s.delay());
                    default -> new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(), s.pulse(),
                            Math.clamp(s.delay() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_DELAY));
                });
                return;
            }
            case "pw" -> {
                if (!red || !out) return;
                sl.power = msg.has("v") ? WeaveSides.power(msg.get("v").getAsInt()) : WeaveSides.nextPower(sl.power, d);
                tile.setSlot(sl, s, true);
                return;
            }
            case "sp" -> {
                if (red) return;
                sl.speed = msg.has("v") ? WeaveSides.speed(msg.get("v").getAsInt()) : Math.floorMod(sl.speed + d, WeaveSides.SPEEDS);
                if (sl.thread) sl.speed = WeaveThreads.speed(sl.speed, tile.tuning().threadSpeed()); // #189: never above the thread speed
                tile.changed();
                return;
            }
            case "keep" -> {
                if (red || !out || sl.energy()) return; // #81: no Stock for energy
                sl.flow = sl.flow.withMode(sl.flow.mode() == WeaveLogic.STOCK ? WeaveLogic.OUT : WeaveLogic.STOCK);
                tile.changed();
                return;
            }
            case "paste" -> {
                paste(sl, msg);
                return;
            }
            case "mode", "take" -> {
                return; // the side's mode is set above; side directions are not cards
            }
            default -> {
                if (!red) flowAction(sl, a, msg, d, big);
            }
        }
    }

    /** #187: Paste in the More window: the copied direction's filter, speed, priority and order (redstone: Invert and power). */
    private void paste(Slot sl, JsonObject msg) {
        if (!msg.has("p") || !msg.get("p").isJsonObject()) return;
        JsonObject p = msg.getAsJsonObject("p");
        if (sl.moves()) {
            WeaveCard.Flow f = sl.flow;
            if (p.has("fmo") && !sl.energy()) f = f.withFilterMode(p.get("fmo").getAsInt());
            if (p.has("fl") && p.get("fl").isJsonArray() && !sl.energy()) {
                List<String> l = new ArrayList<>();
                for (var e : p.getAsJsonArray("fl")) {
                    var parsed = dev.restjack.draconicascension.ui.FilterList.parse(e.getAsString(), dev.restjack.draconicascension.ui.FilterList.ITEMS);
                    if (parsed.entry() != null && !l.contains(parsed.entry())) l.add(parsed.entry());
                }
                f = f.withFilter(l);
            }
            if (p.has("pr")) f = f.withPriority(p.get("pr").getAsInt());
            if (p.has("rr")) f = f.withRoundRobin(p.get("rr").getAsBoolean());
            sl.flow = f;
            if (p.has("sp")) sl.speed = WeaveSides.speed(p.get("sp").getAsInt());
            tile.changed();
            return;
        }
        WeaveCard.Settings s = sl.s;
        if (p.has("inv")) s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), p.get("inv").getAsBoolean(), s.threshold(), s.toggle(), s.pulse(), s.delay());
        if (p.has("pw") && sl.dir == WeaveSides.OUT) sl.power = WeaveSides.power(p.get("pw").getAsInt());
        tile.setSlot(sl, s, true);
    }

    /** An item or fluid direction's own settings (#69); true when {@code a} was one of them. */
    private boolean flowAction(Slot sl, String a, JsonObject msg, int d, boolean big) {
        WeaveCard.Flow f = sl.flow;
        if (sl.energy() && Set.of("sk", "fmo", "fadd", "fdel", "fclr").contains(a)) return true; // #81: energy has no filter or Stock
        switch (a) {
            case "mode" -> f = f.withMode(Math.floorMod(f.mode() + d, 3));
            case "pr" -> f = f.withPriority(msg.has("v") ? msg.get("v").getAsInt() : f.priority() + d);
            case "rr" -> f = f.withRoundRobin(msg.has("v") ? msg.get("v").getAsBoolean() : !f.roundRobin());
            case "sk" -> {
                int step = sl.fluid() ? (big ? 10000 : 1000) : (big ? 64 : 1);
                if (!sl.fluid() && !big && f.stock() >= 64 && f.stock() % 64 == 0 && d > 0) step = 64; // stacks once at a full stack
                f = f.withStock(f.stock() + d * step);
            }
            case "fmo" -> f = f.withFilterMode(msg.has("v") ? msg.get("v").getAsInt() : Math.floorMod(f.filterMode() + d, 3));
            case "fadd" -> {
                String e = msg.has("v") ? msg.get("v").getAsString().strip() : "";
                var parsed = dev.restjack.draconicascension.ui.FilterList.parse(e, dev.restjack.draconicascension.ui.FilterList.ITEMS);
                if (parsed.entry() == null || f.filter().contains(parsed.entry()) || f.filter().size() >= WeaveLogic.CARD_FILTER_MAX) return true;
                List<String> l = new ArrayList<>(f.filter());
                l.add(parsed.entry());
                f = f.withFilter(l);
                if (f.filterMode() == 0) f = f.withFilterMode(1); // the first entry turns the list on (Allow)
            }
            case "fdel" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k >= f.filter().size()) return true;
                List<String> l = new ArrayList<>(f.filter());
                l.remove(k);
                f = f.withFilter(l);
            }
            case "fclr" -> f = f.withFilter(List.of());
            case "face" -> {
                int k = msg.has("k") ? msg.get("k").getAsInt() : -1;
                if (k < 0 || k > 5) return true;
                sl.face = k;
            }
            case "col", "take" -> {
                return false;
            }
            default -> {
                return true;
            }
        }
        sl.flow = f;
        tile.changed();
        return true;
    }

    private static String clean(JsonObject msg) {
        String v = msg.has("v") ? msg.get("v").getAsString() : "";
        v = v.replaceAll("\\p{Cntrl}", "").strip();
        return v.length() > WeaveTile.NAME_MAX ? v.substring(0, WeaveTile.NAME_MAX) : v;
    }
}
