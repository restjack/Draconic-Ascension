package dev.restjack.draconicascension.launchpad;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Launch Pad per-entity state (#357): when it was last launched (the cooldown), when a pad last told it "no power" (so
 * the fail sound does not repeat every tick) and the no-fall-damage guard.
 * <p>
 * The state is an entity attachment that is never saved and never copied on death: a player who logs out or dies
 * mid-flight comes back without it, so nobody can stay immune. The guard ends on the first landing (Minecraft's fall
 * event: the fall is cancelled, the guard cleared), on any other damage, or at its timeout ({@code fallGuardSeconds}).
 * Only players get the guard; mobs and items launched with the farm switch fall as usual.
 */
public final class LaunchGuard {
    private LaunchGuard() {}

    /** One entity's launch state. Game times; {@link Long#MIN_VALUE} for never. */
    public static final class State {
        public long lastLaunch = Long.MIN_VALUE, lastFail = Long.MIN_VALUE, guardUntil = Long.MIN_VALUE;
    }

    /** Not saved, not copied on death (no serializer, no copy handler). */
    static AttachmentType<State> type() {
        return LaunchPads.STATE.get();
    }

    /** The entity's state, or null when it has none yet (most entities never step on a pad). */
    public static @Nullable State peek(Entity e) {
        return e.getExistingDataOrNull(type());
    }

    static State of(Entity e) {
        return e.getData(type());
    }

    /** True while the entity is under a fall guard. */
    public static boolean guarded(Entity e) {
        State s = peek(e);
        return s != null && LaunchMath.guarded(e.level().getGameTime(), s.guardUntil);
    }

    /** Sets the guard from now for {@code ticks}. */
    public static void guard(Entity e, int ticks) {
        of(e).guardUntil = LaunchMath.guardUntil(e.level().getGameTime(), ticks);
    }

    public static void clear(Entity e) {
        State s = peek(e);
        if (s != null) s.guardUntil = Long.MIN_VALUE;
    }

    /** Landing: a guarded fall does no damage and ends the guard; an expired guard is cleared. */
    static void onFall(LivingFallEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        State s = peek(e.getEntity());
        if (s == null || s.guardUntil == Long.MIN_VALUE) return;
        boolean protect = LaunchMath.guarded(e.getEntity().level().getGameTime(), s.guardUntil);
        s.guardUntil = Long.MIN_VALUE;
        if (protect) e.setCanceled(true);
    }

    /**
     * Damage: fall damage that gets past the fall event (another mod's fall) is cancelled while guarded; any other
     * damage ends the guard.
     */
    static void onDamage(LivingIncomingDamageEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        State s = peek(e.getEntity());
        if (s == null || s.guardUntil == Long.MIN_VALUE) return;
        boolean protect = LaunchMath.guarded(e.getEntity().level().getGameTime(), s.guardUntil);
        s.guardUntil = Long.MIN_VALUE;
        if (protect && e.getSource().is(DamageTypeTags.IS_FALL)) e.setCanceled(true);
    }
}
