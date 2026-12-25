package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.inventory.BlockToStackHelper;
import com.brandon3055.brandonscore.inventory.InventoryDynamic;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.ConfigProperty;
import com.brandon3055.draconicevolution.api.config.IntegerProperty;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleHelper;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.data.AOEData;
import com.brandon3055.draconicevolution.api.modules.data.SpeedData;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.ModuleCfg;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.brandon3055.draconicevolution.items.equipment.IModularEnergyItem;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Crystal Laser Drill (#375 part 1), Drake to Chaotic: hold use to send a beam at blocks; every block in the area
 * cracks at once and breaks when its own time is done ({@link LaserDrillMath#breakTicks}), for the tier's OP a block.
 * <p>
 * A Draconic modular energy item (module grid, OP, fusion data transfer) that takes Draconic's {@code ENERGY} and
 * {@code MINING_TOOL} modules: Energy (more OP), Speed (faster), AOE (the size, capped by the tier), Junk Filter and
 * Ender Collection (the drops). It is not a Draconic mining tool, so a left-click is a plain hand hit and never
 * Draconic's instant AOE break. Its OP store is receive only: Rift charging and any charger fill it, nothing drains it.
 * <p>
 * Part 2: the modes Area, Ore only, Vein and Tunnel, the range, keep-floor and volume settings (set on the strip, kept in
 * {@link LaserDrills#SETTINGS}), the mining action bar and the low-energy warning at 10%.
 * <p>
 * #401: the Creative Laser Drill is this item with {@link #everything}: Chaotic numbers, every module built in
 * ({@link LaserDrillBuiltIn}), no energy cost, the Creative pink beam (#503).
 */
public class LaserDrillItem extends Item implements IModularEnergyItem, dev.restjack.draconicascension.SteadyInHand {
    /** Property id of the size slider in the module grid's config screen: Draconic's own, so its lang applies. */
    public static final String SIZE_PROP = "mining_aoe";
    /** At most one "out of energy" line a second per player. */
    static final int FAIL_GAP = 20;
    /** Part 2: the settings key's name as bound (set by the client; null on a server). */
    public static Supplier<Component> wheelKey = () -> null;
    /** #608: the client's player, for the tooltip's Rift Link reach line (null on a server or the title screen). */
    public static Supplier<Player> tooltipPlayer = () -> null;
    /** Part 2: the mode names in the tooltip, by mode number. */
    private static final String[] TIP_MODES = {"tooltip.draconicascension.laser_drill.mode.area", "tooltip.draconicascension.laser_drill.mode.ore",
            "tooltip.draconicascension.laser_drill.mode.vein", "tooltip.draconicascension.laser_drill.mode.tunnel"};

    public final int tier;
    /** #401: the Creative Laser Drill: every module built in ({@link LaserDrillBuiltIn}), no energy cost. */
    public final boolean everything;
    private final TechLevel level;

    public LaserDrillItem(TechLevel level, TechProperties props, int tier) {
        this(level, props, tier, false);
    }

    public LaserDrillItem(TechLevel level, TechProperties props, int tier, boolean everything) {
        super(props);
        this.level = level;
        this.tier = tier;
        this.everything = everything;
    }

    /** #401: the beam's and sparks' colour: the tier's, the Creative pink on the Creative drill (#503). */
    public int beamRgb() {
        return everything ? LaserDrillLook.CREATIVE_RGB : dev.restjack.draconicascension.ui.TierColours.rgb(tier);
    }

    @Override
    public TechLevel getTechLevel() {
        return level;
    }

    /** #416: shears for the loot while the drill breaks a shear-able block with its Shears module on ({@link LaserShears}). */
    @Override
    public boolean canPerformAction(net.minecraft.world.item.ItemInstance stack, net.neoforged.neoforge.common.ItemAbility ability) {
        return LaserShears.canShear(stack, ability) || super.canPerformAction(stack, ability);
    }

    @Override
    public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
        int g = everything ? LaserDrillMath.CREATIVE_GRID : LaserDrillMath.GRID[tier];
        ModuleHostImpl host = everything ? new LaserDrillBuiltIn.Host(level, g, "da_laser_drill", ModuleCfg.removeInvalidModules)
                : new dev.restjack.draconicascension.LazyModuleHost(level, g, g, "da_laser_drill", ModuleCfg.removeInvalidModules); // #607: nothing saved on a fresh drill
        host.addCategories(ModuleCategory.MINING_TOOL, LaserModules.CATEGORY);
        host.addPropertyBuilder(props -> {
            AOEData aoe = host.getModuleData(ModuleTypes.AOE);
            // #412: the slider's top is the drill's cap (the Creative drill's own 15x15)
            int max = aoe == null ? 0 : LaserDrillMath.radius(LaserDrillConfig.tuning(), tier, everything, aoe.aoe(), -1);
            if (max > 0) props.add(new IntegerProperty(SIZE_PROP, max).range(0, max).setFormatter(ConfigProperty.IntegerFormatter.AOE));
        });
        return host;
    }

    /** The tier's built-in OP plus Draconic Energy modules; receive only. */
    @Override
    public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        return new ModularOPStorage(host, LaserDrillMath.capacity(u, tier), LaserDrillMath.receive(u, tier), 0).setIOMode(false, true);
    }

    /**
     * Fusion keeps the modules, OP and enchantments (Draconic's own transfer) and, part 2, the strip's settings; part 3 /
     * 3b the links, part 4 the filter, #400 the modules switched off.
     */
    @Override
    public void transferIngredientData(ItemStack result, com.brandon3055.draconicevolution.api.crafting.IFusionInventory inventory, net.minecraft.core.HolderLookup.Provider provider) {
        IModularEnergyItem.super.transferIngredientData(result, inventory, provider);
        ItemStack cat = inventory.getCatalystStack();
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.SETTINGS.get())) LaserDrills.setSettings(result, LaserDrills.settings(cat));
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.LINK.get())) result.set(LaserDrills.LINK.get(), cat.get(LaserDrills.LINK.get()));
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.TANK.get())) result.set(LaserDrills.TANK.get(), cat.get(LaserDrills.TANK.get()));
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.FILTER.get())) result.set(LaserDrills.FILTER.get(), cat.get(LaserDrills.FILTER.get()));
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.OFF.get())) result.set(LaserDrills.OFF.get(), cat.get(LaserDrills.OFF.get())); // #400
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.RESTORE.get())) result.set(LaserDrills.RESTORE.get(), cat.get(LaserDrills.RESTORE.get())); // #437
        if (cat.getItem() instanceof LaserDrillItem && cat.has(LaserDrills.RESTORE_STORE.get()))
            result.set(LaserDrills.RESTORE_STORE.get(), cat.get(LaserDrills.RESTORE_STORE.get())); // #437 (437c): the store goes along
    }

    // ------------------------------------------------------------------ using

    /**
     * Part 3: sneak + use on a container with a Rift Link module links it (or unlinks the linked one). Part 3b: sneak +
     * use on a Rift Tank with a Tank Link module links its channel (it goes first: a Rift Tank holds items too).
     * #511 part 2: sneak + use on a Quarry Controller (or a part of a formed one) links the drill to mark the quarry's box; while linked, sneak + use
     * on blocks marks its two corners ({@code QuarryMarker}). Anything else passes, so the drill fires as usual.
     */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        ItemStack stack = ctx.getItemInHand();
        // #511 part 2: sneak + use on a Quarry Controller links the drill to mark its box; while linked, sneak + use marks corners
        // a casing or the crystal of a formed quarry counts as its controller (it is boxed in once built)
        BlockPos ctrl = ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof dev.restjack.draconicascension.quarry.QuarryTile ? ctx.getClickedPos() : null;
        if (ctrl == null) {
            var q = dev.restjack.draconicascension.quarry.Quarries.formedOf(ctx.getLevel(), ctx.getClickedPos());
            if (q != null) ctrl = q.getBlockPos();
        }
        boolean controller = ctrl != null;
        if (controller || dev.restjack.draconicascension.quarry.QuarryMarker.active(stack)) {
            if (player instanceof ServerPlayer sp) {
                if (controller) dev.restjack.draconicascension.quarry.QuarryMarker.link(sp, stack, ctrl);
                else dev.restjack.draconicascension.quarry.QuarryMarker.mark(sp, stack, ctx.getClickedPos());
            }
            return InteractionResult.SUCCESS;
        }
        LaserModules.Fitted fitted = LaserModules.fitted(stack);
        if (fitted.tankLink() && ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof dev.restjack.draconicascension.tank.TankTile) {
            if (player instanceof ServerPlayer sp) LaserDrillTank.use(sp, stack, ctx.getClickedPos());
            return InteractionResult.SUCCESS;
        }
        if (!fitted.riftLink()) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp))
            return LaserDrillLink.isContainer(ctx.getLevel(), ctx.getClickedPos(), ctx.getClickedFace()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        return LaserDrillLink.use(sp, stack, ctx.getClickedPos(), ctx.getClickedFace()) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // #438: in Area mode use marks a corner (sneak: cancel); the beam stays off
        if (LaserRestoreArea.on(stack)) {
            if (player instanceof ServerPlayer sp) LaserRestoreArea.use(sp, stack, this);
            return InteractionResult.SUCCESS;
        }
        if (LaserDrillPing.wants(level, player, stack)) { // part 3b: sneak + use at the air pings ores, the beam stays off
            if (player instanceof ServerPlayer sp) LaserDrillPing.ping(sp, stack);
            return InteractionResult.SUCCESS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (entity instanceof ServerPlayer p) {
            Tick t = drillTick(p, stack);
            if (t.result() == Result.NO_POWER) p.stopUsingItem();
        }
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity entity, int count) {
        if (entity instanceof ServerPlayer p) {
            LaserDrills.State s = LaserDrills.of(p);
            clear(p.level(), s);
            release(p, s);
            LaserDrillUndo.endDig(p); // #418: one hold of use is one dig for the undo
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return dev.restjack.draconicascension.SteadyInHand.super.shouldCauseReequipAnimation(oldStack, newStack, slotChanged); // #508
    }

    /** What one tick of drilling did. Part 3: USABLE, aimed at a chest or machine without sneaking (nothing fires). */
    public enum Result { WORKING, MISS, NO_POWER, USABLE }

    /** {@code broken}: blocks broken this tick; {@code refused}: blocks the break event cancelled; {@code end}: beam end. */
    public record Tick(Result result, int broken, int refused, Vec3 end, int sounds) {
        /** No break sound played. */
        public Tick(Result result, int broken, int refused, Vec3 end) {
            this(result, broken, refused, end, 0);
        }
    }

    /**
     * One tick of drilling for {@code p} holding {@code stack} (server only; what holding use runs every tick). Picks
     * the blocks for the drill's mode where the player looks, advances every block's timer, breaks the ones that are done
     * (one block's OP each) and hands the drops to Draconic's collection (Junk Filter, Ender Collection, then the
     * player's feet). Part 2: the modes (Area, Ore only, Vein, Tunnel), the range and keep-floor settings, the mining
     * bar and the low-energy warning. #406: sneaking while it fires locks the dig to the box planned then
     * ({@link LaserDrillLock}).
     */
    public static Tick drillTick(ServerPlayer p, ItemStack stack) {
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return new Tick(Result.MISS, 0, 0, null);
        ServerLevel level = p.level();
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        boolean creative = p.getAbilities().instabuild;
        // #401: the Creative drill gets its modules if it has none yet, and never uses energy
        LaserDrillBuiltIn.fill(stack);
        boolean free = creative || drill.everything;
        int aoe = 0, setting = -1;
        double speedModules = 0;
        boolean ender = false, junk = false;
        LaserModules.Fitted fitted;
        LaserDrillMath.Load load;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            // #400: what is fitted and switched on; a module switched off does nothing and costs nothing
            fitted = LaserModules.active(stack, host);
            load = LaserModules.load(stack, host, fitted, p); // #642: no Rift Link price while out of reach
            if (host != null) {
                if (LaserModules.deOn(stack, host, ModuleTypes.AOE)) aoe = host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe();
                if (host.hasInt(SIZE_PROP)) setting = host.getInt(SIZE_PROP).getValue();
                SpeedData speed = LaserModules.deOn(stack, host, ModuleTypes.SPEED) ? host.getModuleData(ModuleTypes.SPEED) : null;
                if (speed != null) speedModules = speed.speedMultiplier();
                ender = LaserModules.deOn(stack, host, ModuleTypes.ENDER_COLLECTION);
                junk = LaserModules.deOn(stack, host, ModuleTypes.JUNK_FILTER);
            }
        }
        // #419: with a Muffler on, the break sounds and fizzle everyone hears are turned down (times the holder's own levels)
        int mufflerPct = LaserDrillConfig.mufflerPercent();
        int breakLevel = LaserDrillMath.muffled(set.breakLevel(), fitted.muffler(), mufflerPct);
        int fizzleLevel = LaserDrillMath.muffled(set.humLevel(), fitted.muffler(), mufflerPct);
        long base = LaserDrillMath.cost(u, drill.tier, free);
        long cost = LaserDrillMath.perBlock(base, LaserDrillMath.extraPercent(LaserDrillConfig.moduleCosts(), load), fitted.efficiency());
        if (cost > 0 && drill.getEnergyStored(stack) < cost) {
            clear(level, s);
            release(p, s);
            refuse(level, p, s, cost, fizzleLevel);
            return new Tick(Result.NO_POWER, 0, 0, null);
        }

        int range = LaserDrillMath.range(u, drill.tier, set.range(), fitted.rangeBonus());
        Vec3 from = p.getEyePosition();
        Vec3 to = from.add(p.getLookAngle().scale(range));
        BlockHitResult hit = LaserDrillAim.clip(level, p, from, to, fitted.shears()); // #423: by outline while the Shears module is on
        // #406: sneak while firing locks the dig to the box planned then; the server checks the box's range and chunks
        boolean sneaking = p.isShiftKeyDown();
        boolean inRange = true, loaded = true;
        if (s.lock == LaserDrillLock.Phase.ON && s.lockBox != null) {
            inRange = LaserDrillLock.inRange(from.x, from.y, from.z, s.lockBox, range);
            loaded = loaded(level, s.lockBox);
        }
        LaserDrillLock.Step lockStep = s.lock == LaserDrillLock.Phase.ON && (s.lockBox == null || s.lockAt == null || s.lockTarget == null)
                ? LaserDrillLock.Step.DROP
                : LaserDrillLock.step(s.lock, set.mode(), sneaking, hit.getType() == HitResult.Type.BLOCK, inRange, loaded);
        s.lock = LaserDrillLock.next(s.lock, lockStep, sneaking);
        switch (lockStep) {
            // locked: the tick works as if the beam hit where the lock started, wherever the player looks
            case KEEP -> hit = new BlockHitResult(s.lockTarget, s.lockFace, s.lockAt, false);
            case DROP -> {
                // too far from the box, or part of it unloaded: let go (the dig follows the aim again) and say why
                clear(level, s);
                forgetLock(s);
                note(level, p, s, Feedback.Kind.NOTICE, "msg.draconicascension.laser_drill.lock." + (loaded ? "far" : "unloaded"));
                syncLock(p, s);
            }
            case UNLOCK -> {
                forgetLock(s);
                syncLock(p, s);
            }
            default -> {}
        }
        hurtMob(level, p, from, hit.getType() == HitResult.Type.MISS ? to : hit.getLocation());
        if (hit.getType() == HitResult.Type.MISS) {
            clear(level, s);
            if (set.mode() != LaserDrillMath.TUNNEL) s.unlock(); // a tunnel dug past the range keeps its line
            return new Tick(Result.MISS, 0, 0, to);
        }
        if (!p.isShiftKeyDown() && usable(level, hit.getBlockPos())) {
            // part 3: a chest or machine under the beam stops it, so a misclick never mines into a base; sneak to fire
            clear(level, s);
            note(level, p, s, Feedback.Kind.NOTICE, "msg.draconicascension.laser_drill.usable");
            return new Tick(Result.USABLE, 0, 0, hit.getLocation());
        }
        int radius = LaserDrillMath.radius(u, drill.tier, drill.everything, aoe, setting);
        // #437: with the Restore module on, the beam fills holes back to the seed's ground instead of digging
        if (fitted.restore()) {
            clear(level, s);
            if (s.lock != LaserDrillLock.Phase.OFF) release(p, s);
            long each = LaserDrillMath.workCost(base, LaserDrillConfig.moduleCosts().restore(), fitted.efficiency());
            // 437c: Mine ores breaks an ore as a dig does (its energy, the player's break), its drops go where the drill's go
            InventoryDynamic mined = new InventoryDynamic();
            int[] minedXp = {0};
            final LaserModules.Fitted f = fitted;
            final boolean keepFloor = set.keepFloor();
            LaserDrillRestore.Miner miner = new LaserDrillRestore.Miner() {
                @Override
                public boolean can() {
                    return cost <= 0 || drill.getEnergyStored(stack) >= cost;
                }

                @Override
                public boolean mine(BlockPos pos, BlockState state) {
                    if (!mineable(level, p, pos, state, u, keepFloor)) return false;
                    if (!breakBlock(level, p, stack, f, pos, state, mined, breakLevel, true, minedXp)) return false;
                    if (cost > 0) drill.extractEnergy(p, stack, cost);
                    return true;
                }
            };
            LaserDrillRestore.Done d = LaserDrillRestore.tick(level, p, stack, drill, s, hit, radius, range, free, each, miner);
            if (!mined.isEmpty() || minedXp[0] > 0) routeDrops(level, p, stack, drill, s, fitted, set, mined, minedXp[0], free, junk, ender);
            if (d.noPower()) {
                refuse(level, p, s, each, fizzleLevel);
                return new Tick(Result.NO_POWER, d.placed(), 0, hit.getLocation());
            }
            if (!free) lowWarning(level, p, s, drill.getEnergyStored(stack), maxEnergy(stack), set.humLevel());
            return new Tick(Result.WORKING, d.placed(), 0, hit.getLocation());
        }
        Aim aim = new Aim(level, p, u, set, drill.tier, radius, range, hit);
        aim.keepTorches = fitted.light();
        List<BlockPos> targets = aim.targets(s);
        if (lockStep == LaserDrillLock.Step.LOCK) lockTo(s, set, radius, hit);
        if (s.lock == LaserDrillLock.Phase.ON) {
            s.lockTarget = lockTarget(s, set, aim);
            syncLock(p, s);
        }
        List<BlockPos> brokenAt = new ArrayList<>();
        List<BlockState> brokenStates = new ArrayList<>();
        // #403: one break sound per dig (after the loop) unless the config asks for one per block
        boolean onePerDig = LaserDrillConfig.oneBreakSound(p);
        int sounds = 0;

        Set<BlockPos> working = new HashSet<>();
        InventoryDynamic drops = new InventoryDynamic();
        int[] xp = {0};
        int broken = 0, refused = 0;
        boolean outOfPower = false;
        for (BlockPos pos : targets) {
            BlockState state = level.getBlockState(pos);
            if (!aim.takes(pos, state)) continue;
            working.add(pos);
            LaserDrills.Work w = s.blocks.computeIfAbsent(pos, k -> new LaserDrills.Work(crackId(p, s.nextId++)));
            w.needed = LaserDrillMath.breakTicks(u, drill.tier, state.getDestroySpeed(level, pos), speedModules);
            w.done += 1;
            if (w.done < w.needed) {
                int stage = LaserDrillMath.stage(w.done, w.needed);
                if (stage != w.stage) {
                    w.stage = stage;
                    level.destroyBlockProgress(w.id, pos, stage);
                }
                continue;
            }
            if (cost > 0 && drill.getEnergyStored(stack) < cost) {
                outOfPower = true;
                break;
            }
            level.destroyBlockProgress(w.id, pos, -1);
            s.blocks.remove(pos);
            working.remove(pos);
            if (breakBlock(level, p, stack, fitted, pos, state, drops, breakLevel, !onePerDig, xp)) {
                drill.extractEnergy(p, stack, cost);
                broken++;
                brokenAt.add(pos);
                brokenStates.add(state);
                if (!onePerDig && breakLevel > 0) sounds++;
            } else {
                refused++;
            }
        }
        if (onePerDig && breakLevel > 0 && digSound(level, p, brokenAt, brokenStates, hit.getBlockPos(), breakLevel)) sounds++;
        // #418: what broke goes into the dig the undo can put back (blocks that held things are only counted)
        LaserDrillUndo.record(level, p, s, brokenAt, brokenStates);
        // blocks that left the area lose their progress
        s.blocks.entrySet().removeIf(e -> {
            if (working.contains(e.getKey())) return false;
            level.destroyBlockProgress(e.getValue().id, e.getKey(), -1);
            return true;
        });
        // part 3b: Tank Link, Freeze, Fill Holes (Tunnel), Light Placer; #417 Liquid Void
        if (fitted.freeze() || fitted.tankLink() || fitted.fill() || fitted.light() || fitted.liquidVoid()) {
            List<BlockPos> ring = List.of();
            if (fitted.fill() && set.mode() == LaserDrillMath.TUNNEL && aim.layer >= 0 && s.tunnelStart != null) {
                ring = new ArrayList<>();
                for (LaserDrillMath.P q : LaserDrillMath.tunnelRing(Aim.p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                        s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, aim.layer))
                    ring.add(Aim.pos(q));
            }
            s.lastWorld = LaserDrillWorld.afterTick(level, p, stack, drill.tier, fitted, set, s, targets, brokenAt, ring, creative);
            // #400: the work-only modules pay for what they did (a share of the base block each), as far as the drill has energy
            LaserDrillWorld.Done d = s.lastWorld;
            long work = LaserDrillMath.workCost(base, LaserDrillMath.workPercent(LaserDrillConfig.moduleCosts(), d.pulled(), d.frozen(), d.filled(),
                    d.torch() == null ? 0 : 1, d.voided()), fitted.efficiency());
            if (work > 0) drill.extractEnergy(p, stack, Math.min(work, drill.getEnergyStored(stack)));
        }
        if (!drops.isEmpty() || xp[0] > 0) routeDrops(level, p, stack, drill, s, fitted, set, drops, xp[0], free, junk, ender);
        Vec3 end = hit.getLocation(); // part 5: the hit point's sparks are drawn by every client (client/DrillBeams), no packet
        if (outOfPower) {
            clear(level, s);
            release(p, s);
            refuse(level, p, s, cost, fizzleLevel);
            return new Tick(Result.NO_POWER, broken, refused, end, sounds);
        }
        if (!free) lowWarning(level, p, s, drill.getEnergyStored(stack), maxEnergy(stack), set.humLevel());
        miningBar(level, p, s, free ? 0 : cost, () -> aim.left(s, working.size()), s.locked()); // #679: counted only when the bar is due
        return new Tick(Result.WORKING, broken, refused, end, sounds);
    }

    /**
     * The drops of a tick to Draconic's collection (Junk Filter, Ender Collection, then the player's feet), with the
     * notes when a link or tank could not take them. #437 (437c): with a Restore module fitted (on or off), its dirt and
     * stone go to the drill's Restore store first. #479: only with Keep fill on; the store takes the drops as mined,
     * before the Filter, Smelt, Junk Filter, Rift Link and Magnet see them (so cobblestone stays cobblestone, and a
     * Filter's Void box doesn't void what Keep fill keeps); what is past the store's cap goes on as before.
     */
    private static void routeDrops(ServerLevel level, ServerPlayer p, ItemStack stack, LaserDrillItem drill, LaserDrills.State s, LaserModules.Fitted fitted,
                                   LaserDrillMath.Settings set, InventoryDynamic drops, int xp, boolean free, boolean junk, boolean ender) {
        if (LaserDrillRestore.keepsFill(stack)) LaserDrillRestore.collect(stack, drops.getStacks(), LaserDrillConfig.restoreStore());
        LaserDrillDrops.Routed routed = null;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            // #401: the Creative drill's Ender Collection draws on an endless store, not the drill
            if (host != null) routed = LaserDrillDrops.route(p, stack, drill.tier, host, drill.everything ? LaserDrillBuiltIn.endless() : EnergyUtils.getStorage(stack), fitted, set,
                    drops.getStacks(), xp, free, junk, ender);
        }
        // #608: why drops fell back from the Rift Link, each reason at most once every LaserLinkInfo.REASON_GAP ticks
        LaserDrillLink.Link link = LaserDrillLink.link(stack);
        String why = routed == null ? null : LaserLinkInfo.reasonKey(routed.link(), link != null && link.isVault());
        if (why != null && noteOpen(level, s) && LaserLinkInfo.due(s.linkReasons, routed.link(), level.getGameTime())) {
            s.lastLinkReason = routed.link();
            note(level, p, s, Feedback.Kind.NOTICE, why);
        }
        if (routed != null && routed.tank() != null && routed.tank() != LaserDrillTank.Status.OK)
            note(level, p, s, Feedback.Kind.NOTICE, LaserDrillWorld.tankNote(routed.tank()));
    }

    /** What one tick aims at: the hit, the settings, and which blocks the mode takes. */
    static final class Aim {
        final ServerLevel level;
        final ServerPlayer p;
        final LaserDrillMath.Tuning u;
        final LaserDrillMath.Settings set;
        final int tier, radius, range;
        final BlockHitResult hit;
        /** Vein: the block the vein is made of (null = not on a vein: aim at an ore). */
        Block veinBlock;
        /** Tunnel: the layer being dug (-1 = done or out of range). */
        int layer = -1;
        /** Part 3b: with a Light Placer the beam leaves torches alone. */
        boolean keepTorches;

        Aim(ServerLevel level, ServerPlayer p, LaserDrillMath.Tuning u, LaserDrillMath.Settings set, int tier, int radius, int range, BlockHitResult hit) {
            this.level = level;
            this.p = p;
            this.u = u;
            this.set = set;
            this.tier = tier;
            this.radius = radius;
            this.range = range;
            this.hit = hit;
        }

        /** May the beam work on this block in this mode (mineable, keep floor, Ore only's ore check, the vein's block). */
        boolean takes(BlockPos pos, BlockState state) {
            if (!mineable(level, p, pos, state, u, set.keepFloor())) return false;
            if (keepTorches && LaserDrillWorld.isTorch(state)) return false;
            if (set.mode() == LaserDrillMath.VEIN) return veinBlock != null && state.is(veinBlock);
            return LaserDrillMath.keeps(set.mode(), isOre(state));
        }

        List<BlockPos> targets(LaserDrills.State s) {
            BlockPos c = hit.getBlockPos();
            Direction face = hit.getDirection();
            return switch (set.mode()) {
                case LaserDrillMath.VEIN -> vein(s, c);
                case LaserDrillMath.TUNNEL -> tunnel(s, c, face);
                default -> {
                    s.unlock();
                    List<BlockPos> out = new ArrayList<>();
                    for (LaserDrillMath.P q : LaserDrillMath.area(p(c), face.getAxis().ordinal(), face.getAxisDirection() == Direction.AxisDirection.POSITIVE, radius, set.depth()))
                        out.add(pos(q));
                    yield out;
                }
            };
        }

        /**
         * Vein: aiming at an ore starts a vein of that block (joined by faces, edges or corners, within range, up to the
         * tier's limit). It stays while the beam is on one of its blocks or right next to one (a broken block lets the
         * beam through to the stone behind); anything else forgets it.
         */
        private List<BlockPos> vein(LaserDrills.State s, BlockPos c) {
            BlockState at = level.getBlockState(c);
            if (s.vein != null) {
                Block block = s.veinBlock;
                s.vein.removeIf(q -> !level.getBlockState(q).is(block));
                boolean on = !s.vein.isEmpty() && (s.vein.contains(c) || near(s.vein, c));
                if (on && !(isOre(at) && !at.is(block))) {
                    veinBlock = block;
                    return new ArrayList<>(s.vein);
                }
                s.unlock();
            }
            if (!isOre(at) || !mineable(level, p, c, at, u, set.keepFloor())) return List.of();
            Block block = at.getBlock();
            Vec3 eye = p.getEyePosition();
            double reach = (range + 1.0) * (range + 1.0);
            List<LaserDrillMath.P> found = LaserDrillMath.vein(p(c), q -> {
                BlockPos bp = pos(q);
                BlockState st = level.getBlockState(bp);
                return st.is(block) && bp.getCenter().distanceToSqr(eye) <= reach && mineable(level, p, bp, st, u, set.keepFloor());
            }, LaserDrillMath.veinLimit(u, tier));
            s.vein = new java.util.LinkedHashSet<>();
            for (LaserDrillMath.P q : found) s.vein.add(pos(q));
            s.veinBlock = block;
            veinBlock = block;
            return new ArrayList<>(s.vein);
        }

        private static boolean near(Set<BlockPos> vein, BlockPos c) {
            for (BlockPos q : vein) if (Math.abs(q.getX() - c.getX()) <= 1 && Math.abs(q.getY() - c.getY()) <= 1 && Math.abs(q.getZ() - c.getZ()) <= 1) return true;
            return false;
        }

        /**
         * Tunnel: the hit face starts a tunnel of the size and the set length going straight in. It stays while the beam
         * is inside it, so it digs forward layer by layer as you hold; the first layer that still has blocks is dug.
         */
        private List<BlockPos> tunnel(LaserDrills.State s, BlockPos c, Direction face) {
            boolean keep = s.tunnelStart != null && s.tunnelRadius == radius && s.tunnelLength == set.length()
                    && LaserDrillMath.tunnelIndex(p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                    s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, s.tunnelLength, p(c)) >= 0;
            if (!keep) {
                s.unlock();
                s.tunnelStart = c;
                s.tunnelFace = face;
                s.tunnelRadius = radius;
                s.tunnelLength = set.length();
            }
            Vec3 eye = p.getEyePosition();
            double reach = (range + 1.0) * (range + 1.0);
            for (int k = 0; k < s.tunnelLength; k++) {
                List<BlockPos> blocks = layer(s, k);
                if (!loaded(level, blocks)) return List.of(); // #679: never load a chunk to look; nothing past it is dug
                boolean any = false;
                for (BlockPos q : blocks) {
                    if (takes(q, level.getBlockState(q))) {
                        any = true;
                        break;
                    }
                }
                if (!any) continue;
                if (blocks.getFirst().getCenter().distanceToSqr(eye) > reach) return List.of(); // walk closer
                layer = k;
                return blocks;
            }
            return List.of();
        }

        static List<BlockPos> layer(LaserDrills.State s, int k) {
            List<BlockPos> out = new ArrayList<>();
            for (LaserDrillMath.P q : LaserDrillMath.tunnelLayer(p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                    s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, k))
                out.add(pos(q));
            return out;
        }

        /** Blocks still to go: the area's blocks in progress, the vein's blocks, or the tunnel's from its front layer on. */
        int left(LaserDrills.State s, int working) {
            if (set.mode() == LaserDrillMath.VEIN) return s.vein == null ? 0 : s.vein.size();
            if (set.mode() != LaserDrillMath.TUNNEL) return working;
            if (layer < 0 || s.tunnelStart == null) return 0;
            return tunnelLeft(level, s, layer, this::takes);
        }

        /** #679: the tunnel's blocks still to go from layer {@code from} on; a layer in a chunk that is not loaded is skipped. */
        static int tunnelLeft(ServerLevel level, LaserDrills.State s, int from, java.util.function.BiPredicate<BlockPos, BlockState> takes) {
            int n = 0;
            for (int k = Math.max(0, from); k < s.tunnelLength; k++) {
                List<BlockPos> blocks = layer(s, k);
                if (!loaded(level, blocks)) continue;
                for (BlockPos q : blocks) if (takes.test(q, level.getBlockState(q))) n++;
            }
            return n;
        }

        /** #679: is every block of {@code blocks} in a loaded chunk (asking does not load one)? */
        static boolean loaded(ServerLevel level, List<BlockPos> blocks) {
            for (BlockPos q : blocks) if (!level.hasChunk(q.getX() >> 4, q.getZ() >> 4)) return false;
            return true;
        }

        static LaserDrillMath.P p(BlockPos b) {
            return new LaserDrillMath.P(b.getX(), b.getY(), b.getZ());
        }

        static BlockPos pos(LaserDrillMath.P q) {
            return new BlockPos(q.x(), q.y(), q.z());
        }
    }

    /** An ore: the common {@code c:ores} tag. */
    static boolean isOre(BlockState state) {
        return state.is(Tags.Blocks.ORES);
    }

    /**
     * May the beam work on this block: not air or a fluid, breakable (hardness 0 or more), not tagged
     * {@code draconicascension:laser_drill_immune}, no block entity unless {@code mineTileEntities}, and with
     * {@code keepFloor} (the strip's Floor setting, on by default) never a block the player stands on. Not
     * {@code minecraft:dragon_immune}: that tag holds obsidian, which the drill should mine (slowly); the blocks in it
     * that matter (bedrock, portal frames) are unbreakable anyway.
     */
    static boolean mineable(ServerLevel level, Player p, BlockPos pos, BlockState state, LaserDrillMath.Tuning u, boolean keepFloor) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return false;
        if (state.getDestroySpeed(level, pos) < 0) return false;
        if (state.is(LaserDrills.IMMUNE)) return false;
        if (!u.mineTileEntities() && state.hasBlockEntity()) return false;
        return !keepFloor || !underFeet(p, pos);
    }

    /** Is {@code pos} one of the blocks right under the player's feet (keep floor). */
    static boolean underFeet(Player p, BlockPos pos) {
        AABB b = p.getBoundingBox();
        return pos.getY() == Mth.floor(b.minY - 1e-3)
                && pos.getX() >= Mth.floor(b.minX) && pos.getX() <= Mth.floor(b.maxX - 1e-7)
                && pos.getZ() >= Mth.floor(b.minZ) && pos.getZ() <= Mth.floor(b.maxZ - 1e-7);
    }

    /**
     * Breaks one block as the player: spawn protection, then the block-break event (claims and other mods can cancel
     * it), then a normal player break with the held tool (sound and particles, vanilla XP); the drops go to {@code into}.
     * Part 2: at full volume vanilla's break effect; below it the same particles and the block's break sound turned down
     * (none at 0). Part 3: the drill's Silk Touch / Fortune module counts for the loot, and with an XP module the block's
     * XP is added to {@code xp[0]} instead of dropping as orbs. #403: without {@code withSound} only the particles (the dig
     * plays one sound, {@link #digSound}).
     */
    static boolean breakBlock(ServerLevel level, ServerPlayer p, ItemStack drill, LaserModules.Fitted fitted, BlockPos pos, BlockState state,
                              InventoryDynamic into, int volume, boolean withSound, int[] xp) {
        if (!level.mayInteract(p, pos)) return false;
        if (CommonHooks.fireBlockBreak(level, p.gameMode.getGameModeForPlayer(), p, pos, state).isCanceled()) return false;
        if (!withSound) volume = 0;
        // #420: always these particles and the sound through drillSound (vanilla's break effect, event 2001, plays its
        // sound on every computer, so the client option "Laser Drill sounds" could not turn it down)
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.25, 0.25, 0.25, 0.05);
        if (volume > 0) {
            SoundType sound = state.getSoundType(level, pos, p);
            drillSound(level, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound.getBreakSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1F) / 2F * vol(volume), sound.getPitch() * 0.8F);
        }
        // part 3: the loot sees the drill's Silk Touch or Fortune module, and the XP module takes the block's XP
        // #416: and shears, with the Shears module on and a shear-able block (a stand-in Shears when held in the off hand);
        // #681: held in the off hand, a plain stand-in in the main hand, so the main hand's own enchantments don't count
        boolean shear = fitted.shears() && LaserShears.shearable(state);
        ItemStack had = LaserShears.standIn(p, drill, shear);
        LaserModules.Breaking b = new LaserModules.Breaking(p.getMainHandItem(), drill, fitted, pos);
        b.shear = shear;
        LaserModules.breaking = b;
        try {
            BlockToStackHelper.breakAndCollectWithPlayer(level, pos, into, p, 0);
        } finally {
            LaserModules.breaking = null;
            LaserShears.restore(p, had);
        }
        xp[0] += b.xp;
        return true;
    }

    /**
     * #403: a dig's one break sound, for everyone near: the aimed block's if it broke, else the block that broke most
     * ({@link LaserDrillMath#digSound}), a bit louder for more blocks ({@link LaserDrillMath#digLoudness}). False when
     * nothing broke.
     */
    static boolean digSound(ServerLevel level, ServerPlayer p, List<BlockPos> at, List<BlockState> states, BlockPos aimed, int volume) {
        int ai = at.indexOf(aimed);
        BlockState pick = LaserDrillMath.digSound(states, ai >= 0 ? states.get(ai) : null);
        if (pick == null) return false;
        BlockPos pos = ai >= 0 ? aimed : at.get(states.indexOf(pick));
        SoundType sound = pick.getSoundType(level, pos, p);
        drillSound(level, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound.getBreakSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1F) / 2F * vol(volume) * LaserDrillMath.digLoudness(at.size()), sound.getPitch() * 0.8F);
        return true;
    }

    /**
     * #420: plays a Laser Drill sound as the level would for a sound with no source player (NeoForge's sound event first, then every
     * player in range, the holder too), or only to {@code only} (the pings). Each player gets DA's own packet
     * ({@link LaserDrillNet.Sound}), so their client option "Laser Drill sounds" can turn it down or off; a player
     * without DA's channel gets vanilla's sound packet. {@code volume} already holds the holder's level and the Muffler.
     */
    static void drillSound(ServerLevel level, @Nullable ServerPlayer only, double x, double y, double z, SoundEvent sound, SoundSource source,
                           float volume, float pitch) {
        var event = net.neoforged.neoforge.event.EventHooks.onPlaySoundAtPosition(level, x, y, z, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                source, volume, pitch);
        if (event.isCanceled() || event.getSound() == null) return;
        Holder<SoundEvent> s = event.getSound();
        SoundSource src = event.getSource();
        float v = event.getNewVolume(), pi = event.getNewPitch();
        double range = s.value().getRange(v);
        long seed = level.getRandom().nextLong();
        for (ServerPlayer w : only != null ? List.of(only) : level.players()) {
            if (w instanceof FakePlayer || w.connection == null) continue;
            if (only == null && w.distanceToSqr(x, y, z) >= range * range) continue;
            if (w.connection.hasChannel(LaserDrillNet.Sound.TYPE))
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(w, new LaserDrillNet.Sound(s, src, x, y, z, v, pi, seed));
            else w.connection.send(new ClientboundSoundPacket(s, src, x, y, z, v, pi, seed));
        }
    }

    /** A crack id per block in progress: negative, so it is never an entity's id; unique per player. */
    static int crackId(Player p, int n) {
        return -(1 + (p.getId() & 0xFFFFF) * 1024 + (n & 1023));
    }

    // ------------------------------------------------------------------ #406 sneak lock

    /** Locked watchers are told again this often (ticks), so a player who comes near sees the locked beam too. */
    static final int LOCK_RESEND = 20;
    /** Players this close (blocks) are told about a lock (about the distance players are seen at). */
    static final double LOCK_WATCH = 160;

    /** Starts over (the strip, a module switched, out of energy, use let go): the aim's memory and the sneak lock. */
    static void release(ServerPlayer p, LaserDrills.State s) {
        s.release();
        syncLock(p, s);
    }

    private static void forgetLock(LaserDrills.State s) {
        s.lockAt = null;
        s.lockFace = null;
        s.lockBox = null;
        s.lockTarget = null;
    }

    /** Takes the lock: the tunnel being dug (its start and way), or the area at the hit; and the box the outline showed. */
    static void lockTo(LaserDrills.State s, LaserDrillMath.Settings set, int radius, BlockHitResult hit) {
        if (set.mode() == LaserDrillMath.TUNNEL && s.tunnelStart != null) {
            s.lockAt = s.tunnelStart;
            s.lockFace = s.tunnelFace;
            List<LaserDrillMath.P> ends = new ArrayList<>(LaserDrillMath.tunnelLayer(Aim.p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                    s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, 0));
            ends.addAll(LaserDrillMath.tunnelLayer(Aim.p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                    s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, Math.max(0, s.tunnelLength - 1)));
            s.lockBox = LaserDrillLook.bounds(ends);
        } else {
            s.lockAt = hit.getBlockPos();
            s.lockFace = hit.getDirection();
            s.lockBox = LaserDrillLook.bounds(LaserDrillMath.area(Aim.p(s.lockAt), s.lockFace.getAxis().ordinal(),
                    s.lockFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, radius, set.depth()));
        }
        if (s.lockBox == null) s.lockBox = new int[]{s.lockAt.getX(), s.lockAt.getY(), s.lockAt.getZ(), s.lockAt.getX() + 1, s.lockAt.getY() + 1, s.lockAt.getZ() + 1};
    }

    /**
     * Where the locked beam ends: in Tunnel mode the face of the layer being dug (kept while none is), else the face of
     * the block the lock started at.
     */
    static Vec3 lockTarget(LaserDrills.State s, LaserDrillMath.Settings set, Aim aim) {
        Direction f = s.lockFace;
        if (set.mode() == LaserDrillMath.TUNNEL && s.tunnelStart != null) {
            if (aim.layer < 0) return s.lockTarget != null ? s.lockTarget : Vec3.atCenterOf(s.lockAt).add(f.getStepX() * 0.5, f.getStepY() * 0.5, f.getStepZ() * 0.5);
            int[] b = LaserDrillLook.bounds(LaserDrillMath.tunnelLayer(Aim.p(s.tunnelStart), s.tunnelFace.getAxis().ordinal(),
                    s.tunnelFace.getAxisDirection() == Direction.AxisDirection.POSITIVE, s.tunnelRadius, aim.layer));
            if (b != null) {
                Vec3 c = new Vec3((b[0] + b[3]) / 2.0, (b[1] + b[4]) / 2.0, (b[2] + b[5]) / 2.0);
                return c.add(f.getStepX() * 0.5, f.getStepY() * 0.5, f.getStepZ() * 0.5);
            }
        }
        return Vec3.atCenterOf(s.lockAt).add(f.getStepX() * 0.5, f.getStepY() * 0.5, f.getStepZ() * 0.5);
    }

    /** Are all the chunks under the box loaded. */
    static boolean loaded(ServerLevel level, int[] box) {
        for (int cx = box[0] >> 4; cx <= (box[3] - 1) >> 4; cx++)
            for (int cz = box[2] >> 4; cz <= (box[5] - 1) >> 4; cz++)
                if (!level.hasChunk(cx, cz)) return false;
        return true;
    }

    /**
     * Tells the player and everyone near about the lock when it changes (on, off, the beam's end moved) and once a
     * {@link #LOCK_RESEND} while on, so their clients draw the locked beam and the player's bright outline.
     */
    static void syncLock(ServerPlayer p, LaserDrills.State s) {
        boolean on = s.lock == LaserDrillLock.Phase.ON && s.lockBox != null && s.lockTarget != null && s.lockFace != null;
        long now = p.level().getGameTime();
        boolean changed = on != s.lockSentOn || on && !s.lockTarget.equals(s.lockSentTarget);
        boolean again = on && (s.lockSentAt == Long.MIN_VALUE || now - s.lockSentAt >= LOCK_RESEND || now < s.lockSentAt);
        if (!changed && !again) return;
        s.lockSentOn = on;
        s.lockSentTarget = on ? s.lockTarget : null;
        s.lockSentAt = now;
        LaserDrillNet.Lock msg = on
                ? new LaserDrillNet.Lock(p.getId(), true, s.lockBox, s.lockTarget.x, s.lockTarget.y, s.lockTarget.z, s.lockFace.get3DDataValue())
                : new LaserDrillNet.Lock(p.getId(), false, new int[6], 0, 0, 0, 0);
        for (ServerPlayer w : p.level().players())
            if ((w == p || w.distanceToSqr(p) < LOCK_WATCH * LOCK_WATCH) && !(w instanceof FakePlayer) && w.connection != null
                    && w.connection.hasChannel(LaserDrillNet.Lock.TYPE))
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(w, msg);
        s.locksSent++;
    }

    /** Drops every block in progress and its cracks. */
    static void clear(ServerLevel level, LaserDrills.State s) {
        s.blocks.forEach((pos, w) -> level.destroyBlockProgress(w.id, pos, -1));
        s.blocks.clear();
    }

    /** A fizzle (at the drill's volume) and why on the action bar, at most once a second per player. */
    private static void refuse(ServerLevel level, ServerPlayer p, LaserDrills.State s, long cost, int volume) {
        long now = level.getGameTime();
        if (s.lastFail != Long.MIN_VALUE && now - s.lastFail < FAIL_GAP) return;
        s.lastFail = now;
        if (volume > 0) drillSound(level, null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F * vol(volume), 1.6F);
        Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.laser_drill.no_power", NumberFormat.full(cost));
    }

    /** The drill's full store (built-in OP plus Energy modules). */
    static long maxEnergy(ItemStack stack) {
        var op = EnergyUtils.getStorage(stack);
        return op == null ? 0 : op.getMaxOPStored();
    }

    /** Volume percent as a sound factor. */
    static float vol(int volume) {
        return Math.max(0, Math.min(LaserDrillMath.MAX_VOLUME, volume)) / (float) LaserDrillMath.MAX_VOLUME;
    }

    /**
     * Part 2: the low-energy warning. Once each time the drill drops below {@link LaserDrillMath#LOW_PERCENT} percent
     * while drilling: a gold line on the action bar and a low ping only the player hears (at the drill's volume). Charged
     * above the line again, the next drop warns again.
     */
    static void lowWarning(ServerLevel level, ServerPlayer p, LaserDrills.State s, long stored, long max, int volume) {
        if (!LaserDrillMath.low(stored, max)) {
            s.lowWarned = false;
            return;
        }
        if (s.lowWarned) return;
        s.lowWarned = true;
        s.lastLow = level.getGameTime();
        Feedback.bar(p, Feedback.Kind.NOTICE, "msg.draconicascension.laser_drill.low_power", LaserDrillMath.LOW_PERCENT, NumberFormat.shortNum(stored));
        if (volume > 0) drillSound(level, p, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F * vol(volume), 0.6F);
    }

    /** The mining bar every this many ticks while drilling; a refusal or warning keeps the bar for this long first. */
    static final int BAR_GAP = 10, HOLD_LINE = 40;

    /** Is a refusal, the low-energy warning or a note still on the bar (the mining bar and the summary wait for it). */
    static boolean holding(LaserDrills.State s, long now) {
        return s.lastFail != Long.MIN_VALUE && now - s.lastFail < HOLD_LINE && now >= s.lastFail
                || s.lastLow != Long.MIN_VALUE && now - s.lastLow < HOLD_LINE && now >= s.lastLow
                || s.lastNote != Long.MIN_VALUE && now - s.lastNote < HOLD_LINE && now >= s.lastNote;
    }

    /**
     * Part 2, #396, #402: the mining bar while a dig runs, twice a second: "N blocks left" and (#400) the energy a block
     * ({@code perBlock}; 0 in creative, then the count alone). Nothing while no dig runs (aimed at air, nothing left), so
     * the last line fades out (see {@link LaserDrillHud}). It waits while a refusal or warning is still on the bar.
     */
    static void miningBar(ServerLevel level, ServerPlayer p, LaserDrills.State s, long perBlock, java.util.function.IntSupplier count, boolean locked) {
        long now = level.getGameTime();
        if (s.lastBar != Long.MIN_VALUE && now - s.lastBar < BAR_GAP && now >= s.lastBar) return;
        if (holding(s, now)) return;
        // #679: "blocks left" is worked out only here, when the bar is due (a whole tunnel is up to thousands of blocks)
        int left = count.getAsInt();
        s.left = left;
        s.leftCounts++;
        // #396: "blocks left" only while a dig is running; aimed at nothing, "0 blocks left" read like a used-up drill
        if (!LaserDrillMath.showLeft(left)) return;
        s.lastBar = now;
        String k = "msg.draconicascension.laser_drill.";
        String lock = locked ? ".locked" : ""; // #406: "· Locked" while sneak holds the dig to its box
        if (perBlock > 0) Feedback.bar(p, Feedback.Kind.INFO, k + "bar" + lock, left, NumberFormat.full(perBlock));
        else Feedback.bar(p, Feedback.Kind.INFO, k + "bar.left" + lock, left);
    }

    /** #402: the summary line's parts: what the mode works on, the range, where drops go (compared to see a change). */
    record Summary(Component what, int range, Component to) {}

    /** #402: the summary of the drill {@code stack} as set now. */
    static Summary summary(ServerLevel level, ItemStack stack, int tier) {
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        int aoe = 0, setting = -1;
        boolean ender = false;
        LaserModules.Fitted fitted;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            fitted = LaserModules.active(stack, host);
            if (host != null) {
                if (LaserModules.deOn(stack, host, ModuleTypes.AOE)) aoe = host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe();
                if (host.hasInt(SIZE_PROP)) setting = host.getInt(SIZE_PROP).getValue();
                ender = LaserModules.deOn(stack, host, ModuleTypes.ENDER_COLLECTION);
            }
        }
        int w = 2 * LaserDrillMath.radius(u, tier, LaserDrillBuiltIn.is(stack), aoe, setting) + 1;
        String k = "msg.draconicascension.laser_drill.bar.";
        Component what = switch (set.mode()) {
            case LaserDrillMath.VEIN -> Component.translatable(k + "vein", LaserDrillMath.veinLimit(u, tier));
            case LaserDrillMath.TUNNEL -> Component.translatable(k + "tunnel", w, w, set.length());
            case LaserDrillMath.ORE -> Component.translatable(k + "ore", w, w, set.depth());
            default -> Component.translatable(k + "area", w, w, set.depth());
        };
        return new Summary(what, LaserDrillMath.range(u, tier, set.range(), fitted.rangeBonus()),
                destination(stack, fitted, set, ender));
    }

    /**
     * #437 (437b): the spots the drill would fill where {@code p} aims now, as a restore tick would (its grid, window and
     * reach), for the hole highlight; empty without a Restore module that is on, or when the aim hits nothing.
     */
    static List<BlockPos> restoreHoles(ServerLevel level, ServerPlayer p, ItemStack stack, int tier, LaserDrills.State s) {
        LaserDrillRestore.Preview v = restorePreview(level, p, stack, tier, s);
        return v == null ? List.of() : v.shown();
    }

    /**
     * #478: as {@link #restoreHoles}, with every spot of the grid counted by kind for the strip's preview line (the
     * shown spots stay capped at {@link LaserDrillRestore#HOLE_MAX}); null without a Restore module that is on, or when
     * the aim hits nothing.
     */
    static LaserDrillRestore.@Nullable Preview restorePreview(ServerLevel level, ServerPlayer p, ItemStack stack, int tier, LaserDrills.State s) {
        LaserDrillRestore.GridAim a = restoreAim(level, p, stack, tier);
        return a == null ? null : LaserDrillRestore.preview(level, p, s, LaserDrillRestore.source(level, s), a.columns(), a.yLow(), a.yHigh(), a.set(),
                LaserDrillRestore.HOLE_MAX, a.eye(), a.reach());
    }

    /**
     * #489: the grid the Restore preview would count now (the aim, the grid's columns and heights, the settings, the
     * reach), without counting it; null without a Restore module that is on, or when the aim hits nothing.
     */
    static LaserDrillRestore.@Nullable GridAim restoreAim(ServerLevel level, ServerPlayer p, ItemStack stack, int tier) {
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        int aoe = 0, setting = -1;
        LaserModules.Fitted fitted;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            fitted = LaserModules.active(stack, host);
            if (!fitted.restore()) return null;
            if (host != null) {
                if (LaserModules.deOn(stack, host, ModuleTypes.AOE)) aoe = host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe();
                if (host.hasInt(SIZE_PROP)) setting = host.getInt(SIZE_PROP).getValue();
            }
        }
        int range = LaserDrillMath.range(u, tier, LaserDrills.settings(stack).range(), fitted.rangeBonus());
        Vec3 from = p.getEyePosition();
        BlockHitResult hit = LaserDrillAim.clip(level, p, from, from.add(p.getLookAngle().scale(range)), fitted.shears());
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        boolean creative = LaserDrillBuiltIn.is(stack);
        // 437c: the tier table (its options and a Wyvern's small grid), and Mine ores' grid around the aimed block
        LaserRestore.Settings rs = LaserDrillRestore.effective(stack);
        int radius = LaserRestore.radius(LaserDrillMath.radius(u, tier, creative, aoe, setting), tier, creative);
        BlockPos c = LaserDrillRestore.centre(hit, rs);
        int[] win = LaserRestore.window(c.getY(), radius, level.getMinY(), level.getMaxY());
        return new LaserDrillRestore.GridAim(c, radius, win[0], win[1], rs, from, range + 1.0);
    }

    /**
     * #402: the drill in a hand ticks: the summary line (area, range, where drops go) when it comes into the hand or
     * what it says changes; the game shows it a few seconds and fades it. With a drill in each hand the main hand's speaks.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, net.minecraft.world.entity.Entity owner, @Nullable net.minecraft.world.entity.EquipmentSlot slot) {
        LaserDrillBuiltIn.fill(stack); // #401: a Creative drill from /give gets its modules
        // #438: a drill's area restore job works anywhere in its holder's inventory
        if (owner instanceof ServerPlayer ap && stack.has(LaserDrills.RESTORE_AREA.get()))
            LaserRestoreArea.tick(level, ap, stack, LaserRestoreArea.limits(LaserDrills.of(ap)),
                    slot != null && slot.getType() == net.minecraft.world.entity.EquipmentSlot.Type.HAND);
        if (!(owner instanceof ServerPlayer p) || slot == null || slot.getType() != net.minecraft.world.entity.EquipmentSlot.Type.HAND) return;
        if (slot != net.minecraft.world.entity.EquipmentSlot.MAINHAND && p.getMainHandItem().getItem() instanceof LaserDrillItem) return;
        hud(level, p, stack, tier);
    }

    /** #402: one held tick of the summary line (GameTests call it too). */
    static void hud(ServerLevel level, ServerPlayer p, ItemStack stack, int tier) {
        LaserDrills.State s = LaserDrills.of(p);
        long now = level.getGameTime();
        LaserDrillUndo.tick(p, s, now); // #418: old digs go, the strip hears the count
        LaserDrillRestore.highlight(level, p, stack, tier, s); // #437 (437b): the holes the Restore module would fill
        boolean fresh = LaserDrillHud.newlyHeld(now, s.lastHeld);
        s.lastHeld = now;
        if (!LaserDrillHud.check(now, fresh, s.summaryPending)) return;
        Summary line = summary(level, stack, tier);
        boolean changed = !line.equals(s.lastSummary);
        s.lastSummary = line;
        switch (LaserDrillHud.summary(fresh || changed, s.summaryPending, p.isUsingItem(), holding(s, now))) {
            case SHOW -> {
                s.summaryPending = false;
                s.summaries++;
                Feedback.bar(p, Feedback.Kind.INFO, "msg.draconicascension.laser_drill.bar.summary", line.what(), line.range(), line.to());
            }
            case WAIT -> s.summaryPending = true;
            case NONE -> s.summaryPending = false;
        }
    }

    // ------------------------------------------------------------------ part 3 helpers

    /**
     * A block you use rather than mine: one with a block entity (chests, machines, signs) or a screen of its own (a
     * crafting table). The beam won't fire at it unless the player sneaks. Part 5: the client asks it too, so the beam is
     * not drawn while it waits.
     */
    public static boolean usable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.hasBlockEntity() || state.getMenuProvider(level, pos) != null;
    }

    /** #608: may a note go on the bar now ({@link #note} says nothing within {@link #FAIL_GAP} of the last one)? */
    static boolean noteOpen(ServerLevel level, LaserDrills.State s) {
        long now = level.getGameTime();
        return s.lastNote == Long.MIN_VALUE || now - s.lastNote >= FAIL_GAP || now < s.lastNote;
    }

    /** A gold or red note on the action bar, at most once a second; the mining bar waits for it. */
    static void note(ServerLevel level, ServerPlayer p, LaserDrills.State s, Feedback.Kind kind, String key, Object... args) {
        long now = level.getGameTime();
        if (s.lastNote != Long.MIN_VALUE && now - s.lastNote < FAIL_GAP && now >= s.lastNote) return;
        s.lastNote = now;
        Feedback.bar(p, kind, key, args);
    }

    /** Ticks between two hits of {@code hurtsMobs}, and the damage of one. */
    static final int HURT_GAP = 10;
    static final float HURT_DAMAGE = 2F;

    /**
     * Config {@code hurtsMobs} (off by default): every {@link #HURT_GAP} ticks the first living thing on the beam between
     * the eye and {@code end} takes {@link #HURT_DAMAGE} as a hit from the player (a player only where PvP lets you).
     */
    static void hurtMob(ServerLevel level, ServerPlayer p, Vec3 from, Vec3 end) {
        if (!LaserDrillConfig.extras(p).hurtsMobs() || level.getGameTime() % HURT_GAP != 0) return;
        AABB box = new AABB(from, end).inflate(1);
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, p, from, end, box,
                e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator() && e != p && (!(e instanceof Player other) || p.canHarmPlayer(other)), 0F);
        if (hit != null && hit.getEntity() instanceof LivingEntity l) l.hurtServer(level, p.damageSources().playerAttack(p), HURT_DAMAGE);
    }

    /** Where drops go, for the summary line (#402: short, "drops: feet"). */
    static Component destination(ItemStack stack, LaserModules.Fitted f, LaserDrillMath.Settings set, boolean ender) {
        String k = "msg.draconicascension.laser_drill.bar.";
        LaserDrillLink.Link link = LaserDrillLink.link(stack);
        if (f.riftLink() && set.chest() && link != null) return Component.translatable(k + "to_link", link.shortName());
        if (ender) return Component.translatable(k + "to_ender");
        if (f.magnet() && set.magnet()) return Component.translatable(k + "to_inventory");
        return Component.translatable(k + "to_feet");
    }

    // ------------------------------------------------------------------ bar and tooltip

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !everything && damageBarVisible(stack); // #401: the Creative drill has no energy to show
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return damageBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return damageBarColour(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.laser_drill.";
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        int w = LaserDrillMath.maxWidth(u, tier, everything); // #412: the Creative drill's own cap
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        int reach = everything ? LaserDrillMath.MAX_RANGE : LaserDrillMath.range(u, tier); // #401: its Range modules are built in
        tips.detail(Component.translatable(k + "stats", w, w, reach, fmt(LaserDrillMath.speed(u, tier)))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        // #400: the energy a block with the active modules, and how it is made up when modules change it
        long base = LaserDrillMath.cost(u, tier, false);
        int extra, eff;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            LaserModules.Fitted a = LaserModules.active(stack, host);
            extra = LaserDrillMath.extraPercent(LaserDrillConfig.moduleCosts(), LaserModules.load(stack, host, a, tooltipPlayer.get()));
            eff = Math.min(LaserDrillMath.MAX_EFFICIENCY, a.efficiency());
        }
        if (everything) { // #401
            tips.detail(Component.translatable(k + "energy.free").withStyle(ChatFormatting.GOLD));
            tips.detail(Component.translatable(k + "built_in").withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tips.detail(Component.translatable(k + "energy", NumberFormat.full(LaserDrillMath.perBlock(base, extra, eff))).withStyle(ChatFormatting.GOLD));
            if (extra > 0 || eff > 0)
                tips.detail(Component.translatable(k + "energy.breakdown", NumberFormat.full(base), extra, eff).withStyle(ChatFormatting.DARK_GRAY));
            tips.detail(Component.translatable(k + "modules").withStyle(ChatFormatting.DARK_AQUA));
            tips.detail(Component.translatable(k + "charging").withStyle(ChatFormatting.DARK_GRAY));
        }
        LaserDrillMath.Settings set = LaserDrills.settings(stack);
        Component wheel = wheelKey.get();
        tips.add(Component.translatable(k + "mode", Component.translatable(TIP_MODES[set.mode()]),
                wheel == null ? Component.translatable(k + "wheel_key") : wheel).withStyle(ChatFormatting.AQUA));
        LaserDrillLink.Link link = LaserDrillLink.link(stack);
        if (link != null) tips.add(Component.translatable(k + "link", link.describe(context.level() == null ? null
                : context.level().dimension().identifier().toString())).withStyle(ChatFormatting.DARK_AQUA));
        if (link != null) tips.add(LaserLinkLine.line(LaserDrillConfig.extras(), tier, link, tooltipPlayer.get()).copy().withStyle(ChatFormatting.DARK_AQUA)); // #608
        LaserDrillTank.TankLink tank = LaserDrillTank.link(stack);
        if (tank != null) tips.add(Component.translatable(k + "tank", tank.describe()).withStyle(ChatFormatting.DARK_AQUA));
        // #437 (437c): the Restore store, when it holds anything
        LaserRestore.Store store = LaserDrillRestore.store(stack);
        if (store.total() > 0) {
            tips.add(Component.translatable(k + "restore_store", NumberFormat.full(store.total()), NumberFormat.full(LaserDrillConfig.restoreStore()))
                    .withStyle(ChatFormatting.DARK_AQUA));
            for (var e : store.counts().entrySet())
                tips.detail(Component.translatable(k + "restore_store.item", NumberFormat.full(e.getValue()),
                        new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()))).getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
        }
        // #438: the area restore: a first corner, or how far the job is and why it stopped
        LaserRestore.Area area = LaserDrillRestore.area(stack);
        if (area != null && !area.running())
            tips.add(Component.translatable(k + "area.first", area.a().x(), area.a().y(), area.a().z()).withStyle(ChatFormatting.DARK_AQUA));
        else if (area != null) {
            tips.add(Component.translatable(k + "area.progress", area.percent(), NumberFormat.full(area.placed())).withStyle(ChatFormatting.DARK_AQUA));
            if (area.state() == LaserRestore.AreaStatus.NO_ITEMS)
                tips.add(Component.translatable(k + "area.no_items", LaserRestoreArea.item(area.missing())).withStyle(ChatFormatting.GOLD));
            else if (area.state() != LaserRestore.AreaStatus.RUNNING)
                tips.add(Component.translatable(k + "area." + LaserRestore.AREA_STATUS_KEYS[area.state().ordinal()]).withStyle(ChatFormatting.GOLD));
            tips.detail(Component.translatable(k + "area.box", area.maxX() - area.minX() + 1, area.maxZ() - area.minZ() + 1, area.maxY() - area.minY() + 1)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        KeyHints.of().rightClick(k + "use").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
        List<Component> de = new ArrayList<>(); // DE's own module lines, as DE shows them
        addModularItemInformation(stack, context, de, flag);
        de.forEach(tip::accept);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
