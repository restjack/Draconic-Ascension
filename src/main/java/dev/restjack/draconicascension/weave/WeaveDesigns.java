package dev.restjack.draconicascension.weave;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import dev.restjack.draconicascension.weave.WeaveTile.WeaveThread;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A Weave I/O's designs (#81) for the Crystal Binder and the design cards (#318), moved out of {@link WeaveTile}
 * (#667): copy, paste (turned to the way the player faces, #319), the screen's design buttons and the saved list.
 */
final class WeaveDesigns {
    private final WeaveTile tile;

    WeaveDesigns(WeaveTile tile) {
        this.tile = tile;
    }

    /** One row's types (side {@code i}): {@code [type][dir]}. */
    private Slot[][] sideTypes(int i) {
        Slot[][] l = new Slot[WeaveSides.TYPES][];
        for (int type = 0; type < WeaveSides.TYPES; type++) l[type] = tile.parts[type][i];
        return l;
    }

    /** A row's types as the save writes them: each type's face, In and Out. */
    private static CompoundTag typesTag(Slot[][] byType) {
        CompoundTag c = new CompoundTag();
        for (int type = 0; type < byType.length; type++) {
            CompoundTag ty = new CompoundTag();
            ty.putInt("face", byType[type][WeaveSides.IN].face);
            ty.put("in", WeaveSave.saveDir(byType[type][WeaveSides.IN]));
            ty.put("out", WeaveSave.saveDir(byType[type][WeaveSides.OUT]));
            c.put(WeaveSides.TYPE_KEYS[type], ty);
        }
        return c;
    }

    /** Is anything on in a row's saved types? */
    private static boolean anyOn(CompoundTag row) {
        for (String k : WeaveSides.TYPE_KEYS) {
            CompoundTag ty = row.getCompoundOrEmpty(k);
            if (ty.getCompoundOrEmpty("in").getBooleanOr("on", false) || ty.getCompoundOrEmpty("out").getBooleanOr("on", false)) return true;
        }
        return false;
    }

    /**
     * #81: this crystal's design for the Crystal Binder: every side's types, the threads (as offsets from the crystal,
     * with their face and block), the colour names and the comparator colour, its name and counts. Null for a Relay, or
     * when {@code p} may not see this crystal's settings (another team's crystal).
     */
    @Nullable CompoundTag copyDesign(@Nullable ServerPlayer p) {
        if (!tile.io || p != null && !TeamAccess.seesAll(tile.owner, p)) return null;
        CompoundTag d = new CompoundTag();
        d.putInt("v", WeaveDesign.VERSION);
        d.putBoolean("tap", tile.tap);
        d.putInt("fc", tile.tap ? tile.tapSide() : -1);
        d.putInt("pf", facingOf(p)); // #319: the way the player faces, so a paste can turn the design
        d.putString("n", tile.name);
        d.putString("b", tile.getBlockState().getBlock().getDescriptionId());
        ListTag sides = new ListTag();
        int ns = 0;
        for (int i = 0; i < 6; i++) {
            CompoundTag row = typesTag(sideTypes(i));
            sides.add(row);
            if (tile.sideUsable(i) && anyOn(row)) ns++;
        }
        d.put("io", sides);
        ListTag thr = new ListTag();
        for (WeaveThread th : tile.threads) {
            CompoundTag c = typesTag(th.parts);
            c.putIntArray("off", new int[]{th.at.getX() - tile.getBlockPos().getX(), th.at.getY() - tile.getBlockPos().getY(), th.at.getZ() - tile.getBlockPos().getZ()});
            c.putInt("face", th.face);
            c.putString("b", th.block);
            thr.add(c);
        }
        d.put("thr", thr);
        ListTag names = new ListTag();
        for (String n : tile.chanNames) names.add(StringTag.valueOf(n));
        d.put("cn", names);
        d.putInt("cmp", tile.cmpColour);
        d.putInt("red", tile.redstone); // #487: the Control
        d.putInt("ns", ns);
        d.putInt("nt", tile.threads.size());
        return d;
    }

    /** #319: the flat side {@code p} faces (north, south, west, east), or -1 without a player. */
    static int facingOf(@Nullable ServerPlayer p) {
        return p == null ? -1 : p.getDirection().get3DDataValue();
    }

    /** #81: what a paste did: sides with something on, threads pasted, threads left out. */
    public record Pasted(int sides, int threads, int leftOut) {}

    /** #81: Paste from the Binder (the screen's button): the owner and lock rules, then {@link #applyDesign}, and the action bar. */
    @Nullable Pasted pasteDesign(ServerPlayer p, CompoundTag design, boolean keep) {
        if (!tile.io) {
            tile.tell(p, "design.relay", Feedback.Kind.NOTICE);
            return null;
        }
        if (!tile.mayEdit(p)) {
            TeamAccess.tellBlocked(p, tile.ownerName);
            return null;
        }
        Pasted r = applyDesign(design, keep, p);
        if (r.leftOut() > 0) tile.tell(p, "design.pasted.some", Feedback.Kind.DONE, r.sides(), r.threads(), r.leftOut());
        else tile.tell(p, "design.pasted", Feedback.Kind.DONE, r.sides(), r.threads());
        tile.sound(true);
        return r;
    }

    /**
     * #81: a design onto this I/O or Tap. Sides go where {@link WeaveDesign#sideMap} says; threads only where the same
     * block sits at the same offset (turned with a Tap), within reach, the thread count and (with a player) the Binder's
     * protection rules; the rest are left out. {@code keep}: "keep my colours". Colour names only fill unnamed colours.
     * #319: with an I/O on either end the design turns by the player's facing at copy and now.
     */
    Pasted applyDesign(CompoundTag d, boolean keep, @Nullable ServerPlayer p) {
        return applyDesign(d, keep, p, facingOf(p));
    }

    /** {@link #applyDesign(CompoundTag, boolean, ServerPlayer)} with the paste facing given (#319; -1: no turn). */
    Pasted applyDesign(CompoundTag d, boolean keep, @Nullable ServerPlayer p, int pasteFacing) {
        boolean fromTap = d.getBooleanOr("tap", false);
        int fromFc = Math.clamp(d.getIntOr("fc", 0), 0, 5), toFc = tile.tap ? tile.tapSide() : 0;
        ListTag sides = d.getList("io").orElse(new ListTag());
        int used = 0;
        for (int i = 0; i < Math.min(6, sides.size()); i++) if (anyOn(sides.getCompoundOrEmpty(i))) used |= 1 << i;
        int pTurns = WeaveDesign.playerTurns(d.getIntOr("pf", -1), pasteFacing); // a design from before #319 has no pf: 0
        int[] map = WeaveDesign.sideMap(fromTap, fromFc, tile.tap, toFc, used, pTurns);
        int turns = WeaveDesign.threadTurns(fromTap, fromFc, tile.tap, toFc, pTurns);
        int nSides = 0;
        for (int t = 0; t < 6; t++) {
            int s = map[t];
            if (s < 0 || s >= sides.size() || !tile.sideUsable(t)) continue;
            CompoundTag row = sides.getCompoundOrEmpty(s);
            boolean any = false;
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = row.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int face = WeaveDesign.face(Math.clamp(ty.getIntOr("face", WeaveDesign.opposite(s)), 0, 5), s, t, turns);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = tile.parts[type][t][dir];
                    any |= pasteDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), t, keep);
                    sl.face = face;
                }
            }
            if (any) nSides++;
        }
        tile.guessAll = true; // a pasted redstone side the player never set follows its own block here
        WeaveLogic.Tuning u = tile.tuning();
        int nThreads = 0, left = 0;
        ListTag thr = d.getList("thr").orElse(new ListTag());
        for (int k = 0; k < thr.size(); k++) {
            CompoundTag c = thr.getCompoundOrEmpty(k);
            int[] off = c.getIntArray("off").orElse(new int[0]);
            String b = c.getStringOr("b", "");
            if (off.length != 3 || b.isEmpty()) {
                left++;
                continue;
            }
            int[] o = WeaveDesign.turnOffset(off[0], off[1], off[2], turns);
            BlockPos at = tile.getBlockPos().offset(o[0], o[1], o[2]);
            int face = WeaveDesign.turnSide(Math.clamp(c.getIntOr("face", 1), 0, 5), turns);
            if (at.equals(tile.getBlockPos()) || !tile.getLevel().isLoaded(at) || !b.equals(tile.targetBlock(at)) || !WeaveLogic.remoteInRange(u, tile.tier, tile.getBlockPos().distSqr(at))
                    || p != null && !tile.mayThread(p, at)) {
                left++;
                continue;
            }
            WeaveThread th = tile.threadOn(at, face);
            boolean made = th == null;
            if (made) {
                if (tile.threads.size() >= u.remotes()[tile.tier]) {
                    left++;
                    continue;
                }
                th = new WeaveThread(at, face, b);
            }
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int tf = WeaveDesign.turnSide(Math.clamp(ty.getIntOr("face", face), 0, 5), turns);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = th.parts[type][dir];
                    pasteDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS, keep);
                    sl.face = tf;
                    sl.set = true;
                    if (type == WeaveSides.REDSTONE && dir == WeaveSides.OUT) sl.on = false; // a thread can't power a block
                }
            }
            if (made) {
                tile.threads.add(th);
                WeaveNet.watch(tile.getLevel(), th.at, tile.getBlockPos());
            }
            nThreads++;
        }
        if (!keep) {
            ListTag names = d.getList("cn").orElse(new ListTag());
            for (int i = 0; i < Math.min(names.size(), WeaveLogic.COLOURS); i++) {
                String n = names.getStringOr(i, "");
                if (!WeaveDesign.fillName(false, tile.chanNames[i], n)) continue;
                for (WeaveTile t : tile.getLevel() instanceof ServerLevel ? WeaveNet.collect(tile) : List.of(tile)) {
                    if (!t.chanNames[i].isEmpty()) continue;
                    t.chanNames[i] = n.length() > WeaveTile.NAME_MAX ? n.substring(0, WeaveTile.NAME_MAX) : n;
                    t.setChanged();
                }
            }
            // #487: the Control (a design from before has none: this I/O keeps its own)
            d.getInt("red").ifPresent(v -> tile.redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(v));
            int cmp = d.getIntOr("cmp", tile.cmpColour);
            if (cmp >= 0 && cmp < WeaveLogic.COLOURS && WeaveLogic.colourAllowed(u, tile.tier, cmp)) {
                tile.cmpColour = cmp;
                tile.lastCmp = -1;
            }
        }
        tile.changed();
        return new Pasted(nSides, nThreads, left);
    }

    /**
     * #81: one direction from a design: every setting as saved, the colour by "keep my colours" (a colour above this
     * tier becomes a free one), and the running state cleared (timers, toggles, readings). Returns whether it is on.
     */
    private boolean pasteDir(Slot sl, CompoundTag tag, int target, boolean keep) {
        int oldColour = sl.s.colour();
        boolean picked = sl.cset;
        WeaveSave.loadDir(sl, tag, target);
        int c = WeaveDesign.colour(keep, picked, oldColour, sl.s.colour());
        if (!WeaveLogic.colourAllowed(tile.tuning(), tile.tier, c)) c = tile.freeColour();
        sl.s = sl.s.with(sl.s.target(), sl.s.out(), c);
        if (keep && picked) sl.cset = true;
        if (sl.thread) sl.speed = WeaveThreads.speed(sl.speed, tile.tuning().threadSpeed());
        RedstoneChannels.State st = sl.st;
        st.output = st.lastLevel = st.pendingValue = 0;
        st.target = -1;
        st.toggled = st.held = false;
        st.pendingAt = st.pulseEnd = -1;
        sl.reading = sl.turn = sl.got = 0;
        sl.gotWin = -1;
        sl.broken = false;
        return sl.on;
    }

    /**
     * #81: the screen's design buttons: Copy to Binder, Paste from Binder, and the Binder's "keep my colours" toggle.
     * #318: a design card in either hand comes first: Copy writes it, Paste and the toggle read it.
     */
    void designAction(ServerPlayer p, String a) {
        ItemStack binder = a.equals("dcopy") ? Weave.copyTarget(p) : Weave.designSource(p);
        if (binder.isEmpty()) {
            tile.tell(p, a.equals("dcopy") ? "design.no_binder" : "design.none", Feedback.Kind.FAIL);
            return;
        }
        boolean card = WeaveDesignCardItem.isCard(binder);
        switch (a) {
            case "dcopy" -> {
                CompoundTag d = copyDesign(p);
                if (d == null) {
                    tile.tell(p, tile.io ? "design.hidden" : "design.relay", Feedback.Kind.NOTICE);
                    return;
                }
                if (card) WeaveDesignCardItem.write(p, binder, d);
                else Weave.putDesign(binder, d);
                tile.tell(p, card ? "design.copied.card" : "design.copied", Feedback.Kind.DONE, d.getIntOr("ns", 0), d.getIntOr("nt", 0));
            }
            case "dpaste" -> {
                CompoundTag d = Weave.design(binder);
                if (d != null && readable(p, d)) pasteDesign(p, d, Weave.keepColours(binder));
            }
            case "dkeep" -> {
                CompoundTag d = Weave.design(binder);
                if (d == null) return;
                d.putBoolean("keep", !d.getBooleanOr("keep", false));
                binder.set(Weave.DESIGN.get(), net.minecraft.world.item.component.CustomData.of(d));
            }
            default -> {}
        }
    }

    /** #318: may this version paste {@code d}? A design from a newer version is refused, with a message. */
    private boolean readable(ServerPlayer p, CompoundTag d) {
        if (WeaveDesignCard.readable(new WeaveDesignCardItem.Nbt(d))) return true;
        tile.tell(p, "card.newer", Feedback.Kind.FAIL);
        return false;
    }

    /**
     * #318: the Saved designs window: the player's Crystal Binder holds up to {@link WeaveDesignCard#LIST_MAX} named
     * designs. {@code lsave}: this crystal's design under the typed name ({@code v}); {@code lpaste}, {@code lren},
     * {@code ldel}, {@code lcard}: row {@code i} (its name as the screen showed it in {@code n}); {@code lfrom}: a written
     * card's design onto the list. Only Save and Paste touch this crystal (Paste checks the edit rights itself).
     */
    void listAction(ServerPlayer p, String a, JsonObject msg) {
        ItemStack binder = Weave.binderOf(p, false);
        if (binder.isEmpty()) {
            tile.tell(p, "design.no_binder", Feedback.Kind.FAIL);
            return;
        }
        List<WeaveDesignCardItem.Nbt> list = Weave.designList(binder);
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        String shown = msg.has("n") ? msg.get("n").getAsString() : "";
        String typed = msg.has("v") ? msg.get("v").getAsString() : "";
        switch (a) {
            case "lsave" -> {
                CompoundTag d = copyDesign(p);
                if (d == null) {
                    tile.tell(p, tile.io ? "design.hidden" : "design.relay", Feedback.Kind.NOTICE);
                    return;
                }
                var data = new WeaveDesignCardItem.Nbt(d);
                String name = WeaveDesignCard.nameFor(typed, data, list);
                listDone(p, binder, list, WeaveDesignCard.save(list, data, name), name);
            }
            case "lren" -> listDone(p, binder, list, WeaveDesignCard.rename(list, i, shown, typed), WeaveDesignCard.cleanName(typed));
            case "ldel" -> listDone(p, binder, list, WeaveDesignCard.delete(list, i, shown), shown);
            case "lpaste", "lcard" -> {
                if (!WeaveDesignCard.same(list, i, shown)) {
                    tile.tell(p, "list.gone", Feedback.Kind.FAIL);
                    return;
                }
                CompoundTag d = list.get(i).t().copy();
                if (a.equals("lpaste")) {
                    if (readable(p, d)) pasteDesign(p, d, Weave.keepColours(binder));
                    return;
                }
                ItemStack card = WeaveDesignCardItem.cardToWrite(p);
                if (card.isEmpty()) {
                    tile.tell(p, "card.none", Feedback.Kind.FAIL);
                    return;
                }
                WeaveDesignCardItem.write(p, card, d);
                tile.tell(p, "card.written", Feedback.Kind.DONE, shown, d.getIntOr("ns", 0), d.getIntOr("nt", 0));
            }
            case "lfrom" -> {
                ItemStack card = WeaveDesignCardItem.cardToRead(p);
                CompoundTag d = card.isEmpty() ? null : WeaveDesignCardItem.design(card);
                if (d == null) {
                    tile.tell(p, "card.none_written", Feedback.Kind.FAIL);
                    return;
                }
                var data = new WeaveDesignCardItem.Nbt(d);
                String name = WeaveDesignCard.nameFor(data.str(WeaveDesignCard.NAME, ""), data, list);
                listDone(p, binder, list, WeaveDesignCard.save(list, data, name), name);
            }
            default -> {}
        }
    }

    /** #318: stores the list when the change worked, and says what happened. */
    private void listDone(ServerPlayer p, ItemStack binder, List<WeaveDesignCardItem.Nbt> list, WeaveDesignCard.Result r, String name) {
        if (r.ok()) Weave.setDesignList(binder, list);
        tile.tell(p, "list." + r.key, r.ok() ? Feedback.Kind.DONE : Feedback.Kind.FAIL, name, list.size(), WeaveDesignCard.LIST_MAX);
    }
}
