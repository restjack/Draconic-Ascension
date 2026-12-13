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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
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
 * Hook for step 3: {@link #center} (a planted dome).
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
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof Player wearer && e.getEntity() instanceof ServerPlayer viewer && wearer.hasData(ShieldGauntlets.STATE.get()))
                ShieldNet.sendTo(viewer, ShieldNet.dome(wearer, of(wearer)));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity().hasData(ShieldGauntlets.STATE.get())) release(of(e.getEntity()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity().hasData(ShieldGauntlets.STATE.get())) of(e.getEntity()).resend = true;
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
        if (s.mode.equals(ShieldMath.Mode.OFF) || s.stack.isEmpty()) return;
        ShieldRules.Action a = ShieldRules.decide(facts(p, s, e.getProjectile()), tuning(s).pvp(), reflects(s));
        if (a != ShieldRules.Action.STOP && a != ShieldRules.Action.REFLECT) return;
        e.setCanceled(true);
        if (a != ShieldRules.Action.REFLECT || !reflect(level, p, s, e.getProjectile())) stop(level, e.getProjectile());
        blocked(p, s, level.getGameTime());
    }

    static void onDamage(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof Player p && p.level() instanceof ServerLevel level && p.hasData(ShieldGauntlets.STATE.get()))
            onMelee(p, e.getSource(), e.getAmount(), level.getGameTime());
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
        if (s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty()) return false;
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
        if (!stillWorn(p, s) || now - s.lastScan >= RESCAN_TICKS) rescan(p, s, now);
        if (s.stack.isEmpty()) {
            setMode(p, s, ShieldMath.Mode.OFF, -1, 0);
            return;
        }
        ShieldMath.Tuning u = tuning(s);
        int tier = tierOf(s.stack);
        if (s.broken() && now >= s.brokenUntil) restore(level, p, s);
        ShieldMath.Step step = ShieldMath.step(u, tier, s.stored(), now, s.activeUntil, s.brokenUntil);
        s.pending += step.cost();
        boolean changed = setMode(p, s, step.mode(), tier, step.up() ? ShieldMath.radius(u, tier) : 0);
        if (step.up()) enforce(level, p, s, now);
        lowPower(level, p, s);
        if (changed || now - s.lastCommit >= COMMIT_TICKS) {
            commit(s);
            s.lastCommit = now;
        }
    }

    /** Sets the shield's mode and look; tells nearby clients when it changed. True when it changed. */
    static boolean setMode(Player p, State s, ShieldMath.Mode mode, int tier, float radius) {
        s.mode = mode;
        s.tier = tier;
        s.radius = radius;
        if (!s.resend && mode == s.sentMode && tier == s.sentTier && radius == s.sentRadius) return false;
        s.resend = false;
        s.sentMode = mode;
        s.sentTier = tier;
        s.sentRadius = radius;
        ShieldNet.sendNear(p, s);
        return true;
    }

    /** Where the sphere is: the middle of the wearer (step 3 hook: a planted dome stays where it was planted). */
    public static Vec3 center(Player p, State s) {
        return p.position().add(0, p.getBbHeight() / 2, 0);
    }

    private static void enforce(ServerLevel level, Player p, State s, long now) {
        double r = s.radius;
        Vec3 c = center(p, s);
        boolean pvp = tuning(s).pvp(), reflect = reflects(s);
        AABB box = new AABB(c, c).inflate(r + SCAN_EXTRA);
        for (Entity e : level.getEntities(p, box)) {
            if (s.mode == ShieldMath.Mode.OFF) return; // broke on a hit this tick
            if (!e.isAlive() || e.isRemoved()) continue;
            if (e instanceof Projectile pr) {
                Vec3 v = pr.getDeltaMovement();
                if (!ShieldMath.crosses(pr.getX(), pr.getY(), pr.getZ(), v.x, v.y, v.z, c.x, c.y, c.z, r)) continue;
                ShieldRules.Action a = ShieldRules.decide(facts(p, s, pr), pvp, reflect);
                if (a != ShieldRules.Action.STOP && a != ShieldRules.Action.REFLECT) continue;
                if (a != ShieldRules.Action.REFLECT || !reflect(level, p, s, pr)) stop(level, pr);
                blocked(p, s, now);
            } else if (e instanceof Enemy && e instanceof LivingEntity) {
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
            }
        }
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
            default -> {}
        }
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
            if (combat(s).pulseOnHit() && p.level() instanceof ServerLevel level) pulse(level, p, s, now);
            commit(s);
        }
    }

    // ------------------------------------------------------------------ the worn gauntlet

    /** A gauntlet the player wears: its stack and where it is (a Curios handler slot, or the off hand). */
    public record Worn(ItemStack stack, IItemHandlerModifiable handler, int slot) {}

    /**
     * Every gauntlet the player wears, Curios slots first, then the off hand. Curios is reached only through Brandon's
     * Core's equipment manager ({@link ChargeService#curios}; Draconic Evolution sets it only when Curios is installed),
     * so DA has no Curios dependency. The {@code curios:hands} tag lets the gauntlet into the hands slot.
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

    /** Writes the drain and mode to the stack, and back into its Curios slot so the client sees it. */
    static void commit(State s) {
        if (s.stack.isEmpty()) return;
        if (s.pending > 0) ShieldEnergy.take(s.stack, s.pending);
        s.pending = 0;
        Integer mode = s.stack.get(ShieldGauntlets.MODE.get());
        if (mode == null || mode != s.mode.ordinal()) s.stack.set(ShieldGauntlets.MODE.get(), s.mode.ordinal());
        if (s.handler != null && s.slot >= 0 && s.slot < s.handler.getSlots() && s.handler.getStackInSlot(s.slot) == s.stack)
            s.handler.setStackInSlot(s.slot, s.stack);
    }

    /** Lets go of the current gauntlet: its drain is written and it reads Off. */
    static void release(State s) {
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
