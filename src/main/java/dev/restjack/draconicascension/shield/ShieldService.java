package dev.restjack.draconicascension.shield;

import dev.restjack.draconicascension.riftcharge.ChargeService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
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
 * Hooks for the later steps: {@link #center} (step 3: a planted dome), {@link #facts} / {@link ShieldRules.Facts#friend}
 * (step 2: friends), {@link #blocked} (step 2: reflect, overload cost and hit count), {@link State#blocked}.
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

    /** One player's shield. Never saved: rebuilt from the worn gauntlet. */
    public static final class State {
        /** GameTests only: numbers, block list and Curios slots of this player instead of the shared config (#484). */
        public ShieldMath.Tuning testTuning;
        public ShieldRules.BlockList testBlockList;
        public IItemHandlerModifiable testCurios;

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
        /** Things stopped or pushed out so far (tests; step 2 overload). */
        public int blocked;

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
        if (!s.mode.equals(ShieldMath.Mode.OFF) && !s.stack.isEmpty() && ShieldRules.decide(facts(p, s, e.getProjectile()), tuning(s).pvp()) == ShieldRules.Action.STOP) {
            e.setCanceled(true);
            stop(level, e.getProjectile());
            blocked(p, s, level.getGameTime());
        }
    }

    static void onDamage(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof Player p && p.level() instanceof ServerLevel level && p.hasData(ShieldGauntlets.STATE.get()))
            onMelee(p, e.getSource(), level.getGameTime());
    }

    /** A hit on the wearer: a melee one (the attacker hit directly) makes a working shield active. */
    public static boolean onMelee(Player p, DamageSource source, long now) {
        State s = of(p);
        if (s.mode == ShieldMath.Mode.OFF || s.stack.isEmpty()) return false;
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity) || source.getDirectEntity() != attacker || attacker == p) return false;
        boolean fromPlayer = attacker instanceof Player;
        boolean mayHarm = fromPlayer && ((Player) attacker).canHarmPlayer(p);
        if (!ShieldRules.meleeActivates(listed(blockList(s), attacker), fromPlayer, mayHarm, tuning(s).pvp())) return false;
        activate(p, s, now);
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
        ShieldMath.Step step = ShieldMath.step(u, tier, s.stored(), now, s.activeUntil);
        s.pending += step.cost();
        boolean changed = setMode(p, s, step.mode(), tier, step.up() ? ShieldMath.radius(u, tier) : 0);
        if (step.up()) enforce(level, p, s, now);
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
        boolean pvp = tuning(s).pvp();
        AABB box = new AABB(c, c).inflate(r + SCAN_EXTRA);
        for (Entity e : level.getEntities(p, box)) {
            if (!e.isAlive() || e.isRemoved()) continue;
            if (e instanceof Projectile pr) {
                Vec3 v = pr.getDeltaMovement();
                if (!ShieldMath.crosses(pr.getX(), pr.getY(), pr.getZ(), v.x, v.y, v.z, c.x, c.y, c.z, r)) continue;
                if (ShieldRules.decide(facts(p, s, pr), pvp) != ShieldRules.Action.STOP) continue;
                stop(level, pr);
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

    /** What the shield knows about {@code e} (step 2 adds friends here). */
    static ShieldRules.Facts facts(Player p, State s, Entity e) {
        ShieldRules.BlockList bl = blockList(s);
        if (e instanceof Projectile pr) {
            Entity owner = pr.getOwner();
            boolean listed = listed(bl, pr) || owner != null && listed(bl, owner);
            boolean fromPlayer = owner instanceof Player && owner != p;
            boolean mayHarm = fromPlayer && ((Player) owner).canHarmPlayer(p);
            return new ShieldRules.Facts(ShieldRules.Kind.PROJECTILE, listed, owner == p, fromPlayer, mayHarm, false);
        }
        ShieldRules.Kind kind = e instanceof Enemy ? ShieldRules.Kind.HOSTILE : ShieldRules.Kind.OTHER;
        return new ShieldRules.Facts(kind, listed(bl, e), false, false, false, false);
    }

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

    /** Something landed on the shield: it goes active (step 2 hook: reflect, overload). */
    static void blocked(Player p, State s, long now) {
        s.blocked++;
        activate(p, s, now);
    }

    /** Makes a working shield active for the configured time (from now). */
    static void activate(Player p, State s, long now) {
        s.activeUntil = ShieldMath.activeUntil(tuning(s), now);
        if (s.mode == ShieldMath.Mode.STANDBY && setMode(p, s, ShieldMath.Mode.ACTIVE, s.tier, s.radius)) commit(s);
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
    }
}
