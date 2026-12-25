package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.quarry.QuarryWorld;
import dev.restjack.draconicascension.team.TeamAccess;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Farmer and Collector's work at a linked chest (#613 part 4), one per companion, server side only.
 * <p>
 * <b>Cost:</b> a Farmer looks at its area (the work radius around the chest, {@link CompanionRules#FARM_HEIGHT} layers
 * above and below) at most {@link CompanionRules#SCAN_MAX} blocks every {@link CompanionRules#SCAN_EVERY} ticks and
 * keeps the crops it found in a set; every {@link CompanionRules#JOB_EVERY} ticks it picks the nearest ripe crop (or a
 * young one for bone meal, at most once every {@link CompanionRules#BONEMEAL_EVERY} ticks and only with bone meal in
 * the chest) from that set, reading at most {@link CompanionRules#CROP_READS_MAX} of them a time (#624). A Collector
 * does one entity box search every {@link CompanionRules#JOB_EVERY} ticks. Both walk to the job and do it when close.
 * <p>
 * <b>Rules:</b> a harvest is a block break as the owner (a fake player with the owner's id), so spawn protection,
 * claims, Ward Crystals and other mods' break checks stop it, as for the Crystal Quarry ({@link QuarryWorld#waitAt},
 * {@link QuarryWorld#cancelled}). The drops go into the chest (what does not fit lands on top of it); the seed to
 * replant comes from the chest, else from the drops. The Collector's filter is {@link CompanionRules#mayCollect}.
 * <p>
 * <b>Carry pouch</b> (part 5, Wyvern and up): what the chest can't take goes into the companion's pouch
 * ({@link CrystalCompanion#toPouch}) before anything is left on the ground, and once a second the pouch is emptied
 * into the chest as far as it has room.
 * <p>
 * <b>Part 6:</b> cocoa (planted again from the chest's cocoa beans, facing the same log) and the melons and pumpkins of
 * a stem (only the fruit block is taken, the stem never; a fruit no stem faces is left alone). The Collector gives its
 * XP as orbs at its owner's feet ({@link #giveOrbs}, so Mending works), flagged so no companion takes them again.
 */
public final class CompanionWork {
    /** Items in this tag are never picked up by a Collector (empty by default, for packs). */
    public static final TagKey<Item> NEVER_COLLECTS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "companion_never_collects"));

    private enum Kind { HARVEST, BONEMEAL, ITEM, XP }

    private final CrystalCompanion c;
    /** Crop positions found by the scans (packed block positions). */
    private final LongOpenHashSet crops = new LongOpenHashSet();
    /** Crops given up (out of reach, or protected) until the next full pass. */
    private final LongOpenHashSet skipped = new LongOpenHashSet();
    /** Items and orbs given up, until the list is cleared (every {@link CompanionRules#SKIP_CLEAR} ticks). */
    private final IntOpenHashSet skippedEntities = new IntOpenHashSet();
    private int cursor;
    private int scannedRadius = -1;
    private @Nullable GlobalPos scannedChest;
    private @Nullable Kind job;
    private @Nullable BlockPos jobPos;
    private @Nullable Entity jobEntity;
    private int jobTicks;
    private long lastBonemeal = Long.MIN_VALUE / 2;
    /** Game time of the last farm or collect sound (#613 polish: at most one each {@link CompanionRules#WORK_SOUND_GAP}). */
    private long lastWorkSound = Long.MIN_VALUE / 2;
    /** PROTECTED or CHEST_FULL from the last job, cleared by the next one that works. */
    private CompanionRules.@Nullable WorkStatus note;
    /** The status as of the last check (once a second). */
    private CompanionRules.@Nullable WorkStatus last;

    /** GameTests only: overrides the server's farming switch for this companion (null: the config). */
    public @Nullable Boolean testFarming;
    /** GameTests only: a smaller work radius for this companion, so it stays inside its test (null: the config). */
    public @Nullable Integer testRadius;
    /** For the bench note and the GameTests: blocks looked at by the scans, and jobs done. */
    public long scannedBlocks, jobsDone;
    /** For the GameTests (#624): crops read by the job picks, and young crops checked for bone meal. */
    public long cropReads, bonemealChecks;
    /** Where the next job pick starts reading the crop set, when it holds more than {@link CompanionRules#CROP_READS_MAX}. */
    private int cropCursor;

    CompanionWork(CrystalCompanion c) {
        this.c = c;
    }

    /** Forgets the area (a new chest or role): the next scans start again. */
    void reset() {
        crops.clear();
        skipped.clear();
        skippedEntities.clear();
        cursor = 0;
        cropCursor = 0;
        scannedChest = null;
        clearJob();
        note = null;
        last = null;
    }

    private void clearJob() {
        job = null;
        jobPos = null;
        jobEntity = null;
        jobTicks = 0;
    }

    /** For GameTest failure messages: the job and the status as last checked. */
    public String describe() {
        return "job " + job + " at " + (jobPos != null ? jobPos : jobEntity) + " for " + jobTicks + " ticks, status " + last + ", note " + note
                + ", done " + jobsDone + ", companion at " + c.position();
    }

    public boolean hasJob() {
        return job != null;
    }

    boolean farming() {
        return testFarming != null ? testFarming : CompanionConfig.farming();
    }

    /** The crops found so far (for the GameTests and Jade). */
    public int cropsKnown() {
        return crops.size();
    }

    /** Why it is or is not working now. */
    public CompanionRules.WorkStatus status(ServerLevel level) {
        if (c.stale()) return CompanionRules.WorkStatus.SITTING; // #622: an old copy sits still
        CompanionRules.WorkStatus base = c.workPlace(level);
        if (base != CompanionRules.WorkStatus.WORKING) return base;
        if (chest(level) == null) return CompanionRules.WorkStatus.CHEST_MISSING;
        if (chestGuarded(level, c.chest().pos(), c.ownerId(), c.ownerName(), c.chestSince())) return CompanionRules.WorkStatus.CHEST_PROTECTED; // #619, #686: no click event
        if (c.isOrderedToSit()) return CompanionRules.WorkStatus.SITTING;
        if (c.role() == CompanionRules.Role.FARMER && !farming()) return CompanionRules.WorkStatus.FARMING_OFF;
        return note != null ? note : CompanionRules.WorkStatus.WORKING;
    }

    /** The linked chest's item handler, or null when it is gone, unloaded or in another dimension. */
    @Nullable ResourceHandler<ItemResource> chest(ServerLevel level) {
        GlobalPos g = c.chest();
        if (g == null || !g.dimension().equals(level.dimension()) || !level.isLoaded(g.pos())) return null;
        return handlerAt(level, g.pos());
    }

    /** The item handler of the block at {@code pos} (any side), or null when it holds no items. */
    static @Nullable ResourceHandler<ItemResource> handlerAt(ServerLevel level, BlockPos pos) {
        ResourceHandler<ItemResource> h = level.getCapability(Capabilities.Item.BLOCK, pos, null);
        return h != null ? h : level.getCapability(Capabilities.Item.BLOCK, pos, Direction.UP);
    }

    /**
     * The nearest block that holds items within {@code reach} blocks of {@code at}, or null when there is none. #619:
     * with {@code check} set, a block {@link #chestBlocked} for that owner is skipped (the next nearest is taken).
     */
    static @Nullable BlockPos nearestChest(ServerLevel level, BlockPos at, int reach, boolean check, @Nullable UUID owner, String ownerName) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -reach, -reach), at.offset(reach, reach, reach))) {
            double d = p.distSqr(at);
            if (d > (double) reach * reach) continue;
            if (!level.getBlockState(p).hasBlockEntity() || handlerAt(level, p) == null) continue;
            found.add(p.immutable());
        }
        // nearest first; the (costlier) protection check only until one is allowed
        found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(at)));
        for (BlockPos p : found) {
            if (check && chestBlocked(level, p, owner, ownerName)) continue;
            return p;
        }
        return null;
    }

    /**
     * #619: true when the owner may not use the chest at {@code pos}: the Crystal Quarry's rules there (spawn
     * protection, another team's claim, a stranger's active Ward Crystal; {@link QuarryWorld#waitAt}), or another mod
     * (a claim or protection mod) cancels or denies a right-click on it by the owner's stand-in (a fake player with the
     * owner's id, empty hand). Checked when linking; once a second while it works only {@link #chestGuarded} is checked
     * (#686: no right-click event every second).
     */
    public static boolean chestBlocked(ServerLevel level, BlockPos pos, @Nullable UUID owner, String ownerName) {
        FakePlayer as = QuarryWorld.as(level, owner, ownerName);
        if (QuarryWorld.waitAt(level, pos, owner, as, Long.MAX_VALUE) != null) return true;
        as.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        PlayerInteractEvent.RightClickBlock e = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(as, InteractionHand.MAIN_HAND, pos, hit));
        return e.isCanceled() || e.getUseBlock() == TriState.FALSE;
    }

    /**
     * #686: the check once a second while it works, with no event posted: the Crystal Quarry's rules at the chest
     * (world border, spawn protection, another team's claim, a stranger's active Ward Crystal; {@link QuarryWorld#waitAt}),
     * for a chest linked at game time {@code from}: a stranger's ward counts only where it warded the chunk first.
     * {@link Long#MAX_VALUE}: a chest being linked now.
     */
    public static boolean chestGuarded(ServerLevel level, BlockPos pos, @Nullable UUID owner, String ownerName, long from) {
        return QuarryWorld.waitAt(level, pos, owner, QuarryWorld.as(level, owner, ownerName), from) != null;
    }

    // ---- each server tick (from the companion) ----

    void tick(ServerLevel level) {
        int t = c.tickCount + c.getId();
        // the status (a capability look-up for the chest) once a second; a job stops within a second of a change
        if (t % 20 == 0 || last == null) last = status(level);
        CompanionRules.WorkStatus s = last;
        boolean working = s == CompanionRules.WorkStatus.WORKING || s == CompanionRules.WorkStatus.PROTECTED || s == CompanionRules.WorkStatus.CHEST_FULL;
        if (!working) {
            if (job != null) {
                clearJob();
                c.getNavigation().stop();
            }
            return;
        }
        GlobalPos g = c.chest();
        int r = testRadius != null ? testRadius : c.workRadius();
        if (!g.equals(scannedChest) || r != scannedRadius) {
            reset();
            scannedChest = g;
            scannedRadius = r;
        }
        if (c.role() == CompanionRules.Role.COLLECTOR && t % 20 == 0) giveXp(level);
        if (t % 20 == 0) unloadPouch(level);
        if (c.role() == CompanionRules.Role.FARMER && t % CompanionRules.SCAN_EVERY == 0) scan(level, g.pos(), r);
        if (t % CompanionRules.SKIP_CLEAR == 0) skippedEntities.clear();
        if (job != null) {
            if (++jobTicks > CompanionRules.JOB_GIVE_UP) giveUp();
        } else if (t % CompanionRules.JOB_EVERY == 0) {
            if (c.role() == CompanionRules.Role.FARMER) pickCrop(level);
            else pickLoose(level, g.pos(), r);
        }
    }

    /** One step of a scan: up to {@link CompanionRules#SCAN_MAX} blocks of the area; the crops go in the set. */
    private void scan(ServerLevel level, BlockPos chest, int r) {
        int h = CompanionRules.FARM_HEIGHT, total = CompanionRules.areaBlocks(r, h);
        int end = Math.min(total, cursor + CompanionRules.SCAN_MAX);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = cursor; i < end; i++) {
            int[] o = CompanionRules.areaOffset(i, r, h);
            p.set(chest.getX() + o[0], chest.getY() + o[1], chest.getZ() + o[2]);
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (isCrop(s) || s.getBlock() instanceof CocoaBlock) crops.add(p.asLong());
            else if (s.getBlock() instanceof AttachedStemBlock) crops.add(p.relative(s.getValue(AttachedStemBlock.FACING)).asLong()); // part 6: its fruit
            else if (crops.contains(p.asLong()) && harvestKind(level, p, s) == null) crops.remove(p.asLong());
        }
        scannedBlocks += end - cursor;
        cursor = CompanionRules.nextCursor(cursor, CompanionRules.SCAN_MAX, total);
        if (cursor == 0) skipped.clear(); // a full pass: try the given-up crops again
    }

    // ---- #671: the screen's filters ----

    /** The Collector's item filter (allow or deny list, off by default) for {@code stack}. */
    boolean filterAllows(ItemStack stack) {
        return c.settings().allowsItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    /** A block's id, as the crop list keeps it. */
    public static String blockId(BlockState s) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    /**
     * #671: the kinds of crop it knows in its field (block ids, at most {@code max}, the first found first), for the
     * screen's crop list.
     */
    public List<String> cropKinds(ServerLevel level, int max) {
        List<String> out = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (LongIterator it = crops.iterator(); it.hasNext() && out.size() < max; ) {
            p.set(it.nextLong());
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (harvestKind(level, p, s) == null) continue;
            String id = blockId(s);
            if (!out.contains(id)) out.add(id);
        }
        return out;
    }

    // ---- crops ----

    /** A crop a Farmer works: any crop block (vanilla's and other mods' that build on it) and nether wart. */
    public static boolean isCrop(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof NetherWartBlock;
    }

    /**
     * Part 6: what a Farmer harvests at {@code pos}: a crop, cocoa, or the fruit of a stem (a block an attached stem
     * next to it faces); null for anything else.
     */
    public static CompanionRules.@Nullable Harvest harvestKind(ServerLevel level, BlockPos pos, BlockState s) {
        if (isCrop(s)) return CompanionRules.Harvest.CROP;
        if (s.getBlock() instanceof CocoaBlock) return CompanionRules.Harvest.COCOA;
        if (s.isAir()) return null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState n = level.getBlockState(pos.relative(d));
            if (n.getBlock() instanceof AttachedStemBlock) {
                Direction f = n.getValue(AttachedStemBlock.FACING);
                if (CompanionRules.stemFaces(d.getStepX(), d.getStepZ(), f.getStepX(), f.getStepZ())) return CompanionRules.Harvest.FRUIT;
            }
        }
        return null;
    }

    /** A crop (or cocoa) at its full age. A stem's fruit is always ripe ({@link #harvestKind}). */
    public static boolean isRipe(BlockState s) {
        if (s.getBlock() instanceof CocoaBlock) return CompanionRules.ripe(s.getValue(CocoaBlock.AGE), CompanionRules.COCOA_MAX_AGE);
        if (s.getBlock() instanceof CropBlock crop) return CompanionRules.ripe(crop.getAge(s), crop.getMaxAge());
        if (s.getBlock() instanceof NetherWartBlock) return CompanionRules.ripe(s.getValue(NetherWartBlock.AGE), NetherWartBlock.MAX_AGE);
        return false;
    }

    /** A young crop that bone meal grows (nether wart takes none). */
    public static boolean wantsBonemeal(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof CocoaBlock cocoa) // part 6
            return CompanionRules.wantsBonemeal(s.getValue(CocoaBlock.AGE), CompanionRules.COCOA_MAX_AGE) && cocoa.isValidBonemealTarget(level, pos, s);
        return s.getBlock() instanceof CropBlock crop && CompanionRules.wantsBonemeal(crop.getAge(s), crop.getMaxAge())
                && crop.isValidBonemealTarget(level, pos, s);
    }

    /** The item that plants this crop: the crop's own pick-block item (wheat seeds, a carrot, nether wart ...). */
    public static Item seedFor(ServerLevel level, BlockPos pos, BlockState s) {
        return s.getCloneItemStack(level, pos, false).getItem();
    }

    private void pickCrop(ServerLevel level) {
        if (!farming()) return;
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos young = null;
        double youngD = Double.MAX_VALUE;
        // #624: bone meal only when due and the chest has some (counted once, not after reading every crop)
        // #671: "use bone meal" is a setting (on by default)
        boolean meal = c.settings().bonemeal() && CompanionRules.bonemealReady(level.getGameTime(), lastBonemeal, CompanionRules.BONEMEAL_EVERY)
                && count(chest(level), Items.BONE_MEAL) > 0;
        // a big field is read a part at a time: at most CROP_READS_MAX crops from where the last pick stopped
        int size = crops.size(), from = 0, to = size;
        if (size > CompanionRules.CROP_READS_MAX) {
            from = cropCursor >= size ? 0 : cropCursor;
            to = from + CompanionRules.CROP_READS_MAX;
            cropCursor = CompanionRules.nextCursor(from, CompanionRules.CROP_READS_MAX, size);
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int index = -1;
        for (LongIterator it = crops.iterator(); it.hasNext(); ) {
            long l = it.nextLong();
            index++;
            if (index < from) continue;
            if (index >= to) break;
            if (skipped.contains(l)) continue;
            p.set(l);
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            cropReads++;
            CompanionRules.Harvest kind = harvestKind(level, p, s);
            if (kind == null) {
                it.remove();
                continue;
            }
            if (!c.settings().worksCrop(blockId(s))) continue; // #671: a crop left out on its screen
            double d = c.distanceToSqr(Vec3.atCenterOf(p));
            if (kind == CompanionRules.Harvest.FRUIT || isRipe(s)) {
                if (d < bestD) {
                    best = p.immutable();
                    bestD = d;
                }
            } else if (meal && d < youngD) {
                bonemealChecks++;
                if (wantsBonemeal(level, p, s)) {
                    young = p.immutable();
                    youngD = d;
                }
            }
        }
        if (best != null) start(Kind.HARVEST, best, null);
        else if (young != null) start(Kind.BONEMEAL, young, null);
    }

    // ---- loose items and XP ----

    private void pickLoose(ServerLevel level, BlockPos chest, int r) {
        AABB box = new AABB(chest).inflate(r, CompanionRules.FARM_HEIGHT + 1, r);
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        UUID owner = c.ownerId();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box, e -> e.isAlive() && !skippedEntities.contains(e.getId()) && collects(e, owner)
                && filterAllows(e.getItem()))) {
            double d = c.distanceToSqr(e);
            if (d < bestD) {
                best = e;
                bestD = d;
            }
        }
        if (c.storedXp() < CompanionRules.XP_MAX && c.settings().xp()) // #671: "collect XP" is a setting
            for (ExperienceOrb o : level.getEntitiesOfClass(ExperienceOrb.class, box, o -> o.isAlive() && !skippedEntities.contains(o.getId()) && takesOrb(o))) {
                double d = c.distanceToSqr(o);
                if (d < bestD) {
                    best = o;
                    bestD = d;
                }
            }
        if (best != null) start(best instanceof ExperienceOrb ? Kind.XP : Kind.ITEM, null, best);
    }

    /** The Collector's pickup filter for {@code e} ({@link CompanionRules#mayCollect}), for a Collector of {@code owner}. */
    public static boolean collects(ItemEntity e, @Nullable UUID owner) {
        ItemStack s = e.getItem();
        if (s.isEmpty()) return false;
        UUID by = droppedBy(e);
        boolean other = by != null && !(e.level() instanceof ServerLevel sl && TeamAccess.sameTeam(sl.getServer(), owner, by));
        return CompanionRules.mayCollect(new CompanionRules.Loose(e.hasPickUpDelay(), e.getOwner() instanceof Player, e.getAge(),
                e.getPersistentData().getBooleanOr(CompanionRules.PREVENT_REMOTE_MOVEMENT, false), s.is(NEVER_COLLECTS),
                s.get(Companions.DATA.get()) != null, other));
    }

    /**
     * #621: the player who threw {@code e} or dropped it when they died ({@link CompanionRules#DROPPED_BY}, else the
     * thrower if that is a loaded player), or null for anything else (a mob's drop, a broken block, a machine).
     */
    public static @Nullable UUID droppedBy(ItemEntity e) {
        String tag = e.getPersistentData().getStringOr(CompanionRules.DROPPED_BY, "");
        if (!tag.isEmpty()) {
            try {
                return UUID.fromString(tag);
            } catch (IllegalArgumentException ignored) {
                // a bad tag: read the thrower
            }
        }
        return e.getOwner() instanceof Player p && !(p instanceof FakePlayer) ? p.getUUID() : null;
    }

    /** #621: marks {@code e} as thrown or dropped at death by {@code player} (a real player; fake players are machines). */
    public static void tagDrop(ItemEntity e, @Nullable Player player) {
        if (player == null || player instanceof FakePlayer) return;
        e.getPersistentData().putString(CompanionRules.DROPPED_BY, player.getUUID().toString());
    }

    /** Part 6: a Collector never takes an orb a companion gave out ({@link CompanionRules#GIVEN_XP}). */
    public static boolean takesOrb(ExperienceOrb o) {
        return CompanionRules.mayTakeOrb(o.getPersistentData().getBooleanOr(CompanionRules.GIVEN_XP, false));
    }

    /**
     * The owner near the Collector gets its held XP (part 6: as orbs at their feet, so Mending repairs with it, flagged
     * so no companion takes them again). Not a fake player or a spectator.
     */
    private void giveXp(ServerLevel level) {
        int xp = c.storedXp();
        if (xp <= 0 || !(c.getOwner() instanceof Player owner) || owner.level() != level) return;
        if (!CompanionRules.receivesXp(owner instanceof FakePlayer, owner.isSpectator())) return;
        if (owner.distanceToSqr(c) > CompanionRules.XP_GIVE_REACH * CompanionRules.XP_GIVE_REACH) return;
        giveOrbs(level, owner.position(), xp);
        c.setStoredXp(0);
        c.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.3F, 1.0F);
    }

    /**
     * {@code points} of XP as orbs at {@code at}, split as vanilla splits a mob's XP, each flagged
     * {@link CompanionRules#GIVEN_XP} so no Collector takes it again. New orbs, never merged into one lying there (that
     * one would carry the XP unflagged).
     */
    public static List<ExperienceOrb> giveOrbs(ServerLevel level, Vec3 at, int points) {
        List<ExperienceOrb> out = new ArrayList<>();
        while (points > 0) {
            int v = ExperienceOrb.getExperienceValue(points);
            points -= v;
            ExperienceOrb o = new ExperienceOrb(level, at.x, at.y, at.z, v);
            o.setDeltaMovement(Vec3.ZERO);
            o.getPersistentData().putBoolean(CompanionRules.GIVEN_XP, true);
            level.addFreshEntity(o);
            out.add(o);
        }
        return out;
    }

    // ---- doing a job (from the work goal) ----

    private void start(Kind kind, @Nullable BlockPos pos, @Nullable Entity e) {
        job = kind;
        jobPos = pos;
        jobEntity = e;
        jobTicks = 0;
    }

    private void giveUp() {
        if (jobPos != null) skipped.add(jobPos.asLong());
        if (jobEntity != null) skippedEntities.add(jobEntity.getId());
        clearJob();
        c.getNavigation().stop();
    }

    /** Walks to the job and does it when close. Called each tick by the work goal while there is a job. */
    void step(ServerLevel level) {
        if (job == null) return;
        Vec3 at;
        if (jobEntity != null) {
            if (!jobEntity.isAlive()) {
                clearJob();
                return;
            }
            at = jobEntity.position();
        } else {
            at = Vec3.atBottomCenterOf(jobPos);
        }
        c.getLookControl().setLookAt(at.x, at.y, at.z);
        double dx = at.x - c.getX(), dz = at.z - c.getZ(), dy = at.y - c.getY();
        double reach = CompanionRules.JOB_REACH;
        if (dx * dx + dz * dz <= reach * reach && Math.abs(dy) <= 2.0) {
            c.getNavigation().stop();
            Kind k = job;
            BlockPos pos = jobPos;
            Entity e = jobEntity;
            clearJob();
            boolean done = switch (k) {
                case HARVEST -> harvest(level, pos);
                case BONEMEAL -> bonemeal(level, pos);
                case ITEM -> collect(level, (ItemEntity) e);
                case XP -> absorb((ExperienceOrb) e);
            };
            if (done) jobsDone++;
            return;
        }
        if (jobTicks % 10 == 1 || c.getNavigation().isDone()) {
            if (jobEntity != null) c.getNavigation().moveTo(jobEntity, 1.0);
            else c.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
        }
    }

    /** True when the owner (a fake player with the owner's id) may not break the block: spawn protection, claims, wards. */
    private boolean refused(ServerLevel level, BlockPos pos, BlockState s, FakePlayer as) {
        return QuarryWorld.waitAt(level, pos, c.ownerId(), as, c.chestSince()) != null || QuarryWorld.cancelled(level, pos, s, as);
    }

    private FakePlayer as(ServerLevel level) {
        return QuarryWorld.as(level, c.ownerId(), c.ownerName());
    }

    /**
     * Harvests the ripe crop at {@code pos}: the drops go into the chest (the rest lands on top of it), and the same
     * crop is planted again from the chest's seeds, else from the drops. Never on farmland it would trample: it only
     * swaps the crop block, the farmland below stays.
     */
    boolean harvest(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        CompanionRules.Harvest kind = harvestKind(level, pos, s);
        if (kind == null || kind != CompanionRules.Harvest.FRUIT && !isRipe(s) || !farming()) return false;
        ResourceHandler<ItemResource> chest = chest(level);
        if (chest == null) return false;
        FakePlayer as = as(level);
        if (refused(level, pos, s, as)) {
            skipped.add(pos.asLong());
            note = CompanionRules.WorkStatus.PROTECTED;
            return false;
        }
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(s, level, pos, null, as, ItemStack.EMPTY));
        // #671: "replant" is a setting (on by default); off, the seed stays with the harvest
        Item seed = CompanionRules.replants(kind) && c.settings().replant() ? seedFor(level, pos, s) : Items.AIR;
        // part 6: cocoa is planted again facing the same log; a crop as it starts; a stem's fruit not at all (the stem
        // at its side is never touched, and grows a new fruit by itself)
        BlockState plant = kind == CompanionRules.Harvest.COCOA ? s.setValue(CocoaBlock.AGE, 0) : s.getBlock().defaultBlockState();
        level.levelEvent(2001, pos, Block.getId(s)); // the break sound and pieces
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        boolean planted = false;
        if (seed != Items.AIR && plant.canSurvive(level, pos)) {
            int inDrops = 0;
            for (ItemStack d : drops) if (d.is(seed)) inDrops += d.getCount();
            switch (CompanionRules.seedFrom(count(chest, seed), inDrops)) {
                case CHEST -> planted = take(chest, seed);
                case DROPS -> {
                    for (ItemStack d : drops)
                        if (d.is(seed)) {
                            d.shrink(1);
                            planted = true;
                            break;
                        }
                }
                case NONE -> { }
            }
            if (planted) level.setBlock(pos, plant, Block.UPDATE_ALL);
        }
        store(level, chest, drops);
        note = null;
        c.farmPose(seed != Items.AIR ? seed : s.getBlock().asItem());
        workSound(c.level(), CompanionSounds.FARM.get());
        CompanionAdvancements.fire(level.getServer(), c.ownerId(), CompanionAdvancements.HARVEST); // part 6
        return true;
    }

    /** Uses one bone meal from the chest on the young crop at {@code pos}; never more than one each few seconds. */
    boolean bonemeal(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!farming() || !wantsBonemeal(level, pos, s)) return false;
        ResourceHandler<ItemResource> chest = chest(level);
        if (chest == null) return false;
        if (refused(level, pos, s, as(level))) {
            skipped.add(pos.asLong());
            note = CompanionRules.WorkStatus.PROTECTED;
            return false;
        }
        lastBonemeal = level.getGameTime();
        try (Transaction tx = Transaction.openRoot()) {
            if (chest.extract(ItemResource.of(Items.BONE_MEAL), 1, tx) != 1) return false;
            if (!BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, pos)) return false;
            tx.commit();
        }
        level.levelEvent(1505, pos, 15); // the green sparkles
        note = null;
        c.farmPose(Items.BONE_MEAL);
        return true;
    }

    /** Puts the item into the chest; what does not fit stays on the ground (and the chest shows as full). */
    boolean collect(ServerLevel level, ItemEntity e) {
        if (!e.isAlive() || !collects(e, c.ownerId()) || !filterAllows(e.getItem())) return false;
        ResourceHandler<ItemResource> chest = chest(level);
        if (chest == null) return false;
        ItemStack s = e.getItem();
        int moved = ResourceHandlerUtil.insertStacking(chest, ItemResource.of(s), s.getCount(), null);
        ItemStack rest = moved >= s.getCount() ? ItemStack.EMPTY : c.toPouch(s.copyWithCount(s.getCount() - moved)); // part 5
        int taken = s.getCount() - rest.getCount();
        if (taken <= 0) {
            skippedEntities.add(e.getId());
            note = CompanionRules.WorkStatus.CHEST_FULL;
            return false;
        }
        if (rest.isEmpty()) e.discard();
        else {
            e.setItem(rest);
            skippedEntities.add(e.getId());
        }
        note = moved >= s.getCount() ? null : CompanionRules.WorkStatus.CHEST_FULL;
        workSound(c.level(), CompanionSounds.COLLECT.get());
        return true;
    }

    /**
     * #613 polish: the worker's quiet farm or collect sound, at most once each {@link CompanionRules#WORK_SOUND_GAP}
     * ticks (a busy field or an item stream is one soft sound now and then, not a stream). Deeper for a bigger tier.
     */
    private void workSound(net.minecraft.world.level.Level level, net.minecraft.sounds.SoundEvent sound) {
        long now = level.getGameTime();
        if (!CompanionRules.workSoundDue(now, lastWorkSound)) return;
        lastWorkSound = now;
        level.playSound(null, c.getX(), c.getY(), c.getZ(), sound, SoundSource.NEUTRAL, 1.0F, c.tierPitch());
    }

    /** Takes a whole XP orb into the Collector, held for its owner. */
    boolean absorb(ExperienceOrb o) {
        if (!o.isAlive() || !takesOrb(o)) return false;
        int points = (int) Math.min(Integer.MAX_VALUE, (long) o.getValue() * orbCount(o));
        int taken = CompanionRules.xpTaken(c.storedXp(), points);
        if (taken <= 0) {
            skippedEntities.add(o.getId());
            return false;
        }
        c.setStoredXp(c.storedXp() + taken);
        o.discard();
        workSound(c.level(), CompanionSounds.COLLECT.get());
        return true;
    }

    private static Field orbCount;

    /** A merged orb counts several times (the field is private; as the Rift Magnet does). Falls back to 1. */
    private static int orbCount(ExperienceOrb orb) {
        try {
            if (orbCount == null) {
                Field f = ExperienceOrb.class.getDeclaredField("count");
                f.setAccessible(true);
                orbCount = f;
            }
            return Math.max(1, orbCount.getInt(orb));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    // ---- the chest ----

    static int count(@Nullable ResourceHandler<ItemResource> h, Item item) {
        if (h == null) return 0;
        long n = 0;
        for (int i = 0; i < h.size(); i++) if (h.getResource(i).is(item)) n += h.getAmountAsLong(i);
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    private static boolean take(ResourceHandler<ItemResource> h, Item item) {
        try (Transaction tx = Transaction.openRoot()) {
            if (h.extract(ItemResource.of(item), 1, tx) != 1) return false;
            tx.commit();
            return true;
        }
    }

    /** Puts the stacks into the chest; what does not fit goes into the pouch (part 5), the rest on top of the chest. */
    private void store(ServerLevel level, ResourceHandler<ItemResource> chest, List<ItemStack> stacks) {
        BlockPos at = c.chest().pos();
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            int moved = ResourceHandlerUtil.insertStacking(chest, ItemResource.of(s), s.getCount(), null);
            if (moved < s.getCount()) {
                ItemStack rest = c.toPouch(s.copyWithCount(s.getCount() - moved));
                if (!rest.isEmpty()) Block.popResource(level, at.above(), rest);
                note = CompanionRules.WorkStatus.CHEST_FULL;
            }
        }
    }

    /** Part 5: empties the pouch into the chest as far as the chest has room; the rest stays in the pouch. */
    void unloadPouch(ServerLevel level) {
        if (c.pouchUsed() == 0) return;
        ResourceHandler<ItemResource> chest = chest(level);
        if (chest == null) return;
        for (int i = 0; i < c.pouch().size(); i++) {
            ItemStack s = c.pouch().get(i);
            if (s.isEmpty()) continue;
            int moved = ResourceHandlerUtil.insertStacking(chest, ItemResource.of(s), s.getCount(), null);
            if (moved > 0) s.shrink(moved);
            if (s.isEmpty()) c.pouch().set(i, ItemStack.EMPTY);
        }
    }

    /** The farm pose's seeds from the snout: a few item pieces in front of the head. */
    static void snoutParticles(ServerLevel level, CrystalCompanion c, Item seed) {
        if (seed == Items.AIR) return;
        float yaw = c.getYHeadRot() * Mth.DEG_TO_RAD;
        double x = c.getX() - Mth.sin(yaw) * 0.55, z = c.getZ() + Mth.cos(yaw) * 0.55, y = c.getY() + c.getBbHeight() * 0.55;
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, seed), x, y, z, 6, 0.08, 0.04, 0.08, 0.05);
    }
}
