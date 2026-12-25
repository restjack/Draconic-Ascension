package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import dev.restjack.draconicascension.weave.WeaveTile.WeaveThread;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A Weave crystal's save and load (#667: moved out of {@link WeaveTile}), with the old-save readers: the sides
 * before the new side model (#187) and the wireless cards that became threads (#189).
 */
final class WeaveSave {
    private final WeaveTile tile;

    WeaveSave(WeaveTile tile) {
        this.tile = tile;
    }

    private static CompoundTag saveState(Slot sl) {
        CompoundTag c = new CompoundTag();
        c.put("s", sl.s.save());
        c.putBoolean("on", sl.on);
        c.putBoolean("set", sl.set);
        RedstoneChannels.State st = sl.st;
        c.putIntArray("st", new int[]{st.output, st.target, st.lastLevel, st.toggled ? 1 : 0, st.pendingValue});
        c.putLongArray("tm", new long[]{st.pendingAt, st.pulseEnd});
        return c;
    }

    private static void loadState(Slot sl, CompoundTag c) {
        int[] st = c.getIntArray("st").orElse(new int[0]);
        if (st.length == 5) {
            sl.st.output = Math.clamp(st[0], 0, 15);
            sl.st.target = st[1];
            sl.st.lastLevel = st[2];
            sl.st.toggled = st[3] != 0;
            sl.st.pendingValue = st[4];
        }
        long[] tm = c.getLongArray("tm").orElse(new long[0]);
        if (tm.length == 2) {
            sl.st.pendingAt = tm[0];
            sl.st.pulseEnd = tm[1];
        }
    }

    /** The crystal's state into {@code tag} ({@link WeaveTile#writeExtraNBT}). */
    void write(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putLongArray("links", tile.links.stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("ch", tile.channels);
        t.putIntArray("side", tile.sideOut);
        t.putString("name", tile.name);
        ListTag names = new ListTag();
        for (String n : tile.chanNames) names.add(StringTag.valueOf(n));
        t.put("cn", names);
        if (tile.owner != null) t.putString("own", tile.owner.toString());
        t.putString("ownn", tile.ownerName);
        t.putBoolean("lock", tile.locked);
        t.putInt("cmp", tile.cmpColour);
        if (tile.redstone != 0) t.putInt("red", tile.redstone); // #487: the Control; none = Always on
        // #187: "io" holds the sides in the new model (an old save has "sides" instead, read by readOldSides)
        ListTag sl6 = new ListTag();
        for (int i = 0; i < 6; i++) {
            CompoundTag c = new CompoundTag();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = new CompoundTag();
                ty.putInt("face", tile.parts[type][i][WeaveSides.IN].face);
                ty.put("in", saveDir(tile.parts[type][i][WeaveSides.IN]));
                ty.put("out", saveDir(tile.parts[type][i][WeaveSides.OUT]));
                c.put(WeaveSides.TYPE_KEYS[type], ty);
            }
            sl6.add(c);
        }
        t.put("io", sl6);
        // #189: the threads (an old save has "wireless" cards instead; they load as threads)
        ListTag tl = new ListTag();
        for (WeaveThread th : tile.threads) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", th.at.asLong());
            c.putInt("face", th.face);
            c.putString("b", th.block);
            if (th.since >= 0) c.putLong("since", th.since);
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = new CompoundTag();
                ty.putInt("face", th.parts[type][WeaveSides.IN].face);
                ty.put("in", saveDir(th.parts[type][WeaveSides.IN]));
                ty.put("out", saveDir(th.parts[type][WeaveSides.OUT]));
                c.put(WeaveSides.TYPE_KEYS[type], ty);
            }
            tl.add(c);
        }
        t.put("threads", tl);
        // #669: the built-in blocks linked to a Relay, each with its ports in port order (none: no key, as before)
        if (!tile.builtIns.isEmpty()) {
            ListTag bl = new ListTag();
            for (WeaveTile.BuiltInLink b : tile.builtIns) {
                CompoundTag c = new CompoundTag();
                c.putLong("at", b.at.asLong());
                c.putString("k", b.kind.id());
                ListTag ports = new ListTag();
                for (Slot sl : b.ports) ports.add(saveDir(sl));
                c.put("p", ports);
                bl.add(c);
            }
            t.put("bi", bl);
        }
        tile.logic.write(t); // #670: the logic cards and their state
        if (!tile.loose.isEmpty()) { // old card items not dropped yet (saved before the first tick): kept until they drop
            ListTag ll = new ListTag();
            for (ItemStack it : tile.loose) ll.add(StringTag.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it.getItem()) + "*" + it.getCount()));
            t.put("loose", ll);
        }
        tag.put("weave", t);
    }

    /** The crystal's state from {@code tag} ({@link WeaveTile#readExtraNBT}). */
    void read(CompoundTag tag) {
        tag.getCompound("weave").ifPresent(t -> {
            tile.links.clear();
            t.getLongArray("links").ifPresent(a -> { for (long l : a) tile.addLink(BlockPos.of(l)); }); // #658: an old save's twice-listed link counts once
            t.getIntArray("ch").filter(a -> a.length == WeaveLogic.COLOURS).ifPresent(a -> tile.channels = a.clone());
            if (tile.getLevel() == null || !tile.getLevel().isClientSide()) tile.litSync.set(WeaveTile.lit(tile.channels)); // #462
            t.getIntArray("side").filter(a -> a.length == 6).ifPresent(a -> System.arraycopy(a, 0, tile.sideOut, 0, 6));
            tile.name = t.getStringOr("name", "");
            t.getList("cn").ifPresent(l -> { for (int i = 0; i < Math.min(l.size(), tile.chanNames.length); i++) tile.chanNames[i] = l.getStringOr(i, ""); });
            UUID o = parse(t.getStringOr("own", ""));
            if (o != null) tile.owner = o;
            tile.ownerName = t.getStringOr("ownn", tile.ownerName);
            tile.locked = t.getBooleanOr("lock", false);
            tile.cmpColour = Math.clamp(t.getIntOr("cmp", tile.cmpColour), 0, 15);
            tile.redstone = dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.load(t.getIntOr("red", 0)); // #487
            tile.resetParts();
            if (t.getList("io").isPresent()) readSides(t.getList("io").get());
            else t.getList("sides").ifPresent(this::readOldSides); // #187: a save from before the new side model
            tile.logic.read(t); // #670
            tile.threads.clear();
            tile.loose.clear();
            tile.builtIns.clear();
            t.getList("bi").ifPresent(l -> { // #669
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveBuiltIns.Kind kind = WeaveBuiltIns.kind(c.getStringOr("k", ""));
                    if (kind == null) continue; // a kind this version does not know: the link goes (the block forgets it on its next check)
                    WeaveTile.BuiltInLink b = new WeaveTile.BuiltInLink(BlockPos.of(c.getLongOr("at", 0)), kind);
                    ListTag ports = c.getList("p").orElse(new ListTag());
                    for (int k = 0; k < Math.min(ports.size(), b.ports.length); k++) {
                        loadDir(b.ports[k], ports.getCompoundOrEmpty(k), WeaveCard.Settings.WIRELESS);
                        b.ports[k].set = true;
                    }
                    if (tile.builtInAt(b.at) == null) tile.builtIns.add(b);
                }
            });
            t.getList("threads").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveThread th = new WeaveThread(BlockPos.of(c.getLongOr("at", 0)), Math.clamp(c.getIntOr("face", 1), 0, 5), c.getStringOr("b", ""));
                    th.since = c.getLongOr("since", -1L);
                    for (int type = 0; type < WeaveSides.TYPES; type++) {
                        CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                        for (int dir = 0; dir < 2; dir++) {
                            Slot sl = th.parts[type][dir];
                            loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), WeaveCard.Settings.WIRELESS);
                            sl.face = Math.clamp(ty.getIntOr("face", th.face), 0, 5);
                            sl.set = true;
                        }
                    }
                    tile.threads.add(th);
                }
            });
            t.getList("loose").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    String[] e = l.getStringOr(i, "").split("\\*");
                    var id = net.minecraft.resources.Identifier.tryParse(e[0]);
                    var item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
                    if (item != null && item != net.minecraft.world.item.Items.AIR)
                        tile.loose.add(new ItemStack(item, e.length > 1 ? Math.max(1, parseInt(e[1])) : 1));
                }
            });
            // #189: wireless, item and fluid cards (before threads) become threads; the card items drop on the first tick
            t.getList("wireless").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    ItemStack stack = cardStack(c);
                    String kind = stack.getItem() instanceof WeaveCard wc ? wc.type : WeaveCard.REDSTONE;
                    tile.threadOps.cardThread(BlockPos.of(c.getLongOr("at", 0)), kind, Math.clamp(c.getIntOr("face", 1), 0, 5), s.colour(), s.invert(),
                            WeaveCard.Flow.load(c.getCompoundOrEmpty("fl")));
                    tile.loose.add(stack);
                }
            });
            // before sides had settings (first Weave test builds): side cards become side settings and drop as items
            List<BlockPos> oldRem = new ArrayList<>();
            t.getLongArray("rem").ifPresent(a -> { for (long l : a) oldRem.add(BlockPos.of(l)); });
            t.getList("cards").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
                    ItemStack stack = cardStack(c);
                    if (s.target() < 6) {
                        int dir = WeaveSides.oldDirection(true, s.out(), 0);
                        Slot sl = tile.parts[WeaveSides.REDSTONE][s.target()][dir];
                        sl.s = s;
                        sl.on = sl.set = sl.cset = true;
                        tile.loose.add(stack);
                    } else if (s.target() - 6 < oldRem.size()) { // #189: a thread now
                        tile.threadOps.cardThread(oldRem.get(s.target() - 6), WeaveCard.REDSTONE, 1, s.colour(), s.invert(), WeaveCard.Flow.DEFAULT);
                        tile.loose.add(stack);
                    } else tile.loose.add(stack);
                }
            });
        });
        long wake = -1;
        for (Slot sl : tile.redOuts()) {
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        tile.nextWake = wake;
    }

    /** #187: one direction of a side's type: its settings, on, colour picked, state, flow and speed (items, fluids) or power (redstone). */
    static CompoundTag saveDir(Slot sl) {
        CompoundTag c = saveState(sl);
        c.putBoolean("cs", sl.cset);
        if (sl.moves()) {
            c.put("fl", sl.flow.save());
            c.putInt("sp", sl.speed);
        } else c.putInt("pw", sl.power);
        return c;
    }

    /** #187: the sides as saved by {@link WeaveTile#writeExtraNBT}. A direction's flow mode is kept In for In, Out or Stock for Out. */
    private void readSides(ListTag l) {
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            CompoundTag c = l.getCompoundOrEmpty(i);
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                CompoundTag ty = c.getCompoundOrEmpty(WeaveSides.TYPE_KEYS[type]);
                int face = Math.clamp(ty.getIntOr("face", tile.parts[type][i][0].face), 0, 5);
                for (int dir = 0; dir < 2; dir++) {
                    Slot sl = tile.parts[type][i][dir];
                    loadDir(sl, ty.getCompoundOrEmpty(dir == WeaveSides.IN ? "in" : "out"), i);
                    sl.face = face;
                }
            }
        }
    }

    /** One direction as {@link #saveDir} wrote it, for side {@code target} (or {@link WeaveCard.Settings#WIRELESS} for a thread). */
    static void loadDir(Slot sl, CompoundTag d, int target) {
        int dir = sl.dir;
        WeaveCard.Settings s = WeaveCard.Settings.load(d.getCompoundOrEmpty("s"));
        sl.s = s.with(target, dir == WeaveSides.OUT, s.colour());
        sl.on = d.getBooleanOr("on", false);
        sl.set = d.getBooleanOr("set", false);
        sl.cset = d.getBooleanOr("cs", false);
        loadState(sl, d);
        if (sl.moves()) {
            WeaveCard.Flow f = WeaveCard.Flow.load(d.getCompoundOrEmpty("fl"));
            sl.flow = dir == WeaveSides.IN ? f.withMode(WeaveLogic.IN) : f.mode() == WeaveLogic.IN ? f.withMode(WeaveLogic.OUT) : f;
            sl.speed = WeaveSides.speed(d.getIntOr("sp", sl.thread ? WeaveSides.HALF : WeaveSides.MAX));
        } else sl.power = WeaveSides.power(d.getIntOr("pw", WeaveSides.POWER_SAME));
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    /**
     * #187: sides saved before the new model (#185 and older): one redstone setting per side, and (#185) one item and one
     * fluid part. Each goes to the direction {@link WeaveSides#oldDirection} gives, with every value it had; the other
     * direction keeps the same colour and face, Off.
     */
    private void readOldSides(ListTag l) {
        for (int i = 0; i < Math.min(6, l.size()); i++) {
            CompoundTag c = l.getCompoundOrEmpty(i);
            WeaveCard.Settings s = WeaveCard.Settings.load(c.getCompoundOrEmpty("s"));
            boolean on = c.getBooleanOr("on", false), set = c.getBooleanOr("set", false);
            int dir = WeaveSides.oldDirection(true, s.out(), 0);
            Slot sl = tile.parts[WeaveSides.REDSTONE][i][dir], other = tile.parts[WeaveSides.REDSTONE][i][1 - dir];
            sl.s = s.with(i, dir == WeaveSides.OUT, s.colour());
            sl.on = on;
            sl.set = other.set = set;
            sl.cset = on || set;
            loadState(sl, c);
            other.s = other.s.with(i, dir != WeaveSides.OUT, s.colour());
            int side = i;
            c.getCompound("items").ifPresent(m -> readOldPart(WeaveSides.ITEMS, side, m));
            c.getCompound("fluids").ifPresent(m -> readOldPart(WeaveSides.FLUIDS, side, m));
        }
    }

    /** #185's item or fluid part (on, colour, face, flow) into its direction. */
    private void readOldPart(int type, int side, CompoundTag c) {
        WeaveCard.Flow f = WeaveCard.Flow.load(c.getCompoundOrEmpty("fl"));
        int dir = WeaveSides.oldDirection(false, false, f.mode());
        int colour = Math.clamp(c.getIntOr("c", WeaveCard.Settings.DEFAULT.colour()), 0, 15);
        int face = Math.clamp(c.getIntOr("face", tile.parts[type][side][0].face), 0, 5);
        for (int d = 0; d < 2; d++) {
            Slot sl = tile.parts[type][side][d];
            sl.set = true;
            sl.face = face;
            sl.s = sl.s.with(side, d == WeaveSides.OUT, colour);
        }
        Slot sl = tile.parts[type][side][dir];
        sl.on = c.getBooleanOr("on", false);
        sl.cset = true;
        sl.flow = f;
    }

    private static ItemStack cardStack(CompoundTag c) {
        var id = net.minecraft.resources.Identifier.tryParse(c.getStringOr("item", ""));
        var item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
        return item instanceof WeaveCard ? new ItemStack(item) : new ItemStack(Weave.REDSTONE_CARD.get());
    }

    @Nullable
    private static UUID parse(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
