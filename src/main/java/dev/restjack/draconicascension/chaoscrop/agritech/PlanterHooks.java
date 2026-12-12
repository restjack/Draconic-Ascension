package dev.restjack.draconicascension.chaoscrop.agritech;

import com.misterd.agritechevolved.blockentity.custom.AdvancedPlanterBlockEntity;
import com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity;
import com.misterd.agritechevolved.datamap.ATEDataMaps;
import com.misterd.agritechevolved.integration.PlanterPostHarvestEvent;
import com.misterd.agritechevolved.integration.PlanterProcessingTimeEvent;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import dev.restjack.draconicascension.chaoscrop.ChaosFeederTile;
import dev.restjack.draconicascension.chaoscrop.CropConfig;
import dev.restjack.draconicascension.chaoscrop.CropLogic;
import dev.restjack.draconicascension.chaoscrop.PlanterState;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.lang.reflect.Field;

/**
 * AgriTech Evolved planters growing Chaos Seeds on a Chaos Crux. Registered only with AgriTech loaded.
 * <p>
 * AgriTech posts {@link PlanterProcessingTimeEvent} every tick a planter grows, then adds one to its own tick count and
 * is ready once that count reaches the time. It has no way to cancel a tick, so DA counts the ticks itself: a tick
 * counts only if the planter's claimed Chaos Planter Feeder pays {@code opPerTick} for it (and only once per game tick, so
 * speeding the planter up gains nothing). On a tick that doesn't count, DA sets the planter's tick count back by one
 * before AgriTech adds it, so the planter's own stage and percentage stay put while it has no power. The time handed
 * back is "planter ticks so far + ticks still to count" (if the planter's count can't be written, an unpowered tick
 * moves the finish one tick further out instead). Each
 * harvest lasts 5,333 or 5,334 ticks (81 of them = 6 h exactly), whatever modules, soil or fertilizer are in.
 * {@link PlanterPostHarvestEvent} then sets the drops to exactly {@code essencePerHarvest} Chaos Essence: yield
 * modules and fertilizer can't multiply it, and no seeds come out.
 * <p>
 * Fertilizer does nothing here, so the planter takes none while Chaos Seeds are planted ({@link ChaosFertilizer}, #385):
 * the mixins block the fertilizer slot and the harvest's fertilizer use, and {@link #onUse} blocks right-clicking the
 * planter with fertilizer.
 */
public final class PlanterHooks {
    private PlanterHooks() {}

    /** The advanced planter's tick count is private; read it so a reset (seed taken out) starts our count over too. */
    private static final Field ADVANCED_TICKS = field(AdvancedPlanterBlockEntity.class, "growthTicks");

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PlanterHooks::onProcessingTime);
        NeoForge.EVENT_BUS.addListener(PlanterHooks::onPostHarvest);
        NeoForge.EVENT_BUS.addListener(PlanterHooks::onUse);
        ChaosFertilizer.on = true;
    }

    private static Field field(Class<?> c, String name) {
        try {
            Field f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            DraconicAscension.LOG.warn("Chaos crop: can't read {}.{}; planter resets are not seen ({})", c.getSimpleName(), name, e.toString());
            return null;
        }
    }

    /** Sets the planter's own growth tick count; false when it can't be written. */
    static boolean setPlanterTicks(BlockEntity be, int ticks) {
        if (be instanceof PlanterBlockEntity p) {
            p.growthTicks = ticks;
            return true;
        }
        if (be instanceof AdvancedPlanterBlockEntity && ADVANCED_TICKS != null) {
            try {
                ADVANCED_TICKS.setInt(be, ticks);
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }
        return false;
    }

    /** The planter's own growth tick count, or -1 when it can't be read. */
    static int planterTicks(BlockEntity be) {
        if (be instanceof PlanterBlockEntity p) return p.growthTicks;
        if (be instanceof AdvancedPlanterBlockEntity && ADVANCED_TICKS != null) {
            try {
                return ADVANCED_TICKS.getInt(be);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return -1;
            }
        }
        return -1;
    }

    private static boolean chaos(BlockEntity be, ItemStack seed) {
        return be != null && be.getLevel() instanceof ServerLevel && ChaosCrop.isSeeds(seed);
    }

    private static void onProcessingTime(PlanterProcessingTimeEvent e) {
        BlockEntity be = e.getPlanter();
        if (!chaos(be, e.getSeed())) return;
        long now = be.getLevel().getGameTime();
        CropLogic.Tuning u = CropConfig.tuning();
        PlanterState s = be.getData(ChaosCrop.PLANTER.get());

        int read = planterTicks(be);
        int ticks = read >= 0 ? read : (int) Math.min(Integer.MAX_VALUE / 2, s.events);
        // Save (setChanged: chunk dirty, comparators pinged) only when something worth keeping changed, not on every
        // planter tick. lastPlanterTicks alone isn't: a stale lower value only means a restart is spotted a bit later.
        boolean changed = false;
        if (read >= 0 && ticks < s.lastPlanterTicks) { // planter started over
            s.newCycle();
            changed = true;
        }
        if (s.cycleTicks <= 0) {
            CropLogic.Cycle c = CropLogic.nextCycle(s.carry, CropLogic.cycleScaled(u));
            s.cycleTicks = c.ticks();
            s.carry = c.carry();
            changed = true;
        }
        s.lastAsk = now;
        boolean counted = false;
        if (CropConfig.enabled() && now != s.lastTick && s.grown < s.cycleTicks) {
            ChaosFeederTile feeder = ChaosFeederTile.feederOf(be.getLevel(), be.getBlockPos());
            if (feeder != null && feeder.draw(now, u.opPerTick())) {
                s.grown++;
                s.lastTick = now;
                s.lastGrow = now;
                counted = true;
                changed = true;
            }
        }
        // Not counted: undo the tick AgriTech adds after this event, so its stage doesn't creep up without power.
        // That changes the planter's own saved count, so it always saves.
        if (!counted && s.grown < s.cycleTicks && read >= 0 && setPlanterTicks(be, ticks - 1)) {
            ticks--;
            changed = true;
        }
        s.events++;
        if (read < 0) changed = true; // events stands in for the planter's own count, so keep it saved
        s.lastPlanterTicks = ticks;
        e.setProcessingTime(CropLogic.planterTime(ticks, s.grown, s.cycleTicks));
        if (changed) be.setChanged();
    }

    private static void onPostHarvest(PlanterPostHarvestEvent e) {
        BlockEntity be = e.getPlanter();
        if (!chaos(be, e.getSeed())) return;
        e.getDrops().clear();
        e.getDrops().add(new ItemStack(ChaosCrop.essence(), CropConfig.tuning().essencePerHarvest()));
        be.getData(ChaosCrop.PLANTER.get()).newCycle();
        be.setChanged();
    }

    /** The seed slot of a basic or advanced planter, or empty for any other block entity. */
    static ItemStack seedOf(BlockEntity be) {
        if (be instanceof PlanterBlockEntity p) return p.getStack(0);
        if (be instanceof AdvancedPlanterBlockEntity a) return a.getStack(0);
        return ItemStack.EMPTY;
    }

    /**
     * #385: right-clicking a Chaos planter with fertilizer would use one up to push the planter's own count, which DA
     * ignores. Refuse it (both sides, so the hand doesn't swing) and say why. Crouching still opens the screen.
     */
    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity().isCrouching()) return;
        ItemStack held = e.getItemStack();
        if (held.isEmpty() || held.getItem().builtInRegistryHolder().getData(ATEDataMaps.FERTILIZERS) == null) return;
        if (!ChaosFertilizer.refusesFor(seedOf(e.getLevel().getBlockEntity(e.getPos())))) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.FAIL);
        if (!e.getLevel().isClientSide())
            Feedback.bar(e.getEntity(), Feedback.Kind.NOTICE, "msg.draconicascension.chaos_planter.no_fertilizer");
    }
}
