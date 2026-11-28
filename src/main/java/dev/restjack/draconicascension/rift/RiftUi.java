package dev.restjack.draconicascension.rift;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server half of every Rift screen: the state sent down (JSON) and every action sent up, validated here (the client
 * is never trusted). A screen is either for a block (x, y, z) or remote for a channel ("rc", the Rift Binder, #39).
 */
public final class RiftUi {
    private RiftUi() {}

    private static final String CLIP = "draconicascension_rift_clipboard";

    static RiftEngine eng() {
        return RiftEngine.INSTANCE;
    }

    // ------------------------------------------------------------------ permissions

    /** Owner, owner's team, a channel manager, or an admin may change a block's settings. */
    public static boolean canEdit(RiftNode n, ServerPlayer p) {
        if (RiftEngine.admin(p)) return true;
        UUID o = n.riftOwner();
        if (o == null || o.equals(p.getUUID()) || RiftTeams.same(eng().server(), o, p.getUUID())) return true;
        RiftChannel ch = eng().channel(n.riftChannel());
        return ch != null && eng().roleFor(ch, p).manage;
    }

    public static UUID channelAt(String dim, long pos) {
        RiftData d = eng().data();
        if (d == null) return null;
        String k = RiftChannel.key(dim, pos);
        for (RiftChannel c : d.channels.values()) if (c.members.containsKey(k)) return c.id;
        return null;
    }

    // ------------------------------------------------------------------ state

    public static JsonObject state(ServerPlayer viewer, RiftNode n, RiftChannel remote, String page) {
        JsonObject o = new JsonObject();
        RiftChannel ch = n != null ? eng().channel(n.riftChannel()) : remote;
        if (n != null) {
            BlockEntity t = n.riftTile();
            o.addProperty("x", t.getBlockPos().getX());
            o.addProperty("y", t.getBlockPos().getY());
            o.addProperty("z", t.getBlockPos().getZ());
            o.addProperty("kind", n.riftKind());
            o.addProperty("tier", n.riftTier());
            o.addProperty("edit", canEdit(n, viewer));
            if (n instanceof RiftCrystalTile c) crystal(o, c);
            if (n instanceof RiftDeviceTile d) device(o, d);
        } else {
            o.addProperty("rc", remote.id.toString());
            o.addProperty("kind", -1);
            o.addProperty("edit", false);
        }
        o.add("tu", tuning());
        if (ch != null) channel(o, ch, viewer);
        else o.addProperty("ch", "");
        if (n != null) o.addProperty("chId", n.riftChannel() == null ? "" : n.riftChannel().toString());
        JsonArray list = new JsonArray();
        RiftData d = eng().data();
        for (RiftChannel c : d.channels.values()) {
            RiftLogic.Role r = eng().roleFor(c, viewer);
            if (!r.view) continue;
            JsonObject e = new JsonObject();
            e.addProperty("id", c.id.toString());
            e.addProperty("n", c.name);
            e.addProperty("c", c.colour);
            e.addProperty("i", c.icon);
            e.addProperty("o", c.team != null ? c.teamName : c.ownerName);
            e.addProperty("v", c.visibility);
            e.addProperty("r", r.ordinal());
            e.addProperty("m", c.members.size());
            list.add(e);
            if (list.size() >= 200) break;
        }
        o.add("list", list);
        o.addProperty("mutes", d.mutes.getOrDefault(viewer.getUUID(), 0));
        o.addProperty("keystones", count(viewer, RiftContent.KEYSTONE.get()));
        CompoundTag clip = clipboard(viewer);
        if (clip != null) {
            JsonObject c = new JsonObject();
            c.addProperty("t", clip.getIntOr("tier", 0));
            c.addProperty("m", clip.getIntOr("mode", 0));
            c.addProperty("k", clip.getIntOr("kind", 0));
            o.add("clip", c);
        }
        if (ch != null && ("net".equals(page) || remote != null)) network(o, ch, viewer);
        if (ch != null && "chan".equals(page)) channelDetail(o, ch, viewer);
        return o;
    }

    private static void crystal(JsonObject o, RiftCrystalTile c) {
        o.addProperty("st", c.status());
        o.addProperty("on", c.online());
        o.addProperty("e", c.storedOP());
        o.addProperty("m", c.capOP());
        o.addProperty("rate", c.rate());
        o.addProperty("lim", c.rateLimit());
        o.addProperty("prio", c.priorityValue());
        o.addProperty("over", c.overflowOn());
        o.addProperty("mode", c.mode());
        JsonArray f = new JsonArray();
        for (int i = 0; i < 6; i++) f.add(c.face(i));
        o.add("faces", f);
        o.addProperty("red", c.redstone());
        o.addProperty("sig", c.signal());
        o.addProperty("sigIn", c.signalIn());
        o.addProperty("cmp", c.cmpMode());
        o.addProperty("wr", c.wireless());
        o.addProperty("load", c.loadChunkOn());
        o.addProperty("lc", c.chunkLoaded());
        o.addProperty("up", c.upgrade());
        o.addProperty("beam", c.beam());
        o.addProperty("res", c.reservePct());
        o.addProperty("emg", c.emergencyPct());
        long[] core = c.nearCore();
        if (core != null) {
            JsonArray a = new JsonArray();
            a.add(core[0]);
            a.add(core[1]);
            o.add("core", a);
        }
        o.add("slots", c.slotState()); // #53 charge / discharge slots (rift/charging)
        o.addProperty("surge", c.surgeLeft());
        o.addProperty("cd", c.surgeCooldown());
        o.addProperty("sent", c.lastSent());
        o.addProperty("got", c.lastGot());
        o.addProperty("sfin", c.faceIn());
        o.addProperty("sfout", c.faceOut());
        o.addProperty("forb", c.forbidden());
        o.addProperty("links", c.getLinks().size());
        o.addProperty("maxLinks", c.maxLinks());
        o.addProperty("own", c.ownerName());
        o.addProperty("cmpOut", c.comparator());
        if (c.isVoid()) {
            o.addProperty("void", true);
            o.addProperty("vcap", c.voidCap());
            o.addProperty("vlast", c.voidLast());
            o.addProperty("vavg", c.voidAvg());
            o.addProperty("vpeak", c.voidPeak());
            o.addProperty("vtotal", c.voidTotal());
        }
    }

    private static void device(JsonObject o, RiftDeviceTile d) {
        o.addProperty("st", d.status());
        o.addProperty("on", d.online());
        o.addProperty("e", d.energy());
        o.addProperty("m", d.cellCap());
        o.addProperty("red", d.redstone());
        o.addProperty("cmp", d.cmpMode());
        o.addProperty("low", d.lowPct());
        o.addProperty("snd", d.sound());
        o.addProperty("rso", d.rsOut());
        o.addProperty("off", d.onOffline());
        o.addProperty("src", d.onSource());
        o.addProperty("al", d.alarming());
        o.addProperty("own", d.ownerName());
        o.addProperty("cmpOut", d.comparator());
    }

    private static void channel(JsonObject o, RiftChannel ch, ServerPlayer viewer) {
        o.addProperty("ch", ch.id.toString());
        o.addProperty("chn", ch.name);
        o.addProperty("chc", ch.colour);
        o.addProperty("chi", ch.icon);
        o.addProperty("cho", ch.ownerName);
        o.addProperty("team", ch.team == null ? "" : ch.teamName);
        o.addProperty("vis", ch.visibility);
        o.addProperty("bal", ch.balance);
        RiftLogic.Role r = eng().roleFor(ch, viewer);
        o.addProperty("role", r.ordinal());
        o.addProperty("isOwner", viewer.getUUID().equals(ch.owner) || RiftEngine.admin(viewer));
        o.addProperty("signal", ch.signal);
        o.addProperty("fin", ch.flowIn);
        o.addProperty("fout", ch.flowOut);
        o.addProperty("fees", ch.feesPaid);
        long[] st = eng().store(ch.id);
        o.addProperty("cs", st[0]);
        o.addProperty("cc", st[1]);
        o.addProperty("members", ch.members.size());
        o.addProperty("online", RiftDeviceTile.onlineCount(ch));
    }

    /** #19 every member: where, what, online / offline / unloaded, flow; #62 the last 60 s. */
    private static void network(JsonObject o, RiftChannel ch, ServerPlayer viewer) {
        JsonArray rows = new JsonArray();
        boolean seeAll = eng().roleFor(ch, viewer).view;
        for (RiftChannel.Member m : ch.members.values()) {
            JsonObject e = new JsonObject();
            e.addProperty("d", m.dim);
            BlockPos p = BlockPos.of(m.pos);
            e.addProperty("x", p.getX());
            e.addProperty("y", p.getY());
            e.addProperty("z", p.getZ());
            e.addProperty("k", m.kind);
            e.addProperty("t", m.tier);
            e.addProperty("m", m.mode);
            e.addProperty("o", m.ownerName);
            e.addProperty("en", m.enabled);
            RiftNode n = eng().node(ch.id, m.dim, m.pos);
            e.addProperty("ld", n != null);
            e.addProperty("on", n != null && n.riftOnline());
            if (n instanceof RiftCrystalTile c) {
                e.addProperty("in", c.lastSent());
                e.addProperty("out", c.lastGot());
                e.addProperty("st", c.status());
            } else if (n instanceof RiftDeviceTile dv) {
                e.addProperty("in", 0);
                e.addProperty("out", 0);
                e.addProperty("st", dv.status());
                if (dv.riftKind() == RiftLogic.KIND_CELL) e.addProperty("e", dv.energy());
            }
            e.addProperty("mine", viewer.getUUID().equals(m.ownerId));
            if (seeAll) rows.add(e);
            if (rows.size() >= 128) break;
        }
        o.add("net", rows);
        o.add("hin", longs(ch.histIn));
        o.add("hout", longs(ch.histOut));
    }

    private static void channelDetail(JsonObject o, RiftChannel ch, ServerPlayer viewer) {
        JsonArray roles = new JsonArray();
        if (ch.owner != null) {
            JsonObject e = new JsonObject();
            e.addProperty("u", ch.owner.toString());
            e.addProperty("n", ch.team != null ? ch.ownerName + " (" + ch.teamName + ")" : ch.ownerName);
            e.addProperty("r", RiftLogic.Role.OWNER.ordinal());
            e.addProperty("key", false);
            roles.add(e);
        }
        ch.roles.forEach((u, r) -> {
            JsonObject e = new JsonObject();
            e.addProperty("u", u.toString());
            e.addProperty("n", ch.names.getOrDefault(u, u.toString().substring(0, 8)));
            e.addProperty("r", r.ordinal());
            e.addProperty("key", false);
            roles.add(e);
        });
        for (UUID u : ch.keyJoined) {
            if (ch.roles.containsKey(u)) continue;
            JsonObject e = new JsonObject();
            e.addProperty("u", u.toString());
            e.addProperty("n", ch.names.getOrDefault(u, u.toString().substring(0, 8)));
            e.addProperty("r", RiftLogic.Role.MEMBER.ordinal());
            e.addProperty("key", true);
            roles.add(e);
        }
        o.add("roles", roles);
        JsonArray log = new JsonArray();
        List<String> l = new ArrayList<>(ch.log);
        for (int i = Math.max(0, l.size() - 40); i < l.size(); i++) log.add(l.get(i));
        o.add("log", log);
    }

    private static JsonObject tuning() {
        RiftLogic.Tuning t = RiftConfig.get();
        JsonObject o = new JsonObject();
        o.add("rate", longs(t.rate()));
        JsonArray r = new JsonArray();
        for (int v : t.range()) r.add(v);
        o.add("range", r);
        JsonArray c = new JsonArray();
        for (boolean v : t.crossDim()) c.add(v);
        o.add("cross", c);
        o.addProperty("model", t.feeModel());
        o.addProperty("base", t.feeBasePct());
        o.addProperty("perK", t.feePerKPct());
        o.addProperty("max", t.feeMaxSamePct());
        o.addProperty("xdim", t.feeCrossPct());
        o.addProperty("upm", t.upgradeFeeMult());
        o.addProperty("flatS", t.flatSame());
        o.addProperty("flatX", t.flatCross());
        o.addProperty("relay", t.relayCutPct());
        o.addProperty("relays", t.maxRelays());
        o.addProperty("sMult", t.surgeMult());
        o.addProperty("sSec", t.surgeSeconds());
        o.addProperty("sCd", t.surgeCooldown());
        o.addProperty("sFee", t.surgeFeePct());
        o.addProperty("loadOk", t.chunkLoading());
        o.addProperty("loadCost", t.chunkLoadCost());
        o.addProperty("perP", t.perPlayer());
        o.addProperty("perT", t.perTeam());
        o.addProperty("cell", t.cellCapacity());
        return o;
    }

    private static JsonArray longs(long[] v) {
        JsonArray a = new JsonArray();
        for (long l : v) a.add(l);
        return a;
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory()) if (s.is(item)) n += s.getCount();
        return n;
    }

    // ------------------------------------------------------------------ clipboard (kept on the player, survives death)

    static CompoundTag clipboard(ServerPlayer p) {
        return p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG).getCompound(CLIP).orElse(null);
    }

    static void setClipboard(ServerPlayer p, CompoundTag c) {
        CompoundTag data = p.getPersistentData(), keep = data.getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        keep.put(CLIP, c);
        data.put(Player.PERSISTED_NBT_TAG, keep);
    }

    // ------------------------------------------------------------------ actions

    /** The reply line for the status box: a lang key under msg. plus arguments (strings). */
    public record Reply(String key, String... args) {}

    /**
     * One action. {@code n} is the block (null for a remote page), {@code remote} the channel of a remote page.
     * Returns a reply (status box), or null when the action needs none.
     */
    public static Reply action(ServerPlayer p, RiftNode n, RiftChannel remote, JsonObject msg) {
        String a = msg.get("a").getAsString();
        RiftChannel ch = n != null ? eng().channel(n.riftChannel()) : remote;
        switch (a) {
            case "get", "net", "chan" -> {
                return null;
            }
            case "help" -> {
                return RiftHelp.open(p, msg.has("page") ? msg.get("page").getAsString() : "rift") ? null : new Reply("help_none");
            }
            case "mute" -> {
                int bit = msg.get("v").getAsInt();
                if (Integer.bitCount(bit) != 1 || bit > RiftLogic.AL_JOIN) return null;
                RiftData d = eng().data();
                int m = d.mutes.getOrDefault(p.getUUID(), 0) ^ bit;
                d.mutes.put(p.getUUID(), m);
                d.changed();
                return new Reply((m & bit) != 0 ? "muted" : "unmuted", "alert." + RiftLogic.AL_NAMES[Integer.numberOfTrailingZeros(bit)]);
            }
            case "create" -> {
                if (n == null) return null;
                if (!canEdit(n, p)) return new Reply("no_edit");
                String[] why = new String[1];
                RiftChannel c = eng().create(p, str(msg, "name"), msg.has("team") && msg.get("team").getAsBoolean(), why);
                if (c == null) return new Reply(why[0], String.valueOf(why[0].endsWith("team") ? RiftConfig.get().perTeam() : RiftConfig.get().perPlayer()));
                join(n, c.id, p);
                return new Reply("created", c.name);
            }
            case "join" -> {
                if (n == null) return null;
                if (!canEdit(n, p)) return new Reply("no_edit");
                RiftChannel c = eng().channel(RiftChannel.uuid(str(msg, "id")));
                if (c == null) return new Reply("channel_gone");
                if (!RiftMembers.mayJoin(p, c, n.riftMode())) return new Reply(c.visibility == RiftLogic.VIS_PUBLIC ? "join_public" : "join_denied", c.name);
                join(n, c.id, p);
                return new Reply("joined", c.name);
            }
            case "leave" -> {
                if (n == null) return null;
                if (!canEdit(n, p)) return new Reply("no_edit");
                join(n, null, p);
                return new Reply("left");
            }
            case "toggle", "rcopy", "rpaste" -> {
                return member(p, ch, msg, a);
            }
            default -> {}
        }
        if (n instanceof RiftCrystalTile c && crystalAction(p, c, a, msg)) return crystalReply(p, c, a, msg);
        if (n instanceof RiftDeviceTile d && deviceAction(p, d, a, msg)) return null;
        return channelAction(p, ch, a, msg);
    }

    private static void join(RiftNode n, UUID id, ServerPlayer p) {
        if (n instanceof RiftCrystalTile c) c.setChannel(id, p);
        else if (n instanceof RiftDeviceTile d) d.setChannel(id, p);
    }

    private static String str(JsonObject m, String k) {
        return m.has(k) ? m.get(k).getAsString() : "";
    }

    private static int num(JsonObject m, String k) {
        return m.has(k) ? m.get(k).getAsInt() : 0;
    }

    /** Settings of a crystal. Returns true when the action was one of these (and allowed). */
    private static boolean crystalAction(ServerPlayer p, RiftCrystalTile c, String a, JsonObject m) {
        if (!List.of("mode", "face", "rate", "prio", "over", "red", "cmp", "wr", "load", "beam", "res", "emg", "surge", "copy", "paste", "reset", "vcap", "vpeak", "vtotal").contains(a)) return false;
        if (!a.equals("copy") && !canEdit(c, p)) return true;
        switch (a) {
            case "mode" -> {
                int v = RiftLogic.clamp(num(m, "v"), 0, 2);
                RiftChannel ch = eng().channel(c.channel());
                if (ch == null || RiftMembers.mayJoin(p, ch, v)) c.setMode(v);
            }
            case "face" -> c.setFace(num(m, "i"), num(m, "v"));
            case "rate" -> c.setRateLimit(Math.max(0, m.get("v").getAsLong()));
            case "prio" -> c.setPriority(num(m, "v"));
            case "over" -> c.setOverflow(!c.overflowOn());
            case "red" -> c.setRedstone(c.redstone() + num(m, "d"));
            case "cmp" -> c.setCmpMode(c.cmpMode() + 1);
            case "wr" -> c.setWireless(c.wireless() + num(m, "d"));
            case "load" -> {
                if (RiftConfig.get().chunkLoading()) c.setLoadChunk(!c.loadChunkOn());
            }
            case "beam" -> c.setBeam(!c.beam());
            case "res" -> c.setReserve(num(m, "v"));
            case "emg" -> c.setEmergency(num(m, "v"));
            case "surge" -> {
                if (c.canSurge() && c.channel() != null) c.surge(p);
            }
            case "copy" -> {
                CompoundTag t = c.settingsTag();
                t.remove("ch");
                t.remove("up");
                t.putInt("kind", RiftLogic.KIND_CRYSTAL);
                setClipboard(p, t);
            }
            case "paste" -> {
                CompoundTag clip = clipboard(p);
                if (clip != null && clip.getIntOr("kind", 0) == RiftLogic.KIND_CRYSTAL) c.applySettings(clip, false);
            }
            case "reset" -> c.resetSettings();
            case "vcap" -> {
                long v = m.has("v") ? m.get("v").getAsLong() : -1;
                if (c.isVoid() && v >= 0) c.setVoidCap(v);
            }
            case "vpeak" -> c.resetVoidPeak();
            case "vtotal" -> c.resetVoidTotal();
            default -> {}
        }
        return true;
    }

    private static Reply crystalReply(ServerPlayer p, RiftCrystalTile c, String a, JsonObject m) {
        if (!a.equals("copy") && !canEdit(c, p)) return new Reply("no_edit");
        return switch (a) {
            case "mode" -> {
                if (c.isVoid()) yield new Reply("void_mode");
                RiftChannel ch = eng().channel(c.channel());
                int v = RiftLogic.clamp(num(m, "v"), 0, 2);
                yield ch != null && !RiftMembers.mayJoin(p, ch, v) ? new Reply("mode_denied") : null;
            }
            case "load" -> RiftConfig.get().chunkLoading() ? null : new Reply("load_off_cfg");
            case "surge" -> c.surgeLeft() > 0 && c.channel() != null ? new Reply("surging", String.valueOf(c.surgeLeft()))
                    : c.channel() == null ? new Reply("no_channel") : new Reply("surge_wait", String.valueOf(c.surgeCooldown()));
            case "copy" -> new Reply("copied");
            case "paste" -> {
                CompoundTag clip = clipboard(p);
                yield clip == null ? new Reply("clip_empty") : clip.getIntOr("kind", 0) != RiftLogic.KIND_CRYSTAL ? new Reply("clip_kind") : new Reply("pasted");
            }
            case "reset" -> new Reply("reset");
            default -> null;
        };
    }

    private static boolean deviceAction(ServerPlayer p, RiftDeviceTile d, String a, JsonObject m) {
        if (!List.of("red", "cmp", "low", "snd", "rso", "off", "src", "reset").contains(a)) return false;
        if (!canEdit(d, p)) return true;
        switch (a) {
            case "red" -> d.setRedstone(d.redstone() + num(m, "d"));
            case "cmp" -> d.setCmpMode(d.cmpMode() + 1);
            case "low" -> d.setLowPct(num(m, "v"));
            case "snd" -> d.setSound(!d.sound());
            case "rso" -> d.setRsOut(!d.rsOut());
            case "off" -> d.setOnOffline(!d.onOffline());
            case "src" -> d.setOnSource(!d.onSource());
            case "reset" -> d.resetSettings();
            default -> {}
        }
        return true;
    }

    /** Remote on / off and copy / paste for one member (network page, Rift Binder #39). */
    private static Reply member(ServerPlayer p, RiftChannel ch, JsonObject m, String a) {
        if (ch == null) return new Reply("no_channel");
        String dim = str(m, "d");
        long pos = BlockPos.asLong(num(m, "x"), num(m, "y"), num(m, "z"));
        RiftChannel.Member mem = ch.members.get(RiftChannel.key(dim, pos));
        if (mem == null) return new Reply("member_gone");
        boolean mine = p.getUUID().equals(mem.ownerId) || RiftTeams.same(eng().server(), mem.ownerId, p.getUUID());
        if (!mine && !eng().roleFor(ch, p).manage) return new Reply("not_yours");
        RiftNode node = eng().node(ch.id, dim, pos);
        switch (a) {
            case "toggle" -> {
                mem.enabled = !mem.enabled;
                eng().log(ch, p.getGameProfile().name(), (mem.enabled ? "enabled|" : "disabled|") + BlockPos.of(pos).toShortString());
                return new Reply(mem.enabled ? "member_on" : "member_off", BlockPos.of(pos).toShortString());
            }
            case "rcopy" -> {
                if (!(node instanceof RiftCrystalTile c)) return new Reply("member_unloaded");
                CompoundTag t = c.settingsTag();
                t.remove("ch");
                t.remove("up");
                t.putInt("kind", RiftLogic.KIND_CRYSTAL);
                setClipboard(p, t);
                return new Reply("copied");
            }
            default -> {
                if (!(node instanceof RiftCrystalTile c)) return new Reply("member_unloaded");
                CompoundTag clip = clipboard(p);
                if (clip == null || clip.getIntOr("kind", 0) != RiftLogic.KIND_CRYSTAL) return new Reply("clip_empty");
                c.applySettings(clip, false);
                return new Reply("pasted");
            }
        }
    }

    /** Channel settings (#9, #15, #28, #29, #30, #31): managers; ownership and delete: the owner (or an admin). */
    private static Reply channelAction(ServerPlayer p, RiftChannel ch, String a, JsonObject m) {
        if (ch == null) return new Reply("no_channel");
        RiftLogic.Role r = eng().roleFor(ch, p);
        boolean owner = p.getUUID().equals(ch.owner) || RiftEngine.admin(p);
        if (!r.manage) return new Reply("not_manager");
        String who = p.getGameProfile().name();
        RiftData d = eng().data();
        switch (a) {
            case "rename" -> {
                ch.rename(str(m, "name"));
                eng().log(ch, who, "renamed|" + ch.name);
                d.changed();
                return new Reply("renamed", ch.name);
            }
            case "colour" -> {
                ch.colour = RiftLogic.COLOURS[Math.floorMod(num(m, "v"), RiftLogic.COLOURS.length)];
                d.changed();
                return null;
            }
            case "icon" -> {
                ch.icon = Math.floorMod(num(m, "v"), RiftLogic.ICONS);
                d.changed();
                return null;
            }
            case "vis" -> {
                int v = Math.floorMod(num(m, "v"), 3);
                ch.visibility = v;
                eng().log(ch, who, "vis|" + v);
                d.changed();
                return null;
            }
            case "bal" -> {
                ch.balance = Math.floorMod(num(m, "v"), 4);
                eng().log(ch, who, "bal|" + ch.balance);
                d.changed();
                return null;
            }
            case "role" -> {
                ServerPlayer target = p.level().getServer().getPlayerList().getPlayerByName(str(m, "name"));
                UUID u = target != null ? target.getUUID() : RiftChannel.uuid(str(m, "u"));
                if (u == null) return new Reply("player_unknown", str(m, "name"));
                if (u.equals(ch.owner)) return new Reply("role_owner");
                int rv = num(m, "r");
                if (rv <= 0 || rv >= RiftLogic.Role.NONE.ordinal()) {
                    ch.roles.remove(u);
                    ch.keyJoined.remove(u);
                    eng().log(ch, who, "removed|" + ch.names.getOrDefault(u, "?"));
                } else {
                    RiftLogic.Role nr = RiftLogic.Role.of(rv);
                    if (nr == RiftLogic.Role.MANAGER && !owner) return new Reply("owner_only");
                    ch.roles.put(u, nr);
                    if (target != null) ch.names.put(u, target.getGameProfile().name());
                    eng().log(ch, who, "role|" + ch.names.getOrDefault(u, "?") + "|" + nr.key());
                }
                d.changed();
                return new Reply("role_set", ch.names.getOrDefault(u, "?"));
            }
            case "key" -> {
                if (ch.visibility != RiftLogic.VIS_PUBLIC) return new Reply("key_needs_public");
                ItemStack blank = null;
                for (ItemStack s : p.getInventory()) if (s.is(RiftContent.KEYSTONE.get())) { blank = s; break; }
                if (blank == null) return new Reply("key_no_blank");
                blank.shrink(1);
                if (!p.getInventory().add(RiftItems.Key.make(ch))) p.drop(RiftItems.Key.make(ch), false);
                eng().log(ch, who, "key_issued");
                return new Reply("key_issued", ch.name);
            }
            case "revoke" -> {
                ch.keyCode = new java.util.Random().nextLong();
                int n = ch.keyJoined.size();
                ch.keyJoined.clear();
                eng().log(ch, who, "keys_revoked|" + n);
                d.changed();
                return new Reply("keys_revoked", String.valueOf(n));
            }
            case "owner" -> {
                if (!owner) return new Reply("owner_only");
                ServerPlayer target = p.level().getServer().getPlayerList().getPlayerByName(str(m, "name"));
                if (target == null) return new Reply("player_offline", str(m, "name"));
                UUID old = ch.owner;
                ch.owner = target.getUUID();
                ch.ownerName = target.getGameProfile().name();
                ch.roles.remove(target.getUUID());
                if (old != null && ch.team == null) {
                    ch.roles.put(old, RiftLogic.Role.MANAGER);
                    ch.names.put(old, who);
                }
                eng().log(ch, who, "owner|" + ch.ownerName);
                d.changed();
                return new Reply("owner_set", ch.ownerName);
            }
            case "delete" -> {
                if (!owner) return new Reply("owner_only");
                eng().delete(ch, who);
                return new Reply("deleted", ch.name);
            }
            default -> {
                return null;
            }
        }
    }

    /** The node a block screen is for, if the player may look at it (loaded, close enough). */
    public static RiftNode nodeAt(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        if (!level.isLoaded(pos) || p.distanceToSqr(pos.getCenter()) > 16 * 16) return null;
        return level.getBlockEntity(pos) instanceof RiftNode n ? n : null;
    }
}
