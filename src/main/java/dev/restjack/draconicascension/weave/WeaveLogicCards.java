package dev.restjack.draconicascension.weave;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.Features;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * #670: a Weave I/O's logic slots (the cards and their state, {@link WeaveGates}): putting a card in and taking it out,
 * the Logic view's clicks, save and load, and the network pass over every I/O's cards ({@link #pass}). Feature switch
 * {@code weaveLogic} (off by default): off, the recipe is gone, no card goes in, and cards already in give nothing
 * (their outputs read 0; they stay in and keep their state).
 */
public final class WeaveLogicCards {
    private final WeaveTile tile;
    /** The cards in slot order (no holes: a card taken out closes up the list). Saved with their state. */
    final List<WeaveGates.Card> cards = new ArrayList<>();
    /** The tick the next card wants to run by itself (a Timer's turn, a held card), or -1. Not saved: worked out by each pass. */
    long wake = -1;
    /** The switch as the last pass saw it (a change starts a new pass). */
    boolean seenOn;

    WeaveLogicCards(WeaveTile tile) {
        this.tile = tile;
    }

    /** Logic slots here: a Weave I/O's tier number; a Relay and a Tap have none. */
    int slots() {
        return tile.io && !tile.tap ? WeaveGates.slots(tile.tier) : 0;
    }

    // ------------------------------------------------------------------ the switch

    static final String FEATURE = Features.WEAVE_LOGIC;
    /** GameTests only, null in play: the switch for the length of {@link #withSwitchForTest} (never the shared config). */
    private static Boolean testSwitch;
    private static int testHolds;

    /** GameTests: runs {@code body} with the switch {@code on} or off, then lets the config decide again. */
    public static void withSwitchForTest(boolean on, Runnable body) {
        Boolean before = testSwitch;
        testSwitch = on;
        try {
            body.run();
        } finally {
            testSwitch = before;
        }
    }

    /** GameTests that span ticks: while any holds it, the switch reads on (never the shared config). */
    public static void holdOnForTest() {
        testHolds++;
    }

    public static void releaseForTest() {
        testHolds = Math.max(0, testHolds - 1);
    }

    /** The {@code weaveLogic} switch (off while the common config is not loaded). */
    public static boolean enabled() {
        Boolean t = testSwitch;
        if (t != null) return t;
        if (testHolds > 0) return true;
        var v = Config.featureValue(FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    // ------------------------------------------------------------------ the network pass

    /**
     * Runs every logic card of the network {@code net} on {@code ch} (the colours from its In sides and threads), in a
     * fixed order: by the I/O's position, then slot. True when the network should run again next tick (a loop, or a
     * card that feeds one before it). Each I/O with cards works out its next wake-up and saves its state.
     */
    static boolean pass(List<WeaveTile> net, int[] ch, long now) {
        List<WeaveTile> withCards = new ArrayList<>();
        for (WeaveTile t : net) if (!t.logic.cards.isEmpty()) withCards.add(t);
        if (withCards.isEmpty()) return false;
        withCards.sort(Comparator.comparingLong(t -> t.getBlockPos().asLong()));
        List<WeaveGates.Card> all = new ArrayList<>();
        for (WeaveTile t : withCards) all.addAll(t.logic.cards);
        boolean on = enabled(), again = false;
        if (on) again = WeaveGates.pass(all, ch, now, WeaveConfig.logicCap(), withCards.getFirst().tuning().clockLimit());
        else WeaveGates.off(all);
        for (WeaveTile t : withCards) {
            WeaveLogicCards l = t.logic;
            l.seenOn = on;
            long w = -1;
            if (on) for (WeaveGates.Card c : l.cards) {
                long x = WeaveGates.nextWake(c.s, c.st, now);
                if (x >= 0 && (w < 0 || x < w)) w = x;
            }
            l.wake = w;
            t.setChanged(); // counts, latches and timers are saved
        }
        return again;
    }

    /** A Timer's turn or a held card's next second has come, or the switch changed: the network needs a pass. */
    boolean due(long now) {
        if (cards.isEmpty()) return false;
        return wake >= 0 && now >= wake || (now + tile.getBlockPos().asLong()) % 20 == 0 && enabled() != seenOn;
    }

    // ------------------------------------------------------------------ in and out

    /** Right-click with a card: it goes into the next free slot (one card of the stack). */
    void insert(ItemStack held, ServerPlayer p) {
        if (!tile.mayEdit(p)) {
            TeamAccess.tellBlocked(p, tile.ownerName);
            return;
        }
        if (!enabled()) {
            tile.tell(p, "logic.off", Feedback.Kind.FAIL);
            return;
        }
        if (slots() == 0) {
            tile.tell(p, "logic.none", Feedback.Kind.FAIL);
            return;
        }
        if (cards.size() >= slots()) {
            tile.tell(p, "logic.full", Feedback.Kind.FAIL, slots());
            return;
        }
        WeaveGates.Settings from = WeaveLogicCardItem.settings(held);
        WeaveGates.Settings s = fitted(from);
        cards.add(new WeaveGates.Card(s));
        if (!p.getAbilities().instabuild) held.shrink(1);
        tile.changed();
        tile.sound(true);
        tile.tell(p, s.equals(from) ? "logic.added" : "logic.added_moved", s.equals(from) ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, WeaveLogicCardItem.gateName(s.gate()), cards.size(), slots());
    }

    /**
     * #685: a card's settings fitted to this I/O's tier: a colour the tier can't use moves to one it can, the network's
     * free colours first (as a design or a copied thread does).
     */
    private WeaveGates.Settings fitted(WeaveGates.Settings s) {
        WeaveLogic.Tuning u = tile.tuning();
        java.util.function.IntPredicate allowed = c -> WeaveLogic.colourAllowed(u, tile.tier, c);
        if (allowed.test(s.a()) && (s.b() < 0 || allowed.test(s.b())) && allowed.test(s.out())) return s;
        int used = 0;
        for (WeaveTile t : tile.getLevel() instanceof net.minecraft.server.level.ServerLevel ? WeaveNet.collect(tile) : List.of(tile))
            used |= t.cardMask() | t.portMask();
        for (int c : new int[]{s.a(), s.b(), s.out()}) if (c >= 0 && allowed.test(c)) used |= 1 << c;
        return WeaveGates.fit(s, allowed, WeaveGates.spare(u.colours()[WeaveLogic.tier(tile.tier)], used));
    }

    /** The card in slot {@code k} as an item, with its settings (its state stays behind). */
    static ItemStack item(WeaveGates.Card c) {
        ItemStack it = new ItemStack(Weave.LOGIC_CARD.get());
        WeaveLogicCardItem.setSettings(it, c.s);
        return it;
    }

    /** Take card {@code k} out into the player's inventory (dropped at their feet when it is full). */
    void take(int k, ServerPlayer p) {
        if (k < 0 || k >= cards.size()) return;
        ItemStack it = item(cards.remove(k));
        if (!p.getInventory().add(it)) p.drop(it, false);
        tile.changed();
        tile.sound(false);
    }

    /** The I/O is broken: every card drops with its settings. */
    void dropAll() {
        for (WeaveGates.Card c : cards) Block.popResource(tile.getLevel(), tile.getBlockPos(), item(c));
        cards.clear();
    }

    // ------------------------------------------------------------------ the Logic view's clicks

    /**
     * Card {@code i}: {@code ggate} steps its gate by {@code d}; {@code ga}, {@code gb}, {@code gout} pick a colour
     * ({@code c}, else a step by {@code d}; B steps through "none" when the gate may leave it empty); {@code gn} steps
     * the number (Shift: by 10, a Timer by 20); {@code gop} steps the Compare op; {@code gtake} takes it out. #685: the
     * card is named by its id ({@code id}), not its slot, so a click after another player's change can't hit another
     * card; an id that is gone is dropped.
     */
    void action(ServerPlayer p, String a, JsonObject msg, int d, boolean big) {
        int id = msg.has("id") ? msg.get("id").getAsInt() : -1;
        int i = -1;
        for (int k = 0; k < cards.size(); k++) if (cards.get(k).id == id) i = k;
        if (i < 0) return;
        if (a.equals("gtake")) {
            take(i, p);
            return;
        }
        WeaveGates.Card c = cards.get(i);
        WeaveGates.Settings s = c.s;
        WeaveLogic.Tuning u = tile.tuning();
        switch (a) {
            case "ggate" -> {
                WeaveGates.Gate[] all = WeaveGates.Gate.values();
                s = s.withGate(all[Math.floorMod(s.gate().ordinal() + d, all.length)]);
            }
            case "ga" -> s = s.withA(colour(msg, s.a(), d, false, u));
            case "gout" -> s = s.withOut(colour(msg, s.out(), d, false, u));
            case "gb" -> {
                if (!s.gate().usesB()) return;
                s = s.withB(colour(msg, s.b(), d, s.gate().bOptional(), u));
            }
            case "gn" -> {
                if (!s.gate().hasNumber()) return;
                int step = big ? (s.gate() == WeaveGates.Gate.TIMER ? 20 : 10) : 1;
                s = s.withNumber(s.n() + d * step);
            }
            case "gop" -> {
                if (s.gate() != WeaveGates.Gate.COMPARE) return;
                s = s.withOp(s.op() + d);
            }
            default -> {
                return;
            }
        }
        if (s.equals(c.s)) return;
        if (s.gate() != c.s.gate()) c.st.reset(); // a new gate starts afresh; other changes keep the count, latch and timer
        c.s = s;
        tile.changed();
    }

    /** A picked colour ({@code c}, or a step by {@code d} through this tier's colours, and "none" when {@code none} is allowed). */
    private int colour(JsonObject msg, int now, int d, boolean none, WeaveLogic.Tuning u) {
        if (msg.has("c")) {
            int c = msg.get("c").getAsInt();
            if (c == WeaveGates.NONE && none) return c;
            return WeaveLogic.colourAllowed(u, tile.tier, c) ? c : now;
        }
        int n = Math.max(1, u.colours()[WeaveLogic.tier(tile.tier)]);
        if (!none) return WeaveLogic.nextColour(u, tile.tier, now < 0 ? WeaveLogic.ORDER[0] : now, d);
        // with "none": none, then the colours in order, then none again
        int at = now < 0 ? -1 : Math.min(Math.max(0, WeaveLogic.slotOf(now)), n - 1);
        int next = Math.floorMod(at + 1 + d, n + 1) - 1;
        return next < 0 ? WeaveGates.NONE : WeaveLogic.ORDER[next];
    }

    // ------------------------------------------------------------------ what others see

    /** The colours the cards use (the jewels, the free-colour pick). */
    int mask() {
        int m = 0;
        for (WeaveGates.Card c : cards) m |= c.s.mask();
        return m;
    }

    /** #188: the strands: a card's inputs take their colours from the network, its output gives one. */
    void ends(List<WeaveLinkChannels.End> l) {
        for (WeaveGates.Card c : cards) {
            l.add(new WeaveLinkChannels.End(WeaveSides.REDSTONE, c.s.a(), false));
            if (c.s.b() >= 0) l.add(new WeaveLinkChannels.End(WeaveSides.REDSTONE, c.s.b(), false));
            l.add(new WeaveLinkChannels.End(WeaveSides.REDSTONE, c.s.out(), true));
        }
    }

    /** One card's state word for the screen and Jade: 0 runs, 1 held by the clock guard, 2 over the cap, 3 the switch is off. */
    int stateCode(WeaveGates.Card c) {
        if (!enabled()) return 3;
        if (c.st.capped) return 2;
        return c.st.held ? 1 : 0;
    }

    /** The screen's Logic view: the slots and each card's settings and state. */
    void screen(JsonObject o) {
        o.addProperty("gslots", slots());
        o.addProperty("gon", enabled());
        o.addProperty("gcap", WeaveConfig.logicCap());
        JsonArray l = new JsonArray();
        long now = tile.getLevel().getGameTime();
        for (WeaveGates.Card c : cards) {
            JsonObject j = new JsonObject();
            j.addProperty("id", c.id); // #685: clicks name the card by it
            j.addProperty("g", c.s.gate().id());
            j.addProperty("a", c.s.a());
            j.addProperty("b", c.s.b());
            j.addProperty("o", c.s.out());
            j.addProperty("n", c.s.n());
            j.addProperty("op", c.s.op());
            j.addProperty("va", c.st.readA);
            j.addProperty("vb", c.st.readB);
            j.addProperty("v", c.st.output);
            j.addProperty("cnt", c.st.count);
            j.addProperty("lt", c.st.latch);
            j.addProperty("next", c.s.gate() == WeaveGates.Gate.TIMER && c.st.start >= 0 ? WeaveGates.timerNext(c.s.n(), c.st.start, now) - now : -1);
            j.addProperty("state", stateCode(c));
            l.add(j);
        }
        o.add("lg", l);
    }

    /** Jade: per card {gate, a, b, out, n, op, readA, readB, output, count, state}. */
    int[] jade() {
        int[] r = new int[cards.size() * 11];
        for (int k = 0; k < cards.size(); k++) {
            WeaveGates.Card c = cards.get(k);
            int[] v = {c.s.gate().ordinal(), c.s.a(), c.s.b(), c.s.out(), c.s.n(), c.s.op(), c.st.readA, c.st.readB, c.st.output, c.st.count, stateCode(c)};
            System.arraycopy(v, 0, r, k * 11, 11);
        }
        return r;
    }

    // ------------------------------------------------------------------ save

    static CompoundTag save(WeaveGates.Settings s, CompoundTag t) {
        t.putString("g", s.gate().id());
        t.putInt("a", s.a());
        t.putInt("b", s.b());
        t.putInt("o", s.out());
        t.putInt("n", s.n());
        t.putInt("op", s.op());
        return t;
    }

    static WeaveGates.Settings load(CompoundTag t) {
        WeaveGates.Gate g = WeaveGates.Gate.byId(t.getStringOr("g", "and"));
        WeaveGates.Settings d = WeaveGates.Settings.DEFAULT;
        return new WeaveGates.Settings(g, t.getIntOr("a", d.a()), t.getIntOr("b", d.b()), t.getIntOr("o", d.out()),
                t.getIntOr("n", WeaveGates.defaultNumber(g)), t.getIntOr("op", d.op()));
    }

    /** Into the crystal's save ("lg"; no cards: no key). */
    void write(CompoundTag t) {
        if (cards.isEmpty()) return;
        ListTag l = new ListTag();
        for (WeaveGates.Card c : cards) {
            CompoundTag e = save(c.s, new CompoundTag());
            WeaveGates.State st = c.st;
            e.putIntArray("st", new int[]{st.output, st.count, st.lastA ? 1 : 0, st.latch ? 1 : 0, st.readA, st.readB});
            e.putLong("t0", st.start);
            l.add(e);
        }
        t.put("lg", l);
    }

    void read(CompoundTag t) {
        cards.clear();
        wake = -1;
        t.getList("lg").ifPresent(l -> {
            for (int i = 0; i < l.size(); i++) {
                CompoundTag e = l.getCompoundOrEmpty(i);
                WeaveGates.Card c = new WeaveGates.Card(load(e));
                int[] st = e.getIntArray("st").orElse(new int[0]);
                if (st.length == 6) {
                    c.st.output = st[0] > 0 ? WeaveGates.ON : 0;
                    c.st.count = Math.clamp(st[1], 0, WeaveGates.COUNT_MAX);
                    c.st.lastA = st[2] != 0;
                    c.st.latch = st[3] != 0;
                    c.st.readA = Math.clamp(st[4], 0, 15);
                    c.st.readB = Math.clamp(st[5], 0, 15);
                }
                c.st.start = e.getLongOr("t0", -1);
                cards.add(c);
            }
        });
    }
}
