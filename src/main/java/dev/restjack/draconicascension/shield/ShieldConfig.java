package dev.restjack.draconicascension.shield;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * config/draconicascension-server.toml, section [shieldGauntlet] (#500): how long the shield stays active after a hit,
 * whether it works against other players, the block list, then per tier ({@code [shieldGauntlet.drake]} (#602), wyvern,
 * draconic, chaotic) the radius, how much it holds and its standby and active drain. Step 2 adds reflect, the knockback pulse, overload, the low-power warning and the friends defaults
 * ({@link #combat()}). Step 3 adds the planted dome, fall and fire cover and the top-up from worn armor ({@link #utility()}).
 * #506 adds the edge damage ({@link #edge()}). #509 adds the two-way deflector: blasts, outgoing shots, trapping and the
 * planted dome's time limit ({@link #deflect()}).
 * <p>
 * SERVER config: NeoForge sends it to every player, so tooltips show the server's numbers. The numbers are kept in
 * {@link #tuning()} and {@link #blockList()} and only rebuilt when the file loads, so a tick reads no config values.
 */
public final class ShieldConfig {
    private ShieldConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue[] RADIUS = new ModConfigSpec.IntValue[ShieldMath.TIERS];
    public static final ModConfigSpec.LongValue[] CAPACITY = new ModConfigSpec.LongValue[ShieldMath.TIERS],
            STANDBY = new ModConfigSpec.LongValue[ShieldMath.TIERS], ACTIVE = new ModConfigSpec.LongValue[ShieldMath.TIERS];
    public static final ModConfigSpec.IntValue ACTIVE_SECONDS;
    public static final ModConfigSpec.BooleanValue PVP;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCK_LIST;
    // step 2
    public static final ModConfigSpec.BooleanValue REFLECT, PULSE_ON_HIT, FRIENDS_TEAM, FRIENDS_PETS;
    public static final ModConfigSpec.IntValue PULSE_COOLDOWN, HIT_WINDOW, LOW_POWER;
    public static final ModConfigSpec.LongValue[] REFLECT_COST = new ModConfigSpec.LongValue[ShieldMath.TIERS],
            PULSE_COST = new ModConfigSpec.LongValue[ShieldMath.TIERS];
    public static final ModConfigSpec.IntValue[] MAX_HITS = new ModConfigSpec.IntValue[ShieldMath.TIERS],
            BREAK_SECONDS = new ModConfigSpec.IntValue[ShieldMath.TIERS];
    public static final ModConfigSpec.DoubleValue[] HEAVY_HIT = new ModConfigSpec.DoubleValue[ShieldMath.TIERS];
    // step 3
    public static final ModConfigSpec.IntValue PLANT_RANGE, PLANTED_DRAIN, FIRE_SECONDS, ARMOR_RESERVE;
    public static final ModConfigSpec.BooleanValue FALL_COVER, FIRE_COVER, ARMOR_TOP_UP;
    public static final ModConfigSpec.LongValue FALL_COST, FIRE_COST;
    // #506: edge damage
    public static final ModConfigSpec.BooleanValue EDGE_DAMAGE;
    public static final ModConfigSpec.IntValue EDGE_COOLDOWN;
    public static final ModConfigSpec.DoubleValue[] EDGE_HURT = new ModConfigSpec.DoubleValue[ShieldMath.TIERS];
    public static final ModConfigSpec.LongValue[] EDGE_COST = new ModConfigSpec.LongValue[ShieldMath.TIERS];
    // #509: two-way deflector
    public static final ModConfigSpec.BooleanValue HOLD_EXPLOSIONS, STOP_OUTGOING, MY_SHOTS, TRAP_MOBS, TRAP_PLAYERS;
    public static final ModConfigSpec.IntValue PLANT_COOLDOWN;
    public static final ModConfigSpec.LongValue[] BLAST_COST = new ModConfigSpec.LongValue[ShieldMath.TIERS];
    public static final ModConfigSpec.DoubleValue[] MAX_BLAST = new ModConfigSpec.DoubleValue[ShieldMath.TIERS];
    public static final ModConfigSpec.IntValue[] PLANT_SECONDS = new ModConfigSpec.IntValue[ShieldMath.TIERS];

    static {
        ShieldMath.Tuning d = ShieldMath.Tuning.DEFAULT;
        ShieldMath.Combat k = ShieldMath.Combat.DEFAULT;
        ShieldMath.Utility x = ShieldMath.Utility.DEFAULT;
        ShieldMath.Edge g = ShieldMath.Edge.DEFAULT;
        ShieldMath.Deflect v = ShieldMath.Deflect.DEFAULT;
        B.comment("Shield Gauntlet: an area shield worn in a Curios hands slot (or held in the off hand). It keeps hostile mobs",
                "out and stops projectiles and thrown items at its edge, for energy from the gauntlet.", ConfigFiles.LIVE).push("shieldGauntlet");
        ACTIVE_SECONDS = B.comment("Seconds the shield stays active (bright, big drain) after a hit, then back to standby.")
                .defineInRange("activeSeconds", d.activeTicks() / 20, 1, 60);
        PVP = B.comment("The shield also stops other players' projectiles and wakes on their hits, where PvP and teams allow.",
                        "Off: other players and what they shoot or throw pass through. Players are never pushed out.")
                .define("worksInPvp", d.pvp());
        BLOCK_LIST = B.comment("Entities the shield ignores: ids (minecraft:zombie) or tags (#c:bosses). For a projectile, its own",
                        "type or its shooter's. Listed bosses walk through and their shots pass.")
                .defineListAllowEmpty("blockList", ShieldRules.DEFAULT_BLOCK_LIST, () -> "", o -> o instanceof String);
        REFLECT = B.comment("Draconic and Chaotic gauntlets may bounce projectiles back at the shooter (the wearer turns it on in the",
                        "gauntlet's settings, Shield settings key). Off: projectiles are only stopped.")
                .define("reflect", k.reflect());
        PULSE_ON_HIT = B.comment("A knockback pulse goes off by itself when a hit wakes the shield (the Shield pulse key always works).",
                        "Each gauntlet can turn it off in its settings.")
                .define("pulseOnHit", k.pulseOnHit());
        PULSE_COOLDOWN = B.comment("Seconds between two knockback pulses.").defineInRange("pulseCooldownSeconds", k.pulseCooldown() / 20, 1, 60);
        HIT_WINDOW = B.comment("Seconds over which hits are counted for maxBlockedHits.").defineInRange("hitWindowSeconds", k.hitWindow() / 20, 1, 60);
        LOW_POWER = B.comment("A warning plays once when the gauntlet's charge drops under this percent. 0: no warning.")
                .defineInRange("lowPowerPercent", k.lowPowerPercent(), 0, 100);
        FRIENDS_TEAM = B.comment("Default for each gauntlet: players on the wearer's team, and what they shoot, pass. The wearer can",
                        "change it per gauntlet in its settings (Shield settings key).")
                .define("friendsTeam", k.friendsTeam());
        FRIENDS_PETS = B.comment("Default for each gauntlet: tamed pets of the wearer or the wearer's team pass and are never pushed.")
                .define("friendsPets", k.friendsPets());
        PLANT_RANGE = B.comment("A planted dome (the Shield plant key) is picked up by itself when its wearer goes further away than this (blocks).")
                .defineInRange("plantRange", x.plantRange(), 4, 256);
        PLANTED_DRAIN = B.comment("A planted dome's drain, in percent of the normal standby or active drain (150: half as much again).")
                .defineInRange("plantedDrainPercent", x.plantedDrainPercent(), 0, 1000);
        FALL_COVER = B.comment("The shield takes fall damage for the wearer, for energy (fallCostPerDamage).").define("fallCover", x.fallCover());
        FALL_COST = B.comment("Energy per point of fall damage the shield takes (2 points = one heart). Short of energy it takes what it can.")
                .defineInRange("fallCostPerDamage", x.fallCost(), 0L, 1_000_000_000L);
        FIRE_COVER = B.comment("The shield takes lava and fire damage for a short time, for energy (fireCostPerTick).").define("fireCover", x.fireCover());
        FIRE_COST = B.comment("Energy per tick of lava or fire contact while the shield covers it.")
                .defineInRange("fireCostPerTick", x.fireCost(), 0L, 1_000_000_000L);
        FIRE_SECONDS = B.comment("Seconds one lava or fire contact is covered at most. After 3 seconds out of the heat it starts again.")
                .defineInRange("fireCoverSeconds", x.fireTicks() / 20, 1, 600);
        ARMOR_TOP_UP = B.comment("The gauntlet tops itself up from a worn Draconic Evolution chestpiece, once a second.").define("armorTopUp", x.armorTopUp());
        ARMOR_RESERVE = B.comment("The gauntlet never takes the chestpiece below this percent of its charge, so its own shield and flight keep power.")
                .defineInRange("armorReservePercent", x.armorReserve(), 0, 100);
        EDGE_DAMAGE = B.comment("Hostile mobs the shield pushes out take a little damage (edgeDamage per tier), for energy (edgeCost).",
                        "Friends, block-listed and passive mobs never. Each gauntlet can turn it off in its settings.")
                .define("edgeDamage", g.on());
        EDGE_COOLDOWN = B.comment("Ticks before the edge can hurt the same mob again (20 ticks = 1 s).")
                .defineInRange("edgeCooldownTicks", g.cooldown(), 1, 1200);
        HOLD_EXPLOSIONS = B.comment("The shield holds explosions at its edge, both ways: a blast outside breaks no blocks and hurts no one inside,",
                        "a blast inside breaks nothing and hurts no one outside. Costs blastCostPerPower; a blast over maxBlastPower breaks",
                        "the shield and goes through.")
                .define("holdExplosions", v.explosions());
        STOP_OUTGOING = B.comment("Projectiles fired from inside the shield are stopped at its edge too (the wearer's own only when",
                        "\"My shots pass\" is off). Off: anything may shoot out, as before.")
                .define("stopOutgoing", v.outgoing());
        MY_SHOTS = B.comment("Each gauntlet's \"My shots pass\" setting may let the wearer's shots (and friends', if friends pass) go out.",
                        "Off: every shot from inside stops at the edge while stopOutgoing is on.")
                .define("myShotsPass", v.myShots());
        TRAP_MOBS = B.comment("A planted dome keeps mobs inside until it ends, as well as hostile mobs outside. The wearer and friends",
                        "walk through. A worn shield never keeps anything in.")
                .define("trapMobs", v.trapMobs());
        TRAP_PLAYERS = B.comment("A planted dome also keeps other players inside, where PvP is on and worksInPvp allows it.")
                .define("trapPlayers", v.trapPlayers());
        PLANT_COOLDOWN = B.comment("Seconds after a planted dome ends before the next one can be planted.")
                .defineInRange("plantCooldownSeconds", v.plantCooldown() / 20, 0, 600);
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            B.push(ShieldMath.TIER_NAMES[t]);
            RADIUS[t] = B.comment("Radius of the shield sphere in blocks: the biggest size. A gauntlet can be set smaller in its settings, and then",
                    "drains less (the drain times (size / radius) squared).").defineInRange("radius", d.radius()[t], 1, ShieldMath.MAX_RADIUS);
            CAPACITY[t] = B.comment("Energy the gauntlet holds.").defineInRange("capacity", d.capacity()[t], 1L, 1_000_000_000_000L);
            STANDBY[t] = B.comment("Energy per tick while the shield waits in standby (20 ticks = 1 s).")
                    .defineInRange("standbyDrain", d.standbyDrain()[t], 0L, 1_000_000_000L);
            ACTIVE[t] = B.comment("Energy per tick while the shield is active after a hit.")
                    .defineInRange("activeDrain", d.activeDrain()[t], 0L, 1_000_000_000L);
            if (t >= ShieldMath.DRACONIC)
                REFLECT_COST[t] = B.comment("Energy per projectile bounced back at its shooter.")
                        .defineInRange("reflectCost", k.reflectCost()[t], 0L, 1_000_000_000L);
            PULSE_COST[t] = B.comment("Energy per knockback pulse.").defineInRange("pulseCost", k.pulseCost()[t], 0L, 1_000_000_000L);
            MAX_HITS[t] = B.comment("Hits (projectiles and melee) the shield takes within hitWindowSeconds; one more breaks it.")
                    .defineInRange("maxBlockedHits", k.maxHits()[t], 1, 10_000);
            HEAVY_HIT[t] = B.comment("One hit of this much damage or more (2 = one heart) breaks the shield at once. 0: never.")
                    .defineInRange("heavyHitDamage", (double) k.heavyHit()[t], 0.0, 10_000.0);
            BREAK_SECONDS[t] = B.comment("Seconds a broken shield stays off before it comes back.")
                    .defineInRange("breakSeconds", k.breakTicks()[t] / 20, 1, 600);
            EDGE_HURT[t] = B.comment("Damage a hostile mob takes when the edge pushes it out (2 = one heart). 0: none.")
                    .defineInRange("edgeDamageAmount", (double) g.damage()[t], 0.0, 100.0);
            EDGE_COST[t] = B.comment("Energy per edge hit.").defineInRange("edgeCost", g.cost()[t], 0L, 1_000_000_000L);
            BLAST_COST[t] = B.comment("Energy per point of blast power the shield holds (TNT is 4, a creeper 3, a charged creeper 6).")
                    .defineInRange("blastCostPerPower", v.blastCost()[t], 0L, 1_000_000_000L);
            MAX_BLAST[t] = B.comment("A blast of more power than this breaks the shield, and then goes through. 0: never.")
                    .defineInRange("maxBlastPower", (double) v.maxBlast()[t], 0.0, 1_000.0);
            PLANT_SECONDS[t] = B.comment("Seconds a planted dome lasts, then it comes back to the wearer by itself. 0: until picked up.")
                    .defineInRange("plantSeconds", v.plantTicks()[t] / 20, 0, 3600);
            B.pop();
        }
        B.pop();
    }

    private static volatile ShieldMath.Tuning tuning = ShieldMath.Tuning.DEFAULT;
    private static volatile ShieldMath.Combat combat = ShieldMath.Combat.DEFAULT;
    private static volatile ShieldMath.Utility utility = ShieldMath.Utility.DEFAULT;
    private static volatile ShieldMath.Edge edge = ShieldMath.Edge.DEFAULT;
    private static volatile ShieldMath.Deflect deflect = ShieldMath.Deflect.DEFAULT;
    private static volatile ShieldRules.BlockList blockList = ShieldRules.parse(ShieldRules.DEFAULT_BLOCK_LIST);

    /** The current numbers (defaults until the file is loaded, e.g. item tooltips on the title screen). */
    public static ShieldMath.Tuning tuning() {
        return tuning;
    }

    /** Step 2 numbers (defaults until the file is loaded). */
    public static ShieldMath.Combat combat() {
        return combat;
    }

    /** Step 3 numbers (defaults until the file is loaded). */
    public static ShieldMath.Utility utility() {
        return utility;
    }

    /** #506 numbers (defaults until the file is loaded). */
    public static ShieldMath.Edge edge() {
        return edge;
    }

    /** #509 numbers (defaults until the file is loaded). */
    public static ShieldMath.Deflect deflect() {
        return deflect;
    }

    public static ShieldRules.BlockList blockList() {
        return blockList;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            combat = readCombat();
            utility = new ShieldMath.Utility(PLANT_RANGE.get(), PLANTED_DRAIN.get(), FALL_COVER.get(), FALL_COST.get(), FIRE_COVER.get(), FIRE_COST.get(),
                    FIRE_SECONDS.get() * 20, ARMOR_TOP_UP.get(), ARMOR_RESERVE.get());
            float[] hurt = new float[ShieldMath.TIERS];
            long[] cost = new long[ShieldMath.TIERS];
            for (int t = 0; t < ShieldMath.TIERS; t++) {
                hurt[t] = EDGE_HURT[t].get().floatValue();
                cost[t] = EDGE_COST[t].get();
            }
            edge = new ShieldMath.Edge(EDGE_DAMAGE.get(), hurt, cost, EDGE_COOLDOWN.get());
            long[] blast = new long[ShieldMath.TIERS];
            float[] maxBlast = new float[ShieldMath.TIERS];
            int[] plant = new int[ShieldMath.TIERS];
            for (int t = 0; t < ShieldMath.TIERS; t++) {
                blast[t] = BLAST_COST[t].get();
                maxBlast[t] = MAX_BLAST[t].get().floatValue();
                plant[t] = PLANT_SECONDS[t].get() * 20;
            }
            deflect = new ShieldMath.Deflect(HOLD_EXPLOSIONS.get(), blast, maxBlast, STOP_OUTGOING.get(), MY_SHOTS.get(), TRAP_MOBS.get(),
                    TRAP_PLAYERS.get(), plant, PLANT_COOLDOWN.get() * 20);
            List<? extends String> lines = BLOCK_LIST.get();
            blockList = ShieldRules.parse(lines);
            for (String bad : ShieldRules.bad(lines)) DraconicAscension.LOG.warn("[shieldGauntlet] blockList: skipped \"{}\" (not an id or #tag)", bad);
        }
    }

    /** Leaving a world unloads the SERVER config: back to the defaults until the next world sends its numbers. */
    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = ShieldMath.Tuning.DEFAULT;
            combat = ShieldMath.Combat.DEFAULT;
            utility = ShieldMath.Utility.DEFAULT;
            edge = ShieldMath.Edge.DEFAULT;
            deflect = ShieldMath.Deflect.DEFAULT;
            blockList = ShieldRules.parse(ShieldRules.DEFAULT_BLOCK_LIST);
        }
    }

    private static ShieldMath.Tuning read() {
        int[] radius = new int[ShieldMath.TIERS];
        long[] capacity = new long[ShieldMath.TIERS], standby = new long[ShieldMath.TIERS], active = new long[ShieldMath.TIERS];
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            radius[t] = RADIUS[t].get();
            capacity[t] = CAPACITY[t].get();
            standby[t] = STANDBY[t].get();
            active[t] = ACTIVE[t].get();
        }
        return new ShieldMath.Tuning(radius, capacity, standby, active, ACTIVE_SECONDS.get() * 20, PVP.get());
    }

    private static ShieldMath.Combat readCombat() {
        long[] reflect = new long[ShieldMath.TIERS], pulse = new long[ShieldMath.TIERS];
        int[] maxHits = new int[ShieldMath.TIERS], breakTicks = new int[ShieldMath.TIERS];
        float[] heavy = new float[ShieldMath.TIERS];
        for (int t = 0; t < ShieldMath.TIERS; t++) {
            reflect[t] = REFLECT_COST[t] == null ? 0 : REFLECT_COST[t].get();
            pulse[t] = PULSE_COST[t].get();
            maxHits[t] = MAX_HITS[t].get();
            heavy[t] = HEAVY_HIT[t].get().floatValue();
            breakTicks[t] = BREAK_SECONDS[t].get() * 20;
        }
        return new ShieldMath.Combat(REFLECT.get(), reflect, pulse, PULSE_COOLDOWN.get() * 20, PULSE_ON_HIT.get(), maxHits,
                HIT_WINDOW.get() * 20, heavy, breakTicks, LOW_POWER.get(), FRIENDS_TEAM.get(), FRIENDS_PETS.get());
    }
}
