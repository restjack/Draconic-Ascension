package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.BrandonsCore;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.items.equipment.IModularArmor;
import com.brandon3055.draconicevolution.items.equipment.IModularMelee;
import com.brandon3055.draconicevolution.items.equipment.IModularMiningTool;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import dev.restjack.draconicascension.ward.WardFtb;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Server side of player charging. Once a tick (server tick end, after every charger ticked and paid its upkeep) each
 * online player gets exactly one selection across every loaded charger holding their card (#44) plus their Rift Link
 * module (#52): {@link ChargeLogic#select} decides who sends what, only those chargers pay, then the power goes into the
 * player's items in page order (#46). Players whose chargers give them a better player priority (#50) go first, so a
 * charger short on throughput serves them first. Server thread only.
 */
public final class ChargeService {
    private ChargeService() {}

    public static final TagKey<net.minecraft.world.item.Item> BATTERY = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rift_battery"));
    public static final TagKey<net.minecraft.world.item.Item> NOT_BATTERY = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rift_not_battery"));

    /** Selector id of the Rift Link module (chargers use {@link #id}). */
    static final long MODULE = Long.MIN_VALUE + 1;
    private static final long ROOM_PROBE = 1L << 40;
    private static final int ALERT_STABLE_TICKS = 40;

    // ------------------------------------------------------------------ index: card owner -> loaded chargers

    private static final Map<UUID, Set<ChargerTile>> BY_OWNER = new HashMap<>();
    private static final Map<ChargerTile, Set<UUID>> OWNERS = new IdentityHashMap<>();

    static void index(ChargerTile tile) {
        unindex(tile);
        if (tile.isRemoved()) return;
        Set<UUID> owners = new LinkedHashSet<>();
        for (int i = 0; i < tile.cards; i++) {
            BindingCard.Data d = BindingCard.data(tile.card(i));
            if (d != null) owners.add(d.owner());
        }
        if (owners.isEmpty()) return;
        OWNERS.put(tile, owners);
        for (UUID u : owners) BY_OWNER.computeIfAbsent(u, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(tile);
    }

    static void unindex(ChargerTile tile) {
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
        BY_OWNER.clear();
        OWNERS.clear();
        STATE.clear();
        BindRequests.clear();
    }

    static long id(ChargerTile t) {
        return ((long) t.getLevel().dimension().identifier().toString().hashCode() << 32) ^ t.getBlockPos().asLong();
    }

    // ------------------------------------------------------------------ per player state (alerts, page)

    private static final class State {
        long lead = ChargeLogic.NONE, alerted = ChargeLogic.NONE, pendingLead = ChargeLogic.NONE;
        boolean leadPrimary, alertedPrimary;
        int stable;
        String leadName = "";
        long second, lastSecond;
        int tick, linkTier = -1;
    }

    private static final Map<UUID, State> STATE = new HashMap<>();

    /** One energy item, live: charging it writes straight into the stack (curios slots are written back). */
    private record Slot(ChargeLogic.Item item, ItemStack stack, IItemHandlerModifiable handler, int handlerSlot) {}

    // ------------------------------------------------------------------ tick

    static void tick(MinecraftServer server) {
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        if (players.isEmpty()) return;
        Map<ServerPlayer, Integer> prio = new IdentityHashMap<>();
        for (ServerPlayer p : players) {
            int best = ChargeLogic.MAX_PRIORITY + 1;
            for (ChargerTile t : chargersOf(p.getUUID())) {
                int s = t.slotFor(p.getUUID());
                if (s >= 0) best = Math.min(best, t.playerPriority[s]);
            }
            prio.put(p, best);
        }
        players.sort(Comparator.comparingInt(prio::get));
        for (ServerPlayer p : players) {
            try {
                charge(p);
            } catch (Exception e) {
                dev.restjack.draconicascension.DraconicAscension.LOG.warn("Rift charging for {} failed", p.getGameProfile().name(), e);
            }
        }
        if (server.getTickCount() % 20 == 0) BindRequests.expire();
    }

    private static void charge(ServerPlayer p) {
        Set<ChargerTile> chargers = chargersOf(p.getUUID());
        UUID link = ChargeData.data(p).link().orElse(null);
        State st = STATE.computeIfAbsent(p.getUUID(), k -> new State());
        if (++st.tick >= 20) {
            st.tick = 0;
            st.lastSecond = st.second;
            st.second = 0;
            st.linkTier = RiftLink.tier(p); // reading the chestpiece's module grid is not free: once a second
        }
        int linkTier = st.linkTier;
        boolean moduleOn = linkTier >= 0 && link != null;
        if (moduleOn) moduleUpkeep(p, link);
        if (chargers.isEmpty() && !moduleOn) {
            lead(p, st, ChargeLogic.NONE, false, "", false);
            return;
        }
        ChargeLogic.Settings s = ChargeData.get(p);
        List<Slot> slots = slots(p);
        List<ChargeLogic.Item> items = new ArrayList<>();
        for (Slot sl : slots) items.add(sl.item);
        List<ChargeLogic.Item> targets = ChargeLogic.targets(items, s, ChargeConfig.get(ChargeConfig.FORCE_SKIP_BATTERIES));
        long need = ChargeLogic.need(targets, Long.MAX_VALUE / 4);

        Map<Long, ChargerTile> byId = new HashMap<>();
        Map<Long, Integer> slotOf = new HashMap<>();
        Map<Long, Boolean> cross = new HashMap<>();
        List<ChargeLogic.Candidate> cands = new ArrayList<>();
        int gen = s.generation();
        for (ChargerTile t : chargers) {
            int slot = t.slotFor(p.getUUID());
            if (slot < 0) continue;
            BindingCard.Data d = BindingCard.data(t.card(slot));
            if (d == null || !ChargeLogic.cardValid(d.generation(), gen) || !t.accepted(slot)) continue;
            long id = id(t);
            boolean same = t.getLevel() == p.level();
            double dist = same ? Math.sqrt(p.distanceToSqr(t.getBlockPos().getCenter())) : 0;
            boolean ok = ChargeLogic.reach(t.tier, same, dist, BindingCard.dimensional(t.card(slot)), ChargeConfig.get(ChargeConfig.WYVERN_RANGE)) == ChargeLogic.Reach.OK;
            long avail = ok && need > 0 ? t.supply(slot, !same) : 0;
            cands.add(new ChargeLogic.Candidate(id, t.primary[slot], t.priority[slot], ok, avail));
            byId.put(id, t);
            slotOf.put(id, slot);
            cross.put(id, !same);
        }
        if (moduleOn && need > 0) {
            long avail = moduleSupply(p, link, linkTier);
            cands.add(new ChargeLogic.Candidate(MODULE, false, ChargeLogic.MAX_PRIORITY + 1, avail > 0, avail));
        }
        List<ChargeLogic.Allocation> alloc = ChargeLogic.select(cands, need);

        int ti = 0;
        long[] room = new long[targets.size()];
        for (int i = 0; i < targets.size(); i++) room[i] = targets.get(i).room();
        Map<Integer, Slot> byKey = new HashMap<>();
        for (Slot sl : slots) byKey.put(sl.item.key(), sl);
        Set<Slot> touched = new LinkedHashSet<>();
        for (ChargeLogic.Allocation a : alloc) {
            long paid;
            ChargerTile t = byId.get(a.id());
            if (a.id() == MODULE) paid = modulePay(p, link, linkTier, a.amount());
            else paid = t.pay(slotOf.get(a.id()), a.amount(), cross.get(a.id()));
            long left = paid;
            while (left > 0 && ti < targets.size()) {
                Slot sl = byKey.get(targets.get(ti).key());
                long put = EnergyUtils.insertEnergy(sl.stack, Math.min(left, room[ti]), false);
                if (put > 0) touched.add(sl);
                left -= put;
                room[ti] -= put;
                if (room[ti] <= 0 || put <= 0) ti++;
            }
            if (t != null) {
                t.refund(left); // didn't fit after all: back into that charger's buffer
                t.note(slotOf.get(a.id()), paid - left);
            }
            st.second += paid - left;
        }
        for (Slot sl : touched) if (sl.handler != null) sl.handler.setStackInSlot(sl.handlerSlot, sl.stack);

        long now = ChargeLogic.lead(alloc);
        boolean nowPrimary = !alloc.isEmpty() && alloc.get(0).primary();
        String name = now == MODULE ? Component.translatable("screen.draconicascension.rift_page.module").getString()
                : byId.containsKey(now) ? byId.get(now).displayName() : "";
        lead(p, st, now, nowPrimary, name, need > 0);
    }

    /** Lead bookkeeping plus the failover alert (#45), debounced so a flickering buffer doesn't spam chat. */
    private static void lead(ServerPlayer p, State st, long now, boolean nowPrimary, String name, boolean needs) {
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
        st.alerted = now;
        st.alertedPrimary = nowPrimary;
        st.stable = 0;
        if (sw == ChargeLogic.Switch.NONE) return;
        String k = "msg.draconicascension.rift_page.switch." + sw.name().toLowerCase(java.util.Locale.ROOT);
        ChatFormatting c = sw == ChargeLogic.Switch.TO_PRIMARY ? ChatFormatting.GREEN : sw == ChargeLogic.Switch.LOST ? ChatFormatting.RED : ChatFormatting.GOLD;
        p.sendSystemMessage(Component.translatable(k, name).withStyle(c));
        if (sw == ChargeLogic.Switch.LOST || !ChargeConfig.get(ChargeConfig.ALERT_OWNER)) return;
        for (ChargerTile t : chargersOf(p.getUUID())) {
            if (id(t) != now || t.owner == null || t.owner.equals(p.getUUID())) continue;
            ServerPlayer o = p.level().getServer().getPlayerList().getPlayer(t.owner);
            if (o != null) o.sendSystemMessage(Component.translatable(k + ".owner", p.getGameProfile().name(), name).withStyle(ChatFormatting.GRAY));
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

    // ------------------------------------------------------------------ Rift Link module (#52)

    private static RiftApi.Access linkAccess(ServerPlayer p) {
        return new RiftApi.Access(p.getUUID(), p.level().dimension(), p.blockPosition(), RiftApi.Purpose.PLAYER_CHARGE);
    }

    /** Can the module reach the channel from here (tier rules)? */
    static boolean linkReach(ServerPlayer p, UUID link, int tier) {
        if (tier >= ChargeLogic.CHAOTIC) return true;
        var d = RiftApi.channels().nearestCrystal(link, p.level().dimension(), p.blockPosition());
        if (d.isEmpty()) return false;
        return tier >= ChargeLogic.DRACONIC || d.getAsDouble() <= ChargeConfig.get(ChargeConfig.LINK_RANGE);
    }

    private static final Map<UUID, Boolean> LINK_PAID = new HashMap<>();

    private static void moduleUpkeep(ServerPlayer p, UUID link) {
        long u = ChargeConfig.get(ChargeConfig.LINK_UPKEEP);
        boolean paid = u <= 0 || RiftApi.channels().draw(link, u, linkAccess(p), true) >= u;
        if (paid && u > 0) RiftApi.channels().draw(link, u, linkAccess(p), false);
        LINK_PAID.put(p.getUUID(), paid);
    }

    private static long moduleSupply(ServerPlayer p, UUID link, int tier) {
        if (!LINK_PAID.getOrDefault(p.getUUID(), false) || !linkReach(p, link, tier)) return 0;
        double fee = ChargeConfig.get(ChargeConfig.LINK_FEE[tier]);
        long rate = ChargeConfig.get(ChargeConfig.LINK_RATE[tier]);
        return Math.min(rate, ChargeLogic.affordable(RiftApi.channels().draw(link, ChargeLogic.cost(rate, fee), linkAccess(p), true), fee));
    }

    private static long modulePay(ServerPlayer p, UUID link, int tier, long amount) {
        double fee = ChargeConfig.get(ChargeConfig.LINK_FEE[tier]);
        long got = RiftApi.channels().draw(link, ChargeLogic.cost(amount, fee), linkAccess(p), false);
        return Math.min(amount, ChargeLogic.affordable(got, fee));
    }

    // ------------------------------------------------------------------ player page (#46, #47, #48)

    public enum Status { ACTIVE, STANDBY, OFFLINE, NO_POWER, OUT_OF_RANGE, REVOKED, REFUSED }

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
        // Rift Link
        int lt = RiftLink.tier(p);
        st.linkTier = lt;
        o.addProperty("lt", lt);
        UUID link = ChargeData.data(p).link().orElse(null);
        o.addProperty("link", link == null ? "" : link.toString());
        o.addProperty("linkName", link == null ? "" : RiftApi.channels().view(link).map(RiftApi.ChannelView::name).orElse("?"));
        o.addProperty("linkOk", link != null && lt >= 0 && linkReach(p, link, lt) && LINK_PAID.getOrDefault(p.getUUID(), false));
        o.addProperty("api", !RiftApi.channels().equals(RiftApi.RiftChannels.NONE));
        JsonArray chans = new JsonArray();
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(p)) {
            if (!RiftApi.channels().canDraw(v.id(), p.getUUID())) continue;
            JsonObject c = new JsonObject();
            c.addProperty("id", v.id().toString());
            c.addProperty("n", v.name());
            c.addProperty("c", v.color());
            chans.add(c);
        }
        o.add("chans", chans);
        // charger list: every charger the registry knows holds one of this player's cards
        Map<String, ChargerTile> loaded = new HashMap<>();
        for (ChargerTile t : chargersOf(p.getUUID())) loaded.put(t.at(), t);
        JsonArray list = new JsonArray();
        Set<String> seen = new LinkedHashSet<>();
        for (ChargerRegistry.Entry e : ChargerRegistry.get(p.level().getServer()).of(p.getUUID())) {
            seen.add(e.at());
            list.add(row(p, e, loaded.get(e.at()), st, s.generation()));
        }
        for (var e : loaded.entrySet()) if (!seen.contains(e.getKey())) list.add(row(p, null, e.getValue(), st, s.generation()));
        o.add("list", list);
        return o;
    }

    private static JsonObject row(ServerPlayer p, ChargerRegistry.Entry e, ChargerTile t, State st, int gen) {
        JsonObject r = new JsonObject();
        String at = t != null ? t.at() : e.at();
        String[] parts = at.split("\\|");
        String dim = parts[0];
        BlockPos pos = BlockPos.of(Long.parseLong(parts[1]));
        UUID owner = t != null ? t.owner : e.chargerOwner();
        boolean show = t != null ? t.showLocation : e.showLocation();
        // privacy (#48): owner, same team, or the owner turned "show location" on
        boolean visible = p.getUUID().equals(owner) || WardFtb.sameTeam(owner, p.getUUID()) || show;
        r.addProperty("at", at);
        r.addProperty("dim", dim);
        if (visible) {
            r.addProperty("x", pos.getX());
            r.addProperty("y", pos.getY());
            r.addProperty("z", pos.getZ());
        }
        r.addProperty("name", t != null ? t.displayName() : e.name().isEmpty() ? "" : e.name());
        r.addProperty("tier", t != null ? t.tier : e.tier());
        r.addProperty("owner", t != null ? t.ownerName : e.ownerName());
        Status status;
        if (t == null) {
            status = Status.OFFLINE;
            r.addProperty("pri", e.primary());
            r.addProperty("p", e.priority());
            r.addProperty("slot", -1);
        } else {
            int slot = t.slotFor(p.getUUID());
            BindingCard.Data d = slot < 0 ? null : BindingCard.data(t.card(slot));
            r.addProperty("pri", slot >= 0 && t.primary[slot]);
            r.addProperty("p", slot >= 0 ? t.priority[slot] : 0);
            r.addProperty("slot", slot);
            boolean same = t.getLevel() == p.level();
            double dist = same ? Math.sqrt(p.distanceToSqr(t.getBlockPos().getCenter())) : 0;
            if (d == null) status = Status.OFFLINE;
            else if (!ChargeLogic.cardValid(d.generation(), gen)) status = Status.REVOKED;
            else if (!t.accepted(slot)) status = Status.REFUSED;
            else if (ChargeLogic.reach(t.tier, same, dist, BindingCard.dimensional(t.card(slot)), ChargeConfig.get(ChargeConfig.WYVERN_RANGE)) != ChargeLogic.Reach.OK)
                status = Status.OUT_OF_RANGE;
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
            case "revoke" -> s = s.withGeneration(s.generation() + 1);
            case "link" -> {
                String v = msg.get("v").getAsString();
                if (v.isEmpty()) ChargeData.setLink(p, null);
                else {
                    try {
                        UUID id = UUID.fromString(v);
                        if (!RiftApi.channels().canDraw(id, p.getUUID())) return "channel_denied";
                        ChargeData.setLink(p, id);
                    } catch (IllegalArgumentException e) {
                        return "channel_denied";
                    }
                }
                return null;
            }
            case "slot" -> {
                String at = msg.get("at").getAsString();
                for (ChargerTile t : chargersOf(p.getUUID())) {
                    if (!t.at().equals(at)) continue;
                    Boolean prim = msg.has("pri") ? msg.get("pri").getAsBoolean() : null;
                    return t.setFromPage(p, t.slotFor(p.getUUID()), prim, msg.has("d") ? msg.get("d").getAsInt() : 0) ? null : "slot_denied";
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
