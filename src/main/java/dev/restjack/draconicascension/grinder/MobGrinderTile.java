package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ui.RedstoneControl;
import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.entityfilter.EntityFilter;
import com.brandon3055.brandonscore.lib.entityfilter.FilterType;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Wyvern / Draconic / Chaotic Mob Grinder. Works like Draconic Evolution's Grinder (same zone shape, filter, weapon
 * slot, item push and XP store) with tier numbers from {@link GrinderConfig}: a bigger zone, a strike every few ticks
 * that hits several mobs, a Looting floor, and a much larger XP tank that pumps can drain as liquid XP.
 * <p>
 * Kills are made by a fake player holding a copy of the weapon (or a stick when the slot is empty) with Looting raised
 * to the tier's level; the real weapon then loses one point of durability per hit (never breaking, as DE's).
 */
public class MobGrinderTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned {
    public static final int CHARGE_SLOT = 0, WEAPON_SLOT = 1;
    /**
     * Packet ids: 0 = entity filter (both ways), 1 = XP take / store (to server) and the sword throw (to clients),
     * 2 = a setting (to server; audit L4, checked against the owner like the other two).
     */
    public static final int PKT_FILTER = 0, PKT_XP = 1, PKT_SETTING = 2;
    /** Setting packet ops: zone size (+ a byte), and three toggles. */
    public static final int SET_SIZE = 0, SET_SHOW_AREA = 1, SET_ITEMS = 2, SET_XP = 3;
    /** XP packet ops. */
    public static final int XP_TAKE = 0, XP_STORE = 1;
    /** Status codes for the screen and Jade. */
    public static final int ST_IDLE = 0, ST_RUNNING = 1, ST_NO_POWER = 2, ST_OFF = 3, ST_DISABLED = 4;

    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("3f1c6a52-8f0e-4c55-9a7e-d4a5e0c3b912"), "Draconic Ascension Grinder");

    private final int tier;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 2);
    public final OPStorage opStorage;
    public final ResourceHandler<ItemResource> automation;
    public final EntityFilter entityFilter;
    private CompoundTag pendingFilter;

    public final ManagedBool active = register(new ManagedBool("active", false, DataFlags.SAVE_NBT_SYNC_TILE));
    // audit L4: no CLIENT_CONTROL; the screen asks with PKT_SETTING and the server checks the owner
    public final ManagedByte size = register(new ManagedByte("size", 1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool showArea = register(new ManagedBool("show_area", false, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool collectItems = register(new ManagedBool("collect_items", true, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    public final ManagedBool collectXp = register(new ManagedBool("collect_xp", true, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** Audit L4: who may change the settings, filter and XP (saved with the block, not on the item). */
    public final dev.restjack.draconicascension.MachineOwner owner = new dev.restjack.draconicascension.MachineOwner();
    /** XP in the tank for the screen (the tank itself is {@link #xp}, saved in writeExtraNBT). */
    public final ManagedInt xpShown = register(new ManagedInt("xp_shown", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedLong kills = register(new ManagedLong("kills", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    public final ManagedByte status = register(new ManagedByte("status", ST_IDLE, DataFlags.SYNC_CONTAINER));

    private int xp;
    private final XpTank tank = new XpTank();
    private int coolDown;
    private int lastComparator = -1;

    /** Client: two swords flying at targets. */
    public Entity targetA, targetB;
    public float animA = 1F, animB = 1F, areaShown;
    private boolean flip;

    public MobGrinderTile(BlockPos pos, BlockState state) {
        super(MobGrinders.TILE.get(), pos, state);
        tier = state.getBlock() instanceof MobGrinderBlock b ? b.tier : GrinderLogic.WYVERN;
        enablePlayerAccessTracking(true);
        GrinderLogic.Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], u.input()[tier], 0);
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        setupPowerSlot(items, CHARGE_SLOT, opStorage, false);
        automation = items.view((slot, stack) -> slot == CHARGE_SLOT && EnergyUtils.canExtractEnergy(stack),
                (slot, stack) -> slot == CHARGE_SLOT && EnergyUtils.isEmptyOrInvalid(stack));
        installIOTracker(opStorage);

        size.set(u.maxSize()[tier]);
        size.setValidator(v -> (byte) GrinderLogic.clamp(v, 1, maxSize()));

        entityFilter = new EntityFilter(true, FilterType.HOSTILE, FilterType.TAMED, FilterType.ADULTS, FilterType.ENTITY_TYPE, FilterType.FILTER_GROUP, FilterType.PLAYER);
        entityFilter.setDirtyHandler(this::setChanged);
        entityFilter.setTypePredicate(e -> e != FilterType.PLAYER || DEConfig.allowGrindingPlayers);
        entityFilter.setupServerPacketHandling(() -> createClientBoundPacket(PKT_FILTER), packet -> sendPacketToClients(getAccessingPlayers(), packet));
        entityFilter.setupClientPacketHandling(() -> createServerBoundPacket(PKT_FILTER));
        setClientSidePacketHandler(PKT_FILTER, entityFilter::receivePacketFromServer);
        setServerSidePacketHandler(PKT_FILTER, (input, player) -> {
            if (owner.edit(player, this::setChanged)) entityFilter.receivePacketFromClient(input);
            else entityFilter.syncClient(player); // undo the change the screen already made
        });
        setClientSidePacketHandler(PKT_XP, this::receiveThrow);
        setServerSidePacketHandler(PKT_XP, this::receiveXpRequest);
        setServerSidePacketHandler(PKT_SETTING, this::receiveSetting);
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    // issue #14: the shared owner model (settings: owner.edit, which also claims an unowned machine)
    @Override public java.util.UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    /** May this player change settings (the menu's redstone switch too)? Claims an unowned grinder. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /** Client: ask the server to change a setting. */
    public void requestSetting(int op, int value) {
        sendPacketToServer(out -> out.writeByte(op).writeByte(value), PKT_SETTING);
    }

    private void receiveSetting(MCDataInput data, ServerPlayer player) {
        int op = data.readByte(), value = data.readByte();
        if (!mayEdit(player)) return;
        switch (op) {
            case SET_SIZE -> size.set((byte) GrinderLogic.clamp(value, 1, maxSize()));
            case SET_SHOW_AREA -> showArea.invert();
            case SET_ITEMS -> collectItems.invert();
            case SET_XP -> collectXp.invert();
            default -> {
                return;
            }
        }
        setChanged();
    }

    public int tier() {
        return tier;
    }

    public GrinderLogic.Tuning tuning() {
        return GrinderConfig.tuning();
    }

    public int maxSize() {
        return Math.max(1, tuning().maxSize()[tier]);
    }

    public int looting() {
        return tuning().looting()[tier];
    }

    public int opPerHealth() {
        return tuning().opPerHealth()[tier];
    }

    public int tankSize() {
        return Math.max(0, tuning().xpTank()[tier]);
    }

    public int xp() {
        return level != null && level.isClientSide() ? xpShown.get() : xp;
    }

    public double killsPerSecond() {
        return GrinderLogic.killsPerSecond(tuning().interval()[tier], tuning().perStrike()[tier]);
    }

    public float animSpeed() {
        return 0.425F / Math.max(1, tuning().interval()[tier]);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        items.loadPending();
        attachFilter();
    }

    private void attachFilter() {
        if (pendingFilter != null && level != null) {
            entityFilter.deserializeNBT(level.registryAccess(), pendingFilter);
            pendingFilter = null;
        }
    }

    private boolean canHold(int slot, ItemStack stack) {
        if (slot == CHARGE_SLOT) return EnergyUtils.canExtractEnergy(stack);
        return true;
    }

    @Override
    public void onPlayerOpenContainer(Player player) {
        super.onPlayerOpenContainer(player);
        if (player instanceof ServerPlayer sp) entityFilter.syncClient(sp);
    }

    // ------------------------------------------------------------------ zone

    /** The kill zone in world space. */
    public AABB zone() {
        BlockState s = getBlockState();
        Direction facing = s.hasProperty(MobGrinderBlock.FACING) ? s.getValue(MobGrinderBlock.FACING) : Direction.NORTH;
        int[] z = GrinderLogic.zone(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), facing.getStepX(), facing.getStepZ(),
                GrinderLogic.clamp(size.get(), 1, maxSize()));
        return new AABB(z[0], z[1], z[2], z[3] + 1, z[4] + 1, z[5] + 1);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        items.loadPending();
        super.tick();
        attachFilter();
        if (!(level instanceof ServerLevel sl)) {
            clientTick();
            return;
        }
        GrinderLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != u.input()[tier]) opStorage.setMaxReceive(u.input()[tier]);
        if (size.get() > maxSize()) size.set(maxSize());
        xpShown.set(xp);

        int st;
        if (!GrinderConfig.enabled()) st = ST_DISABLED;
        else if (!isTileEnabled()) st = ST_OFF;
        else if (opStorage.getOPStored() < GrinderLogic.runReserve(opPerHealth())) st = ST_NO_POWER;
        else st = status.get() == ST_RUNNING ? ST_RUNNING : ST_IDLE;
        boolean run = st == ST_RUNNING || st == ST_IDLE;
        setActive(run);

        if (onInterval(20)) collectLoot(sl);
        if (onInterval(10)) {
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
        if (!run) {
            status.set(st);
            return;
        }
        if (coolDown > 0) {
            coolDown--;
            return;
        }
        status.set(strike(sl, u));
    }

    private void clientTick() {
        if (animA < 1) animA = Math.min(1, animA + animSpeed());
        else targetA = null;
        if (animB < 1) animB = Math.min(1, animB + animSpeed());
        else targetB = null;
        float want = showArea.get() ? size.get() : 0.5F;
        areaShown += (want - areaShown) * 0.15F;
    }

    /** One strike: hit up to perStrike mobs in the zone. Returns the status. */
    private int strike(ServerLevel sl, GrinderLogic.Tuning u) {
        List<LivingEntity> found = sl.getEntitiesOfClass(LivingEntity.class, zone(), e -> entityFilter.test(e) && valid(e));
        if (found.isEmpty()) {
            coolDown = GrinderLogic.IDLE_WAIT;
            return ST_IDLE;
        }
        Collections.shuffle(found, new java.util.Random(sl.getRandom().nextLong()));
        int oph = u.opPerHealth()[tier], want = Math.max(1, u.perStrike()[tier]);
        ItemStack weapon = items.getStackInSlot(WEAPON_SLOT);
        FakePlayer fp = FakePlayerFactory.get(sl, PROFILE);
        fp.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        fp.setItemInHand(InteractionHand.MAIN_HAND, lootingWeapon(sl, weapon, u.looting()[tier]));
        List<Integer> hit = new ArrayList<>();
        boolean starved = false;
        try {
            for (LivingEntity e : found) {
                if (hit.size() >= want) break;
                if (e.isInvulnerable() || !e.isAlive()) continue;
                long[] s = GrinderLogic.strike(e.getHealth(), oph, opStorage.getOPStored());
                if (s[0] <= 0 && oph > 0) {
                    starved = true;
                    break;
                }
                float damage = s[1] == 1 ? Float.MAX_VALUE / 100F : GrinderLogic.partialDamage(s[0], oph);
                if (e.hurtServer(sl, sl.damageSources().playerAttack(fp), damage)) {
                    opStorage.modifyEnergyStored(-s[0]);
                    hit.add(e.getId());
                    if (!e.isAlive()) kills.add(1L);
                    wearWeapon(sl, fp);
                }
                if (s[1] == 0) {
                    starved = true;
                    break;
                }
            }
        } finally {
            fp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        if (hit.isEmpty()) {
            coolDown = 5;
            return starved ? ST_NO_POWER : ST_IDLE;
        }
        coolDown = Math.max(0, u.interval()[tier] - 1);
        int a = hit.get(0), b = hit.size() > 1 ? hit.get(1) : -1;
        sendPacketToChunk(out -> out.writeInt(a).writeInt(b), PKT_XP);
        sl.playSound(null, worldPosition, SoundEvents.TRIDENT_THROW.value(), SoundSource.BLOCKS, 1F, 0.55F + sl.getRandom().nextFloat() * 0.1F);
        return ST_RUNNING;
    }

    private boolean valid(LivingEntity e) {
        if (!e.isAlive()) return false;
        if (e instanceof Player && (!DEConfig.allowGrindingPlayers || e instanceof FakePlayer)) return false;
        if (DEConfig.grinderBlackList == null || DEConfig.grinderBlackList.isEmpty()) return true;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id == null || !DEConfig.grinderBlackList.contains(id.toString());
    }

    /** A copy of the weapon (a stick when empty) with Looting raised to the tier's level; the weapon's own higher level stays. */
    static ItemStack lootingWeapon(ServerLevel sl, ItemStack weapon, int looting) {
        ItemStack held = weapon.isEmpty() ? new ItemStack(Items.STICK) : weapon.copy();
        if (looting <= 0) return held;
        sl.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.LOOTING)
                .ifPresent(h -> EnchantmentHelper.updateEnchantments(held, m -> m.upgrade(h, looting)));
        return held;
    }

    /** The weapon's own Looting level (0 when empty or none). */
    public int weaponLooting() {
        ItemStack w = items.getStackInSlot(WEAPON_SLOT);
        if (w.isEmpty() || level == null) return 0;
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.LOOTING)
                .map(h -> EnchantmentHelper.getItemEnchantmentLevel(h, w)).orElse(0);
    }

    /** One point of wear on the real weapon; it stops at 1 durability left instead of breaking (as DE's grinder). */
    private void wearWeapon(ServerLevel sl, FakePlayer fp) {
        ItemStack weapon = items.getStackInSlot(WEAPON_SLOT);
        if (weapon.isEmpty() || !weapon.isDamageableItem()) return;
        ItemStack justInCase = weapon.copy();
        justInCase.setDamageValue(justInCase.getMaxDamage() - 1);
        weapon.hurtAndBreak(1, sl, fp, item -> items.setStackInSlot(WEAPON_SLOT, justInCase));
        setChanged();
    }

    private void setActive(boolean on) {
        if (active.get() == on) return;
        active.set(on);
        BlockState s = getBlockState();
        if (s.hasProperty(MobGrinderBlock.ACTIVE)) level.setBlockAndUpdate(worldPosition, s.setValue(MobGrinderBlock.ACTIVE, on));
    }

    public int comparator() {
        return GrinderLogic.comparator(xp(), tankSize());
    }

    // ------------------------------------------------------------------ loot

    /** Drops into touching inventories, XP orbs into the tank (zone + 4 blocks for orbs, + 1 for items, as DE). */
    private void collectLoot(ServerLevel sl) {
        AABB zone = zone();
        if (collectXp.get()) {
            int tankMax = tankSize();
            for (ExperienceOrb orb : sl.getEntitiesOfClass(ExperienceOrb.class, zone.inflate(4), ExperienceOrb::isAlive)) {
                int fits = GrinderLogic.orbFits((long) orb.getValue() * orbCount(orb), xp, tankMax);
                if (fits <= 0) continue;
                xp += fits;
                orb.discard();
                setChanged();
            }
        }
        if (!collectItems.get()) return;
        List<ItemEntity> drops = sl.getEntitiesOfClass(ItemEntity.class, zone.inflate(1), ItemEntity::isAlive);
        if (drops.isEmpty()) return;
        for (Direction dir : Direction.values()) {
            var target = sl.getCapability(Capabilities.Item.BLOCK, worldPosition.relative(dir), dir.getOpposite());
            if (target == null) continue;
            Iterator<ItemEntity> it = drops.iterator();
            while (it.hasNext()) {
                ItemEntity entity = it.next();
                if (!entity.isAlive()) {
                    it.remove();
                    continue;
                }
                ItemStack stack = entity.getItem();
                int moved;
                try (Transaction tx = Transaction.openRoot()) {
                    moved = target.insert(ItemResource.of(stack), stack.getCount(), tx);
                    if (moved <= 0) continue;
                    tx.commit();
                }
                if (moved >= stack.getCount()) {
                    entity.discard();
                    it.remove();
                } else entity.setItem(stack.copyWithCount(stack.getCount() - moved));
            }
            if (drops.isEmpty()) return;
        }
    }

    private static Field orbCountField;

    /** A merged orb counts several times (the field is private). Falls back to 1. */
    private static int orbCount(ExperienceOrb orb) {
        try {
            if (orbCountField == null) {
                orbCountField = ExperienceOrb.class.getDeclaredField("count");
                orbCountField.setAccessible(true);
            }
            return Math.max(1, orbCountField.getInt(orb));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 1;
        }
    }

    // ------------------------------------------------------------------ liquid XP

    private static Fluid xpFluid;
    private static boolean xpFluidLooked;

    /** The first fluid in c:experience, or null when no mod adds one. */
    static Fluid xpFluid() {
        if (!xpFluidLooked) {
            xpFluidLooked = true;
            for (var h : BuiltInRegistries.FLUID.getTagOrEmpty(Tags.Fluids.EXPERIENCE)) {
                if (h.value().isSource(h.value().defaultFluidState())) {
                    xpFluid = h.value();
                    break;
                }
            }
        }
        return xpFluid;
    }

    /** Drain-only liquid XP tank for pumps and pipes (any c:experience fluid may be asked for). */
    public @Nullable ResourceHandler<FluidResource> fluid() {
        return xpFluid() == null ? null : tank;
    }

    private final class XpTank extends SnapshotJournal<Integer> implements ResourceHandler<FluidResource> {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int i) { return xp > 0 && xpFluid() != null ? FluidResource.of(xpFluid()) : FluidResource.EMPTY; }
        @Override public long getAmountAsLong(int i) { return GrinderLogic.mb(xp); }
        @Override public long getCapacityAsLong(int i, FluidResource r) { return GrinderLogic.mb(tankSize()); }
        @Override public boolean isValid(int i, FluidResource r) { return false; }
        @Override public int insert(int i, FluidResource r, int amount, TransactionContext tx) { return 0; }

        @Override
        public int extract(int i, FluidResource r, int amount, TransactionContext tx) {
            if (i != 0 || r.isEmpty() || !r.getFluid().builtInRegistryHolder().is(Tags.Fluids.EXPERIENCE) || amount < GrinderLogic.MB_PER_XP) return 0;
            int points = Math.min(xp, amount / GrinderLogic.MB_PER_XP);
            if (points <= 0) return 0;
            updateSnapshots(tx);
            xp -= points;
            return points * GrinderLogic.MB_PER_XP;
        }

        @Override protected Integer createSnapshot() { return xp; }
        @Override protected void revertToSnapshot(Integer snapshot) { xp = snapshot; }
        @Override protected void onRootCommit(Integer original) { setChanged(); }
    }

    // ------------------------------------------------------------------ packets

    /** Client: a strike's targets (second id -1 when only one), for the sword animation. */
    private void receiveThrow(MCDataInput data) {
        int a = data.readInt(), b = data.readInt();
        throwAt(level.getEntity(a));
        if (b >= 0) throwAt(level.getEntity(b));
    }

    private void throwAt(@Nullable Entity target) {
        if (target == null) return;
        if (flip) {
            targetA = target;
            animA = 0;
        } else {
            targetB = target;
            animB = 0;
        }
        flip = !flip;
    }

    /** Server: op (take / store) and levels (n &lt;= 0 = all). */
    private void receiveXpRequest(MCDataInput data, ServerPlayer player) {
        int op = data.readByte(), levels = GrinderLogic.clampLevels(data.readInt()); // H2: the client picks the number
        if (!mayEdit(player)) return; // L4: neighbours may not drain or fill the tank
        if (op == XP_TAKE) {
            int give = (int) GrinderLogic.takeLevels(player.experienceLevel, player.experienceProgress, levels, xp);
            if (give <= 0) return;
            xp -= give;
            player.giveExperiencePoints(give);
        } else if (op == XP_STORE) {
            long move = GrinderLogic.storeLevels(player.experienceLevel, player.experienceProgress, levels, (long) tankSize() - xp);
            if (move <= 0) return;
            long have = GrinderLogic.totalXp(player.experienceLevel) + Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
            double left = GrinderLogic.levelOf(have - move);
            xp += (int) move;
            player.experienceProgress = (float) (left - (int) left);
            player.totalExperience = (int) Math.max(0, player.totalExperience - move);
            player.setExperienceLevels((int) left); // also re-syncs the XP bar
        }
        xpShown.set(xp);
        setChanged();
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer) {
            player.openMenu(this, worldPosition);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new GrinderMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Broken: the weapon and the charge item drop (settings, filter, energy and XP stay on the item). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ save + item

    private HolderLookup.Provider registries() {
        return level != null ? level.registryAccess() : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private CompoundTag filterTag() {
        return pendingFilter != null ? pendingFilter.copy() : entityFilter.serializeNBT(registries());
    }

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putInt("xp", xp);
        t.putByte("size", (byte) size.get());
        t.putBoolean("show", showArea.get());
        t.putBoolean("items", collectItems.get());
        t.putBoolean("xpon", collectXp.get());
        t.putInt("rs", getRSMode().index);
        t.putLong("kills", kills.get());
        t.put("filter", filterTag());
        return t;
    }

    private void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        xp = Math.max(0, t.getIntOr("xp", 0));
        size.set(GrinderLogic.clamp(t.getByteOr("size", (byte) maxSize()), 1, 127));
        showArea.set(t.getBooleanOr("show", false));
        collectItems.set(t.getBooleanOr("items", true));
        collectXp.set(t.getBooleanOr("xpon", true));
        kills.set(Math.max(0, t.getLongOr("kills", 0L)));
        // Brandon's Core's RSMode index is the shared redstone code (#98): 0 always on, 1 with, 2 without, 3 always off
        if (t.contains("rs")) setRSMode(RSMode.values()[RedstoneControl.STANDARD.load(t.getIntOr("rs", 0))]);
        t.getCompound("filter").ifPresent(f -> {
            pendingFilter = f.isEmpty() ? null : f.copy();
            attachFilter();
        });
        // Only from Draconic Evolution's Grinder by fusion (its weapon and power item stay on its item); our own
        // settings never carry items, they drop when the block is broken.
        t.getCompound("inv").ifPresent(inv -> {
            items.deserializeNBT(inv);
            items.loadPending();
        });
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && xp <= 0 && entityFilter.nodeMap.isEmpty() && getRSMode() == RSMode.ALWAYS_ACTIVE
                && collectItems.get() && collectXp.get() && size.get() == maxSize() && kills.get() == 0;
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
        if (!isDefault()) components.set(MobGrinders.GRINDER_DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(MobGrinders.GRINDER_DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putInt("xp", xp);
        t.put("filter", filterTag());
        owner.save(t);
        tag.put("mg", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("mg").ifPresent(t -> {
            long e = Math.max(0, t.getLongOr("e", 0L)); // saved since 1.9.0; older saves had none (the OP was lost)
            opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
            opStorage.modifyEnergyStored(e - opStorage.getOPStored());
            xp = Math.max(0, t.getIntOr("xp", 0));
            owner.load(t);
            if (level != null && level.isClientSide()) return; // the screen gets the filter through its own packets
            t.getCompound("filter").ifPresent(f -> {
                pendingFilter = f.isEmpty() ? null : f.copy();
                attachFilter();
            });
        });
    }
}
