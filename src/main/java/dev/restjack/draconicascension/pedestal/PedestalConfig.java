package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.pedestal.PedestalLogic.TIER_NAMES;

/** config/draconicascension-common.toml. Changes apply when the file is saved, also while running (ticketRadius too since #165). */
public final class PedestalConfig {
    private PedestalConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue[] SPOTS = new ModConfigSpec.IntValue[4], WIDTH = new ModConfigSpec.IntValue[4],
            OPEN_TICKS = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.BooleanValue[] CROSS_DIM = new ModConfigSpec.BooleanValue[4];
    private static final ModConfigSpec.IntValue HEIGHT, RING_RADIUS, LOAD_TIMEOUT, LANDING_RADIUS, MAX_FALL, TICKET_RADIUS, TICKET_LINGER,
            PET_RADIUS, LEASH_RADIUS, ARRIVAL_COOLDOWN, MAX_POINTS, MAX_CHUNKS_SERVER, MAX_CHUNKS_PLAYER;
    private static final ModConfigSpec.LongValue HOLD_OPEN, OPENING, PER_BLOCK, BUFFER, CAPACITOR_FEED, RIFT_FEED;
    private static final ModConfigSpec.DoubleValue CROSS_DIM_MULT;
    private static final ModConfigSpec.BooleanValue BRING_PETS, ALLOW_MOBS, RESPECT_WARDS, RESPECT_CLAIMS;
    private static final ModConfigSpec.EnumValue<Access> DEFAULT_ACCESS;

    public enum Access { PRIVATE, TEAM, PUBLIC }

    // [portalTablet] (job 07): the Portal Tablet, per tier and shared
    private static final ModConfigSpec.IntValue[] T_ACTIVE = new ModConfigSpec.IntValue[4], T_PORTALS = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.LongValue[] T_CAPACITY = new ModConfigSpec.LongValue[4];
    private static final ModConfigSpec.BooleanValue[] T_CROSS = new ModConfigSpec.BooleanValue[4], T_RECALL = new ModConfigSpec.BooleanValue[4],
            T_PARTY = new ModConfigSpec.BooleanValue[4];
    private static final ModConfigSpec.BooleanValue T_ENABLED;
    private static final ModConfigSpec.IntValue T_COOLDOWN, T_OPEN, T_PARTY_OPEN, T_WIDTH, T_HEIGHT, T_PARTY_WIDTH, T_PARTY_HEIGHT, T_DISTANCE,
            T_RECEIVE_DIV, T_MAX_POINTS, T_AUTOSYNC;
    private static final ModConfigSpec.DoubleValue T_PARTY_COST;

    static {
        PedestalLogic.Tuning d = PedestalLogic.Tuning.DEFAULT;
        B.comment("Portal Pedestal: opens walk-through portals to saved points, on a circle around it.", ConfigFiles.LIVE).push("portalPedestal"); // "pedestal" before #165 (ConfigMove.RENAMES)
        ENABLED = B.comment("Master switch: when false, no pedestal opens portals.").define("enabled", true);

        B.comment("Spots and portals, per tier.").push("portals");
        for (int t = 0; t < 4; t++) {
            B.push(TIER_NAMES[t]);
            SPOTS[t] = B.comment("Portal spots on the circle (how many points can be on a spot at once). Spot i stands at 360*i/spots degrees, clockwise from the front.").defineInRange("spots", d.spots()[t], 1, PedestalLogic.MAX_SPOTS);
            WIDTH[t] = B.comment("Portal width, blocks, before the 1-4 px trim at each end. When the portals would overlap on the circle, they get a bigger trim, then one block narrower, then the old square ring is used.").defineInRange("width", d.width()[t], 1, 5);
            CROSS_DIM[t] = B.comment("May open portals to another dimension.").define("crossDimension", d.crossDimension()[t]);
            OPEN_TICKS[t] = B.comment("How long a portal stays open, ticks (20 = 1 s), unless held open.").defineInRange("openTicks", d.openTicks()[t], 20, 72_000);
            B.pop();
        }
        HEIGHT = B.comment("Portal height, blocks (rows of trigger cells).").defineInRange("height", d.height(), 2, 5);
        RING_RADIUS = B.comment("Radius of the circle of portals, blocks.").defineInRange("ringRadius", d.ringRadius(), 2, 8);
        B.pop();

        B.comment("Costs, OP.").push("costs");
        HOLD_OPEN = B.comment("Holding a portal open, OP per tick per portal.").defineInRange("holdOpenPerTick", d.holdOpenPerTick(), 0L, 1_000_000_000L);
        OPENING = B.comment("Opening a portal: base cost, OP.").defineInRange("openingCost", d.openingCost(), 0L, 1_000_000_000_000L);
        PER_BLOCK = B.comment("Opening a portal: extra OP per block of distance.").defineInRange("perBlock", d.perBlock(), 0L, 1_000_000L);
        CROSS_DIM_MULT = B.comment("Opening cost multiplier to another dimension.").defineInRange("crossDimensionMultiplier", d.crossDimMultiplier(), 1.0, 1000.0);
        B.pop();

        B.comment("Power.").push("power");
        BUFFER = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer(), 1L, Long.MAX_VALUE / 4);
        CAPACITOR_FEED = B.comment("Most OP per tick taken from the capacitor slot.").defineInRange("capacitorFeed", d.capacitorFeed(), 0L, Long.MAX_VALUE / 4);
        RIFT_FEED = B.comment("Most OP per tick drawn from the Rift channel.").defineInRange("riftFeed", d.riftFeed(), 0L, Long.MAX_VALUE / 4);
        B.pop();

        B.comment("Loading the far side and landing safely.").push("loading");
        LOAD_TIMEOUT = B.comment("Give up (and refund) when the far side is not loaded after this many ticks.").defineInRange("loadTimeout", d.loadTimeout(), 20, 6_000);
        LANDING_RADIUS = B.comment("How far from a point to look for a safe place to land, blocks.").defineInRange("landingSearchRadius", d.landingSearchRadius(), 0, 16);
        MAX_FALL = B.comment("Highest drop allowed onto the landing, blocks.").defineInRange("maxSafeFall", d.maxSafeFall(), 0, 16);
        // #165: a portal keeps the radius it opened with and frees those chunks, so a change applies to new portals at once
        TICKET_RADIUS = B.comment("Chunks loaded around the destination while a portal loads or is open (1 = 3x3). Portals already open keep theirs.")
                .defineInRange("ticketRadius", d.ticketRadius(), 0, 2);
        TICKET_LINGER = B.comment("Ticks the destination stays loaded after the portal closes.").defineInRange("ticketLinger", d.ticketLinger(), 0, 1_200);
        MAX_CHUNKS_SERVER = B.comment("Most chunks all pedestal and tablet portals may keep loaded at once, server-wide, counting the linger after a portal closes. 0 = no cap.")
                .defineInRange("maxLoadedChunksServer", PedestalLogic.MAX_CHUNKS_SERVER, 0, 100_000);
        MAX_CHUNKS_PLAYER = B.comment("Most chunks one player's portals may keep loaded at once (the player who opened it, else the pedestal's owner). 90 = 10 portals at ticketRadius 1 (one full Chaotic pedestal). 0 = no cap.")
                .defineInRange("maxLoadedChunksPerPlayer", PedestalLogic.MAX_CHUNKS_PER_PLAYER, 0, 100_000);
        B.pop();

        B.comment("Who goes through.").push("passengers");
        BRING_PETS = B.comment("A player's own tamed pets (not sitting) and leashed mobs go with them.").define("bringPets", d.bringPets());
        PET_RADIUS = B.comment("Pets within this many blocks go along.").defineInRange("petRadius", d.petRadius(), 0, 64);
        LEASH_RADIUS = B.comment("Leashed mobs within this many blocks go along.").defineInRange("leashRadius", d.leashRadius(), 0, 64);
        ALLOW_MOBS = B.comment("Mobs that walk into a portal on their own go through too.").define("allowMobs", d.allowMobs());
        ARRIVAL_COOLDOWN = B.comment("Ticks after arriving before a player can go through another pedestal portal.").defineInRange("arrivalCooldown", d.arrivalCooldown(), 0, 1_200);
        B.pop();

        B.comment("Rules.").push("rules");
        RESPECT_WARDS = B.comment("No portal into a ward with the player teleport lock whose owner is not on the opener's team.").define("respectWards", d.respectWards());
        RESPECT_CLAIMS = B.comment("No portal into a chunk claimed (FTB Chunks) by another team.").define("respectFtbClaims", d.respectFtbClaims());
        DEFAULT_ACCESS = B.comment("Who may use a new pedestal: PRIVATE, TEAM or PUBLIC. Placed pedestals keep their own.").defineEnum("defaultAccess", Access.TEAM);
        MAX_POINTS = B.comment("Most points per pedestal, 0 = unlimited.").defineInRange("maxPoints", d.maxPoints(), 0, 100_000);
        B.pop();

        B.pop();

        dev.restjack.draconicascension.tablet.TabletLogic.Tuning td = dev.restjack.draconicascension.tablet.TabletLogic.Tuning.DEFAULT;
        B.comment("Portal Tablet: a handheld pedestal. Opens a portal in front of you; costs as the pedestal's [costs].", ConfigFiles.LIVE).push("portalTablet"); // "tablet" before #165 (ConfigMove.RENAMES)
        T_ENABLED = B.comment("Master switch for tablet portals.").define("enabled", td.enabled());
        for (int t = 0; t < 4; t++) {
            B.push(TIER_NAMES[t]);
            T_ACTIVE[t] = B.comment("Points that can be active (opened) at once; 0 = unlimited. How many it can store is maxPoints.").defineInRange("activePoints", td.activePoints()[t], 0, 100_000);
            T_PORTALS[t] = B.comment("Portals open at once.").defineInRange("portalsAtOnce", td.portalsAtOnce()[t], 1, 10);
            T_CAPACITY[t] = B.comment("Charge, OP.").defineInRange("capacity", td.capacity()[t], 1L, Long.MAX_VALUE / 4);
            T_CROSS[t] = B.comment("May open portals to another dimension.").define("crossDimension", td.crossDimension()[t]);
            T_RECALL[t] = B.comment("Has Recall home.").define("recallHome", td.recallHome()[t]);
            T_PARTY[t] = B.comment("Has the party portal (your team may follow).").define("partyPortal", td.partyPortal()[t]);
            B.pop();
        }
        T_COOLDOWN = B.comment("Ticks after asking for a portal before the next one (300 = 15 s).").defineInRange("cooldownTicks", td.cooldownTicks(), 0, 72_000);
        T_OPEN = B.comment("How long a portal stays open, ticks.").defineInRange("openTicks", td.openTicks(), 20, 72_000);
        T_PARTY_OPEN = B.comment("How long a party portal stays open, ticks.").defineInRange("partyOpenTicks", td.partyOpenTicks(), 20, 72_000);
        T_PARTY_COST = B.comment("Party portal cost multiplier.").defineInRange("partyCostMultiplier", td.partyCostMultiplier(), 1.0, 100.0);
        T_WIDTH = B.comment("Portal width, blocks.").defineInRange("portalWidth", td.portalWidth(), 1, 3);
        T_HEIGHT = B.comment("Portal height, blocks.").defineInRange("portalHeight", td.portalHeight(), 2, 4);
        T_PARTY_WIDTH = B.comment("Party portal width, blocks.").defineInRange("partyWidth", td.partyWidth(), 1, 3);
        T_PARTY_HEIGHT = B.comment("Party portal height, blocks.").defineInRange("partyHeight", td.partyHeight(), 2, 4);
        T_DISTANCE = B.comment("Blocks in front of you for the first place tried.").defineInRange("portalDistance", td.portalDistance(), 1, 4);
        T_RECEIVE_DIV = B.comment("Charging rate: capacity / this, OP per tick at most (so at least this many ticks from empty to full).").defineInRange("receivePerTickDivisor", td.receivePerTickDivisor(), 1, 72_000);
        T_MAX_POINTS = B.comment("Most points per tablet, 0 = unlimited.").defineInRange("maxPoints", td.maxPoints(), 0, 100_000);
        T_AUTOSYNC = B.comment("Shortest gap between automatic syncs of one tablet, ticks.").defineInRange("autoSyncMinTicks", td.autoSyncMinTicks(), 0, 72_000);
        B.pop();
    }


    private static volatile dev.restjack.draconicascension.tablet.TabletLogic.Tuning tabletTuning = dev.restjack.draconicascension.tablet.TabletLogic.Tuning.DEFAULT;

    /** The tablet's numbers (job 07). On a client connected to another server: that server's numbers. */
    public static dev.restjack.draconicascension.tablet.TabletLogic.Tuning tablet() {
        var s = serverTablet;
        return s != null ? s : tabletTuning;
    }

    private static volatile PedestalLogic.Tuning tuning = PedestalLogic.Tuning.DEFAULT;

    /** On a client connected to another server: that server's numbers (TuningSync), else this game's own config. */
    public static PedestalLogic.Tuning tuning() {
        var s = serverTuning;
        return s != null ? s : tuning;
    }

    /** This game's own numbers, read from its own file (what TuningSync sends). */
    public static PedestalLogic.Tuning ownTuning() {
        return tuning;
    }

    public static dev.restjack.draconicascension.tablet.TabletLogic.Tuning ownTablet() {
        return tabletTuning;
    }

    // The server's numbers, set only on a client playing on another server (TuningSync); null = use our own.
    private static volatile PedestalLogic.Tuning serverTuning;
    private static volatile dev.restjack.draconicascension.tablet.TabletLogic.Tuning serverTablet;

    /** TuningSync: the server's numbers, or null twice to go back to our own (on disconnect). */
    public static void useServer(PedestalLogic.Tuning pedestal, dev.restjack.draconicascension.tablet.TabletLogic.Tuning tablet) {
        serverTuning = pedestal;
        serverTablet = tablet;
    }

    /** Server-wide chunk cap for portal tickets (audit M7), 0 = none. Server side only, not synced. */
    public static int maxChunksServer() {
        return ConfigFiles.COMMON.isLoaded() ? MAX_CHUNKS_SERVER.get() : PedestalLogic.MAX_CHUNKS_SERVER;
    }

    /** Per-player chunk cap for portal tickets (audit M7), 0 = none. */
    public static int maxChunksPerPlayer() {
        return ConfigFiles.COMMON.isLoaded() ? MAX_CHUNKS_PLAYER.get() : PedestalLogic.MAX_CHUNKS_PER_PLAYER;
    }

    public static boolean enabled() {
        return !ConfigFiles.COMMON.isLoaded() || ENABLED.get();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.COMMON) return;
        int[] spots = new int[4], width = new int[4], open = new int[4];
        boolean[] cross = new boolean[4];
        for (int t = 0; t < 4; t++) {
            spots[t] = SPOTS[t].get();
            width[t] = WIDTH[t].get();
            open[t] = OPEN_TICKS[t].get();
            cross[t] = CROSS_DIM[t].get();
        }
        tuning = new PedestalLogic.Tuning(spots, width, HEIGHT.get(), RING_RADIUS.get(), cross, open,
                HOLD_OPEN.get(), OPENING.get(), PER_BLOCK.get(), CROSS_DIM_MULT.get(),
                BUFFER.get(), CAPACITOR_FEED.get(), RIFT_FEED.get(),
                LOAD_TIMEOUT.get(), LANDING_RADIUS.get(), MAX_FALL.get(), TICKET_RADIUS.get(), TICKET_LINGER.get(),
                BRING_PETS.get(), PET_RADIUS.get(), LEASH_RADIUS.get(), ALLOW_MOBS.get(), ARRIVAL_COOLDOWN.get(),
                RESPECT_WARDS.get(), RESPECT_CLAIMS.get(), DEFAULT_ACCESS.get().ordinal(), MAX_POINTS.get());
        int[] act = new int[4], prt = new int[4];
        long[] cap = new long[4];
        boolean[] tc = new boolean[4], rec = new boolean[4], par = new boolean[4];
        for (int t = 0; t < 4; t++) {
            act[t] = T_ACTIVE[t].get();
            prt[t] = T_PORTALS[t].get();
            cap[t] = T_CAPACITY[t].get();
            tc[t] = T_CROSS[t].get();
            rec[t] = T_RECALL[t].get();
            par[t] = T_PARTY[t].get();
        }
        tabletTuning = new dev.restjack.draconicascension.tablet.TabletLogic.Tuning(act, prt, cap, tc, rec, par, T_ENABLED.get(),
                T_COOLDOWN.get(), T_OPEN.get(), T_PARTY_OPEN.get(), T_PARTY_COST.get(), T_WIDTH.get(), T_HEIGHT.get(),
                T_PARTY_WIDTH.get(), T_PARTY_HEIGHT.get(), T_DISTANCE.get(), T_RECEIVE_DIV.get(), T_MAX_POINTS.get(), T_AUTOSYNC.get());
        DraconicAscension.LOG.info("Pedestal config: spots {}, width {}, open {} ticks, opening {} + {}/block (x{} other dimension), buffer {}",
                Arrays.toString(spots), Arrays.toString(width), Arrays.toString(open), OPENING.get(), PER_BLOCK.get(), CROSS_DIM_MULT.get(), BUFFER.get());
        if (e instanceof ModConfigEvent.Reloading) dev.restjack.draconicascension.TuningSync.configChanged();
    }
}
