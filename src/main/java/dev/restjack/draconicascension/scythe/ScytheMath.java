package dev.restjack.draconicascension.scythe;

/**
 * The Draconic Scythe's numbers and its sweep maths, in plain Java (no Minecraft classes) so the unit tests can load it.
 * <p>
 * Tiers are indexed like Draconic's {@code TechLevel}: 0 Drake (Draconic's "Draconium"), 1 Wyvern, 2 Draconic, 3 Chaotic.
 * Angles are in degrees and use Minecraft's yaw: yaw 0 looks south (+Z), 90 looks west (-X), so the look direction on the
 * ground is {@code (-sin yaw, cos yaw)}.
 */
public final class ScytheMath {
    private ScytheMath() {}

    public static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};

    /** Sweep arc per tier (owner 2026-11-29): each about 1/3 wider than the one below. */
    public static final double[] ARC = {90, 120, 160, 213};
    /** Sweep radius per tier, in blocks: 3 at Drake, then x4/3 per tier like the arc. */
    public static final double[] RADIUS = {3.0, 4.0, 5.33, 7.11};

    /** Shown damage = Draconic's tier value x this (Draconic's sword is 7, its staff 9). */
    public static final double DAMAGE_MULTIPLIER = 8.0;
    /** Shown attack speed = Draconic's tier value x this (sword 1.6, staff 0.5). */
    public static final double SWING_MULTIPLIER = 1.0;
    /** Share of the hit every swept target takes. */
    public static final double SWEEP_DAMAGE = 1.0;
    /** Most targets one swing sweeps (server load in big mob farms). */
    public static final int MAX_TARGETS = 64;
    /** How far above and below the player's own box the sweep reaches. */
    public static final double VERTICAL_REACH = 1.5;
    /** Built-in OP of the Drake scythe and how fast it charges (Wyvern and up use energy modules, as Draconic's gear). */
    public static final long DRAKE_ENERGY = 1_000_000L;
    public static final long DRAKE_TRANSFER = 16_000L;
    /** Looting level of the Drake / Wyvern / Draconic / Chaotic Looting module. */
    public static final int[] LOOTING = {1, 2, 3, 4};
    /** Module grid of the Drake scythe (Draconic has no Draconium tool grid and would give 1x1). */
    public static final int DRAKE_GRID = 2;

    /** Radius n tiers above Drake if every step is exactly 1/3 bigger (the rule the table rounds). */
    public static double thirdBigger(double base, int steps) {
        return base * Math.pow(4.0 / 3.0, steps);
    }

    /**
     * Angle in degrees (0..180) between where the player looks (yaw) and the direction to a point dx, dz away on the
     * ground.
     */
    public static double angleOff(double yawDeg, double dx, double dz) {
        double yaw = Math.toRadians(yawDeg);
        double lx = -Math.sin(yaw), lz = Math.cos(yaw);
        double dot = lx * dx + lz * dz;
        double cross = lx * dz - lz * dx;
        return Math.abs(Math.toDegrees(Math.atan2(cross, dot)));
    }

    /**
     * True if a target whose centre is dx, dz away (on the ground) and who is {@code halfWidth} wide each side is inside a
     * sweep of {@code arcDeg} degrees and {@code radius} blocks. The target counts when any part of it reaches in: its near
     * edge within the radius, and its side within the arc. A target standing on the player is always in.
     */
    public static boolean inSweep(double dx, double dz, double halfWidth, double yawDeg, double arcDeg, double radius) {
        if (radius <= 0 || arcDeg <= 0) return false;
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist - halfWidth > radius) return false;
        if (dist <= Math.max(halfWidth, 0.3) || arcDeg >= 360) return true;
        double widen = Math.toDegrees(Math.atan(halfWidth / dist));
        return angleOff(yawDeg, dx, dz) <= arcDeg / 2 + widen;
    }

    /** True if a target spanning targetMinY..targetMaxY is within {@code reach} of the player's box playerMinY..playerMaxY. */
    public static boolean inHeight(double targetMinY, double targetMaxY, double playerMinY, double playerMaxY, double reach) {
        return targetMinY <= playerMaxY + reach && targetMaxY >= playerMinY - reach;
    }

    /**
     * Damage one swept target takes: the weapon's full hit ({@code hit}, what the tooltip shows) times the sweep share,
     * scaled by how charged the swing was the way Draconic's own sweep does it (0.2 + 0.8 x charge squared).
     */
    public static double sweepDamage(double hit, double share, double charge) {
        double c = Math.max(0, Math.min(1, charge));
        return Math.max(0, hit * share * (0.2 + c * c * 0.8));
    }

    /** What a tool shows: Draconic's tier value x the item multiplier. */
    public static double shown(double tierValue, double multiplier) {
        return tierValue * multiplier;
    }

    /** The radius the swing uses: the player's slider setting, never above the tier's radius, never below 0. */
    public static double effectiveRadius(double tierRadius, double setting) {
        if (Double.isNaN(setting)) return tierRadius;
        return Math.max(0, Math.min(tierRadius, setting));
    }

    /** Looting the scythe ends up with: the module's level or the enchantment's, whichever is higher (no stacking). */
    public static int looting(int enchantLevel, int moduleLevel) {
        return Math.max(enchantLevel, Math.max(0, moduleLevel));
    }

    // ------------------------------------------------------------------ who a sweep may hit

    /** Server switches for who the sweep leaves alone. The clicked target is always a normal hit. */
    public record Rules(boolean sparePlayers, boolean sparePets, boolean spareVillagers, boolean spareNamed) {
        public static final Rules DEFAULT = new Rules(true, true, true, true);
    }

    /**
     * What the sweep needs to know about one living thing near the player.
     *
     * @param self       the swinging player
     * @param clicked    the target the player clicked (vanilla hits it already)
     * @param ally       on the player's team
     * @param ridden     the player's mount, or riding with the player
     * @param gone       dead, removed, invulnerable or a spectator
     * @param armorStand an armour stand
     * @param player     another player
     * @param pvp        that player may be hurt by this one (server PvP and team rules)
     * @param pet        tamed by anyone, or an iron / snow golem a player built
     * @param villager   a villager, wandering trader or other NPC
     * @param named      has a custom name (name tag)
     */
    public record Target(boolean self, boolean clicked, boolean ally, boolean ridden, boolean gone, boolean armorStand,
                         boolean player, boolean pvp, boolean pet, boolean villager, boolean named) {}

    /** True if the sweep may hit this target. */
    public static boolean mayHit(Target t, Rules r) {
        if (t.self() || t.clicked() || t.ally() || t.ridden() || t.gone() || t.armorStand()) return false;
        if (t.player()) return !r.sparePlayers() && t.pvp();
        if (t.pet() && r.sparePets()) return false;
        if (t.villager() && r.spareVillagers()) return false;
        return !(t.named() && r.spareNamed());
    }
}
