package dev.restjack.draconicascension.pedestal;

import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.pedestal.PedestalLogic.TIER_NAMES;

/** config/draconicascension-pedestal.toml. Changes apply when the file is saved (also while running). */
public final class PedestalConfig {
    private PedestalConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue[] SPOTS = new ModConfigSpec.IntValue[4], WIDTH = new ModConfigSpec.IntValue[4],
            OPEN_TICKS = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.BooleanValue[] CROSS_DIM = new ModConfigSpec.BooleanValue[4];
    private static final ModConfigSpec.IntValue HEIGHT, RING_RADIUS, LOAD_TIMEOUT, LANDING_RADIUS, MAX_FALL, TICKET_RADIUS, TICKET_LINGER,
            PET_RADIUS, LEASH_RADIUS, ARRIVAL_COOLDOWN, MAX_POINTS;
    private static final ModConfigSpec.LongValue HOLD_OPEN, OPENING, PER_BLOCK, BUFFER, CAPACITOR_FEED, RIFT_FEED;
    private static final ModConfigSpec.DoubleValue CROSS_DIM_MULT;
    private static final ModConfigSpec.BooleanValue BRING_PETS, ALLOW_MOBS, RESPECT_WARDS, RESPECT_CLAIMS;
    private static final ModConfigSpec.EnumValue<Access> DEFAULT_ACCESS;

    public enum Access { PRIVATE, TEAM, PUBLIC }

    static {
        PedestalLogic.Tuning d = PedestalLogic.Tuning.DEFAULT;
        B.comment("Advanced Dislocator Pedestal: opens walk-through portals to saved points, in a ring around it.").push("pedestal");
        ENABLED = B.comment("Master switch: when false, no pedestal opens portals.").define("enabled", true);

        B.comment("Spots and portals, per tier.").push("portals");
        for (int t = 0; t < 4; t++) {
            B.push(TIER_NAMES[t]);
            SPOTS[t] = B.comment("Portal spots on the ring (how many points can be on a spot at once).").defineInRange("spots", d.spots()[t], 1, PedestalLogic.MAX_SPOTS);
            WIDTH[t] = B.comment("Portal width, blocks (shrunk to fit when a side gets more spots).").defineInRange("width", d.width()[t], 1, 5);
            CROSS_DIM[t] = B.comment("May open portals to another dimension.").define("crossDimension", d.crossDimension()[t]);
            OPEN_TICKS[t] = B.comment("How long a portal stays open, ticks (20 = 1 s), unless held open.").defineInRange("openTicks", d.openTicks()[t], 20, 72_000);
            B.pop();
        }
        HEIGHT = B.comment("Portal height, blocks.").defineInRange("height", d.height(), 2, 5);
        RING_RADIUS = B.comment("Distance from the pedestal to the ring of portals, blocks.").defineInRange("ringRadius", d.ringRadius(), 2, 8);
        B.pop();

        B.comment("Costs, OP.").push("costs");
        HOLD_OPEN = B.comment("Holding a portal open, OP per tick per portal.").defineInRange("holdOpenPerTick", d.holdOpenPerTick(), 0L, 1_000_000_000L);
        OPENING = B.comment("Opening a portal: base cost.").defineInRange("openingCost", d.openingCost(), 0L, 1_000_000_000_000L);
        PER_BLOCK = B.comment("Opening a portal: extra per block of distance.").defineInRange("perBlock", d.perBlock(), 0L, 1_000_000L);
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
        TICKET_RADIUS = B.comment("Chunks loaded around the destination while a portal loads or is open (1 = 3x3).").defineInRange("ticketRadius", d.ticketRadius(), 0, 2);
        TICKET_LINGER = B.comment("Ticks the destination stays loaded after the portal closes.").defineInRange("ticketLinger", d.ticketLinger(), 0, 1_200);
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
        DEFAULT_ACCESS = B.comment("Who may use a new pedestal: PRIVATE, TEAM or PUBLIC.").defineEnum("defaultAccess", Access.TEAM);
        MAX_POINTS = B.comment("Most points per pedestal, 0 = unlimited.").defineInRange("maxPoints", d.maxPoints(), 0, 100_000);
        B.pop();

        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private static volatile PedestalLogic.Tuning tuning = PedestalLogic.Tuning.DEFAULT;

    public static PedestalLogic.Tuning tuning() {
        return tuning;
    }

    public static boolean enabled() {
        return !SPEC.isLoaded() || ENABLED.get();
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != SPEC) return;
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
        DraconicAscension.LOG.info("Pedestal config: spots {}, width {}, open {} ticks, opening {} + {}/block (x{} other dimension), buffer {}",
                Arrays.toString(spots), Arrays.toString(width), Arrays.toString(open), OPENING.get(), PER_BLOCK.get(), CROSS_DIM_MULT.get(), BUFFER.get());
    }
}
