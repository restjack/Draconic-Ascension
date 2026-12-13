package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.AlertSender;
import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.BrandonsCore;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.items.equipment.IModularArmor;
import com.brandon3055.draconicevolution.items.equipment.IModularMelee;
import com.brandon3055.draconicevolution.items.equipment.IModularMiningTool;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Server side of player charging. Once a tick (server tick end, after every charger ticked and paid its upkeep) each
 * online player gets exactly one selection across every loaded charger that can charge them (#44): chargers whose pad
 * or area they are in (no card) and chargers where a Link Card they carry is paired. {@link ChargeLogic#select} decides
 * who sends what, only those chargers pay, then the power goes into the player's items in page order (#46). Pad / area
 * chargers count as backups ahead of the card backups, so a chosen Primary keeps leading and walking through an area
 * doesn't flip the lead (and its alerts) back and forth. Server thread only.
 */
public final class ChargeService {
    private ChargeService() {}

    public static final TagKey<net.minecraft.world.item.Item> BATTERY = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rift_battery"));
    public static final TagKey<net.minecraft.world.item.Item> NOT_BATTERY = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rift_not_battery"));

    private static final long ROOM_PROBE = 1L << 40;
    private static final int ALERT_STABLE_TICKS = 40;
    /** Pad / area chargers: backups, tried before the card backups (above any card priority; higher first, #149). */
    private static final int LOCAL_PRIORITY = ChargeLogic.MAX_PRIORITY + 1;
    /** Ticks a player whose items needed nothing is not scanned again (audit L11). */
    private static final int IDLE_TICKS = 20;

    // ------------------------------------------------------------------ index: loaded chargers, and card owner -> chargers

    private static final Set<ChargerTile> LOADED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<UUID, Set<ChargerTile>> BY_OWNER = new HashMap<>();
    private static final Map<ChargerTile, Set<UUID>> OWNERS = new IdentityHashMap<>();

    static void index(ChargerTile tile) {
        unindex(tile);
        if (tile.isRemoved()) return;
        LOADED.add(tile);
        Set<UUID> owners = new LinkedHashSet<>();
        for (ChargerTile.Paired c : tile.cards) owners.add(c.owner);
        if (owners.isEmpty()) return;
        OWNERS.put(tile, owners);
        for (UUID u : owners) BY_OWNER.computeIfAbsent(u, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(tile);
    }

    static void unindex(ChargerTile tile) {
        LOADED.remove(tile);
        Set<UUID> owners = OWNERS.remove(tile);
        if (owners == null) return;
        for (UUID u : owners) {
            Set<ChargerTile> s = BY_OWNER.get(u);
            if (s != null && s.remove(tile) && s.isEmpty()) BY_OWNER.remove(u);
        }
    }

    static Set<ChargerTile> chargersOf(UUID player) {
        return BY_OWNER.getOrDefault(player, Set.of());
    }

    static void clear() {
        LOADED.clear();
        BY_OWNER.clear();
        OWNERS.clear();
        STATE.clear();
    }

    static long id(ChargerTile t) {
        return ((long) t.getLevel().dimension().identifier().toString().hashCode() << 32) ^ t.getBlockPos().asLong();
    }

    // ------------------------------------------------------------------ per player state (alerts, page, carried cards)

    private static final class State {
        long lead = ChargeLogic.NONE, alerted = ChargeLogic.NONE, pendingLead = ChargeLogic.NONE;
        boolean leadPrimary, alertedPrimary, alertedLocal;
        int stable;
        String leadName = "";
        long second, lastSecond;
        int tick;
        /** Ticks left in which "nothing needs power" is trusted without scanning the items again (audit L11). */
        int idle;
        /** Link Cards the player carries, current and paired: charger "at" -> card codes. Scanned once a second. */
        Map<String, Set<Long>> carried;
    }

    private static final Map<UUID, State> STATE = new HashMap<>();

    private static State state(ServerPlayer p) {
        return STATE.computeIfAbsent(p.getUUID(), k -> new State());
    }

    /** A card was bound / paired / revoked: rescan this player's inventory next tick. */
    static void cardsChanged(ServerPlayer p) {
        state(p).carried = null;
    }

    /** Does the player carry a current card paired at {@code at} with this code (cached, at most a second old)? */
    static boolean carries(ServerPlayer p, String at, long code) {
        return carried(p).getOrDefault(at, Set.of()).contains(code);
    }

    private static Map<String, Set<Long>> carried(ServerPlayer p) {
        State st = state(p);
        if (st.carried == null) st.carried = scanCards(p);
        return st.carried;
    }

    private static Map<String, Set<Long>> scanCards(ServerPlayer p) {
        Map<String, Set<Long>> out = new HashMap<>();
        int gen = ChargeData.get(p).generation();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) addCard(out, inv.getItem(i), p.getUUID(), gen);
        IItemHandlerModifiable curios = curios(p);
        if (curios != null) for (int i = 0; i < curios.getSlots(); i++) addCard(out, curios.getStackInSlot(i), p.getUUID(), gen);
        return out;
    }

    private static void addCard(Map<String, Set<Long>> out, ItemStack stack, UUID player, int gen) {
        LinkCard.Data d = LinkCard.data(stack);
        if (d == null || d.at().isEmpty() || !d.owner().equals(player) || !ChargeLogic.cardValid(d.generation(), gen)) return;
        out.computeIfAbsent(d.at(), k -> new HashSet<>()).add(d.code());
    }

    /** One energy item, live: charging it writes straight into the stack (curios slots are written back). */
    private record Slot(ChargeLogic.Item item, ItemStack stack, IItemHandlerModifiable handler, int handlerSlot) {}

    /** One charger that can charge this player this tick. {@code card} null = pad / area. */
    private record Source(ChargerTile tile, ChargerTile.Paired card, boolean cross) {}

    // ------------------------------------------------------------------ tick

    static void tick(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        for (ServerPlayer p : List.copyOf(players)) {
            try {
                charge(p);
            } catch (Exception e) {
                dev.restjack.draconicascension.DraconicAscension.LOG.warn("Rift charging for {} failed", p.getGameProfile().name(), e);
            }
        }
    }

    /**
     * GameTests (#500): one charging tick for {@code p} now, as the server tick gives every online player. A fake player
     * is not in the player list that tick walks.
     */
    public static void chargeNow(ServerPlayer p) {
        charge(p);
    }

    /** The paired card here, if the player carries it and may be charged from here (cardReach aside). */
    private static ChargerTile.Paired usableCard(ServerPlayer p, ChargerTile t) {
        ChargerTile.Paired c = t.card(p.getUUID());
        return c != null && t.allows(p.getUUID()) && carries(p, t.at(), c.code) ? c : null;
    }

    private static void charge(ServerPlayer p) {
        State st = state(p);
        if (++st.tick >= 20) {
            st.tick = 0;
            st.lastSecond = st.second;
            st.second = 0;
            st.carried = null;
        }
        // who could charge: card chargers (paired, carried, in reach), then pad / area chargers
        Map<ChargerTile, Source> sources = new LinkedHashMap<>();
        for (ChargerTile t : chargersOf(p.getUUID())) {
            ChargerTile.Paired c = usableCard(p, t);
            boolean same = t.getLevel() == p.level();
            if (c != null && ChargeLogic.cardReach(t.tier, same) == ChargeLogic.Reach.OK) sources.put(t, new Source(t, c, !same));
        }
        for (ChargerTile t : LOADED) {
            if (!sources.containsKey(t) && t.covers(p) && t.allows(p.getUUID())) sources.put(t, new Source(t, null, false));
        }
        if (sources.isEmpty() || st.idle > 0) {
            if (st.idle > 0) st.idle--;
            lead(p, st, ChargeLogic.NONE, false, "", false, false);
            return;
        }
        ChargeLogic.Settings s = ChargeData.get(p);
        List<Slot> slots = slots(p);
        List<ChargeLogic.Item> items = new ArrayList<>();
        for (Slot sl : slots) items.add(sl.item);
        List<ChargeLogic.Item> targets = ChargeLogic.targets(items, s, ChargeConfig.get(ChargeConfig.FORCE_SKIP_BATTERIES));
        long need = ChargeLogic.need(targets, Long.MAX_VALUE / 4);
        if (need <= 0) { // everything is full: skip the inventory and Curios scan for a second
            st.idle = IDLE_TICKS;
            lead(p, st, ChargeLogic.NONE, false, "", false, false);
            return;
        }

        Map<Long, Source> byId = new HashMap<>();
        List<ChargeLogic.Candidate> cands = new ArrayList<>();
        for (Source src : sources.values()) {
            ChargerTile t = src.tile;
            long id = id(t);
            ChargerTile.Paired c = src.card;
            long avail = need > 0 ? t.supply(p.getUUID(), c, src.cross) : 0;
            if (c != null && avail <= 0 && !src.cross && t.covers(p)) { // card side stalled (upkeep): the pad / area still works
                c = null;
                avail = need > 0 ? t.supply(p.getUUID(), null, false) : 0;
            }
            Source used = new Source(t, c, src.cross);
            cands.add(c != null ? new ChargeLogic.Candidate(id, c.primary, c.priority, true, avail)
                    : new ChargeLogic.Candidate(id, false, LOCAL_PRIORITY, true, avail));
            byId.put(id, used);
        }
        List<ChargeLogic.Allocation> alloc = ChargeLogic.select(cands, need);

        int ti = 0;
        long[] room = new long[targets.size()];
        for (int i = 0; i < targets.size(); i++) room[i] = targets.get(i).room();
        Map<Integer, Slot> byKey = new HashMap<>();
        for (Slot sl : slots) byKey.put(sl.item.key(), sl);
        Set<Slot> touched = new LinkedHashSet<>();
        for (ChargeLogic.Allocation a : alloc) {
            Source src = byId.get(a.id());
            long paid = src.tile.pay(p.getUUID(), a.amount(), src.cross);
            long left = paid;
            while (left > 0 && ti < targets.size()) {
                Slot sl = byKey.get(targets.get(ti).key());
                long put = EnergyUtils.insertEnergy(sl.stack, Math.min(left, room[ti]), false);
                if (put > 0) touched.add(sl);
                left -= put;
                room[ti] -= put;
                if (room[ti] <= 0 || put <= 0) ti++;
            }
            src.tile.refund(left); // didn't fit after all: back into that charger's buffer
            src.tile.note(p.getUUID(), paid - left);
            st.second += paid - left;
        }
        for (Slot sl : touched) if (sl.handler != null) sl.handler.setStackInSlot(sl.handlerSlot, sl.stack);

        long now = ChargeLogic.lead(alloc);
        Source lead = byId.get(now);
        boolean nowPrimary = !alloc.isEmpty() && alloc.get(0).primary();
        lead(p, st, now, nowPrimary, lead == null ? "" : lead.tile.displayName(), need > 0, lead != null && lead.card == null);
    }

    /**
     * Lead bookkeeping plus the failover alert (#45), debounced so a flickering buffer doesn't spam chat. Quiet when a
     * pad / area charger is involved (stepping on or off one is not a failover).
     */
    private static void lead(ServerPlayer p, State st, long now, boolean nowPrimary, String name, boolean needs, boolean local) {
        st.lead = now;
        st.leadPrimary = nowPrimary;
        if (now != ChargeLogic.NONE || !needs) st.leadName = name;
        if (now == st.alerted) {
            st.stable = 0;
            return;
        }
        if (now != st.pendingLead) {
            st.pendingLead = now;
            st.stable = 0;
        }
        if (++st.stable < ALERT_STABLE_TICKS) return;
        ChargeLogic.Switch sw = ChargeLogic.failover(st.alerted, st.alertedPrimary, now, nowPrimary, needs);
        boolean quiet = local || st.alertedLocal;
        st.alerted = now;
        st.alertedPrimary = nowPrimary;
        st.alertedLocal = local;
        st.stable = 0;
        if (sw == ChargeLogic.Switch.NONE || quiet) return;
        String k = "msg.draconicascension.rift_page.switch." + sw.name().toLowerCase(java.util.Locale.ROOT);
        Feedback.Kind c = sw == ChargeLogic.Switch.TO_PRIMARY ? Feedback.Kind.DONE : sw == ChargeLogic.Switch.LOST ? Feedback.Kind.FAIL : Feedback.Kind.NOTICE;
        // #167: the shared alerts (#123): chat and toast to the player, "[Rift charging] Your charging: Switched to backup (...)"
        var server = p.level().getServer();
        AlertSender.send(server, p.getUUID(), ChargeLogic.FAILOVER_ALERTS, Feedback.from("rift_charging"),
                Component.translatable("msg.draconicascension.rift_page.switch.watched"), Component.translatable(k, name), c.colour);
        if (sw == ChargeLogic.Switch.LOST || !ChargeConfig.get(ChargeConfig.ALERT_OWNER)) return;
        for (ChargerTile t : chargersOf(p.getUUID())) {
            if (id(t) != now || t.owner == null || t.owner.equals(p.getUUID())) continue;
            AlertSender.send(server, t.owner, ChargeLogic.OWNER_ALERTS, Feedback.from("rift_charging"),
                    Component.translatable("msg.draconicascension.rift_page.switch.watched_owner"),
                    Component.translatable(k + ".owner", p.getGameProfile().name(), name), Feedback.Kind.NOTICE.colour);
        }
    }

    // ------------------------------------------------------------------ the player's items

    private static List<Slot> slots(ServerPlayer p) {
        List<Slot> out = new ArrayList<>();
        var inv = p.getInventory();
        for (int i = 0; i < 4; i++) add(out, Group.ARMOR, i, inv.getItem(36 + i), null, 0);
        add(out, Group.OFFHAND, 0, inv.getItem(40), null, 0);
        for (int i = 0; i < 9; i++) add(out, Group.HOTBAR, i, inv.getItem(i), null, 0);
        for (int i = 0; i < 27; i++) add(out, Group.MAIN, i, inv.getItem(9 + i), null, 0);
        IItemHandlerModifiable curios = curios(p);
        if (curios != null) for (int i = 0; i < curios.getSlots(); i++) add(out, Group.CURIOS, i, curios.getStackInSlot(i), curios, i);
        return out;
    }

    /** Curios equipment, optional: through Brandon's Core's equipment manager (set by Draconic only with Curios installed). */
    public static IItemHandlerModifiable curios(net.minecraft.world.entity.LivingEntity p) {
        try {
            return BrandonsCore.equipmentManager == null ? null : BrandonsCore.equipmentManager.getInventory(p).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void add(List<Slot> out, Group g, int index, ItemStack stack, IItemHandlerModifiable handler, int handlerSlot) {
        if (stack.isEmpty() || stack.getCount() != 1) return;
        IOPStorage storage = EnergyUtils.getStorage(stack);
        if (storage == null || !storage.canReceive()) return;
        long room = storage.receiveOP(ROOM_PROBE, true);
        out.add(new Slot(new ChargeLogic.Item(ChargeLogic.key(g, index), storage.getOPStored(), storage.getMaxOPStored(), room, battery(stack, storage)),
                stack, handler, handlerSlot));
    }

    /**
     * Battery / capacitor (#46 skip): tagged rift_battery, or gives power out and isn't worn or wielded (tools, armor,
     * Draconic gear). Tag rift_not_battery overrides.
     */
    static boolean battery(ItemStack stack, IOPStorage storage) {
        if (stack.is(NOT_BATTERY)) return false;
        if (stack.is(BATTERY)) return true;
        var item = stack.getItem();
        if (item instanceof IModularArmor || item instanceof IModularMelee || item instanceof IModularMiningTool
                || item instanceof com.brandon3055.draconicevolution.items.equipment.ModularBow
                || item instanceof com.brandon3055.draconicevolution.items.equipment.ModularStaff) return false;
        if (stack.has(DataComponents.EQUIPPABLE) || stack.has(DataComponents.TOOL) || stack.has(DataComponents.WEAPON)) return false;
        return storage.canExtract();
    }

    // ------------------------------------------------------------------ player page (#46, #47, #48)

    public enum Status { ACTIVE, STANDBY, OFFLINE, NO_POWER, OUT_OF_RANGE, NOT_CARRIED, REFUSED }

    static JsonObject pageState(ServerPlayer p) {
        JsonObject o = new JsonObject();
        ChargeLogic.Settings s = ChargeData.get(p);
        o.addProperty("groups", s.groups());
        o.addProperty("order", s.order());
        o.addProperty("below", s.below());
        o.addProperty("skip", s.skipBatteries());
        o.addProperty("force", ChargeConfig.get(ChargeConfig.FORCE_SKIP_BATTERIES));
        o.addProperty("paused", s.paused());
        JsonArray pins = new JsonArray();
        s.pins().forEach(pins::add);
        o.add("pins", pins);
        State st = STATE.getOrDefault(p.getUUID(), new State());
        o.addProperty("sec", st.lastSecond);
        o.addProperty("lead", st.lead == ChargeLogic.NONE ? "" : st.leadName);
        o.addProperty("leadPrimary", st.leadPrimary);
        o.addProperty("curios", curios(p) != null);
        // charger list: every charger the registry knows has this player's card paired
        Map<String, ChargerTile> loaded = new HashMap<>();
        for (ChargerTile t : chargersOf(p.getUUID())) loaded.put(t.at(), t);
        JsonArray list = new JsonArray();
        Set<String> seen = new LinkedHashSet<>();
        for (ChargerRegistry.Entry e : ChargerRegistry.get(p.level().getServer()).of(p.getUUID())) {
            seen.add(e.at());
            list.add(row(p, e, loaded.get(e.at()), st));
        }
        for (var e : loaded.entrySet()) if (!seen.contains(e.getKey())) list.add(row(p, null, e.getValue(), st));
        o.add("list", list);
        return o;
    }

    private static JsonObject row(ServerPlayer p, ChargerRegistry.Entry e, ChargerTile t, State st) {
        JsonObject r = new JsonObject();
        String at = t != null ? t.at() : e.at();
        String[] parts = at.split("\\|");
        String dim = parts[0];
        BlockPos pos = BlockPos.of(Long.parseLong(parts[1]));
        UUID owner = t != null ? t.owner : e.chargerOwner();
        boolean show = t != null ? t.showLocation : e.showLocation();
        // privacy (#48): owner, same team, or the owner turned "show location" on
        boolean visible = show || owner != null && dev.restjack.draconicascension.team.TeamAccess.seesAll(owner, p); // issue #14: owner, team or an op
        r.addProperty("at", at);
        r.addProperty("dim", dim);
        if (visible) {
            r.addProperty("x", pos.getX());
            r.addProperty("y", pos.getY());
            r.addProperty("z", pos.getZ());
        }
        r.addProperty("name", t != null ? t.name : e.name());
        r.addProperty("tier", t != null ? t.tier : e.tier());
        if (t != null ? t.creative : e.creative()) r.addProperty("cr", true); // #193: the page names it Creative
        r.addProperty("owner", t != null ? t.ownerName : e.ownerName());
        Status status;
        if (t == null) {
            status = Status.OFFLINE;
            r.addProperty("pri", e.primary());
            r.addProperty("p", e.priority());
            r.addProperty("loaded", false);
        } else {
            ChargerTile.Paired c = t.card(p.getUUID());
            r.addProperty("pri", c != null && c.primary);
            r.addProperty("p", c != null ? c.priority : 0);
            r.addProperty("loaded", c != null);
            boolean same = t.getLevel() == p.level();
            if (c == null || !carries(p, t.at(), c.code)) status = Status.NOT_CARRIED;
            else if (!t.allows(p.getUUID())) status = Status.REFUSED;
            else if (ChargeLogic.cardReach(t.tier, same) != ChargeLogic.Reach.OK) status = Status.OUT_OF_RANGE;
            else if (st.lead == id(t)) status = Status.ACTIVE;
            else if (!t.upkeepPaid() || (t.opStorage.getOPStored() <= 0 && t.channelSupply(1) <= 0)) status = Status.NO_POWER;
            else status = Status.STANDBY;
        }
        r.addProperty("st", status.name());
        return r;
    }

    /** A change from the page. Returns an error / info key for the status box, or null. */
    static String pageAction(ServerPlayer p, JsonObject msg) {
        String a = msg.get("a").getAsString();
        ChargeLogic.Settings s = ChargeData.get(p);
        switch (a) {
            case "get" -> {
                return null;
            }
            case "groups" -> s = s.withGroups(msg.get("v").getAsInt());
            case "order" -> s = s.withOrder(msg.get("v").getAsInt());
            case "below" -> s = s.withBelow(msg.get("v").getAsInt());
            case "skip" -> s = s.withSkipBatteries(!s.skipBatteries());
            case "pause" -> s = s.withPaused(!s.paused());
            case "pin" -> {
                int k = msg.get("v").getAsInt();
                List<Integer> pins = new ArrayList<>(s.pins());
                if (pins.contains(k)) pins.remove((Integer) k);
                else if (pins.size() < ChargeLogic.MAX_PINS) pins.add(k);
                s = s.withPins(pins);
            }
            case "unpin" -> s = s.withPins(List.of());
            case "revoke" -> {
                s = s.withGeneration(s.generation() + 1);
                cardsChanged(p);
            }
            case "slot" -> {
                String at = msg.get("at").getAsString();
                for (ChargerTile t : chargersOf(p.getUUID())) {
                    if (!t.at().equals(at)) continue;
                    Boolean prim = msg.has("pri") ? msg.get("pri").getAsBoolean() : null;
                    return t.setFromPage(p, prim, msg.has("d") ? msg.get("d").getAsInt() : 0) ? null : "slot_denied";
                }
                return "slot_offline";
            }
            default -> {
                return null;
            }
        }
        ChargeData.set(p, s);
        return null;
    }
}
