package dev.restjack.draconicascension.shield;

import dev.restjack.draconicascension.riftcharge.ChargeService;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.items.equipment.IModularArmor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Shield Gauntlet's server side (#500). Each player tick ({@link #tick}):
 * <ol>
 *   <li>Find the one gauntlet that works ({@link #worn}: Curios slots through Brandon's Core's equipment manager, then
 *       the off hand; {@link ShieldMath#pick}: no stacking). Rescanned once a second or when that stack leaves its slot.</li>
 *   <li>{@link ShieldMath#step}: standby or active, and the tick's drain. No energy for it: no shield (Off).</li>
 *   <li>While up: hostile mobs inside the sphere are pushed out to its edge, and projectiles and thrown items that
 *       would cross the edge this tick are stopped there ({@link #stop}). A stop makes the shield active.</li>
 * </ol>
 * A projectile that still reaches the wearer ({@link ProjectileImpactEvent}) is stopped the same way, and a melee hit
 * on the wearer makes the shield active ({@link LivingIncomingDamageEvent}; the hit itself is not blocked in step 1).
 * <p>
 * The drain is added up in {@link State#pending} and written to the stack once a second or when the mode changes
 * ({@link #commit}), so a worn gauntlet does not send an item update every tick. Mode, tier and radius changes go to
 * nearby clients for the dome ({@link ShieldNet}).
 * <p>
 * Step 2 (combat):
 * <ul>
 *   <li>Reflect ({@link #reflect}): a Draconic or Chaotic gauntlet with reflect on sends a projectile it would stop back
 *       at its shooter, as the wearer's own, for {@code reflectCost}.</li>
 *   <li>Knockback pulse ({@link #pulse}): on the Shield pulse key, and by itself when a hit wakes the shield; hostile
 *       and neutral mobs are thrown out past the edge, for {@code pulseCost}, then a cooldown.</li>
 *   <li>Overload ({@link #blocked}, {@link #onMelee}): one heavy hit, or more hits in the window than the tier takes,
 *       breaks the shield: off for {@code breakSeconds}, with a break sound and sparks. A low-power warning plays once
 *       when the charge drops under {@code lowPowerPercent} ({@link #lowPower}).</li>
 *   <li>Friends ({@link #friend}): team mates and the pets of the wearer or the team pass, per gauntlet
 *       ({@link ShieldGauntlets#FRIENDS}; the Shield options key cycles it).</li>
 * </ul>
 * Step 3 (utility):
 * <ul>
 *   <li>Planted dome ({@link #plant}, {@link #pickUp}): the Shield plant key leaves the sphere where it is, as a base
 *       defence; {@link #center} is then that spot. It guards the planted sphere, not the wearer: hits on a wearer
 *       outside it are not its business. Its drain is {@code plantedDrainPercent} of the normal one. It is picked up by
 *       the key again, or by itself when the wearer goes further than {@code plantRange}, changes dimension, logs out,
 *       dies or takes the gauntlet off. Never saved, no blocks placed; one per player.</li>
 *   <li>Fall and fire cover ({@link #cover}): while the wearer is inside a working shield, fall damage is taken for
 *       {@code fallCostPerDamage} a point (short of energy: what it can pay for), and lava and fire damage for
 *       {@code fireCostPerTick} a tick of contact, for at most {@code fireCoverSeconds} a contact ({@link #fireContact}).
 *       Neither counts as a hit.</li>
 *   <li>Power: once a second the gauntlet tops itself up from a worn Draconic Evolution chestpiece, never below its
 *       {@code armorReservePercent} ({@link #topUp}). Rift charging needs nothing new: {@code ChargeService} already fills
 *       a gauntlet in a Curios slot or the off hand like any other worn item.</li>
 *   <li>Look: a ripple where something hits the shield ({@link ShieldNet.Ripple}), and the dome's planted and broken
 *       flags ({@link #lookFlags}), also on the item's tooltip.</li>
 * </ul>
 * #509, the two-way deflector (numbers in {@link ShieldMath.Deflect}):
 * <ul>
 *   <li>Explosions ({@link #onDetonate}, {@link #hold}): a blast on one side of the edge breaks no block and hurts or
 *       pushes nothing on the other side, for {@code blastCostPerPower} a point of blast power, with a ripple where it
 *       meets the edge. A blast over the tier's {@code maxBlastPower} breaks the shield and goes through; so does one the
 *       charge can't pay for. Worn and planted shields alike. Several shields: each holds what is on its far side,
 *       nearest to the blast first; what one already held costs the next nothing.</li>
 *   <li>Outgoing shots ({@link #enforce}): a projectile leaving the sphere from inside is stopped at the edge, except a
 *       listed one and, with the gauntlet's "My shots pass" on, the wearer's and friends' ({@link ShieldRules#passesOut}).
 *       A projectile sent back by reflect always goes out.</li>
 *   <li>Trapping ({@link #trap}): a planted dome keeps mobs (and other players, where the server allows it) that are
 *       inside in, until it ends; the wearer and friends walk through. The worn shield never keeps anything in.</li>
 *   <li>Time limit: a planted dome comes back by itself after {@code plantSeconds}, with a countdown on the dome and on
 *       the wearer's action bar; then {@code plantCooldownSeconds} before the next plant.</li>
 * </ul>
 */
public final class ShieldService {
    private ShieldService() {}

    /** Ticks between two writes of the drain to the stack. */
    static final int COMMIT_TICKS = 20;
    /** Ticks between two scans for the worn gauntlet (also the first look at a player without a shield state). */
    static final int RESCAN_TICKS = 20;
    /** Extra blocks around the sphere searched for projectiles (the fastest ones move about 4 blocks a tick). */
    static final double SCAN_EXTRA = 5;
    /** A pushed-out mob ends this far outside the edge, moving outward at this speed. */
    static final double PUSH_MARGIN = 0.6, PUSH_SPEED = 0.35;
    /** The pulse reaches this far past the edge, and throws mobs out at this sideways and upward speed. */
    static final double PULSE_EXTRA = 1.5, PULSE_SPEED = 1.2, PULSE_LIFT = 0.35;
    /** Step 3: a planted dome is sent to nearby players again this often (ticks), so players who walk up see it. */
    static final int PLANT_RESEND = 40;
    /** Step 3: at most one ripple per shield in this many ticks. */
    static final int RIPPLE_TICKS = 3;
    /** A projectile is only sent back at a shooter this close (blocks); further away it is stopped. */
    static final double REFLECT_RANGE = 64;
    /** A reflected projectile flies at least this fast (blocks a tick). */
    static final double REFLECT_MIN_SPEED = 0.6;

    /** One player's shield. Never saved: rebuilt from the worn gauntlet. */
    public static final class State {
        /** GameTests only: numbers, block list and Curios slots of this player instead of the shared config (#484). */
        public ShieldMath.Tuning testTuning;
        public ShieldRules.BlockList testBlockList;
        public IItemHandlerModifiable testCurios;
        /** GameTests only: step 2 numbers of this player (#484). */
        public ShieldMath.Combat testCombat;
        /** GameTests only: step 3 numbers of this player (#484). */
        public ShieldMath.Utility testUtility;
        /** GameTests only: #506 edge numbers of this player. */
        public ShieldMath.Edge testEdge;
        /** GameTests only: #509 deflector numbers of this player. */
        public ShieldMath.Deflect testDeflect;

        ItemStack stack = ItemStack.EMPTY;
        /** The Curios handler holding {@link #stack}, or null for the off hand. */
        IItemHandlerModifiable handler;
        int slot = -1;
        long pending;
        long activeUntil = Long.MIN_VALUE;
        long lastCommit, lastScan = -(1L << 40); // far back, but no overflow in now - lastScan
        ShieldMath.Mode mode = ShieldMath.Mode.OFF;
        int tier = -1;
        float radius;
        /** What the clients were last told; {@link #resend} forces the next tick to tell them again. */
        ShieldMath.Mode sentMode = ShieldMath.Mode.OFF;
        int sentTier = -1;
        float sentRadius;
        boolean resend;
        /** Things stopped or pushed out so far (tests). */
        public int blocked;
        /** Step 2 counts (tests): projectiles sent back, pulses, breaks, low-power warnings. */
        public int reflected, pulses, breaks, lowWarnings;
        /** Step 2: off until this game time after a break. */
        long brokenUntil = Long.MIN_VALUE;
        long lastPulse = -(1L << 40);
        ShieldMath.Hits hits = ShieldMath.Hits.NONE;
        /** The low-power warning was given; again only after the charge is back over the line. */
        boolean warned;
        /** Step 3: the planted dome's middle and dimension, or null. #506: how far the ground is below that middle. */
        Vec3 planted;
        float plantedDrop;
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> plantedIn;
        int sentFlags;
        Vec3 sentPlanted;
        long lastRipple = -(1L << 40), lastTopUp = -(1L << 40);
        /** Step 3 fire cover: the current contact's start, the last hot tick, the last tick decided and its outcome. */
        long fireStart = -(1L << 40), lastHot = -(1L << 40), fireTick = -(1L << 40);
        boolean fireCovering, fireWarned;
        /** Step 3 counts (tests): fall damage taken, fire ticks covered, energy taken from worn armor, ripples sent. */
        public float fallTaken;
        public int fireCovered, ripples;
        public long fromArmor;
        /** #506: when the edge last hurt each mob (entity id to game time), and how many edge hits so far (tests). */
        final it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap edgeHits = new it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap();
        public int edgeHurt;
        /** #509: the last tick this shield ran (blasts only count a shield that is being ticked). */
        long lastTick = Long.MIN_VALUE;
        /** #509: when the planted dome drops by itself ({@link Long#MAX_VALUE}: never) and its full time; the last dome's end. */
        long plantedUntil = Long.MAX_VALUE, lastPlantEnd = -(1L << 40);
        int plantedTotal;
        /** #509: entity ids the planted dome keeps in. */
        final it.unimi.dsi.fastutil.ints.IntOpenHashSet trapped = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
        /** #509 counts (tests): blasts held, blasts that broke the shield, shots stopped going out, times a trapped thing was put back. */
        public int blastsHeld, blastsThrough, heldOut, keptIn;

        /** The planted dome's middle, or null while the dome goes with the wearer. */
        public Vec3 planted() {
            return planted;
        }

        /** Broken and waiting to come back. */
        public boolean broken() {
            return brokenUntil != Long.MIN_VALUE;
        }

        public ShieldMath.Mode mode() {
            return mode;
        }

        /** The gauntlet that works, or empty. */
        public ItemStack stack() {
            return stack;
        }

        /** Its charge now, with the drain not yet written to it taken off. */
        public long stored() {
            return stack.isEmpty() ? 0 : Math.max(0, ShieldEnergy.stored(stack) - pending);
        }

        public float radius() {
            return radius;
        }
    }

    public static State of(Player p) {
        return ShieldGauntlets.of(p);
    }

    static ShieldMath.Tuning tuning(State s) {
        return s.testTuning != null ? s.testTuning : ShieldConfig.tuning();
    }

    static ShieldMath.Combat combat(State s) {
        return s.testCombat != null ? s.testCombat : ShieldConfig.combat();
    }

    static ShieldMath.Utility utility(State s) {
        return s.testUtility != null ? s.testUtility : ShieldConfig.utility();
    }

    static ShieldMath.Edge edge(State s) {
        return s.testEdge != null ? s.testEdge : ShieldConfig.edge();
    }

    static ShieldMath.Deflect deflect(State s) {
        return s.testDeflect != null ? s.testDeflect : ShieldConfig.deflect();
    }

    static ShieldRules.BlockList blockList(State s) {
        return s.testBlockList != null ? s.testBlockList : ShieldConfig.blockList();
    }

    static int tierOf(ItemStack stack) {
        return stack.getItem() instanceof ShieldGauntletItem g ? g.tier : -1;
    }

    // ------------------------------------------------------------------ events

    static void registerEvents() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) tick(p);
        });
        NeoForge.EVENT_BUS.addListener(ProjectileImpactEvent.class, ShieldService::onImpact);
        NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class, ShieldService::onDamage);
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, ShieldService::onDetonate);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof Player wearer && e.getEntity() instanceof ServerPlayer viewer && wearer.hasData(ShieldGauntlets.STATE.get()))
                ShieldNet.sendTo(viewer, ShieldNet.dome(wearer, of(wearer)));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity().hasData(ShieldGauntlets.STATE.get())) release(of(e.getEntity()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (!e.getEntity().hasData(ShieldGauntlets.STATE.get())) return;
            State s = of(e.getEntity());
            s.planted = null; // a planted dome stays in its own dimension only while its wearer is there
            s.trapped.clear();
            s.resend = true;
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.Clone e) -> {
            // death or the End exit: a new player object. The old gauntlet lets go, and the clients that saw the old dome hear Off.
            if (!e.getOriginal().hasData(ShieldGauntlets.STATE.get())) return;
            release(of(e.getOriginal()));
            of(e.getEntity()).resend = true;
        });
    }

    static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Player p)) return;
        if (!(p.level() instanceof ServerLevel level) || !p.hasData(ShieldGauntlets.STATE.get())) return;
        State s = of(p);
        if (s.mode.equals(ShieldMath.Mode.OFF) || s.stack.isEmpty() || !insideShield(p, s)) return;
        ShieldRules.Action a = ShieldRules.decide(facts(p, s, e.getProjectile()), tuning(s).pvp(), reflects(s));
        if (a != ShieldRules.Action.STOP && a != ShieldRules.Action.REFLECT) return;
        e.setCanceled(true);
        Vec3 at = e.getProjectile().position();
        if (a != ShieldRules.Action.REFLECT || !reflect(level, p, s, e.getProjectile())) stop(level, e.getProjectile());
        ripple(level, p, s, at, level.getGameTime());
        blocked(p, s, level.getGameTime());
    }

    static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel level) || !p.hasData(ShieldGauntlets.STATE.get())) return;
        long now = level.getGameTime();
        float left = cover(p, e.getSource(), e.getAmount(), now);
        if (left <= 0) {
            e.setCanceled(true);
            return;
        }
        if (left < e.getAmount()) e.setAmount(left);
        if (onMelee(p, e.getSource(), e.getAmount(), now) && e.getSource().getEntity() != null)
            ripple(level, p, of(p), e.getSource().getEntity().getBoundingBox().getCenter(), now);
    }

    /** A hit on the wearer: a melee one (the attacker hit directly) makes a working shield active. */
    public static boolean onMelee(Player p, DamageSource source, long now) {
        return onMelee(p, source, 0, now);
    }

    /**
     * As above, with the hit's damage: a melee hit (a creeper's blast counts: the creeper is its own source) counts
     * toward the overload, and one of {@code heavyHitDamage} or more breaks the shield at once. True when the shield
     * took the hit (woke, or broke).
     */
    public static boolean onMelee(Player p, DamageSource source, float damage, long now) {
        State s = of(p);
        if (s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty() || !insideShield(p, s)) return false;
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity) || source.getDirectEntity() != attacker || attacker == p) return false;
        boolean fromPlayer = attacker instanceof Player;
        boolean mayHarm = fromPlayer && ((Player) attacker).canHarmPlayer(p);
        if (!ShieldRules.meleeActivates(listed(blockList(s), attacker), friend(p, s, attacker), fromPlayer, mayHarm, tuning(s).pvp())) return false;
        hit(p, s, damage, now);
        return true;
    }

    // ------------------------------------------------------------------ the tick

    /** One shield tick for {@code p} (the server's player tick; GameTests call it for their fake players). */
    public static void tick(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        boolean has = p.hasData(ShieldGauntlets.STATE.get());
        if (!has) {
            // most players never wear one: look once a second and only make a state when a gauntlet is there
            if ((now + p.getId()) % RESCAN_TICKS != 0 || worn(p, null).isEmpty()) return;
        }
        State s = of(p);
        s.lastTick = now;
        if (!stillWorn(p, s) || now - s.lastScan >= RESCAN_TICKS) rescan(p, s, now);
        if (s.stack.isEmpty()) {
            setMode(p, s, ShieldMath.Mode.OFF, -1, 0);
            return;
        }
        ShieldMath.Tuning u = tuning(s);
        int tier = tierOf(s.stack);
        if (s.planted != null) {
            if (s.plantedIn != level.dimension()) s.planted = null;
            else if (p.position().distanceToSqr(s.planted) > sq(utility(s).plantRange())) pickUp(p, s, "far");
            else if (now >= s.plantedUntil) pickUp(p, s, "time"); // #509: its time is up
            else if (s.plantedUntil != Long.MAX_VALUE && (s.plantedUntil - now) % 20 == 0)
                Feedback.bar(p, Feedback.Kind.NOTICE, MSG + "plant.left", NumberFormat.seconds(s.plantedUntil - now));
        }
        if (s.broken() && now >= s.brokenUntil) restore(level, p, s);
        ShieldOptions o = ShieldOptions.of(s.stack);
        if (!o.on()) {
            // #506: switched off in its settings: no shield, no drain, a planted dome goes away
            if (s.planted != null) s.lastPlantEnd = now;
            s.planted = null;
            s.trapped.clear();
            s.activeUntil = Long.MIN_VALUE;
            if (setMode(p, s, ShieldMath.Mode.OFF, tier, 0) || now - s.lastCommit >= COMMIT_TICKS) {
                commit(s);
                s.lastCommit = now;
            }
            return;
        }
        int radius = ShieldMath.radius(u, tier, o.radius());
        ShieldMath.Step step = ShieldMath.step(u, tier, s.stored(), now, s.activeUntil, s.brokenUntil, s.planted != null ? utility(s) : null, radius);
        s.pending += step.cost();
        boolean changed = setMode(p, s, step.mode(), tier, step.up() ? radius : 0);
        if (step.up()) enforce(level, p, s, now);
        if (hot(p)) fireContact(p, s, now);
        lowPower(level, p, s);
        if (changed || now - s.lastCommit >= COMMIT_TICKS) {
            commit(s);
            if (now - s.lastTopUp >= COMMIT_TICKS) {
                s.lastTopUp = now;
                if (topUp(p, s) > 0) commit(s);
            }
            s.lastCommit = now;
        }
        if (s.planted != null && !changed && (now + p.getId()) % PLANT_RESEND == 0) ShieldNet.sendNear(p, s);
    }

    private static double sq(double d) {
        return d * d;
    }

    /** Sets the shield's mode and look; tells nearby clients when it changed. True when it changed. */
    static boolean setMode(Player p, State s, ShieldMath.Mode mode, int tier, float radius) {
        if (mode != ShieldMath.Mode.OFF && radius > 0) UP.add(p);
        else UP.remove(p);
        s.mode = mode;
        s.tier = tier;
        s.radius = radius;
        int flags = lookFlags(s);
        if (!s.resend && mode == s.sentMode && tier == s.sentTier && radius == s.sentRadius && flags == s.sentFlags && s.planted == s.sentPlanted)
            return false;
        s.resend = false;
        s.sentMode = mode;
        s.sentTier = tier;
        s.sentRadius = radius;
        s.sentFlags = flags;
        s.sentPlanted = s.planted;
        ShieldNet.sendNear(p, s);
        return true;
    }

    /**
     * Step 3: the dome's look flags ({@link ShieldNet.Dome#PLANTED}, {@link ShieldNet.Dome#BROKEN}). #506: the gauntlet's
     * look settings too ({@link ShieldNet.Dome#GROUND_OFF}, the wearer's own look in {@link ShieldNet.Dome#LOOK_SHIFT}).
     */
    static int lookFlags(State s) {
        ShieldOptions o = ShieldOptions.of(s.stack);
        return (s.planted != null ? ShieldNet.Dome.PLANTED : 0) | (s.broken() ? ShieldNet.Dome.BROKEN : 0)
                | (o.ground() ? 0 : ShieldNet.Dome.GROUND_OFF) | o.domeLook().ordinal() << ShieldNet.Dome.LOOK_SHIFT;
    }

    /** The working gauntlet's radius by its tier and its size setting (also while it is down). */
    static float tierRadius(State s) {
        int tier = s.stack.isEmpty() ? s.tier : tierOf(s.stack);
        return tier < 0 ? 0 : ShieldMath.radius(tuning(s), tier, ShieldOptions.of(s.stack).radius());
    }

    /** Where the sphere is: the middle of the wearer, or where it was planted (step 3). */
    public static Vec3 center(Player p, State s) {
        return s.planted != null ? s.planted : p.position().add(0, p.getBbHeight() / 2, 0);
    }

    /** The wearer is inside their own sphere: always, unless the dome is planted somewhere else. */
    static boolean insideShield(Player p, State s) {
        if (s.planted == null) return true;
        Vec3 m = p.position().add(0, p.getBbHeight() / 2, 0);
        return ShieldMath.inside(m.x, m.y, m.z, s.planted.x, s.planted.y, s.planted.z, s.radius);
    }

    private static void enforce(ServerLevel level, Player p, State s, long now) {
        double r = s.radius;
        Vec3 c = center(p, s);
        boolean pvp = tuning(s).pvp(), reflect = reflects(s);
        boolean outgoing = deflect(s).outgoing(), myShots = myShots(s);
        AABB box = new AABB(c, c).inflate(r + SCAN_EXTRA);
        for (Entity e : level.getEntities(p, box)) {
            if (s.mode == ShieldMath.Mode.OFF) return; // broke on a hit this tick
            if (!e.isAlive() || e.isRemoved()) continue;
            if (e instanceof Projectile pr) {
                Vec3 v = pr.getDeltaMovement();
                // #509: leaving = inside now and outside after this tick's move, or it already left since the last tick
                boolean in = ShieldMath.inside(pr.getX(), pr.getY(), pr.getZ(), c.x, c.y, c.z, r);
                boolean leaving = outgoing && (in ? !ShieldMath.inside(pr.getX() + v.x, pr.getY() + v.y, pr.getZ() + v.z, c.x, c.y, c.z, r)
                        : ShieldMath.inside(pr.xo, pr.yo, pr.zo, c.x, c.y, c.z, r));
                if (!leaving && !ShieldMath.crosses(pr.getX(), pr.getY(), pr.getZ(), v.x, v.y, v.z, c.x, c.y, c.z, r)) continue;
                ShieldRules.Facts f = facts(p, s, pr);
                ShieldRules.Action a = ShieldRules.decide(f, pvp, reflect);
                if (a == ShieldRules.Action.PASS) {
                    // #509: allowed inside, but going out: only listed shots, reflected ones, and with "My shots pass" the wearer's and friends'
                    if (!leaving || pr.entityTags().contains(REFLECTED) || ShieldRules.passesOut(f, myShots)) continue;
                    Vec3 at = pr.position();
                    stop(level, pr);
                    s.heldOut++;
                    ripple(level, p, s, at, now); // the wearer's own shots don't count as hits on the shield
                    continue;
                }
                if (a != ShieldRules.Action.STOP && a != ShieldRules.Action.REFLECT) continue;
                Vec3 at = pr.position();
                if (a != ShieldRules.Action.REFLECT || !reflect(level, p, s, pr)) stop(level, pr);
                ripple(level, p, s, at, now);
                blocked(p, s, now);
            } else {
                if (s.planted != null && (e instanceof Mob || e instanceof Player) && trap(level, p, s, e, c, r, now)) continue;
                if (!(e instanceof Enemy && e instanceof LivingEntity)) continue;
                Vec3 m = e.getBoundingBox().getCenter();
                double reach = r + e.getBbWidth() / 2;
                if (!ShieldMath.inside(m.x, m.y, m.z, c.x, c.y, c.z, reach)) continue;
                if (ShieldRules.decide(facts(p, s, e), pvp) != ShieldRules.Action.PUSH_OUT) continue;
                double[] d = ShieldMath.pushOut(m.x, m.y, m.z, c.x, c.y, c.z, reach, PUSH_MARGIN);
                if (d[0] == 0 && d[2] == 0) continue;
                e.move(MoverType.SELF, new Vec3(d[0], 0, d[2]));
                double len = Math.sqrt(d[0] * d[0] + d[2] * d[2]);
                e.setDeltaMovement(d[0] / len * PUSH_SPEED, e.getDeltaMovement().y, d[2] / len * PUSH_SPEED);
                e.hurtMarked = true;
                s.blocked++;
                edge(level, p, s, (LivingEntity) e, now);
            }
        }
    }

    // ------------------------------------------------------------------ #509: outgoing shots, trapping, explosions

    /** #509: the tag a projectile sent back by reflect carries, so it may leave the sphere whatever "My shots pass" says. */
    static final String REFLECTED = "draconicascension.shield_reflected";
    /** #509: a trapped thing ends this far inside the edge, moving inward at this speed. */
    static final double TRAP_MARGIN = 0.3, TRAP_SPEED = 0.2;
    /** #509: a trapped thing found this far past the edge (it was teleported) is let go. */
    static final double TRAP_LOST = 3;

    /** "My shots pass" is on: allowed on the server and set on the gauntlet. */
    static boolean myShots(State s) {
        return deflect(s).myShots() && ShieldOptions.of(s.stack).myShots();
    }

    /**
     * #509: a planted dome keeps {@code e} inside. A mob (not a friend, not listed) or another player (only with
     * {@code trapPlayers}, where PvP, {@code worksInPvp} and teams allow, not in creative or spectator) whose middle is
     * inside the sphere is kept in until the dome ends: moved back to {@value #TRAP_MARGIN} inside the edge when it
     * reaches it. A hostile one also takes the edge damage. True when the dome looks after {@code e} (it is trapped), so
     * the push-out rule leaves it alone.
     */
    static boolean trap(ServerLevel level, Player p, State s, Entity e, Vec3 c, double r, long now) {
        ShieldMath.Deflect d = deflect(s);
        if (e instanceof Player other) {
            if (!d.trapPlayers() || other.isSpectator() || other.isCreative() || !tuning(s).pvp() || !other.canHarmPlayer(p) || friend(p, s, other))
                return false;
        } else if (!d.trapMobs() || listed(blockList(s), e) || friend(p, s, e)) return false;
        Vec3 m = e.getBoundingBox().getCenter();
        double d2 = ShieldMath.dist2(m.x, m.y, m.z, c.x, c.y, c.z);
        if (!s.trapped.contains(e.getId())) {
            if (d2 > r * r) return false;
            s.trapped.add(e.getId());
        } else if (d2 > sq(r + TRAP_LOST)) {
            s.trapped.remove(e.getId());
            return false;
        }
        double in = Math.max(0.5, r - e.getBbWidth() / 2);
        double[] v = ShieldMath.pushIn(m.x, m.y, m.z, c.x, c.y, c.z, in, TRAP_MARGIN);
        if (v[0] == 0 && v[1] == 0 && v[2] == 0) return true;
        if (e instanceof Player) e.teleportTo(e.getX() + v[0], e.getY() + v[1], e.getZ() + v[2]);
        else e.move(MoverType.SELF, new Vec3(v[0], v[1], v[2]));
        double len = Math.sqrt(v[0] * v[0] + v[2] * v[2]);
        if (len > 1e-6) e.setDeltaMovement(v[0] / len * TRAP_SPEED, e.getDeltaMovement().y, v[2] / len * TRAP_SPEED);
        e.hurtMarked = true;
        s.keptIn++;
        ripple(level, p, s, m, now);
        if (e instanceof Enemy && e instanceof LivingEntity mob) edge(level, p, s, mob, now);
        return true;
    }

    /** Shields up now (their wearers), for blasts. Weak, so a gone player is dropped; only touched on the server thread. */
    static final java.util.Set<Player> UP = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /**
     * #509: a blast goes off. Every shield up in that level and near enough ({@link #hold}), nearest to the blast's
     * middle first, takes out of the blast's lists the blocks and entities on its far side.
     */
    static void onDetonate(ExplosionEvent.Detonate e) {
        if (UP.isEmpty() || !(e.getLevel() instanceof ServerLevel level)) return;
        ServerExplosion x = e.getExplosion();
        Vec3 b = x.center();
        long now = level.getGameTime();
        List<Player> near = new ArrayList<>();
        for (Player p : new ArrayList<>(UP)) {
            if (p.level() != level || !p.hasData(ShieldGauntlets.STATE.get())) continue;
            State s = of(p);
            // a shield that is not being ticked (its wearer left) holds nothing
            if (s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty() || s.radius <= 0 || now - s.lastTick > 1 || !deflect(s).explosions()) continue;
            double reach = s.radius + x.radius() * 2 + 2;
            if (center(p, s).distanceToSqr(b) <= reach * reach) near.add(p);
        }
        if (near.isEmpty()) return;
        near.sort(java.util.Comparator.comparingDouble(p -> center(p, of(p)).distanceToSqr(b)));
        for (Player p : near) hold(level, p, of(p), x, e.getAffectedBlocks(), e.getAffectedEntities(), now);
    }

    /**
     * #509: one shield holds a blast: the blocks and entities on the other side of its edge from the blast's middle are
     * taken out of the blast's lists (so they are not broken, hurt or pushed), for the tier's {@code blastCostPerPower}
     * times the blast's power; a ripple shows where it meets the edge, and it counts as a hit. Nothing to hold (all on one
     * side), a listed source (a boss), too little charge: it does nothing. A blast over {@code maxBlastPower} breaks the
     * shield and goes through. True when it held.
     */
    static boolean hold(ServerLevel level, Player p, State s, ServerExplosion x, List<net.minecraft.core.BlockPos> blocks, List<Entity> entities, long now) {
        ShieldRules.BlockList bl = blockList(s);
        if (x.getDirectSourceEntity() != null && listed(bl, x.getDirectSourceEntity())
                || x.getIndirectSourceEntity() != null && listed(bl, x.getIndirectSourceEntity())) return false;
        Vec3 c = center(p, s), b = x.center();
        double r = s.radius;
        java.util.function.Predicate<net.minecraft.core.BlockPos> blockHeld = pos ->
                ShieldMath.otherSide(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, b.x, b.y, b.z, c.x, c.y, c.z, r);
        java.util.function.Predicate<Entity> entityHeld = en -> {
            Vec3 m = en.getBoundingBox().getCenter();
            return ShieldMath.otherSide(m.x, m.y, m.z, b.x, b.y, b.z, c.x, c.y, c.z, r);
        };
        // count first: an explosion without blocks hands over an unmodifiable empty list
        boolean anyBlock = blocks.stream().anyMatch(blockHeld), anyEntity = entities.stream().anyMatch(entityHeld);
        if (!anyBlock && !anyEntity) return false;
        int tier = tierOf(s.stack);
        float power = x.radius();
        ShieldMath.Deflect d = deflect(s);
        if (ShieldMath.blastOverloads(d, tier, power)) {
            s.blastsThrough++;
            breakShield(level, p, s, now);
            return false;
        }
        long cost = ShieldMath.blastCost(d, tier, power);
        if (s.stored() < cost) return false;
        s.pending += cost;
        if (anyBlock) blocks.removeIf(blockHeld);
        if (anyEntity) entities.removeIf(entityHeld);
        s.blastsHeld++;
        ripple(level, p, s, b, now);
        hit(p, s, 0, now);
        return true;
    }

    // ------------------------------------------------------------------ edge damage (#506)

    /**
     * #506: a hostile mob the edge pushed out takes the tier's {@code edgeDamageAmount}, for {@code edgeCost}, at most
     * once per {@code edgeCooldownTicks} per mob. Only while the server and the gauntlet both have edge damage on, and the
     * charge pays for it; never friends or listed mobs ({@link ShieldRules#edgeHurts}). The damage is DA's own
     * {@code shield_edge} type, from the wearer, with no knockback. True when it hurt.
     */
    static boolean edge(ServerLevel level, Player p, State s, LivingEntity mob, long now) {
        ShieldMath.Edge k = edge(s);
        if (!k.on() || s.stack.isEmpty() || !ShieldOptions.of(s.stack).edgeDamage()) return false;
        if (!ShieldRules.edgeHurts(facts(p, s, mob))) return false;
        int tier = tierOf(s.stack);
        float damage = ShieldMath.edgeDamage(k, tier);
        long cost = ShieldMath.edgeCost(k, tier);
        if (damage <= 0 || s.stored() < cost) return false;
        if (s.edgeHits.containsKey(mob.getId()) && !ShieldMath.edgeReady(k, now, s.edgeHits.get(mob.getId()))) return false;
        if (s.edgeHits.size() > 64) s.edgeHits.int2LongEntrySet().removeIf(en -> ShieldMath.edgeReady(k, now, en.getLongValue()));
        s.edgeHits.put(mob.getId(), now);
        var types = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        if (!mob.hurtServer(level, new DamageSource(types.getOrThrow(ShieldGauntlets.EDGE_DAMAGE), p), damage)) return false;
        s.pending += cost;
        s.edgeHurt++;
        Vec3 m = mob.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y, m.z, 5, 0.2, 0.3, 0.2, 0.05);
        return true;
    }

    // ------------------------------------------------------------------ rules

    /** What the shield knows about {@code e}: its kind, the block list, friends, and for a projectile its shooter. */
    static ShieldRules.Facts facts(Player p, State s, Entity e) {
        ShieldRules.BlockList bl = blockList(s);
        if (e instanceof Projectile pr) {
            Entity owner = pr.getOwner();
            boolean listed = listed(bl, pr) || owner != null && listed(bl, owner);
            boolean fromPlayer = owner instanceof Player && owner != p;
            boolean mayHarm = fromPlayer && ((Player) owner).canHarmPlayer(p);
            boolean friend = owner != null && owner != p && friend(p, s, owner);
            return new ShieldRules.Facts(ShieldRules.Kind.PROJECTILE, listed, owner == p, fromPlayer, mayHarm, friend, reflectable(p, pr, owner));
        }
        ShieldRules.Kind kind = e instanceof Enemy ? ShieldRules.Kind.HOSTILE
                : e instanceof NeutralMob || e instanceof Mob m && m.getTarget() == p ? ShieldRules.Kind.NEUTRAL : ShieldRules.Kind.OTHER;
        return new ShieldRules.Facts(kind, listed(bl, e), false, false, false, friend(p, s, e));
    }

    // ------------------------------------------------------------------ friends (step 2)

    /** The gauntlet's friends setting ({@link ShieldRules.Friends} bits); unset: the server's defaults. */
    public static int friends(ItemStack stack, ShieldMath.Combat k) {
        Integer f = stack.get(ShieldGauntlets.FRIENDS.get());
        return f != null ? f & ShieldRules.Friends.BOTH : ShieldRules.Friends.of(k.friendsTeam(), k.friendsPets());
    }

    /**
     * Does {@code e} pass as the wearer's friend: a player on the wearer's team, or a tamed animal owned by the wearer or
     * by someone on the team (DA's one team rule, {@link TeamAccess#sameTeam}: FTB Teams, scoreboard team, /rift party),
     * as the gauntlet's friends setting allows.
     */
    static boolean friend(Player p, State s, Entity e) {
        if (e == p || s.stack.isEmpty()) return false;
        int friends = friends(s.stack, combat(s));
        if (friends == ShieldRules.Friends.NONE) return false;
        var server = p.level().getServer();
        if (e instanceof Player other) return ShieldRules.Friends.friend(friends, TeamAccess.sameTeam(server, p.getUUID(), other.getUUID()), false, false);
        if (e instanceof OwnableEntity pet) {
            EntityReference<LivingEntity> ref = pet.getOwnerReference();
            if (ref == null) return false;
            java.util.UUID owner = ref.getUUID();
            boolean mine = owner.equals(p.getUUID());
            return ShieldRules.Friends.friend(friends, false, mine, !mine && TeamAccess.sameTeam(server, p.getUUID(), owner));
        }
        return false;
    }

    // ------------------------------------------------------------------ reflect (step 2)

    /** Reflect is on for the working gauntlet: allowed on the server, Draconic or Chaotic, and turned on by the wearer. */
    static boolean reflects(State s) {
        return !s.stack.isEmpty() && ShieldMath.canReflect(combat(s), tierOf(s.stack)) && Boolean.TRUE.equals(s.stack.get(ShieldGauntlets.REFLECT.get()));
    }

    /**
     * Can {@code pr} be sent back? Its shooter is a living thing (not the wearer) still in the world within
     * {@value #REFLECT_RANGE} blocks, and it is a kind that flies straight back: arrows (not a player's trident: its
     * loyalty would bring it to the wearer), fireballs, wither skulls and wind charges, snowballs, llama spit. Potions,
     * eggs, ender pearls, bottles o' enchanting, fireworks, fishing hooks and shulker bullets (they home in) are stopped.
     */
    static boolean reflectable(Player p, Projectile pr, Entity owner) {
        if (!(owner instanceof LivingEntity shooter) || owner == p || !shooter.isAlive() || shooter.level() != p.level()) return false;
        if (shooter.distanceToSqr(pr) > REFLECT_RANGE * REFLECT_RANGE) return false;
        if (pr instanceof ThrownTrident) return !(owner instanceof Player);
        return pr instanceof AbstractArrow || pr instanceof AbstractHurtingProjectile || pr instanceof Snowball || pr instanceof LlamaSpit;
    }

    /**
     * Sends {@code pr} back at its shooter, as the wearer's own (so it hurts the shooter and the shield lets it go), for
     * the tier's {@code reflectCost}. False when the gauntlet is short of that: the caller stops it instead.
     */
    static boolean reflect(ServerLevel level, Player p, State s, Projectile pr) {
        long cost = combat(s).reflectCost()[ShieldMath.t(tierOf(s.stack))];
        if (s.stored() < cost || !(pr.getOwner() instanceof LivingEntity shooter)) return false;
        s.pending += cost;
        Vec3 v = pr.getDeltaMovement();
        double speed = Math.max(REFLECT_MIN_SPEED, v.length());
        Vec3 t = shooter.getBoundingBox().getCenter();
        double[] a = ShieldMath.aim(pr.getX(), pr.getY(), pr.getZ(), t.x, t.y, t.z, speed, pr.isNoGravity() ? 0 : pr.getGravity());
        Vec3 out = new Vec3(a[0], a[1], a[2]);
        pr.deflect((proj, by, random) -> {
            proj.setDeltaMovement(out);
            double flat = out.horizontalDistance();
            proj.setYRot((float) (net.minecraft.util.Mth.atan2(out.x, out.z) * (180F / Math.PI)));
            proj.setXRot((float) (net.minecraft.util.Mth.atan2(out.y, flat) * (180F / Math.PI)));
            proj.yRotO = proj.getYRot();
            proj.xRotO = proj.getXRot();
            proj.needsSync = true;
        }, p, EntityReference.of(p), false);
        pr.hurtMarked = true;
        pr.addTag(REFLECTED); // #509: it may go out through the shield
        s.reflected++;
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pr.getX(), pr.getY(), pr.getZ(), 8, 0.15, 0.15, 0.15, 0.08);
        level.playSound(null, pr.getX(), pr.getY(), pr.getZ(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 0.7F, 1.2F);
        return true;
    }

    // ------------------------------------------------------------------ knockback pulse (step 2)

    /**
     * Throws hostile and neutral mobs within the edge (and {@value #PULSE_EXTRA} past it) out past the edge, for the
     * tier's {@code pulseCost}; then the cooldown. Friends, listed mobs and players stay. Null when it went off, else
     * the reason it didn't (a lang key part): off, cooldown, charge.
     */
    static String pulse(ServerLevel level, Player p, State s, long now) {
        if (s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty()) return "off";
        ShieldMath.Combat k = combat(s);
        if (!ShieldMath.pulseReady(k, now, s.lastPulse)) return "cooldown";
        long cost = k.pulseCost()[ShieldMath.t(tierOf(s.stack))];
        if (s.stored() < cost) return "charge";
        s.pending += cost;
        s.lastPulse = now;
        s.pulses++;
        double r = s.radius;
        Vec3 c = center(p, s);
        for (Entity e : level.getEntities(p, new AABB(c, c).inflate(r + PULSE_EXTRA))) {
            if (!(e instanceof Mob mob) || !mob.isAlive()) continue;
            Vec3 m = mob.getBoundingBox().getCenter();
            double reach = r + mob.getBbWidth() / 2;
            if (!ShieldMath.inside(m.x, m.y, m.z, c.x, c.y, c.z, reach + PULSE_EXTRA)) continue;
            if (!ShieldRules.pulsePushes(facts(p, s, mob))) continue;
            double[] d = ShieldMath.pushOut(m.x, m.y, m.z, c.x, c.y, c.z, reach, PUSH_MARGIN);
            if (d[0] != 0 || d[2] != 0) mob.move(MoverType.SELF, new Vec3(d[0], 0, d[2]));
            double[] out = ShieldMath.outward(m.x, m.z, c.x, c.z);
            mob.setDeltaMovement(out[0] * PULSE_SPEED, PULSE_LIFT, out[1] * PULSE_SPEED);
            mob.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.PLAYERS, 0.8F, 0.9F);
        return null;
    }

    // ------------------------------------------------------------------ overload and low power (step 2)

    /** A hit the shield took (a projectile, a melee hit): it counts toward the overload and wakes the shield. */
    static void hit(Player p, State s, float damage, long now) {
        ShieldMath.Combat k = combat(s);
        s.hits = s.hits.add(now, k.hitWindow());
        if (ShieldMath.overloaded(k, tierOf(s.stack), s.hits, damage) && p.level() instanceof ServerLevel level) {
            breakShield(level, p, s, now);
            return;
        }
        activate(p, s, now);
    }

    /** The shield breaks: off until its break time is over, with the shield-break sound and a ring of sparks. */
    static void breakShield(ServerLevel level, Player p, State s, long now) {
        ShieldMath.Combat k = combat(s);
        int tier = tierOf(s.stack);
        long until = ShieldMath.brokenUntil(k, tier, now);
        Vec3 c = center(p, s);
        double r = s.radius;
        s.brokenUntil = until;
        s.activeUntil = Long.MIN_VALUE;
        s.hits = ShieldMath.Hits.NONE;
        s.breaks++;
        if (setMode(p, s, ShieldMath.Mode.OFF, tier, 0)) commit(s);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 3, 0.1, 0.4, 0.1, 0.05);
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        Feedback.bar(p, Feedback.Kind.FAIL, MSG + "broken", NumberFormat.seconds(until - now));
    }

    /** A broken shield's time is over: it can come up again (if it has the energy). */
    static void restore(ServerLevel level, Player p, State s) {
        s.brokenUntil = Long.MIN_VALUE;
        s.hits = ShieldMath.Hits.NONE;
        toPlayer(p, SoundEvents.BEACON_ACTIVATE, 0.5F, 1.6F);
        Feedback.bar(p, Feedback.Kind.DONE, MSG + "restored");
    }

    /** Once when the charge drops under the low-power line: an action-bar line and a low note only the wearer hears. */
    static void lowPower(ServerLevel level, Player p, State s) {
        if (s.stack.isEmpty()) return;
        ShieldMath.Combat k = combat(s);
        boolean low = ShieldMath.lowPower(s.stored(), ShieldMath.capacity(tuning(s), tierOf(s.stack)), k.lowPowerPercent());
        if (!low) {
            s.warned = false;
            return;
        }
        if (s.warned) return;
        s.warned = true;
        s.lowWarnings++;
        Feedback.bar(p, Feedback.Kind.NOTICE, MSG + "low_power", k.lowPowerPercent());
        toPlayer(p, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.6F);
    }

    /** A sound only {@code p} hears (nothing for a fake player). */
    static void toPlayer(Player p, SoundEvent sound, float volume, float pitch) {
        if (!(p instanceof ServerPlayer sp) || sp instanceof FakePlayer || sp.connection == null) return;
        sp.connection.send(new ClientboundSoundPacket(Holder.direct(sound), SoundSource.PLAYERS, p.getX(), p.getEyeY(), p.getZ(), volume, pitch,
                p.getRandom().nextLong()));
    }

    // ------------------------------------------------------------------ keys (step 2)

    /** Lang key prefix of the shield's action-bar lines. */
    static final String MSG = "msg.draconicascension.shield_gauntlet.";

    /**
     * A Shield Gauntlet key ({@link ShieldNet.Key}): the pulse, the next friends setting, or reflect on / off. Works on
     * the gauntlet that works now (or the first one worn); the answer goes on the action bar.
     */
    public static void onKey(Player p, int action) {
        if (!(p.level() instanceof ServerLevel level)) return;
        if (action == ShieldNet.Key.CHRONO) { // #513: its own gauntlet (the one with the module), its own answers
            dev.restjack.draconicascension.chrono.ChronoBurst.onKey(p);
            return;
        }
        long now = level.getGameTime();
        State s = of(p);
        if (s.stack.isEmpty()) rescan(p, s, now);
        ItemStack stack = s.stack;
        if (stack.isEmpty()) {
            Feedback.bar(p, Feedback.Kind.FAIL, MSG + "none");
            return;
        }
        ShieldMath.Combat k = combat(s);
        switch (action) {
            case ShieldNet.Key.PULSE -> {
                String why = pulse(level, p, s, now);
                if (why == null) commit(s);
                else if (why.equals("cooldown")) Feedback.bar(p, Feedback.Kind.NOTICE, MSG + "pulse.cooldown", NumberFormat.seconds(ShieldMath.pulseWait(k, now, s.lastPulse)));
                else Feedback.bar(p, Feedback.Kind.FAIL, MSG + "pulse." + why);
            }
            case ShieldNet.Key.FRIENDS -> {
                int next = ShieldRules.Friends.next(friends(stack, k));
                stack.set(ShieldGauntlets.FRIENDS.get(), next);
                commit(s);
                Feedback.bar(p, Feedback.Kind.DONE, MSG + "friends.set", Component.translatable(TIP + "friends." + ShieldRules.Friends.id(next)));
            }
            case ShieldNet.Key.REFLECT -> {
                int tier = tierOf(stack);
                if (!k.reflect()) Feedback.bar(p, Feedback.Kind.FAIL, MSG + "reflect.server_off");
                else if (!ShieldMath.canReflect(k, tier)) Feedback.bar(p, Feedback.Kind.FAIL, MSG + "reflect.tier");
                else {
                    boolean on = !Boolean.TRUE.equals(stack.get(ShieldGauntlets.REFLECT.get()));
                    stack.set(ShieldGauntlets.REFLECT.get(), on);
                    commit(s);
                    Feedback.bar(p, Feedback.Kind.DONE, MSG + (on ? "reflect.on" : "reflect.off"));
                }
            }
            case ShieldNet.Key.PLANT -> {
                long wait = ShieldMath.plantWait(deflect(s), now, s.lastPlantEnd);
                if (s.planted != null) pickUp(p, s, "picked_up");
                else if (s.mode == ShieldMath.Mode.OFF || s.radius <= 0) Feedback.bar(p, Feedback.Kind.FAIL, MSG + "plant.off");
                else if (wait > 0) Feedback.bar(p, Feedback.Kind.NOTICE, MSG + "plant.cooldown", NumberFormat.seconds(wait)); // #509
                else plant(p, s);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ planted dome (step 3)

    /**
     * Leaves the sphere where it is now (the wearer's middle) as a base defence; the next tick tells the clients. #509:
     * for the tier's {@code plantSeconds} at most.
     */
    static void plant(Player p, State s) {
        long now = p.level().getGameTime();
        ShieldMath.Deflect d = deflect(s);
        s.planted = center(p, s);
        // #509: the ground ring only where there is ground: planted in the air (jumping, flying) the dome has none
        s.plantedDrop = p.onGround() ? p.getBbHeight() / 2 : 0;
        s.plantedIn = p.level().dimension();
        s.plantedUntil = ShieldMath.plantedUntil(d, tierOf(s.stack), now);
        s.plantedTotal = s.plantedUntil == Long.MAX_VALUE ? 0 : (int) (s.plantedUntil - now);
        s.trapped.clear();
        if (p.level() instanceof ServerLevel level)
            level.playSound(null, s.planted.x, s.planted.y, s.planted.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.4F);
        if (s.plantedTotal > 0) Feedback.bar(p, Feedback.Kind.DONE, MSG + "plant.done_timed", NumberFormat.seconds(s.plantedTotal), utility(s).plantRange());
        else Feedback.bar(p, Feedback.Kind.DONE, MSG + "plant.done", utility(s).plantRange());
    }

    /**
     * The planted dome goes back to the wearer; {@code why}: picked_up (the key), far (walked too far away) or time (#509:
     * its time is up). What it kept in is let go, and the plant cooldown starts.
     */
    static void pickUp(Player p, State s, String why) {
        if (s.planted == null) return;
        s.planted = null;
        s.plantedUntil = Long.MAX_VALUE;
        s.lastPlantEnd = p.level().getGameTime();
        s.trapped.clear();
        s.resend = true;
        toPlayer(p, SoundEvents.BEACON_DEACTIVATE, 0.5F, 1.4F);
        Feedback.bar(p, why.equals("picked_up") ? Feedback.Kind.DONE : Feedback.Kind.NOTICE, MSG + "plant." + why);
    }

    // ------------------------------------------------------------------ fall and fire cover (step 3)

    /**
     * The damage left after the shield took its part: fall damage for {@code fallCostPerDamage} a point (all of it, or
     * what the charge pays for), lava and fire damage while the contact is covered ({@link #fireContact}). Only while the
     * shield is up and the wearer is inside it; anything else is left as it is. Neither counts as a hit.
     */
    public static float cover(Player p, DamageSource source, float amount, long now) {
        State s = of(p);
        if (amount <= 0 || s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty() || !insideShield(p, s)) return amount;
        ShieldMath.Utility k = utility(s);
        if (source.is(DamageTypeTags.IS_FALL)) {
            if (!k.fallCover()) return amount;
            float covered = ShieldMath.fallCovered(amount, s.stored(), k.fallCost());
            if (covered <= 0) return amount;
            s.pending += Math.min(s.stored(), ShieldMath.fallCost(covered, k.fallCost()));
            s.fallTaken += covered;
            if (p.level() instanceof ServerLevel level)
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.1, p.getZ(), 10, 0.4, 0.05, 0.4, 0.05);
            float left = amount - covered;
            return left < 0.01F ? 0 : left;
        }
        if (source.is(DamageTypeTags.IS_FIRE)) return fireContact(p, s, now) ? 0 : amount;
        return amount;
    }

    /** The wearer is in lava or burning, and could be hurt by it. */
    static boolean hot(Player p) {
        return (p.isInLava() || p.isOnFire()) && !p.fireImmune() && !p.hasEffect(MobEffects.FIRE_RESISTANCE) && !p.getAbilities().invulnerable;
    }

    /**
     * One tick of lava or fire contact at {@code now} (once a tick, from the player tick or the damage, whichever comes
     * first): covered while the shield is up around the wearer, the contact is younger than {@code fireCoverSeconds}
     * and the charge pays {@code fireCostPerTick}. A contact starts again after 3 seconds out of the heat. When the
     * cover runs out the wearer is told once.
     */
    static boolean fireContact(Player p, State s, long now) {
        if (s.fireTick == now) return s.fireCovering;
        s.fireStart = ShieldMath.fireStart(now, s.lastHot, s.fireStart);
        if (s.fireStart == now) s.fireWarned = false;
        s.lastHot = now;
        s.fireTick = now;
        ShieldMath.Utility k = utility(s);
        boolean up = s.mode != ShieldMath.Mode.OFF && !s.stack.isEmpty() && insideShield(p, s) && k.fireCover();
        boolean ok = up && ShieldMath.fireCovered(k, now, s.fireStart) && s.stored() >= k.fireCost();
        if (ok) {
            s.pending += k.fireCost();
            s.fireCovered++;
        } else if (up && !s.fireWarned) {
            s.fireWarned = true;
            Feedback.bar(p, Feedback.Kind.NOTICE, MSG + "fire_used_up");
        }
        s.fireCovering = ok;
        return ok;
    }

    // ------------------------------------------------------------------ power from worn armor (step 3)

    /**
     * Tops the working gauntlet up from a worn Draconic Evolution chestpiece (armor slots, then Curios), at most what a
     * charger could put in over a second, never taking the chestpiece under {@code armorReservePercent}. The energy is
     * moved the way Draconic's own armor spends it ({@code modifyEnergyStored}), so it works whatever the chestpiece's
     * transfer settings. Called right after a commit. The energy taken.
     */
    static long topUp(Player p, State s) {
        ShieldMath.Utility k = utility(s);
        if (!k.armorTopUp() || s.stack.isEmpty()) return 0;
        long cap = ShieldMath.capacity(tuning(s), tierOf(s.stack));
        long room = cap - s.stored(), max = ShieldMath.receiveRate(cap) * COMMIT_TICKS, got = 0;
        if (room <= 0) return 0;
        List<Worn> armor = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.VALUES)
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && p.getItemBySlot(slot).getItem() instanceof IModularArmor)
                armor.add(new Worn(p.getItemBySlot(slot), null, -1));
        IItemHandlerModifiable curios = s.testCurios != null ? s.testCurios : ChargeService.curios(p);
        if (curios != null) for (int i = 0; i < curios.getSlots(); i++)
            if (curios.getStackInSlot(i).getItem() instanceof IModularArmor) armor.add(new Worn(curios.getStackInSlot(i), curios, i));
        for (Worn w : armor) {
            if (got >= room || got >= max) break;
            IOPStorage st = EnergyUtils.getStorage(w.stack());
            if (st == null) continue;
            long before = st.getOPStored();
            long take = ShieldMath.armorTake(k, room - got, max - got, before, st.getMaxOPStored());
            if (take <= 0) continue;
            st.modifyEnergyStored(-take);
            long done = Math.max(0, before - st.getOPStored());
            if (done <= 0) continue;
            got += done;
            if (w.handler() != null) w.handler().setStackInSlot(w.slot(), w.stack());
        }
        if (got > 0) {
            ShieldEnergy.set(s.stack, ShieldEnergy.stored(s.stack) + got);
            s.fromArmor += got;
        }
        return got;
    }

    // ------------------------------------------------------------------ ripple (step 3)

    /** A ripple where something hit the shield: {@code at} moved onto the sphere's edge. At most one per {@value #RIPPLE_TICKS} ticks. */
    static void ripple(ServerLevel level, Player p, State s, Vec3 at, long now) {
        if (now - s.lastRipple < RIPPLE_TICKS || s.radius <= 0) return;
        s.lastRipple = now;
        Vec3 c = center(p, s);
        Vec3 d = at.subtract(c);
        double len = d.length();
        Vec3 dir = len < 1e-3 ? new Vec3(0, 1, 0) : d.scale(1 / len);
        s.ripples++;
        ShieldNet.ripple(level, p, c.add(dir.scale(s.radius)));
    }

    /** Lang key prefix of the tooltip lines (the friends names are shared). */
    static final String TIP = "tooltip.draconicascension.shield_gauntlet.";

    private static final Map<String, TagKey<EntityType<?>>> TAGS = new ConcurrentHashMap<>();

    static boolean listed(ShieldRules.BlockList bl, Entity e) {
        if (bl.isEmpty()) return false;
        EntityType<?> type = e.getType();
        return bl.matches(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(),
                t -> type.builtInRegistryHolder().is(TAGS.computeIfAbsent(t, k -> TagKey.create(Registries.ENTITY_TYPE, Identifier.parse(k)))));
    }

    /**
     * Stops a projectile at the edge: it is removed, without its hit (no explosion, no splash). An arrow or trident a
     * player could pick up drops as its item there, so nothing a player shot is lost.
     */
    static void stop(ServerLevel level, Projectile pr) {
        double x = pr.getX(), y = pr.getY(), z = pr.getZ();
        if (pr instanceof AbstractArrow a && a.pickup == AbstractArrow.Pickup.ALLOWED) {
            ItemStack drop = a.getPickupItemStackOrigin().copy();
            if (!drop.isEmpty()) {
                ItemEntity item = new ItemEntity(level, x, y, z, drop);
                item.setDeltaMovement(Vec3.ZERO);
                level.addFreshEntity(item);
            }
        }
        pr.discard();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 6, 0.15, 0.15, 0.15, 0.05);
        level.playSound(null, x, y, z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.5F, 1.3F);
    }

    /** A projectile landed on the shield (stopped or sent back): it counts toward the overload and wakes the shield. */
    static void blocked(Player p, State s, long now) {
        s.blocked++;
        hit(p, s, 0, now);
    }

    /**
     * Makes a working shield active for the configured time (from now). Waking from standby sends a knockback pulse when
     * the server has {@code pulseOnHit} on (and the cooldown and charge allow).
     */
    static void activate(Player p, State s, long now) {
        s.activeUntil = ShieldMath.activeUntil(tuning(s), now);
        if (s.mode == ShieldMath.Mode.STANDBY && setMode(p, s, ShieldMath.Mode.ACTIVE, s.tier, s.radius)) {
            // #506: the gauntlet's own Pulse on hit as well as the server's
            if (combat(s).pulseOnHit() && ShieldOptions.of(s.stack).pulseOnHit() && p.level() instanceof ServerLevel level) pulse(level, p, s, now);
            commit(s);
        }
    }

    // ------------------------------------------------------------------ the worn gauntlet

    /** A gauntlet the player wears: its stack and where it is (a Curios handler slot, or the off hand). */
    public record Worn(ItemStack stack, IItemHandlerModifiable handler, int slot) {}

    /**
     * Every gauntlet the player wears, Curios slots first, then the off hand. Curios is reached only through Brandon's
     * Core's equipment manager ({@link ChargeService#curios}; Draconic Evolution sets it only when Curios is installed),
     * so DA has no Curios dependency. The {@code curios:hands} tag lets the gauntlet into the hands slot. The main hand
     * does not count (#501): it holds tools and weapons, and a gauntlet there would switch on and off with the hotbar.
     */
    public static List<Worn> worn(Player p, State s) {
        List<Worn> out = new ArrayList<>();
        IItemHandlerModifiable curios = s != null && s.testCurios != null ? s.testCurios : ChargeService.curios(p);
        if (curios != null) {
            for (int i = 0; i < curios.getSlots(); i++) {
                ItemStack st = curios.getStackInSlot(i);
                if (st.getItem() instanceof ShieldGauntletItem) out.add(new Worn(st, curios, i));
            }
        }
        ItemStack off = p.getOffhandItem();
        if (off.getItem() instanceof ShieldGauntletItem) out.add(new Worn(off, null, -1));
        return out;
    }

    private static boolean stillWorn(Player p, State s) {
        if (s.stack.isEmpty()) return true; // nothing to lose; the timed rescan finds a new one
        if (s.handler == null) return p.getOffhandItem() == s.stack;
        return s.slot >= 0 && s.slot < s.handler.getSlots() && s.handler.getStackInSlot(s.slot) == s.stack;
    }

    private static void rescan(Player p, State s, long now) {
        s.lastScan = now;
        List<Worn> worn = worn(p, s);
        List<ShieldMath.Candidate> c = new ArrayList<>(worn.size());
        for (Worn w : worn) c.add(new ShieldMath.Candidate(tierOf(w.stack()), w.stack() == s.stack ? s.stored() : ShieldEnergy.stored(w.stack())));
        int i = ShieldMath.pick(c);
        Worn pick = i < 0 ? null : worn.get(i);
        // #501: only the working gauntlet shows a mode; a spare one (or one loaded with an old look) reads unused
        for (Worn w : worn) if (w != pick && w.stack() != s.stack && w.stack().has(ShieldGauntlets.MODE.get())) clearLook(w);
        if (pick != null && pick.stack() == s.stack) {
            s.handler = pick.handler();
            s.slot = pick.slot();
            return;
        }
        release(s);
        if (pick != null) {
            s.stack = pick.stack();
            s.handler = pick.handler();
            s.slot = pick.slot();
            s.lastCommit = now;
            // a gauntlet put on already low doesn't warn; the warning is for one that runs low while worn
            s.warned = ShieldMath.lowPower(ShieldEnergy.stored(s.stack), ShieldMath.capacity(tuning(s), tierOf(s.stack)), combat(s).lowPowerPercent());
        }
    }

    /** #501: takes the look off a worn gauntlet that doesn't work, and puts it back into its Curios slot so the client sees it. */
    private static void clearLook(Worn w) {
        w.stack().remove(ShieldGauntlets.MODE.get());
        if (w.handler() != null && w.slot() >= 0 && w.slot() < w.handler().getSlots() && w.handler().getStackInSlot(w.slot()) == w.stack())
            w.handler().setStackInSlot(w.slot(), w.stack());
    }

    /**
     * #501: true when {@code stack} is a gauntlet carrying a look it should not: {@code p} has no shield, or works another
     * gauntlet. {@link ShieldGauntletItem#inventoryTick} clears it.
     */
    public static boolean staleLook(Player p, ItemStack stack) {
        if (!stack.has(ShieldGauntlets.MODE.get())) return false;
        return !p.hasData(ShieldGauntlets.STATE.get()) || of(p).stack != stack;
    }

    /** Writes the drain and mode to the stack, and back into its Curios slot so the client sees it. */
    static void commit(State s) {
        if (s.stack.isEmpty()) return;
        if (s.pending > 0) ShieldEnergy.take(s.stack, s.pending);
        s.pending = 0;
        int look = look(s);
        Integer mode = s.stack.get(ShieldGauntlets.MODE.get());
        if (mode == null || mode != look) s.stack.set(ShieldGauntlets.MODE.get(), look);
        if (s.handler != null && s.slot >= 0 && s.slot < s.handler.getSlots() && s.handler.getStackInSlot(s.slot) == s.stack)
            s.handler.setStackInSlot(s.slot, s.stack);
    }

    /**
     * Step 3: the item's look value: the mode's ordinal, plus {@link #LOOK_BROKEN} and {@link #LOOK_PLANTED}. #506:
     * {@link #LOOK_SWITCHED_OFF} when its settings switched it off.
     */
    public static final int LOOK_MODE = 3, LOOK_BROKEN = 4, LOOK_PLANTED = 8, LOOK_SWITCHED_OFF = 16;

    static int look(State s) {
        return s.mode.ordinal() | (s.broken() ? LOOK_BROKEN : 0) | (s.planted != null ? LOOK_PLANTED : 0)
                | (ShieldOptions.of(s.stack).on() ? 0 : LOOK_SWITCHED_OFF);
    }

    // ------------------------------------------------------------------ settings screen (#506)

    /** {@link ShieldNet.Settings#target}: the working worn gauntlet, or the one held in the main hand. */
    public static final int TARGET_WORN = 0, TARGET_MAIN_HAND = 1;

    /**
     * The gauntlet that works for {@code p} as the server picks it (Curios slots, then the off hand; the highest charged
     * tier), or empty. The settings screen edits this one on the client.
     */
    public static ItemStack working(Player p) {
        List<Worn> worn = worn(p, null);
        List<ShieldMath.Candidate> c = new ArrayList<>(worn.size());
        for (Worn w : worn) c.add(new ShieldMath.Candidate(tierOf(w.stack()), ShieldEnergy.stored(w.stack())));
        int i = ShieldMath.pick(c);
        return i < 0 ? ItemStack.EMPTY : worn.get(i).stack();
    }

    /**
     * #506: the settings screen's choices for one gauntlet ({@link ShieldNet.Settings}). The server checks them: the
     * size from 1 to the tier's radius here ({@link ShieldOptions#clean}), reflect only where the server and the tier
     * allow it (else it stays as it was), friends as bits. False (with an action-bar line) when there is no gauntlet.
     */
    public static boolean applySettings(Player p, int target, ShieldOptions options, boolean reflect, int friends) {
        if (!(p.level() instanceof ServerLevel level)) return false;
        State s = of(p);
        ItemStack stack;
        if (target == TARGET_MAIN_HAND) stack = p.getMainHandItem();
        else {
            if (s.stack.isEmpty()) rescan(p, s, level.getGameTime());
            stack = s.stack;
        }
        if (!(stack.getItem() instanceof ShieldGauntletItem g)) {
            Feedback.bar(p, Feedback.Kind.FAIL, MSG + "none");
            return false;
        }
        stack.set(ShieldGauntlets.OPTIONS.get(), options.clean(ShieldMath.radius(tuning(s), g.tier)));
        if (ShieldMath.canReflect(combat(s), g.tier)) stack.set(ShieldGauntlets.REFLECT.get(), reflect);
        stack.set(ShieldGauntlets.FRIENDS.get(), friends & ShieldRules.Friends.BOTH);
        if (stack == s.stack) commit(s);
        return true;
    }

    /** Lets go of the current gauntlet: its drain is written and it reads Off. A planted dome ends with it. */
    static void release(State s) {
        s.planted = null;
        s.trapped.clear();
        if (s.stack.isEmpty()) return;
        s.mode = ShieldMath.Mode.OFF;
        commit(s);
        s.stack.remove(ShieldGauntlets.MODE.get());
        s.stack = ItemStack.EMPTY;
        s.handler = null;
        s.slot = -1;
        s.activeUntil = Long.MIN_VALUE;
        // a break belongs to the player, not the gauntlet: swapping gauntlets does not skip the break time
    }
}
