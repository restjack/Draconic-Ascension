package dev.restjack.draconicascension.spawner;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.inventory.TileItemStackHandler;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedStack;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wyvern / Draconic / Chaotic Soul Spawner (#16). Spawns the mob of the Mob Soul inside, like Draconic Evolution's
 * Stabilized Spawner (same 9x3x9 spawn area), with the tier's numbers from {@link SpawnerConfig}: a delay range, more
 * mobs per spawn, OP per mob (by its health) and caps.
 * <p>
 * Caps (see {@link SpawnerLogic#batch}): the soul's mob type near the spawner, every mob within 16 blocks, a per-dimension
 * spawn budget each tick, and (when {@code obeyMobCap} is on) the dimension's natural mob cap. Every spawn posts
 * NeoForge's {@code PositionCheck} with reason SPAWNER, so Ward Crystals ("block spawners") and claim mods can refuse it;
 * free space is always needed. Spawned mobs are kept from despawning for {@code keepSeconds} ({@link SoulSpawners}).
 * <p>
 * Redstone (#227): Always on / With signal / Without signal ({@link SpawnerLogic#REDSTONE}), kept in Brandon's Core's
 * saved mode. A spawner with no saved mode is Always on; saved spawners keep theirs (before #227 new ones were Without
 * signal, DE's rule, which a kit swap from DE's spawner still gives). The screen ({@link SpawnerMenu}) changes it.
 * <p>
 * {@code active} (light 7) means spawning: on while running and held {@link SpawnerLogic#ACTIVE_HOLD} ticks after
 * (#227, the #266 way), so a power edge or a redstone clock does not relight the area every retry.
 * <p>
 * Mob cap (#314): the player sets the local cap on the screen ({@link #capSet}), from 1 to the tier's {@code localCap};
 * unset (0, every spawner saved before #314) uses the config's number ({@link SpawnerLogic#capFor}). Saved with the
 * block and on the item; the screen and Jade show "its mob near: n / max".
 * <p>
 * Upgrade cards (#313, the Rift Vault's card pattern, {@link SpawnerUpgrades}): {@link SpawnerUpgrades#MAX_SLOTS} card
 * slots ({@link #upgrades}), of which the tier's {@code upgradeSlots} work; one of each card. Speed, Count, Range, No
 * Player and Light change the numbers ({@link #effect()}) and add to each mob's OP. Saved with the block and kept on the
 * item like the soul (never dropped, never lost); a kit and the Fusion upgrade carry them. No cards (every spawner saved
 * before #313) = the tier's numbers exactly. The player check ({@code playerRange}, 0 by default: no player needed, as
 * before) gives "no player in range".
 */
public class SoulSpawnerTile extends TileBCore implements IRSSwitchable, IInteractTile, ITilePlaceListener, Owned, MenuProvider {
    /** The entity data key holding the game time a Soul Spawner made the mob (for the despawn keep). */
    public static final String SPAWNED_AT = "draconicascension:soul_spawned_at";

    /** Spawn budgets by dimension (server thread only). */
    private static final Map<ResourceKey<Level>, SpawnerLogic.TickBudget> BUDGETS = new HashMap<>();

    private final int tier;
    /** #488: read the redstone signal once since loading ({@link dev.restjack.draconicascension.ui.SignalRecheck}). */
    private boolean signalRead;
    /** The Creative Soul Spawner (#181 pattern): Chaotic numbers, needs no OP; the caps still apply. */
    private final boolean creative;
    public final OPStorage opStorage;
    /** The Mob Soul inside (one item, DE's Mob Soul); synced for the renderer and the screen. */
    public final ManagedStack soul = register(new ManagedStack("soul", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte status = register(new ManagedByte("status", (byte) SpawnerLogic.ST_NO_SOUL, DataFlags.SYNC_TILE));
    /** Mobs made so far (Jade). */
    public final ManagedLong spawned = register(new ManagedLong("spawned", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** #227: game time of the next try while running (-1 otherwise), for the screen's timer; changes only on a new delay. */
    public final ManagedLong nextAt = register(new ManagedLong("next_at", -1L, DataFlags.SYNC_CONTAINER));
    /** #227: what one mob of the soul costs (-1 until the first try), for the screen. */
    public final ManagedLong mobCost = register(new ManagedLong("mob_cost", -1L, DataFlags.SYNC_CONTAINER));
    /**
     * #314: the player's local cap; 0 = not set, the tier's {@code localCap} from the config (old saves, and a spawner
     * set back to the top). See {@link #localCap()}.
     */
    public final ManagedInt capSet = register(new ManagedInt("cap", 0, DataFlags.SAVE_NBT_SYNC_TILE));
    /** #314: its own mob in the cap area, counted on each try and every second (-1 with no soul), for the screen. */
    public final ManagedInt localCount = register(new ManagedInt("local", -1, DataFlags.SYNC_CONTAINER));
    /** Who may change the soul and settings (the shared owner model, #14). */
    public final MachineOwner owner = new MachineOwner();
    /**
     * #313: the upgrade card slots (one card each). Not offered to pipes; only the screen's slots reach it. A card in a
     * slot the tier lacks stays (it can be taken out) but does nothing.
     */
    public final TileItemStackHandler upgrades = new TileItemStackHandler(this, SpawnerUpgrades.MAX_SLOTS);
    /** Ticks to the next try. */
    private int wait = -1;
    /** Game time of the last running tick, for the light hold (not saved). */
    private long lastRun = Long.MIN_VALUE;
    /** Block state writes of {@code active} (the GameTest guard counts them). */
    int activeWrites;

    public SoulSpawnerTile(BlockPos pos, BlockState state) {
        super(SoulSpawners.TILE.get(), pos, state);
        tier = state.getBlock() instanceof SoulSpawnerBlock b ? b.tier : SpawnerLogic.WYVERN;
        creative = state.getBlock() instanceof SoulSpawnerBlock b && b.creative;
        SpawnerLogic.Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], u.input()[tier], 0);
        // #227: no setRSMode here: Brandon's Core's default is Always on, and a saved mode loads over it
        setServerSidePacketHandler(PKT_CAP, this::receiveCap);
        upgrades.setSlotLimit(1);
        upgrades.setStackValidator(this::cardFits);
        upgrades.setContentsChangeListener(i -> setChanged());
    }

    // ------------------------------------------------------------------ upgrade cards (#313)

    /** Working card slots on this tier (the Creative one has the Chaotic number). */
    public int upgradeSlots() {
        return SpawnerUpgrades.slots(tier, upgradeTuning());
    }

    /** The card kind in each slot (null for empty or not a card). */
    public SpawnerUpgrades.Kind[] cards() {
        SpawnerUpgrades.Kind[] k = new SpawnerUpgrades.Kind[SpawnerUpgrades.MAX_SLOTS];
        for (int i = 0; i < k.length; i++) k[i] = SpawnerCardItem.kind(upgrades.getStackInSlot(i));
        return k;
    }

    /** The cards that work (in the tier's working slots). */
    public Set<SpawnerUpgrades.Kind> activeCards() {
        return SpawnerUpgrades.active(cards(), upgradeSlots());
    }

    /** May this card go into this slot? A card, a working slot, and no other of its kind ({@link SpawnerUpgrades#insertRefusal}). */
    public boolean cardFits(int slot, ItemStack stack) {
        return SpawnerUpgrades.insertRefusal(cards(), upgradeSlots(), slot, SpawnerCardItem.kind(stack)) == null;
    }

    /** What the cards do on this tier now: delays, batch, area, player check, spawn rules, extra OP. */
    public SpawnerUpgrades.Effect effect() {
        return SpawnerUpgrades.effect(activeCards(), tier, tuning(), upgradeTuning());
    }

    /** The spawn area's reach on X and Z (4; the Range card's number with one). */
    public int spawnRange() {
        return effect().spawnRange();
    }

    /** #314: the screen's cap packet (an int: the cap asked for). */
    public static final int PKT_CAP = 0;

    /** #314: the local cap in use: the player's setting, or the config's number when none ({@link SpawnerLogic#capFor}). */
    public int localCap() {
        return SpawnerLogic.capFor(capSet.get(), tuning().localCap()[tier]);
    }

    /** #314: the highest cap a player may set here: the tier's {@code localCap} in the config. */
    public int maxCap() {
        return Math.max(1, tuning().localCap()[tier]);
    }

    /** #314: sets the player's cap (server side), clamped to 1 .. {@link #maxCap()}; the top is saved as "follow the config". */
    public void setCap(int value) {
        int v = SpawnerLogic.storeCap(value, maxCap());
        if (capSet.get() != v) {
            capSet.set(v);
            wait = Math.min(wait, SpawnerLogic.RETRY_TICKS); // a raised cap is tried within a second
            setChanged();
        }
    }

    /** Client: ask the server to set the cap (the server checks the owner). */
    public void requestCap(int value) {
        sendPacketToServer(out -> out.writeInt(value), PKT_CAP);
    }

    private void receiveCap(MCDataInput data, ServerPlayer player) {
        int v = data.readInt();
        if (mayEdit(player)) setCap(v);
    }

    /** #314: mobs of the soul's type alive in the cap area. */
    public int countLocal(ServerLevel sl, EntityType<?> type) {
        return sl.getEntitiesOfClass(Entity.class, capArea(), e -> e.getType() == type && e.isAlive()).size();
    }

    /** #314: the screen's cap words, which Jade shows too: "%s / %s" (its mob near, the cap). */
    public static final String CAP_KEY = "screen.draconicascension.soul_spawner.cap.value";
    /** #314: the same, before the first count ("waits at %s"). */
    public static final String CAP_ONLY_KEY = "screen.draconicascension.soul_spawner.cap.only";

    /**
     * #314: the cap line the screen's card and Jade share: "12 / 36" (its mob near, the cap), or "Waits at 36" when
     * nothing was counted yet ({@code near} below 0). Plain words, the caller adds the row name or colour.
     */
    public static MutableComponent capLine(int near, int cap) {
        return near < 0 ? Component.translatable(CAP_ONLY_KEY, NumberFormat.shortNum(cap))
                : Component.translatable(CAP_KEY, NumberFormat.shortNum(near), NumberFormat.shortNum(cap));
    }

    /**
     * #314: what Jade gets from the server: the status code (the screen's {@link SpawnerStatus} words and colour), OP,
     * soul, the next try, mobs made, redstone, its mob near and the cap, and how many Mob Grinders reach its area.
     */
    public CompoundTag jadeData(ServerLevel sl) {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putLong("m", opStorage.getMaxOPStored());
        t.putInt("st", status.get());
        t.putInt("rs", redstoneCode());
        Identifier mob = mobId();
        if (mob != null) t.putString("mob", mob.toString());
        t.putInt("wait", waitTicks());
        t.putLong("n", spawned.get());
        EntityType<?> type = mobType();
        t.putInt("near", type == null ? -1 : countLocal(sl, type));
        t.putInt("cap", localCap());
        t.putInt("grinders", grindersInReach(sl));
        ListTag up = new ListTag(); // #313: the cards that work, for the "Upgrades: Speed, Count" line
        for (SpawnerUpgrades.Kind k : activeCards()) up.add(StringTag.valueOf(k.id()));
        if (!up.isEmpty()) t.put("up", up);
        return t;
    }

    /**
     * #314 (the issue's idea): Mob Grinders whose kill zone reaches into this spawner's spawn area, in the loaded chunks
     * around it (zones reach at most {@link #GRINDER_LOOK} blocks out). Asked only by Jade, not every tick.
     */
    public int grindersInReach(ServerLevel sl) {
        AABB area = spawnArea(), look = area.inflate(GRINDER_LOOK);
        int n = 0;
        for (int cx = ((int) Math.floor(look.minX)) >> 4; cx <= ((int) Math.floor(look.maxX)) >> 4; cx++) {
            for (int cz = ((int) Math.floor(look.minZ)) >> 4; cz <= ((int) Math.floor(look.maxZ)) >> 4; cz++) {
                if (!sl.hasChunk(cx, cz)) continue;
                for (var be : sl.getChunk(cx, cz).getBlockEntities().values())
                    if (be instanceof MobGrinderTile g && !g.isRemoved() && g.zone().intersects(area)) n++;
            }
        }
        return n;
    }

    /** #314: how far around the spawn area {@link #grindersInReach} looks for grinders. */
    static final int GRINDER_LOOK = 32;

    /** #314: the soul's mob type, or null with no soul or an unknown mob. */
    public @Nullable EntityType<?> mobType() {
        Identifier id = mobId();
        return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    public int tier() {
        return tier;
    }

    public boolean creative() {
        return creative;
    }

    /**
     * GameTests only (#483, the #432 pattern): this spawner's own numbers, upgrade numbers and blocked list instead of the
     * config's, never saved (null in play: the config's). A test that needs other numbers sets them here, on its own
     * spawner. It must never swap the config's: a config reload (an edit or a save of the server file, read on NeoForge's
     * file watcher thread) can put the file's numbers back in the middle of a test, and every other test reads them too.
     */
    @Nullable SpawnerLogic.Tuning testTuning;
    @Nullable SpawnerUpgrades.Tuning testUpgrades;
    @Nullable List<String> testBlocked;

    public SpawnerLogic.Tuning tuning() {
        return testTuning != null ? testTuning : SpawnerConfig.tuning();
    }

    /** The upgrade cards' numbers (#313). */
    public SpawnerUpgrades.Tuning upgradeTuning() {
        return testUpgrades != null ? testUpgrades : SpawnerConfig.upgrades();
    }

    /** DA's own {@code blockedMobs} list. */
    public List<String> blockedMobs() {
        return testBlocked != null ? testBlocked : SpawnerConfig.blockedMobs();
    }

    public int waitTicks() {
        return wait;
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public @Nullable UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    // ------------------------------------------------------------------ soul

    /** The soul's mob id, or null when empty. */
    public @Nullable Identifier mobId() {
        ItemStack s = soul.get();
        return s.isEmpty() ? null : DEContent.MOB_SOUL.get().getEntity(s);
    }

    /** The mob's shown name from its id ("minecraft:zombie" gives "Zombie"); an unknown id shows as it is. */
    public static Component mobName(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null) return Component.literal(id);
        return BuiltInRegistries.ENTITY_TYPE.getOptional(rl).map(EntityType::getDescription).orElse(Component.literal(id));
    }

    /** Puts a soul in (one item); returns the soul that was in before (empty when none). */
    public ItemStack setSoul(ItemStack stack) {
        ItemStack old = soul.get().copy();
        ItemStack one = stack.copy();
        one.setCount(1);
        soul.set(one);
        mobCost.set(-1L);
        wait = -1;
        setChanged();
        return old;
    }

    /**
     * May this soul spawn here? DE's soul list (white or black) and boss rule, and DA's own {@code blockedMobs}
     * (part 2), checked when spawning.
     */
    public static boolean soulAllowed(EntityType<?> type, List<String> blocked) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        boolean boss = type.builtInRegistryHolder().is(Tags.EntityTypes.BOSSES);
        return SpawnerLogic.allowedByList(id, DEConfig.spawnerList, DEConfig.spawnerListWhiteList)
                && SpawnerLogic.allowedBoss(boss, DEConfig.allowBossSouls)
                && !SpawnerLogic.blockedByServer(id, blocked);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead); // #488
        SpawnerLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != u.input()[tier]) opStorage.setMaxReceive(u.input()[tier]);
        if (creative && opStorage.getOPStored() < opStorage.getMaxOPStored())
            opStorage.modifyEnergyStored(opStorage.getMaxOPStored() - opStorage.getOPStored()); // #181: no power needed

        step(sl, u);
        if ((sl.getGameTime() + worldPosition.asLong()) % 20 == 0) refreshCount(sl); // #314: the screen's "n / max", once a second
        boolean run = status.get() == SpawnerLogic.ST_RUNNING;
        long now = sl.getGameTime();
        long next = run && wait >= 0 ? now + wait : -1L;
        if (nextAt.get() != next) nextAt.set(next); // the same while counting down: no packet a tick
        if (run) lastRun = now;
        setActive(SpawnerLogic.lit(run, lastRun, now)); // #227: held on, written only on a change
    }

    private void step(ServerLevel sl, SpawnerLogic.Tuning u) {
        int st = gate();
        if (st != SpawnerLogic.ST_RUNNING) {
            dev.restjack.draconicascension.ManagedBytes.set(status, (byte) st);
            return;
        }
        if (wait < 0) wait = nextDelay(sl, u);
        if (wait > 0) {
            wait--;
            // a spawn-time reason (cap, power, light, room) stays on show until the next try
            if (!SpawnerStatus.of(status.get()).retry) dev.restjack.draconicascension.ManagedBytes.set(status, (byte) SpawnerLogic.ST_RUNNING);
            return;
        }
        SpawnResult r = trySpawn(sl);
        dev.restjack.draconicascension.ManagedBytes.set(status, (byte) r.status());
        if (r.made() > 0) wait = nextDelay(sl, u);
        else if (r.status() == SpawnerLogic.ST_RUNNING && r.budgetOut()) wait = 0; // the dimension's budget: next tick
        else wait = SpawnerLogic.RETRY_TICKS;
    }

    /** The status before any spawn maths: off in the config, off by redstone, no soul, soul not allowed; else running. */
    public int gate() {
        if (!SpawnerConfig.enabled()) return SpawnerLogic.ST_DISABLED;
        if (!redstoneLetsRun()) return SpawnerLogic.ST_OFF;
        Identifier id = mobId();
        if (id == null) return SpawnerLogic.ST_NO_SOUL;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null || !soulAllowed(type, blockedMobs())) return SpawnerLogic.ST_BLOCKED;
        return SpawnerLogic.ST_RUNNING;
    }

    /** The redstone mode's saved code (0 Always on, 1 With signal, 2 Without signal; anything else reads as 0). */
    public int redstoneCode() {
        return SpawnerLogic.REDSTONE.load(getRSMode().index);
    }

    /** Sets the redstone mode by its code (server side, or the screen through Brandon's Core's client control). */
    public void setRedstone(int code) {
        setRSMode(RSMode.values()[SpawnerLogic.REDSTONE.load(code)]);
    }

    /** May the redstone mode run it now? Always on ignores the signal; the others are Brandon's Core's own check. */
    public boolean redstoneLetsRun() {
        return redstoneCode() == 0 || isTileEnabled();
    }

    /** #314: counts its mob in the cap area for the screen (-1 with no soul); synced only on a change. */
    private void refreshCount(ServerLevel sl) {
        EntityType<?> type = mobType();
        int n = type == null ? -1 : countLocal(sl, type);
        if (localCount.get() != n) localCount.set(n);
    }

    private int nextDelay(ServerLevel sl, SpawnerLogic.Tuning u) {
        SpawnerUpgrades.Effect e = effect(); // #313: the Speed card's waits
        return SpawnerLogic.pickDelay(e.minDelay(), e.maxDelay(), sl.getRandom().nextDouble());
    }

    private void setActive(boolean on) {
        BlockState s = getBlockState();
        if (s.hasProperty(SoulSpawnerBlock.ACTIVE) && s.getValue(SoulSpawnerBlock.ACTIVE) != on) {
            level.setBlock(worldPosition, s.setValue(SoulSpawnerBlock.ACTIVE, on), 3);
            activeWrites++;
        }
    }

    /** One spawn's outcome: mobs made, the status, and whether the dimension's tick budget cut it to nothing. */
    public record SpawnResult(int made, int status, boolean budgetOut) {}

    /** The spawn area: 4 blocks around on X and Z (the Range card's number with one, #313), one below to one above. */
    public AABB spawnArea() {
        int r = spawnRange();
        return new AABB(worldPosition.getX() - r, worldPosition.getY() - SpawnerLogic.SPAWN_DOWN, worldPosition.getZ() - r,
                worldPosition.getX() + r + 1, worldPosition.getY() + SpawnerLogic.SPAWN_UP + 1, worldPosition.getZ() + r + 1);
    }

    /** The area the local cap counts in: the spawn area plus {@link SpawnerLogic#CAP_MARGIN}. */
    public AABB capArea() {
        return spawnArea().inflate(SpawnerLogic.CAP_MARGIN);
    }

    /**
     * One spawn now (the tick calls it when the delay runs out; GameTests call it directly). Checks the gate, the caps,
     * the budget and the OP, then places up to the batch size, two tries a mob. OP is paid per mob made.
     */
    public SpawnResult trySpawn(ServerLevel sl) {
        int gate = gate();
        if (gate != SpawnerLogic.ST_RUNNING) return new SpawnResult(0, gate, false);
        SpawnerLogic.Tuning u = tuning();
        SpawnerUpgrades.Effect fx = effect(); // #313: the cards
        Entity probe = DEContent.MOB_SOUL.get().createEntity(sl, soul.get());
        if (probe == null) return new SpawnResult(0, SpawnerLogic.ST_BLOCKED, false);
        EntityType<?> type = probe.getType();
        float health = probe instanceof LivingEntity le ? le.getMaxHealth() : SpawnerLogic.MIN_HEALTH;
        long cost = creative ? 0 : fx.cost(SpawnerLogic.spawnCost(health, u.opPerHealth()[tier]));
        if (mobCost.get() != cost) mobCost.set(cost);
        // #313: the player check (playerRange; 0 = none needed, the default; the No Player card makes it 0)
        if (fx.playerRange() > 0 && !playerNear(sl, fx.playerRange())) return new SpawnResult(0, SpawnerLogic.ST_NO_PLAYER, false);

        if (u.obeyMobCap() && !underCategoryCap(sl, type.getCategory())) return new SpawnResult(0, SpawnerLogic.ST_CAPPED, false);
        int local = countLocal(sl, type);
        if (localCount.get() != local) localCount.set(local);
        int nearby = sl.getEntitiesOfClass(Mob.class, new AABB(worldPosition).inflate(SpawnerLogic.NEARBY_RADIUS), Entity::isAlive).size();
        SpawnerLogic.TickBudget budget = ownBudget != null ? ownBudget : budget(sl);
        long now = sl.getGameTime();
        int left = budget.left(now, u.maxSpawnsPerTick());
        SpawnerLogic.Batch b = SpawnerLogic.batch(fx.perSpawn(), local, localCap(), nearby, u.maxMobsNearby(), left,
                opStorage.getOPStored(), cost);
        if (b.count() <= 0) return new SpawnResult(0, b.status(), b.status() == SpawnerLogic.ST_RUNNING && left <= 0);

        boolean ignoreRules = fx.ignoreRules(); // the tier's setting, or the Light card (#313)
        int made = 0, tries = b.count() * SpawnerLogic.TRIES_PER_MOB, dark = 0;
        Entity next = probe;
        for (int i = 0; i < tries && made < b.count(); i++) {
            Entity e = next != null ? next : DEContent.MOB_SOUL.get().createEntity(sl, soul.get());
            next = null;
            if (e == null || e.getType() != type) continue;
            int why = place(sl, e, ignoreRules, fx.spawnRange());
            if (why != PLACED) {
                if (why == TOO_BRIGHT) dark++;
                continue;
            }
            if (!sl.tryAddFreshEntityWithPassengers(e)) continue;
            if (e instanceof Mob mob) {
                mob.getPersistentData().putLong(SPAWNED_AT, now);
                mob.spawnAnim();
            }
            made++;
        }
        if (made > 0) {
            budget.take(now, made, u.maxSpawnsPerTick());
            if (cost > 0) opStorage.modifyEnergyStored(-Math.min(opStorage.getOPStored(), cost * made));
            spawned.add((long) made);
            localCount.set(local + made);
            sl.levelEvent(2004, worldPosition, 0); // the vanilla spawner's puff
            setChanged();
        }
        // #227: every try failed: say why (too bright for the mob, else no free spot)
        int st = made > 0 ? SpawnerLogic.ST_RUNNING : dark > 0 ? SpawnerLogic.ST_LIGHT : SpawnerLogic.ST_NO_ROOM;
        return new SpawnResult(made, st, false);
    }

    /** {@link #place} results. */
    private static final int PLACED = 0, NO_ROOM = 1, TOO_BRIGHT = 2;

    /**
     * GameTests only (#313): a budget of this spawner's own, so a test's spawns neither use up nor wait on the dimension's
     * budget that the other tests running in the same tick share (null in play: the shared one).
     */
    SpawnerLogic.TickBudget ownBudget;

    /** The dimension's shared spawn budget ({@code maxSpawnsPerTick}); package-level for the GameTests. */
    static SpawnerLogic.TickBudget budget(ServerLevel sl) {
        return BUDGETS.computeIfAbsent(sl.dimension(), k -> new SpawnerLogic.TickBudget());
    }

    /** #313: is a living player (not a spectator) within {@code range} blocks? */
    public boolean playerNear(ServerLevel sl, int range) {
        return sl.hasNearbyAlivePlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, range);
    }

    /** Picks a spot in the spawn area ({@code r} blocks around, not the spawner's own column) and checks it: {@link #PLACED} or why not. */
    private int place(ServerLevel sl, Entity e, boolean ignoreRules, int r) {
        var rnd = sl.getRandom();
        double x, z;
        int y;
        int guard = 0;
        do {
            x = worldPosition.getX() + (rnd.nextDouble() - rnd.nextDouble()) * r + 0.5;
            z = worldPosition.getZ() + (rnd.nextDouble() - rnd.nextDouble()) * r + 0.5;
            y = worldPosition.getY() + rnd.nextInt(SpawnerLogic.SPAWN_DOWN + SpawnerLogic.SPAWN_UP + 1) - SpawnerLogic.SPAWN_DOWN;
        } while (Math.floor(x) == worldPosition.getX() && Math.floor(z) == worldPosition.getZ() && ++guard < 8);
        e.snapTo(x, y, z, rnd.nextFloat() * 360F, 0F);
        if (!(e instanceof Mob mob)) return sl.noCollision(e) ? PLACED : NO_ROOM;
        var check = new MobSpawnEvent.PositionCheck(mob, sl, EntitySpawnReason.SPAWNER, null);
        NeoForge.EVENT_BUS.post(check);
        if (check.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL) return NO_ROOM;
        if (check.getResult() == MobSpawnEvent.PositionCheck.Result.DEFAULT && !ignoreRules && !mob.checkSpawnRules(sl, EntitySpawnReason.SPAWNER))
            return mob instanceof Monster && !Monster.isDarkEnoughToSpawn(sl, mob.blockPosition(), rnd) ? TOO_BRIGHT : NO_ROOM;
        return mob.checkSpawnObstruction(sl) && sl.noCollision(mob) ? PLACED : NO_ROOM;
    }

    /** {@code obeyMobCap}: is the dimension under its natural cap for this kind of mob? Misc mobs have no cap. */
    private static boolean underCategoryCap(ServerLevel sl, MobCategory cat) {
        if (cat == MobCategory.MISC) return true;
        NaturalSpawner.SpawnState state = sl.getChunkSource().getLastSpawnState();
        if (state == null) return true;
        return SpawnerLogic.underCategoryCap(state.getMobCategoryCounts().getInt(cat), cat.getMaxInstancesPerChunk(), state.getSpawnableChunkCount());
    }

    // ------------------------------------------------------------------ interaction

    /**
     * Mob Soul: put it in (the soul inside comes back). Spawn egg: a soul of its mob, as DE. Sneak + empty hand: take
     * the soul out. Only the owner or their team may change it (#14).
     */
    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean isSoul = held.is(DEContent.MOB_SOUL.get());
        EntityType<?> egg = held.getItem() instanceof SpawnEggItem ? SpawnEggItem.getType(held) : null;
        boolean take = held.isEmpty() && player.isShiftKeyDown() && !soul.get().isEmpty();
        if (!isSoul && egg == null && !take) {
            // #227: anything else (an empty hand) opens the screen; sneaking with an item lets the item act
            if (player.isShiftKeyDown() && !held.isEmpty()) return InteractionResult.PASS;
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (player instanceof ServerPlayer) player.openMenu(this, worldPosition);
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!owner.edit(sp, this::setChanged)) return InteractionResult.FAIL; // owner.edit told the player why
        if (take) {
            player.setItemInHand(hand, setSoulEmpty());
            Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.soul_spawner.soul_out");
            return InteractionResult.SUCCESS;
        }
        ItemStack put;
        if (isSoul) {
            put = held.copyWithCount(1);
        } else {
            put = new ItemStack(DEContent.MOB_SOUL.get());
            DEContent.MOB_SOUL.get().setEntity(BuiltInRegistries.ENTITY_TYPE.getKey(egg), put);
        }
        ItemStack old = setSoul(put);
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
            if (isSoul && !old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
        }
        level.playSound(null, worldPosition, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1F, 1F);
        Identifier id = mobId();
        Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.soul_spawner.soul_in", mobName(id == null ? "?" : id.toString()));
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new SpawnerMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** May this player change settings (the redstone mode)? The owner, their team or an op; claims an unowned one. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    private ItemStack setSoulEmpty() {
        ItemStack old = soul.get().copy();
        soul.set(ItemStack.EMPTY);
        wait = -1;
        setChanged();
        return old;
    }

    // ------------------------------------------------------------------ save + item

    private HolderLookup.Provider registries() {
        if (level != null) return level.registryAccess();
        return loadLookup != null ? loadLookup : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    /**
     * #540: the registries a world loads with (the block entity has no level yet then). Without them the data-pack
     * registries (enchantments) are missing and a card with such a component would fail to load and be lost.
     */
    private HolderLookup.@Nullable Provider loadLookup;

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        loadLookup = input.lookup();
        try {
            super.loadAdditional(input);
        } finally {
            loadLookup = null;
        }
    }

    /** The settings a broken spawner keeps on its item and a kit carries up: OP, soul, redstone mode, count, the cap (#314). */
    public CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", creative ? 0 : opStorage.getOPStored()); // a Creative one's OP is free: never carried
        if (!soul.get().isEmpty()) {
            t.store("soul", ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries()), soul.get());
            Identifier id = mobId();
            if (id != null) t.putString("mob", id.toString()); // for the item tooltip
        }
        t.putInt("rs", getRSMode().index);
        t.putLong("spawned", spawned.get());
        if (capSet.get() > 0) t.putInt("cap", capSet.get()); // #314: only when set
        writeCards(t); // #313: only when any
        return t;
    }

    /** #313: the cards as a list of {slot, item}, and their kinds for the item tooltip; nothing when there are none. */
    private void writeCards(CompoundTag t) {
        ListTag list = new ListTag(), ids = new ListTag();
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
        for (int i = 0; i < upgrades.getSlots(); i++) {
            ItemStack c = upgrades.getStackInSlot(i);
            if (c.isEmpty()) continue;
            CompoundTag e = new CompoundTag();
            e.putInt("slot", i);
            e.store("item", ItemStack.CODEC, ops, c);
            list.add(e);
            SpawnerUpgrades.Kind k = SpawnerCardItem.kind(c);
            if (k != null) ids.add(StringTag.valueOf(k.id()));
        }
        if (list.isEmpty()) return;
        t.put("up", list);
        t.put("up_ids", ids);
    }

    /** #313: loads the cards ({@link #writeCards}); none saved (every spawner before #313) = no cards. */
    private void readCards(CompoundTag t) {
        var ops = RegistryOps.create(NbtOps.INSTANCE, registries());
        for (int i = 0; i < upgrades.getSlots(); i++) upgrades.setStackInSlot(i, ItemStack.EMPTY);
        List<ItemStack> spill = new ArrayList<>();
        for (Tag e : t.getList("up").orElseGet(ListTag::new)) {
            if (!(e instanceof CompoundTag c)) continue;
            ItemStack stack = c.read("item", ItemStack.CODEC, ops).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) continue;
            int slot = c.getIntOr("slot", -1);
            if (slot >= 0 && slot < upgrades.getSlots() && upgrades.getStackInSlot(slot).isEmpty()) upgrades.setStackInSlot(slot, stack);
            else spill.add(stack);
        }
        for (ItemStack stack : spill) { // a slot clash (a hand-edited item): the next free slot, never lost
            for (int i = 0; i < upgrades.getSlots() && !stack.isEmpty(); i++) {
                if (upgrades.getStackInSlot(i).isEmpty()) {
                    upgrades.setStackInSlot(i, stack);
                    stack = ItemStack.EMPTY;
                }
            }
            if (!stack.isEmpty() && level != null && !level.isClientSide())
                net.minecraft.world.level.block.Block.popResource(level, worldPosition, stack);
        }
    }

    /** #313: "Speed, Count": the cards' short names, in card order (the item tooltip, Jade, the screen). */
    public static MutableComponent cardList(java.util.Collection<SpawnerUpgrades.Kind> kinds) {
        MutableComponent out = Component.empty();
        boolean first = true;
        for (SpawnerUpgrades.Kind k : SpawnerUpgrades.Kind.values()) {
            if (!kinds.contains(k)) continue;
            if (!first) out.append(", ");
            out.append(SpawnerCardItem.shortName(k));
            first = false;
        }
        return out;
    }

    /** #313: the card kinds a spawner item holds, for its tooltip (from {@link #settings()}). */
    public static List<SpawnerUpgrades.Kind> cardsOnItem(CompoundTag t) {
        List<SpawnerUpgrades.Kind> out = new ArrayList<>();
        for (Tag e : t.getList("up_ids").orElseGet(ListTag::new))
            e.asString().map(SpawnerUpgrades.Kind::of).ifPresent(out::add);
        return out;
    }

    public void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        soul.set(t.read("soul", ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries())).orElse(ItemStack.EMPTY));
        if (t.contains("rs")) setRedstone(t.getIntOr("rs", 0)); // #227: three modes; a saved Always off loads as Always on
        spawned.set(Math.max(0, t.getLongOr("spawned", 0L)));
        capSet.set(Math.max(0, t.getIntOr("cap", 0))); // #314: none = the config's cap; a higher tier's kit keeps it (capFor clamps)
        readCards(t); // #313
        wait = -1;
    }

    private boolean isDefault() {
        return (creative || opStorage.getOPStored() <= 0) && soul.get().isEmpty() && redstoneCode() == 0 && spawned.get() == 0 && capSet.get() == 0
                && allCards().isEmpty();
    }

    /** #313: every card in the slots, working or not. */
    private List<ItemStack> allCards() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < upgrades.getSlots(); i++) if (!upgrades.getStackInSlot(i).isEmpty()) l.add(upgrades.getStackInSlot(i));
        return l;
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(SoulSpawners.SPAWNER_DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(SoulSpawners.SPAWNER_DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putInt("wait", wait);
        owner.save(t);
        writeCards(t); // #313
        tag.put("ss", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("ss").ifPresent(t -> {
            long e = Math.max(0, t.getLongOr("e", 0L));
            opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
            opStorage.modifyEnergyStored(e - opStorage.getOPStored());
            wait = t.getIntOr("wait", -1);
            owner.load(t);
            readCards(t); // #313: none in a save from before = no cards
        });
    }

    /** Copies the owner from another spawner (the kit's swap in place keeps it). */
    void copyOwner(MachineOwner from) {
        CompoundTag t = new CompoundTag();
        from.save(t);
        owner.load(t);
    }
}
