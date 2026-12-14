package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pure rules of Rift charging (DA 1.4.0, design items 41-53), free of Minecraft so they are unit tested:
 * charger selection with Primary / Backup failover (#44), fee and upkeep maths (#51), which inventory slots get power
 * and in what order (#46), card revocation (#43) and charger tiers (#41).
 */
public final class ChargeLogic {
    private ChargeLogic() {}

    // ------------------------------------------------------------------ tiers (#41)

    /**
     * Charger tier index; each tier keeps the lower tiers' abilities. Drake: charges a player standing on it. Wyvern:
     * also everyone allowed inside its box area. Draconic: also players carrying a Link Card paired here, anywhere in
     * its dimension. Chaotic: those players in any dimension.
     */
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    /** #503: the Creative charger's look index: the shared Creative pink (#496 had Chaotic, the tier it runs on). */
    public static final int CREATIVE_LOOK = dev.restjack.draconicascension.ui.CreativeLook.LOOK;

    /**
     * The renderer's look index (0 Drake .. 3 Chaotic) for a charger block id ({@code <tier>_rift_charger}), or -1 if the
     * id has no tier prefix. #503: {@code creative_rift_charger} takes the Creative look (4, the Creative pink); it still
     * runs on Chaotic numbers. It fell back to Wyvern purple before #496.
     */
    public static int look(String path) {
        if (path.startsWith(dev.restjack.draconicascension.ui.CreativeTier.PREFIX)) return CREATIVE_LOOK;
        for (int i = 0; i < TIER_NAMES.length; i++) if (path.startsWith(TIER_NAMES[i] + "_")) return i;
        return -1;
    }

    /** Range result for card charging: why a charger can or cannot reach a paired card's player. */
    public enum Reach { OK, NO_CARDS, OTHER_DIMENSION }

    /** Can a charger of {@code tier} charge a paired card's player ({@code sameDim} false: in another dimension)? */
    public static Reach cardReach(int tier, boolean sameDim) {
        if (tier < DRACONIC) return Reach.NO_CARDS;
        if (!sameDim && tier < CHAOTIC) return Reach.OTHER_DIMENSION;
        return Reach.OK;
    }

    public static boolean canPair(int tier) {
        return tier >= DRACONIC;
    }

    /**
     * Is a player whose feet block is at {@code dx, dy, dz} from the charger standing on it? The block space right
     * above it, or the charger's own space (a pad lower than a full block puts the feet there).
     */
    public static boolean onPad(int dx, int dy, int dz) {
        return dx == 0 && dz == 0 && (dy == 1 || dy == 0);
    }

    /** No-card charging (pad, plus the box area from Wyvern up) of a player whose feet block is at {@code dx, dy, dz}. */
    public static boolean local(int tier, int[] box, int dx, int dy, int dz) {
        if (onPad(dx, dy, dz)) return true;
        return tier >= WYVERN && dx >= box[0] && dx <= box[3] && dy >= box[1] && dy <= box[4] && dz >= box[2] && dz <= box[5];
    }

    /** Outcome of right-clicking a charger with your bound Link Card. */
    public enum Pair { PAIRED, REPAIRED, TIER_TOO_LOW, FULL }

    /** {@code listed}: cards paired here now; {@code alreadyHere}: this player has an entry here (it is replaced). */
    public static Pair pair(int tier, int listed, boolean alreadyHere, int cap) {
        if (!canPair(tier)) return Pair.TIER_TOO_LOW;
        if (alreadyHere) return Pair.REPAIRED;
        return listed >= cap ? Pair.FULL : Pair.PAIRED;
    }

    /**
     * A carried card charges at a charger only while it is current (not revoked), says it is paired at that charger,
     * and its code is the one listed there (pairing elsewhere or a Revoke at the charger turns it off).
     */
    public static boolean cardCharges(int cardGeneration, int ownerGeneration, String cardAt, long cardCode, String chargerAt, long listedCode) {
        return cardValid(cardGeneration, ownerGeneration) && chargerAt.equals(cardAt) && cardCode == listedCode;
    }

    // ------------------------------------------------------------------ selection + failover (#44)

    /**
     * One card slot holding the player's card, as the selector sees it this tick. {@code available} is what this
     * charger can deliver to this player right now (after its rate limits); {@code online} false = chunk unloaded or the
     * charger can't reach the player.
     */
    public record Candidate(long id, boolean primary, int priority, boolean online, long available) {
        public boolean usable() {
            return online && available > 0;
        }
    }

    /** What one charger sends this tick. Only these chargers pay fees: one allocation, one fee (#44 "no double charging"). */
    public record Allocation(long id, long amount, boolean primary) {}

    /**
     * Orders candidates the way the selector tries them: primaries before backups, then higher priority number first
     * (#149: every priority in DA runs higher-first, like the Rift Crystal), then the bigger supply, then id (stable
     * between ticks, so the choice doesn't flicker).
     */
    public static final Comparator<Candidate> ORDER = Comparator.comparing((Candidate c) -> !c.primary())
            .thenComparing(Comparator.comparingInt(Candidate::priority).reversed())
            .thenComparing(Comparator.comparingLong(Candidate::available).reversed())
            .thenComparingLong(Candidate::id);

    /**
     * Splits {@code need} OP over the candidates. The best usable Primary sends first; only one Primary is used. Backups
     * (in priority order) cover only what is still missing: the Primary is offline, empty or can't keep up. Without a
     * usable Primary the best Backup leads. Never asks a charger for more than its {@code available}; the sum never
     * exceeds {@code need}. The same charger appearing twice (two copies of a card in one charger) is used once.
     */
    public static List<Allocation> select(List<Candidate> candidates, long need) {
        List<Allocation> out = new ArrayList<>();
        if (need <= 0) return out;
        List<Candidate> sorted = new ArrayList<>(candidates);
        sorted.sort(ORDER);
        long left = need;
        boolean primaryUsed = false;
        List<Long> used = new ArrayList<>();
        for (Candidate c : sorted) {
            if (left <= 0) break;
            if (!c.usable() || used.contains(c.id())) continue;
            if (c.primary()) {
                if (primaryUsed) continue;
                primaryUsed = true;
            }
            long take = Math.min(left, c.available());
            out.add(new Allocation(c.id(), take, c.primary()));
            used.add(c.id());
            left -= take;
        }
        return out;
    }

    /** "No charger": lead value when nothing sends. Charger ids are hashes and may be negative, so not -1. */
    public static final long NONE = Long.MIN_VALUE;

    /** The charger the player page shows as "charging you now": the first allocation (the lead), or {@link #NONE}. */
    public static long lead(List<Allocation> allocations) {
        return allocations.isEmpty() ? NONE : allocations.get(0).id();
    }

    /**
     * #167: failover alerts go through the shared alerts ({@code ui.AlertSender}): chat and toast to the player whose
     * charging switched ({@link Alerts#DEFAULT}), chat only to a charger's owner (config {@code alertChargerOwner}).
     */
    public static final int FAILOVER_ALERTS = Alerts.DEFAULT, OWNER_ALERTS = Alerts.Channel.CHAT.bit;

    /** Failover alert (#45) to send when the lead charger changes. */
    public enum Switch { NONE, TO_BACKUP, TO_PRIMARY, LOST }

    /**
     * Compares last tick's lead with this tick's. Alerts only when the player actually loses their Primary (switches to
     * a backup), gets it back, or loses every charger while still needing power.
     */
    public static Switch failover(long before, boolean beforePrimary, long now, boolean nowPrimary, boolean stillNeeds) {
        if (before == now) return Switch.NONE;
        if (now == NONE) return before != NONE && stillNeeds ? Switch.LOST : Switch.NONE;
        if (before == NONE) return Switch.NONE; // started charging: not a failover
        if (beforePrimary && !nowPrimary) return Switch.TO_BACKUP;
        if (!beforePrimary && nowPrimary) return Switch.TO_PRIMARY;
        return Switch.NONE;
    }

    // ------------------------------------------------------------------ fees + upkeep (#51)

    /**
     * OP a source pays to deliver {@code delivered} OP with a fee of {@code feePercent} (rounded up, so a fee never rounds
     * to free). 0 delivered costs 0.
     */
    public static long cost(long delivered, double feePercent) {
        if (delivered <= 0) return 0;
        double c = delivered * (1 + Math.max(0, feePercent) / 100D);
        return c >= Long.MAX_VALUE ? Long.MAX_VALUE : (long) Math.ceil(c - 1e-9);
    }

    /** Largest delivery a source holding {@code stored} OP can pay for at {@code feePercent}. Inverse of {@link #cost}. */
    public static long affordable(long stored, double feePercent) {
        if (stored <= 0) return 0;
        long d = (long) Math.floor(stored / (1 + Math.max(0, feePercent) / 100D));
        while (d > 0 && cost(d, feePercent) > stored) d--;
        while (cost(d + 1, feePercent) <= stored) d++; // floating point can land one short
        return d;
    }

    /** Upkeep a charger pays per tick: a flat amount per paired card whose owner is online, paused or not. */
    public static long upkeep(int activeCards, long perCard) {
        return activeCards <= 0 || perCard <= 0 ? 0 : activeCards * perCard;
    }

    /** Fee (percent) of one delivery: the charger fee, plus the Dimensional surcharge across dimensions. */
    public static double feePercent(double chargerFee, double dimensionalFee, boolean crossDimension) {
        return chargerFee + (crossDimension ? dimensionalFee : 0);
    }

    /**
     * Fee models (#108). {@link #FEE_RIFT} (default): one rule with the Rift channels. Every hop of power pays the Rift fee
     * for that hop with the "playerCharge" purpose: power from the charger's own buffer pays the hop charger to player
     * (next door, or across dimensions), power drawn live from a channel pays the channel's fee to the charger plus, for
     * a player in another dimension, the cross-dimension hop. {@link #FEE_FLAT}: the old flat percent (10%, +15% across
     * dimensions), kept as a config choice.
     */
    public static final int FEE_RIFT = 0, FEE_FLAT = 1;

    /** The Rift fee (percent) of one hop from a charger of {@code tier} to a player next door or in another dimension. */
    public static double riftHopFee(dev.restjack.draconicascension.rift.RiftLogic.Tuning t, int tier, boolean crossDimension, int purpose) {
        var here = new dev.restjack.draconicascension.rift.RiftLogic.End("here", 0, 0, 0, tier, false);
        var there = crossDimension ? new dev.restjack.draconicascension.rift.RiftLogic.End("there", 0, 0, 0, tier, false) : here;
        return dev.restjack.draconicascension.rift.RiftLogic.feePct(t, here, there, purpose, false);
    }

    /** Fee (percent) on power from the charger's own buffer, by {@code model}. {@code riftSame} / {@code riftCross}: {@link #riftHopFee}. */
    public static double bufferFee(int model, double chargerFee, double dimensionalFee, double riftSame, double riftCross, boolean crossDimension) {
        if (model == FEE_FLAT) return feePercent(chargerFee, dimensionalFee, crossDimension);
        return crossDimension ? riftCross : riftSame;
    }

    /** Extra fee (percent) on power drawn live from a channel, on top of the channel's own fee: only across dimensions. */
    public static double channelExtra(int model, double dimensionalFee, double riftCross, boolean crossDimension) {
        if (!crossDimension) return 0;
        return model == FEE_FLAT ? dimensionalFee : riftCross;
    }

    // ------------------------------------------------------------------ item slots (#108, built on DE's Energy Transfuser)

    /** Item slots: four, each set to charge or discharge, like DE's Energy Transfuser. */
    public static final int SLOTS = 4;
    public static final int MODE_CHARGE = 0, MODE_DISCHARGE = 1;
    /** A new charger: the left two charge, the right two discharge (batteries in). */
    public static final int[] DEFAULT_MODES = {MODE_CHARGE, MODE_CHARGE, MODE_DISCHARGE, MODE_DISCHARGE};
    /** Before #108: slot 0 charged an item, slot 1 took a battery. */
    public static final int OLD_CHARGE_SLOT = 0, OLD_BATTERY_SLOT = 1;

    public static int[] defaultModes() {
        return DEFAULT_MODES.clone();
    }

    /** A saved mode list: 4 values of 0 / 1; anything else (missing, broken) loads as the default. */
    public static int[] readModes(int[] saved) {
        int[] m = defaultModes();
        if (saved == null) return m;
        for (int i = 0; i < Math.min(SLOTS, saved.length); i++) m[i] = saved[i] == MODE_DISCHARGE ? MODE_DISCHARGE : MODE_CHARGE;
        return m;
    }

    /** Slots in {@code mode}, left to right: where an old save's item of that kind goes. */
    public static List<Integer> slotsIn(int[] modes, int mode) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < modes.length; i++) if (modes[i] == mode) out.add(i);
        return out;
    }

    /** Which mode an item in an old slot keeps: the old battery slot discharges, the old charge slot charges. */
    public static int oldSlotMode(int oldSlot) {
        return oldSlot == OLD_BATTERY_SLOT ? MODE_DISCHARGE : MODE_CHARGE;
    }

    // ------------------------------------------------------------------ what to charge (#46)

    /** Inventory groups on the player page. Bit = 1 << ordinal in {@link Settings#groups}. */
    public enum Group { ARMOR, CURIOS, OFFHAND, HOTBAR, MAIN }

    /** Charging orders offered on the page (#46 "Charging order, including Curios first"). */
    public static final Group[][] ORDERS = {
            {Group.ARMOR, Group.CURIOS, Group.OFFHAND, Group.HOTBAR, Group.MAIN},
            {Group.CURIOS, Group.ARMOR, Group.OFFHAND, Group.HOTBAR, Group.MAIN},
            {Group.HOTBAR, Group.OFFHAND, Group.ARMOR, Group.CURIOS, Group.MAIN},
            {Group.MAIN, Group.HOTBAR, Group.OFFHAND, Group.ARMOR, Group.CURIOS}};
    public static final String[] ORDER_KEYS = {"armor", "curios", "held", "main"};
    public static final int ALL_GROUPS = (1 << Group.values().length) - 1;

    /**
     * A player's charging page settings. {@code pins}: slot keys ({@link #key}); when not empty only pinned slots charge.
     * {@code below}: only charge items under this fill percent (100 = always). {@code generation}: card revocation
     * counter (#43).
     */
    public record Settings(int groups, int order, int below, boolean skipBatteries, boolean paused, List<Integer> pins, int generation) {
        public static final Settings DEFAULT = new Settings(ALL_GROUPS, 0, 100, true, false, List.of(), 0);

        public boolean on(Group g) {
            return (groups & (1 << g.ordinal())) != 0;
        }

        public Settings withGroups(int v) { return new Settings(v & ALL_GROUPS, order, below, skipBatteries, paused, pins, generation); }
        public Settings withOrder(int v) { return new Settings(groups, Math.floorMod(v, ORDERS.length), below, skipBatteries, paused, pins, generation); }
        public Settings withBelow(int v) { return new Settings(groups, order, Math.max(1, Math.min(100, v)), skipBatteries, paused, pins, generation); }
        public Settings withSkipBatteries(boolean v) { return new Settings(groups, order, below, v, paused, pins, generation); }
        public Settings withPaused(boolean v) { return new Settings(groups, order, below, skipBatteries, v, pins, generation); }
        public Settings withPins(List<Integer> v) { return new Settings(groups, order, below, skipBatteries, paused, List.copyOf(v), generation); }
        public Settings withGeneration(int v) { return new Settings(groups, order, below, skipBatteries, paused, pins, v); }
    }

    /** Most pinned slots kept (the whole player inventory plus a generous Curios allowance). */
    public static final int MAX_PINS = 128;

    /** Slot key: group in the high byte, index in the group below (stable across sessions, saved in pins). */
    public static int key(Group g, int index) {
        return (g.ordinal() << 16) | (index & 0xFFFF);
    }

    public static Group groupOf(int key) {
        int g = key >>> 16;
        return g >= 0 && g < Group.values().length ? Group.values()[g] : Group.MAIN;
    }

    public static int indexOf(int key) {
        return key & 0xFFFF;
    }

    /** One energy item the player carries. {@code room} = how much more it takes this tick (its own input limit). */
    public record Item(int key, long stored, long capacity, long room, boolean battery) {}

    /**
     * Items to charge, in charging order: group switches, pins, battery skip (when on, or forced by the server), and the
     * "below X%" rule (an item at or above X% waits until it drops). Items within a group keep inventory order.
     */
    public static List<Item> targets(List<Item> items, Settings s, boolean serverForcesSkip) {
        List<Item> out = new ArrayList<>();
        if (s.paused()) return out;
        boolean skip = s.skipBatteries() || serverForcesSkip;
        Group[] order = ORDERS[Math.floorMod(s.order(), ORDERS.length)];
        for (Group g : order) {
            if (!s.on(g)) continue;
            for (Item it : items) {
                if (groupOf(it.key()) != g || it.room() <= 0 || it.capacity() <= 0) continue;
                if (!s.pins().isEmpty() && !s.pins().contains(it.key())) continue;
                if (skip && it.battery()) continue;
                if (s.below() < 100 && fillPercent(it.stored(), it.capacity()) >= s.below()) continue;
                out.add(it);
            }
        }
        return out;
    }

    public static double fillPercent(long stored, long capacity) {
        return capacity <= 0 ? 100 : 100D * stored / capacity;
    }

    /** Total this tick: what the targets take, capped by {@code cap} (the per-player rate limit / module limit). */
    public static long need(List<Item> targets, long cap) {
        long sum = 0;
        for (Item it : targets) {
            sum += it.room();
            if (sum >= cap || sum < 0) return cap;
        }
        return Math.min(sum, cap);
    }

    // ------------------------------------------------------------------ cards (#42, #43)

    /**
     * A card is valid while its revocation generation matches its owner's. "Revoke all my cards" bumps the owner's
     * generation, which turns every card bound before it off at once.
     */
    public static boolean cardValid(int cardGeneration, int ownerGeneration) {
        return cardGeneration == ownerGeneration;
    }

    /** Shown as "Code A1B2-C3D4" so a player can tell their cards apart. */
    public static String codeText(long code) {
        String h = String.format(Locale.ROOT, "%08X", (int) (code ^ (code >>> 32)));
        return h.substring(0, 4) + "-" + h.substring(4);
    }

    // ------------------------------------------------------------------ owner controls (#50)

    /** Who a charger charges (pad, area and paired cards): only its owner, its owner's team too, or anyone. */
    public static final int ACCEPT_OWNER = 0, ACCEPT_TEAM = 1, ACCEPT_ANYONE = 2;

    public static boolean accepts(int mode, boolean isOwner, boolean sameTeam) {
        // issue #14: the modes are the shared scopes (0 Personal, 1 Team, 2 Public); an unknown mode is Personal as before
        if (mode < ACCEPT_OWNER || mode > ACCEPT_ANYONE) mode = ACCEPT_OWNER;
        return dev.restjack.draconicascension.team.TeamRules.allows(dev.restjack.draconicascension.team.TeamRules.Scope.of(mode), false, isOwner, sameTeam);
    }

    /** Failover priority of a paired card, 0 to 9: higher numbers are tried first (#149). */
    public static final int MAX_PRIORITY = 9;

    public static int clampPriority(int v) {
        return Math.max(0, Math.min(MAX_PRIORITY, v));
    }

    // ------------------------------------------------------------------ state words (#179, the #102 rule)

    /**
     * The shared state of a charger row on the player's Charging page ({@code ChargeService.Status} name, "ACTIVE"):
     * charging is working; standby, offline, no power and too far wait on something; no card and refused are stopped.
     * The page draws the word with the state's icon in front.
     */
    public static StatusState pageState(String status) {
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "ACTIVE" -> StatusState.WORKING;
            case "STANDBY", "OFFLINE", "NO_POWER", "OUT_OF_RANGE" -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    /**
     * #210: a charger on standby is ready and has nothing wrong (another charger leads, or nothing needs power), so its row
     * on the Charging page shows a grey idle mark instead of the waiting hourglass that offline, no power and too far
     * use. {@link #pageState} still counts it as waiting where one state is needed.
     */
    public static boolean pageIdle(String status) {
        return status.equalsIgnoreCase("STANDBY");
    }

    /**
     * #210: the Charging page's status box state while the player has paused charging: waiting (amber hourglass), not
     * stopped; nothing is wrong and one click resumes it.
     */
    public static final StatusState PAUSED = StatusState.WAITING;

    /**
     * The shared state of a paired card row on the Charger screen ("charging", "ready", "away", "offline", "refused"):
     * charging is working; ready, away and offline wait; refused is stopped.
     */
    public static StatusState cardState(String card) {
        return switch (card) {
            case "charging" -> StatusState.WORKING;
            case "ready", "away", "offline" -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }
}
