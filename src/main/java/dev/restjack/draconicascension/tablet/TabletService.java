package dev.restjack.draconicascension.tablet;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.pedestal.PedestalData;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalPoint;
import dev.restjack.draconicascension.riftcharge.ChargeService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The server side of the tablet's screen, quick wheel and hotkeys (job 07), and its sync with a pedestal. Every action
 * finds the tablet on the sender by its UUID (hands, then the charm slot), or "worn" for the hotkeys (the first tablet
 * held or worn). Nothing from the client is trusted: ids are looked up, names are cut to 32, icons are read from the
 * player's other hand.
 */
public final class TabletService {
    private TabletService() {}

    /** Screen tabs (the client sends its tab in {@code v.tab}): only the Points tab gets the library, only the wheel the wheel list. */
    public static final int TAB_POINTS = 0, TAB_CAPTURE = 1, TAB_PORTAL = 2, TAB_SETTINGS = 3, TAB_WHEEL = 4;
    private static final String K = "msg.draconicascension.dislocator_tablet.";

    /** Tablet -> game time of its last automatic sync. */
    private static final Map<UUID, Long> LAST_AUTO = new HashMap<>();

    static void clear() {
        LAST_AUTO.clear();
    }

    static PedestalLogic.Tuning pt() {
        return PedestalConfig.tuning();
    }

    static TabletLogic.Tuning tt() {
        return PedestalConfig.tablet();
    }

    // ------------------------------------------------------------------ finding the tablet

    /** A tablet stack the player has, and how to write it back after changing it (a charm slot needs that). */
    public record Held(ItemStack stack, String where, Runnable saver) {
        public void save() {
            saver.run();
        }
    }

    private static Held inHand(ServerPlayer p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        return s.getItem() instanceof TabletItem ? new Held(s, "held", () -> {}) : null;
    }

    private static List<Held> worn(ServerPlayer p) {
        List<Held> out = new ArrayList<>();
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h == null) return out;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            int slot = i;
            if (s.getItem() instanceof TabletItem) out.add(new Held(s, "worn", () -> h.setStackInSlot(slot, s)));
        }
        return out;
    }

    /** The tablet with this UUID in a hand or the charm slot, or null. */
    @Nullable
    public static Held find(ServerPlayer p, UUID id) {
        if (id == null) return null;
        for (InteractionHand hand : InteractionHand.values()) {
            Held h = inHand(p, hand);
            if (h != null && id.equals(TabletItem.id(h.stack()))) return h;
        }
        for (Held h : worn(p)) if (id.equals(TabletItem.id(h.stack()))) return h;
        return null;
    }

    /** As {@link #find}, then the main inventory too (paying for a portal that is loading while the tablet was put away). */
    @Nullable
    public static Held findAnywhere(ServerPlayer p, UUID id) {
        Held h = find(p, id);
        if (h != null || id == null) return h;
        Inventory inv = p.getInventory();
        for (int k = 0; k < inv.getContainerSize(); k++) {
            ItemStack s = inv.getItem(k);
            if (s.getItem() instanceof TabletItem && id.equals(TabletItem.id(s))) return new Held(s, "inventory", inv::setChanged);
        }
        return null;
    }

    /** The hotkeys' tablet: the first one held (main hand, off hand) or worn. */
    @Nullable
    public static Held findWorn(ServerPlayer p) {
        for (InteractionHand hand : InteractionHand.values()) {
            Held h = inHand(p, hand);
            if (h != null) return h;
        }
        List<Held> w = worn(p);
        return w.isEmpty() ? null : w.get(0);
    }

    /** The first tablet the player carries anywhere: hands, charm slot, inventory (the pedestal's Sync button). */
    public static ItemStack firstCarried(ServerPlayer p) {
        Held h = findWorn(p);
        if (h != null) return h.stack();
        Inventory inv = p.getInventory();
        for (int k = 0; k < inv.getContainerSize(); k++) if (inv.getItem(k).getItem() instanceof TabletItem) return inv.getItem(k);
        return ItemStack.EMPTY;
    }

    static TabletData.Entry entry(ServerPlayer p, ItemStack stack) {
        TabletData.Entry e = TabletData.get(p.level().getServer()).getOrCreate(TabletItem.ensureId(stack));
        if (stack.getItem() instanceof TabletItem t) e.tier = t.tier;
        return e;
    }

    static int tier(ItemStack stack) {
        return stack.getItem() instanceof TabletItem t ? t.tier : 0;
    }

    /** Is this tablet linked to that pedestal? */
    public static boolean linkedTo(ServerPlayer p, ItemStack stack, UUID pedestal) {
        UUID id = TabletItem.id(stack);
        TabletData.Entry e = id == null ? null : TabletData.get(p.level().getServer()).get(id);
        return e != null && pedestal.equals(e.link);
    }

    /** A point on the tablet was used: its "last used" for sorting. */
    static void used(MinecraftServer server, UUID tablet, UUID point) {
        TabletData data = TabletData.get(server);
        TabletData.Entry e = data.get(tablet);
        PedestalPoint p = e == null ? null : e.point(point);
        if (p == null) return;
        p.lastUsed = System.currentTimeMillis();
        data.changed();
    }

    // ------------------------------------------------------------------ sync

    /** What a sync did. {@code error} is a screen error key when it could not run. */
    public record SyncResult(boolean ok, String error, int toPedestal, int toTablet, int removed, int skipped, MutableComponent message) {
        static SyncResult refused(String key, Object... args) {
            return new SyncResult(false, key, 0, 0, 0, 0, Component.translatable(K + key, args));
        }
    }

    /**
     * Shift + right-click on a pedestal, or its Add page's Sync button: makes that pedestal the tablet's home pedestal
     * and syncs both ways. The caller has checked that the player may edit the pedestal.
     */
    public static SyncResult linkAndSync(ServerPlayer sp, ItemStack stack, PedestalData.Entry ped) {
        TabletData.Entry e = entry(sp, stack);
        boolean relinked = !ped.id.equals(e.link);
        if (relinked) {
            e.link = ped.id;
            e.synced.clear(); // a new pedestal: the first sync is a union, nothing is deleted
        }
        SyncResult r = sync(sp, e, ped);
        holder(e, sp);
        return new SyncResult(true, "", r.toPedestal(), r.toTablet(), r.removed(), r.skipped(),
                Component.translatable(K + (relinked ? "linked_synced" : "synced"), r.toPedestal(), r.toTablet(), r.removed()));
    }

    /** Merges the tablet's and the pedestal's points (see {@link TabletSync}) and applies the result to both. */
    static SyncResult sync(ServerPlayer sp, TabletData.Entry e, PedestalData.Entry ped) {
        MinecraftServer server = sp.level().getServer();
        PedestalLogic.Tuning t = pt();
        TabletSync.Result r = TabletSync.merge(e.points, ped.points, e.synced, t.maxPoints());
        // the pedestal: deletions, edits, additions (names unique there; new points fill empty spots like any added point)
        for (UUID id : r.deleteFromPedestal()) ped.removePoint(id);
        for (Map.Entry<UUID, PedestalPoint> ed : r.editPedestal().entrySet()) {
            PedestalPoint q = ped.point(ed.getKey());
            if (q != null) q.copyFields(ed.getValue());
        }
        Map<UUID, String> renamed = new HashMap<>();
        int spots = PedestalLogic.spots(t, ped.tier, false).size();
        for (PedestalPoint add : r.toPedestal()) {
            String name = PedestalPoint.uniqueName(ped.points, add.name);
            if (!name.equals(add.name)) renamed.put(add.id, name);
            add.name = name;
            ped.points.add(add);
            for (int i = 0; i < spots; i++)
                if (ped.onSpot(i) == null) {
                    ped.spots[i] = add.id;
                    break;
                }
            if (ped.onePoint == null) ped.onePoint = add.id;
        }
        // the tablet
        for (Map.Entry<UUID, UUID> rt : r.retag().entrySet()) e.retag(rt.getKey(), rt.getValue());
        TabletSync.applyToTablet(e.points, r);
        for (Map.Entry<UUID, String> rn : renamed.entrySet()) {
            PedestalPoint q = e.point(rn.getKey());
            if (q != null) q.name = rn.getValue();
        }
        e.tidy();
        e.synced.clear();
        e.synced.addAll(r.synced());
        e.syncedAt = System.currentTimeMillis();
        PedestalData.get(server).changed();
        TabletData.get(server).changed();
        LAST_AUTO.put(e.id, server.overworld().getGameTime());
        return new SyncResult(true, "", r.toPedestal().size(), r.toTablet().size(), r.removed(), r.skipped(), Component.empty());
    }

    /** Auto-sync (screen or wheel opened, a point changed): when it is on, a pedestal is linked, allowed, and not too soon. */
    static void autoSync(ServerPlayer sp, TabletData.Entry e, boolean force) {
        if (!e.autoSync || e.link == null) return;
        MinecraftServer server = sp.level().getServer();
        long now = server.overworld().getGameTime();
        Long last = LAST_AUTO.get(e.id);
        if (!force && last != null && now - last < tt().autoSyncMinTicks()) return;
        PedestalData.Entry ped = PedestalData.get(server).get(e.link);
        if (ped == null || !dev.restjack.draconicascension.team.TeamAccess.mayEdit(ped.owner, sp)) {
            LAST_AUTO.put(e.id, now);
            return;
        }
        sync(sp, e, ped);
    }

    private static void holder(TabletData.Entry e, ServerPlayer sp) {
        if (sp.getUUID().equals(e.lastHolder) && e.lastHolderName.equals(sp.getGameProfile().name())) return;
        e.lastHolder = sp.getUUID();
        e.lastHolderName = sp.getGameProfile().name();
        TabletData.get(sp.level().getServer()).changed();
    }

    // ------------------------------------------------------------------ the packet

    /** Job 08: "Retake picture" works within this many blocks of one of the tablet's points. */
    public static final double RETAKE_RADIUS = 4;

    /** One message from the client: does the action, returns the state to send back. */
    @Nullable
    static JsonObject handle(ServerPlayer sp, JsonObject msg) {
        String tid = msg.has("tid") ? msg.get("tid").getAsString() : "worn";
        Held h = tid.equals("worn") || tid.isEmpty() ? findWorn(sp) : find(sp, PedestalData.uuid(tid));
        String a = msg.has("a") ? msg.get("a").getAsString() : "get";
        boolean hotkey = msg.has("hk") && msg.get("hk").getAsBoolean();
        JsonObject v = msg.has("v") && msg.get("v").isJsonObject() ? msg.getAsJsonObject("v") : new JsonObject();
        if (h == null) {
            if (hotkey) sp.sendOverlayMessage(Component.translatable(K + "no_tablet").withStyle(ChatFormatting.RED));
            JsonObject o = new JsonObject();
            o.addProperty("tid", tid);
            o.addProperty("gone", true);
            o.addProperty("ack", vi(v, "n", 0));
            o.addProperty("err", "no_tablet");
            return o;
        }
        TabletData.Entry e = entry(sp, h.stack());
        holder(e, sp);
        if (vb(v, "first")) autoSync(sp, e, false);
        String err = a.equals("get") ? null : act(sp, h, e, a, msg);
        if (hotkey && err != null) {
            sp.sendOverlayMessage(text(err).withStyle(err.startsWith("info:") ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
        } else if (hotkey && (a.equals("open") || a.equals("back") || a.equals("home") || a.equals("party"))) {
            sp.sendOverlayMessage(Component.translatable(K + "opening").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        JsonObject o = state(sp, h, e, v);
        if (err != null) o.addProperty("err", err);
        return o;
    }

    /** An error or "info:" key as chat text (hotkeys have no screen to show it). */
    private static MutableComponent text(String err) {
        if (err.startsWith("info:")) {
            String[] parts = err.substring(5).split(":", -1);
            return Component.translatable(K + "info." + parts[0]);
        }
        return Component.translatable("screen.draconicascension.dislocator_tablet.err." + err);
    }

    private static int vi(JsonObject v, String k, int def) {
        try {
            return v.has(k) ? v.get(k).getAsInt() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }

    private static boolean vb(JsonObject v, String k) {
        try {
            return v.has(k) && v.get(k).getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String vs(JsonObject v, String k) {
        try {
            return v.has(k) ? v.get(k).getAsString() : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static TabletPortals.TabletInfo info(Held h, TabletData.Entry e) {
        return new TabletPortals.TabletInfo(e.id, tier(h.stack()), TabletEnergy.stored(h.stack()), e.pets);
    }

    /** The item in the hand that is not holding the tablet (main hand first). */
    private static ItemStack otherHand(ServerPlayer sp, Held h) {
        ItemStack main = sp.getMainHandItem(), off = sp.getOffhandItem();
        if (main == h.stack()) return off;
        return main.isEmpty() ? (off == h.stack() ? ItemStack.EMPTY : off) : main;
    }

    /** One action, checked here. Returns an error or "info:" key, or null. */
    static String act(ServerPlayer sp, Held h, TabletData.Entry e, String a, JsonObject msg) {
        MinecraftServer server = sp.level().getServer();
        TabletData data = TabletData.get(server);
        int tier = tier(h.stack());
        switch (a) {
            case "open", "party" -> {
                PedestalPoint p = e.point(PedestalData.uuid(str(msg, "p")));
                if (p == null) return "no_point";
                int kind = a.equals("party") ? TabletLogic.PARTY : TabletLogic.NORMAL;
                return TabletPortals.open(sp, info(h, e), kind, p, e.isActive(p.id), p.name);
            }
            case "back" -> {
                PedestalPoint b = PedestalData.get(server).back(sp.getUUID());
                if (b == null) return "no_back";
                if (!PedestalLogic.backUseful(true, b.dim, b.bx(), b.by(), b.bz(), sp.level().dimension().identifier().toString(),
                        sp.getBlockX(), sp.getBlockY(), sp.getBlockZ())) return "back_here";
                return TabletPortals.open(sp, info(h, e), TabletLogic.BACK, b, true, "Back");
            }
            case "home" -> {
                PedestalPoint home = homePoint(server, e);
                if (home == null) return TabletLogic.recall(tt(), tier) ? "no_home" : "no_recall";
                return TabletPortals.open(sp, info(h, e), TabletLogic.RECALL, home, true, home.name);
            }
            case "close" -> {
                return TabletPortals.close(sp.getUUID(), msg.get("id").getAsInt()) ? null : "not_open";
            }
            case "closeall" -> {
                return TabletPortals.closeAllOf(sp.getUUID()) > 0 ? null : "none_open";
            }
            case "capture" -> {
                if (!PedestalLogic.roomForPoint(e.points.size(), tt().maxPoints())) return "full";
                String biome = sp.level().getBiome(sp.blockPosition()).unwrapKey().map(k -> pretty(k.identifier().getPath())).orElse("Point");
                String wanted = str(msg, "n").strip();
                if (wanted.length() > TabletLogic.NAME_MAX) wanted = wanted.substring(0, TabletLogic.NAME_MAX);
                PedestalPoint p = new PedestalPoint(UUID.randomUUID(), wanted.isEmpty() ? TabletLogic.captureName(biome, e.points)
                        : PedestalPoint.uniqueName(e.points, wanted), sp.getX(), sp.getY(), sp.getZ(),
                        sp.level().dimension().identifier().toString(), sp.getYRot(), sp.getXRot());
                p.created = System.currentTimeMillis();
                if (msg.has("icon") && msg.get("icon").getAsBoolean()) {
                    ItemStack other = otherHand(sp, h);
                    if (other.isEmpty()) return "icon_empty";
                    p.icon = BuiltInRegistries.ITEM.getKey(other.getItem()).toString();
                }
                e.points.add(p);
                boolean active = msg.has("act") && msg.get("act").getAsBoolean()
                        && TabletLogic.roomToActivate(e.active.size(), TabletLogic.activeMax(tt(), tier));
                if (active) e.active.add(p.id);
                if (msg.has("home") && msg.get("home").getAsBoolean()) e.home = p.id;
                data.changed();
                autoSync(sp, e, true);
                return "info:captured:" + p.id + ":" + (active ? 1 : 0);
            }
            case "retake" -> {
                // job 08: the picture itself is taken on the client; the server only says which point you stand at
                PedestalPoint near = null;
                double best = RETAKE_RADIUS * RETAKE_RADIUS;
                String here = sp.level().dimension().identifier().toString();
                for (PedestalPoint p : e.points) {
                    if (!p.dim.equals(here)) continue;
                    double d = sp.distanceToSqr(p.x, p.y, p.z);
                    if (d <= best) {
                        best = d;
                        near = p;
                    }
                }
                return near == null ? "retake_none" : "info:retake:" + near.id + ":" + near.bx() + ":" + near.by() + ":" + near.bz();
            }
            case "rename" -> {
                PedestalPoint p = e.point(PedestalData.uuid(str(msg, "p")));
                if (p == null) return "no_point";
                List<PedestalPoint> others = new ArrayList<>(e.points);
                others.remove(p);
                p.name = PedestalPoint.uniqueName(others, str(msg, "v"));
                p.edited = System.currentTimeMillis();
            }
            case "delete" -> {
                UUID id = PedestalData.uuid(str(msg, "p"));
                if (id == null || e.point(id) == null) return "no_point";
                e.removePoint(id);
            }
            case "fav" -> {
                PedestalPoint p = e.point(PedestalData.uuid(str(msg, "p")));
                if (p == null) return "no_point";
                p.fav = !p.fav;
                p.edited = System.currentTimeMillis();
            }
            case "act" -> {
                PedestalPoint p = e.point(PedestalData.uuid(str(msg, "p")));
                if (p == null) return "no_point";
                String r = TabletLogic.toggleActive(e.active, p.id, TabletLogic.activeMax(tt(), tier));
                if (r != null) return r;
                data.changed();
                return null; // check marks are the tablet's own: no sync
            }
            case "sethome" -> {
                UUID id = PedestalData.uuid(str(msg, "p"));
                if (id != null && e.point(id) == null) return "no_point";
                e.home = id == null || id.equals(e.home) ? null : id;
                data.changed();
                return null;
            }
            case "icon" -> {
                PedestalPoint p = e.point(PedestalData.uuid(str(msg, "p")));
                if (p == null) return "no_point";
                if (msg.has("clear") && msg.get("clear").getAsBoolean()) p.icon = "";
                else {
                    ItemStack other = otherHand(sp, h);
                    if (other.isEmpty()) return "icon_empty";
                    p.icon = BuiltInRegistries.ITEM.getKey(other.getItem()).toString();
                }
                p.edited = System.currentTimeMillis();
            }
            case "sync" -> {
                if (e.link == null) return "no_link";
                PedestalData.Entry ped = PedestalData.get(server).get(e.link);
                if (ped == null) return "link_gone";
                if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(ped.owner, sp)) return "sync_no_edit";
                SyncResult r = sync(sp, e, ped);
                return "info:synced:" + r.toPedestal() + ":" + r.toTablet() + ":" + r.removed() + ":" + r.skipped();
            }
            case "unlink" -> {
                if (e.link == null) return "no_link";
                e.link = null;
                e.synced.clear();
                data.changed();
                return "info:unlinked";
            }
            case "autosync" -> {
                e.autoSync = !e.autoSync;
                data.changed();
                if (e.autoSync) autoSync(sp, e, true);
                return null;
            }
            case "confirm" -> {
                e.confirmCross = !e.confirmCross;
                data.changed();
                return null;
            }
            case "pets" -> {
                e.pets = !e.pets;
                data.changed();
                return null;
            }
            default -> {
                return null;
            }
        }
        // a point changed (rename, delete, fav, icon): save, then auto-sync
        data.changed();
        autoSync(sp, e, true);
        return null;
    }

    private static String str(JsonObject msg, String k) {
        return msg.has(k) && !msg.get(k).isJsonNull() ? msg.get(k).getAsString() : "";
    }

    /** "birch_forest" -> "Birch Forest" (the server can't translate; the screen prefills the translated name). */
    static String pretty(String path) {
        StringBuilder b = new StringBuilder();
        for (String w : path.split("[_/]")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.length() == 0 ? "Point" : b.toString();
    }

    /** Where Recall home goes: the point marked home, else the linked pedestal's front (2 blocks in front, facing it). */
    @Nullable
    static PedestalPoint homePoint(MinecraftServer server, TabletData.Entry e) {
        PedestalData.Entry ped = e.link == null ? null : PedestalData.get(server).get(e.link);
        boolean pedOk = ped != null && ped.placed;
        switch (TabletLogic.homeTarget(e.point(e.home) != null, pedOk)) {
            case TabletLogic.HOME_POINT -> {
                return e.point(e.home);
            }
            case TabletLogic.HOME_PEDESTAL -> {
                Direction f = Direction.from2DDataValue(ped.facing);
                BlockPos at = BlockPos.of(ped.pos).relative(f, PedestalLogic.PEDESTAL_POINT_DISTANCE);
                PedestalPoint p = new PedestalPoint(UUID.nameUUIDFromBytes(("home:" + ped.id).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                        ped.name.isEmpty() ? "Home pedestal" : ped.name, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, ped.dim,
                        f.getOpposite().toYRot(), 0);
                p.pedestal = ped.id;
                return p;
            }
            default -> {
                return null;
            }
        }
    }

    // ------------------------------------------------------------------ state

    private static String dim(ServerPlayer sp) {
        return sp.level().dimension().identifier().toString();
    }

    private static long distance(ServerPlayer sp, PedestalPoint p) {
        if (!p.dim.equals(dim(sp))) return -1;
        return PedestalLogic.distance(sp.getX(), sp.getY(), sp.getZ(), p.x, p.y, p.z);
    }

    private static int linkedTier(MinecraftServer server, PedestalPoint p) {
        if (p.pedestal == null) return -1;
        PedestalData.Entry o = PedestalData.get(server).get(p.pedestal);
        return o == null ? -1 : o.tier;
    }

    /** One point for the screen: the pedestal's row keys plus {@code act} and {@code home}. Cost and distance from the player. */
    private static JsonObject pointJson(ServerPlayer sp, Held h, TabletData.Entry e, PedestalPoint p, long now, long cd, int openNow) {
        MinecraftServer server = sp.level().getServer();
        JsonObject j = new JsonObject();
        boolean cross = !p.dim.equals(dim(sp));
        long cost = TabletPortals.cost(sp, p, false);
        j.addProperty("id", p.id.toString());
        j.addProperty("n", p.name);
        j.addProperty("d", p.dim);
        j.addProperty("px", p.bx());
        j.addProperty("py", p.by());
        j.addProperty("pz", p.bz());
        j.addProperty("c", cost);
        j.addProperty("fav", p.fav);
        j.addProperty("ped", p.pedestal != null);
        j.addProperty("ic", PedestalList.icon(p, linkedTier(server, p)));
        j.addProperty("ica", p.icon.isEmpty());
        j.addProperty("u", PedestalList.since(p.lastUsed, now));
        long dist = distance(sp, p);
        j.addProperty("dist", dist);
        j.addProperty("far", PedestalList.far(dim(sp), sp.getX(), sp.getZ(), p.dim, p.x, p.z, Math.max(0, dist)));
        boolean active = e.isActive(p.id);
        j.addProperty("act", active);
        j.addProperty("home", p.id.equals(e.home));
        String why = TabletLogic.why(tt(), tier(h.stack()), TabletLogic.NORMAL, active, cross, cd, openNow, TabletEnergy.stored(h.stack()), cost);
        if (why != null) j.addProperty("why", why);
        return j;
    }

    static JsonObject state(ServerPlayer sp, Held h, TabletData.Entry e, JsonObject v) {
        MinecraftServer server = sp.level().getServer();
        TabletLogic.Tuning t = tt();
        int tier = tier(h.stack());
        long now = System.currentTimeMillis();
        long cd = TabletPortals.cooldownLeft(server, sp.getUUID());
        List<TabletPortals.TPortal> mine = TabletPortals.of(sp.getUUID());
        int tab = vi(v, "tab", TAB_POINTS);
        JsonObject o = new JsonObject();
        o.addProperty("tid", e.id.toString());
        o.addProperty("t", tier);
        o.addProperty("e", TabletEnergy.stored(h.stack()));
        o.addProperty("m", TabletEnergy.capacity(h.stack()));
        o.addProperty("cd", cd);
        o.addProperty("cdmax", t.cooldownTicks());
        o.addProperty("max", TabletLogic.portalsAtOnce(t, tier));
        o.addProperty("ack", vi(v, "n", 0));
        o.addProperty("worn", h.where());
        o.addProperty("curios", ChargeService.curios(sp) != null);
        o.addProperty("enabled", t.enabled());
        o.addProperty("cross", TabletLogic.crossDim(t, tier));
        o.addProperty("recall", TabletLogic.recall(t, tier));
        o.addProperty("party", TabletLogic.party(t, tier));
        o.addProperty("secs", t.openTicks() / 20);
        o.addProperty("psecs", t.partyOpenTicks() / 20);
        o.addProperty("pmult", t.partyCostMultiplier());
        o.addProperty("base", pt().openingCost());
        o.addProperty("pb", pt().perBlock());
        o.addProperty("xm", pt().crossDimMultiplier());
        // open portals
        JsonArray open = new JsonArray();
        for (TabletPortals.TPortal p : mine) {
            JsonObject j = new JsonObject();
            j.addProperty("id", p.id);
            j.addProperty("n", p.name);
            j.addProperty("st", p.state);
            j.addProperty("left", p.left() / 20);
            j.addProperty("party", p.party);
            j.addProperty("p", p.pointId == null ? "" : p.pointId.toString());
            open.add(j);
        }
        o.add("open", open);
        // points: counts, home, link, settings
        o.addProperty("act", e.active.size());
        o.addProperty("actMax", TabletLogic.activeMax(t, tier));
        o.addProperty("np", e.points.size());
        PedestalPoint homeP = e.point(e.home);
        o.addProperty("home", homeP == null ? "" : homeP.id.toString());
        PedestalPoint home = homePoint(server, e);
        o.addProperty("homeVia", home == null ? "" : home.pedestal != null ? "pedestal" : "point");
        if (home != null) {
            JsonObject r = new JsonObject();
            boolean cross = !home.dim.equals(dim(sp));
            long cost = TabletPortals.cost(sp, home, false);
            r.addProperty("n", home.name);
            r.addProperty("d", home.dim);
            r.addProperty("px", home.bx());
            r.addProperty("py", home.by());
            r.addProperty("pz", home.bz());
            r.addProperty("c", cost);
            long dist = distance(sp, home);
            r.addProperty("far", PedestalList.far(dim(sp), sp.getX(), sp.getZ(), home.dim, home.x, home.z, Math.max(0, dist)));
            String why = TabletLogic.why(t, tier, TabletLogic.RECALL, true, cross, cd, mine.size(), TabletEnergy.stored(h.stack()), cost);
            if (why != null) r.addProperty("why", why);
            o.add("rec", r);
        }
        PedestalData.Entry ped = e.link == null ? null : PedestalData.get(server).get(e.link);
        if (ped != null) {
            JsonObject l = new JsonObject();
            l.addProperty("n", ped.name);
            l.addProperty("owner", ped.ownerName);
            l.addProperty("tier", ped.tier);
            l.addProperty("d", ped.dim);
            BlockPos at = BlockPos.of(ped.pos);
            l.addProperty("px", at.getX());
            l.addProperty("pz", at.getZ());
            l.addProperty("edit", dev.restjack.draconicascension.team.TeamAccess.mayEdit(ped.owner, sp));
            l.addProperty("placed", ped.placed);
            l.addProperty("np", ped.points.size());
            o.add("link", l);
        } else if (e.link != null) o.addProperty("linkGone", true);
        o.addProperty("syncedAgo", e.syncedAt <= 0 ? -1 : now - e.syncedAt);
        o.addProperty("autosync", e.autoSync);
        o.addProperty("confirm", e.confirmCross);
        o.addProperty("pets", e.pets);
        o.addProperty("petsok", pt().bringPets());
        o.addProperty("holder", e.lastHolderName);
        // the Back point
        PedestalPoint back = PedestalData.get(server).back(sp.getUUID());
        if (back != null) {
            JsonObject b = new JsonObject();
            boolean cross = !back.dim.equals(dim(sp));
            long cost = TabletPortals.cost(sp, back, false);
            b.addProperty("d", back.dim);
            b.addProperty("px", back.bx());
            b.addProperty("py", back.by());
            b.addProperty("pz", back.bz());
            b.addProperty("c", cost);
            long dist = distance(sp, back);
            b.addProperty("far", PedestalList.far(dim(sp), sp.getX(), sp.getZ(), back.dim, back.x, back.z, Math.max(0, dist)));
            String why = TabletLogic.why(t, tier, TabletLogic.BACK, true, cross, cd, mine.size(), TabletEnergy.stored(h.stack()), cost);
            if (why == null && !PedestalLogic.backUseful(true, back.dim, back.bx(), back.by(), back.bz(), dim(sp), sp.getBlockX(), sp.getBlockY(), sp.getBlockZ()))
                why = "back_here";
            if (why != null) b.addProperty("why", why);
            o.add("back", b);
        }
        // where the player stands (Capture)
        JsonObject here = new JsonObject();
        here.addProperty("d", dim(sp));
        here.addProperty("x", sp.getBlockX());
        here.addProperty("y", sp.getBlockY());
        here.addProperty("z", sp.getBlockZ());
        here.addProperty("biome", sp.level().getBiome(sp.blockPosition()).unwrapKey().map(k -> k.identifier().toString()).orElse(""));
        o.add("here", here);
        // the library (Points tab): one page, sorted and searched here; "spot" sort = active first
        if (tab == TAB_POINTS) {
            List<PedestalPoint> rows = PedestalList.sorted(e.points, vi(v, "sort", PedestalList.NAME), vs(v, "q"), p -> e.active.indexOf(p.id),
                    p -> distance(sp, p), p -> TabletPortals.cost(sp, p, false));
            int pg = PedestalList.clampPage(vi(v, "pg", 0), rows.size(), PedestalList.PAGE);
            JsonArray lib = new JsonArray();
            for (PedestalPoint p : PedestalList.page(rows, pg, PedestalList.PAGE)) lib.add(pointJson(sp, h, e, p, now, cd, mine.size()));
            o.add("lib", lib);
            o.addProperty("nf", rows.size());
            o.addProperty("pg", pg);
        }
        // the wheel (and the Portal page's "Open" card): the active points, favourites (or all) in order
        if (tab == TAB_WHEEL || tab == TAB_PORTAL) {
            List<PedestalPoint> active = new ArrayList<>();
            for (UUID id : e.active) {
                PedestalPoint p = e.point(id);
                if (p != null) active.add(p);
            }
            JsonArray wheel = new JsonArray();
            for (PedestalPoint p : TabletLogic.wheelList(active, p -> p.fav)) wheel.add(pointJson(sp, h, e, p, now, cd, mine.size()));
            o.add("wheel", wheel);
        }
        // the picked point, whatever page of the library it is on
        PedestalPoint sel = e.point(PedestalData.uuid(vs(v, "sel")));
        if (sel != null) o.add("sel", pointJson(sp, h, e, sel, now, cd, mine.size()));
        return o;
    }
}
