package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.gadget.CrystalPort;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.ui.BoxPicker;
import dev.restjack.draconicascension.ui.ChannelRows;
import dev.restjack.draconicascension.ui.XpMath;
import dev.restjack.draconicascension.ui.XpTanks;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.UiSounds;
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
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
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
 * <p>
 * #126: power from cables, the Battery slot (a capacitor drained into the grinder), Crystal Binder links
 * ({@link CrystalPort}, as the Rift Magnet and Portal Pedestal) and a Rift channel. The zone is the shared box
 * ({@link BoxPicker}, front-of-face anchor); drops go into touching inventories on the sides switched on (all by
 * default).
 */
public class MobGrinderTile extends TileBCore implements IRSSwitchable, MenuProvider, IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned,
        com.brandon3055.draconicevolution.api.energy.ICrystalLink {
    /** Slot 0 is the Battery slot (#126: a capacitor here is drained to power the grinder; the id name stays). */
    public static final int CHARGE_SLOT = 0, BATTERY_SLOT = CHARGE_SLOT, WEAPON_SLOT = 1;
    /**
     * Packet ids: 0 = entity filter (both ways), 1 = XP take / store (to server) and the sword throw (to clients),
     * 2 = a setting (to server; audit L4, checked against the owner like the other two), 3 = a zone change (to server:
     * op, axis, delta), 4 = the Rift channel (to server: the channel id, "" for none; to the screen: the channel rows).
     */
    public static final int PKT_FILTER = 0, PKT_XP = 1, PKT_SETTING = 2, PKT_BOX = 3, PKT_CHANNEL = 4;
    /** Setting packet ops: zone size (+ a byte, the old cube; kept for old clients), three toggles, a drop side, zone reset. */
    public static final int SET_SIZE = 0, SET_SHOW_AREA = 1, SET_ITEMS = 2, SET_XP = 3, SET_SIDE = 4, SET_BOX_RESET = 5;
    /** Zone packet ops (#109's "rad" / "off"). */
    public static final int BOX_RAD = 0, BOX_OFF = 1;
    /** XP packet ops: the shared ones (#125). */
    public static final int XP_TAKE = XpMath.TAKE, XP_STORE = XpMath.STORE;

    private static final GameProfile PROFILE = new GameProfile(UUID.fromString("3f1c6a52-8f0e-4c55-9a7e-d4a5e0c3b912"), "Draconic Ascension Grinder");

    private final int tier;
    /** #488: read the redstone signal once since loading ({@link dev.restjack.draconicascension.ui.SignalRecheck}). */
    private boolean signalRead;
    /** Creative Mob Grinder (#181): the buffer stays full, so it never stops for power. */
    private final boolean creative;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 2);
    public final OPStorage opStorage;
    public final ResourceHandler<ItemResource> automation;
    public final EntityFilter entityFilter;
    private CompoundTag pendingFilter;

    public final ManagedBool active = register(new ManagedBool("active", false, DataFlags.SAVE_NBT_SYNC_TILE));
    // audit L4: no CLIENT_CONTROL; the screen asks with PKT_SETTING and the server checks the owner
    /** The zone size before #126 (a cube); only read once to make the box of an old grinder ({@link #boxSet}). */
    public final ManagedByte size = register(new ManagedByte("size", 1, DataFlags.SAVE_NBT_SYNC_TILE));
    /** The zone (#126): radius and offset per axis (X, Y, Z), in front of the face. */
    private final ManagedInt[] boxRad = {
            register(new ManagedInt("box_rx", 0, DataFlags.SAVE_NBT_SYNC_TILE)),
            register(new ManagedInt("box_ry", 0, DataFlags.SAVE_NBT_SYNC_TILE)),
            register(new ManagedInt("box_rz", 0, DataFlags.SAVE_NBT_SYNC_TILE))};
    private final ManagedInt[] boxOff = {
            register(new ManagedInt("box_ox", 0, DataFlags.SAVE_NBT_SYNC_TILE)),
            register(new ManagedInt("box_oy", 0, DataFlags.SAVE_NBT_SYNC_TILE)),
            register(new ManagedInt("box_oz", 0, DataFlags.SAVE_NBT_SYNC_TILE))};
    /** False until the box is set: an old grinder (or one fresh from DE's) then gets its box from {@link #size}. */
    public final ManagedBool boxSet = register(new ManagedBool("box_set", false, DataFlags.SAVE_NBT));
    /** Drop sides (#126): bit per world side (0 down .. 5 east); a missing key (old saves) loads as all on. */
    public final ManagedByte dropSides = register(new ManagedByte("drop_sides", (byte) GrinderLogic.ALL_SIDES, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** The Rift channel's id and name, and the Crystal Binder link count, for the screen (server copies them each tick). */
    public final ManagedString channelShown = register(new ManagedString("chan_shown", "", DataFlags.SYNC_CONTAINER));
    public final ManagedString channelName = register(new ManagedString("chan_name", "", DataFlags.SYNC_CONTAINER));
    public final ManagedInt linksShown = register(new ManagedInt("links_shown", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedBool showArea = register(new ManagedBool("show_area", false, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool collectItems = register(new ManagedBool("collect_items", true, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    public final ManagedBool collectXp = register(new ManagedBool("collect_xp", true, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    /** Audit L4: who may change the settings, filter and XP (saved with the block, not on the item). */
    public final dev.restjack.draconicascension.MachineOwner owner = new dev.restjack.draconicascension.MachineOwner();
    /** XP in the tank for the screen (the tank itself is {@link #xp}, saved in writeExtraNBT). */
    public final ManagedInt xpShown = register(new ManagedInt("xp_shown", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedLong kills = register(new ManagedLong("kills", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));
    public final ManagedByte status = register(new ManagedByte("status", GrinderLogic.ST_IDLE, DataFlags.SYNC_CONTAINER));

    private int xp;
    private final XpTank tank = new XpTank();
    /** Crystal Binder links (#126): linked Draconic crystals fill the buffer. */
    private final CrystalPort port;
    /** The Rift channel that tops the buffer up (#126), or null. */
    private @Nullable UUID channel;
    /** Game time of the next channel draw: an empty draw waits 20 ticks (as the Rift Magnet, audit L10). */
    private long nextDraw;
    /** Client: the channel rows the server last sent (for the shared channel picker). */
    public com.google.gson.JsonArray channelRows = new com.google.gson.JsonArray();
    private int coolDown;
    /** Game time of the last strike sound (#140: at most one per {@link UiSounds#MACHINE_GAP_TICKS}); not saved. */
    private long lastStrikeSound = -1;
    private int lastComparator = -1;

    /** Client: two swords flying at targets. */
    public Entity targetA, targetB;
    public float animA = 1F, animB = 1F;
    private boolean flip;

    public MobGrinderTile(BlockPos pos, BlockState state) {
        super(MobGrinders.TILE.get(), pos, state);
        tier = state.getBlock() instanceof MobGrinderBlock b ? b.tier : GrinderLogic.WYVERN;
        creative = state.getBlock() instanceof MobGrinderBlock b && b.creative;
        enablePlayerAccessTracking(true);
        GrinderLogic.Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], u.input()[tier], 0);
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        setupPowerSlot(items, CHARGE_SLOT, opStorage, false);
        automation = items.view((slot, stack) -> slot == CHARGE_SLOT && EnergyUtils.canExtractEnergy(stack),
                (slot, stack) -> slot == CHARGE_SLOT && EnergyUtils.isEmptyOrInvalid(stack));
        dev.restjack.draconicascension.GameTickIO.install(opStorage); // #587: measured by game tick, so a Chrono speed-up shows
        port = new CrystalPort(this, opStorage, 0.5);

        size.set(u.maxSize()[tier]);
        size.setValidator(v -> (byte) GrinderLogic.clamp(v, 1, maxSize()));
        int[] r = GrinderLogic.radiusFromSize(u.maxSize()[tier]);
        for (int a = 0; a < 3; a++) boxRad[a].set(r[a]);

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
        setServerSidePacketHandler(PKT_BOX, this::receiveBox);
        setServerSidePacketHandler(PKT_CHANNEL, this::receiveChannel);
        setClientSidePacketHandler(PKT_CHANNEL, data -> {
            try {
                channelRows = com.google.gson.JsonParser.parseString(data.readString()).getAsJsonArray();
            } catch (RuntimeException e) {
                channelRows = new com.google.gson.JsonArray();
            }
        });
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

    /** #460: a computer sets the redstone control ({@link dev.restjack.draconicascension.compat.ComputerAccess}): null when set, else why not. */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner.get(), mode, c -> {
            setRSMode(com.brandon3055.brandonscore.lib.IRSSwitchable.RSMode.values()[c]);
            setChanged();
        });
    }

    /** Client: ask the server to change a setting. */
    public void requestSetting(int op, int value) {
        sendPacketToServer(out -> out.writeByte(op).writeByte(value), PKT_SETTING);
    }

    private void receiveSetting(MCDataInput data, ServerPlayer player) {
        int op = data.readByte(), value = data.readByte();
        if (!mayEdit(player)) return;
        switch (op) {
            case SET_SIZE -> setBox(GrinderLogic.radiusFromSize(GrinderLogic.clamp(value, 1, maxSize())), new int[3]);
            case SET_SHOW_AREA -> showArea.invert();
            case SET_ITEMS -> collectItems.invert();
            case SET_XP -> collectXp.invert();
            case SET_SIDE -> dropSides.set((byte) GrinderLogic.toggleSide(dropSides.get(), value));
            case SET_BOX_RESET -> setBox(GrinderLogic.radiusFromSize(maxSize()), new int[3]);
            default -> {
                return;
            }
        }
        setChanged();
    }

    public int tier() {
        return tier;
    }

    /** Creative Mob Grinder (#181). */
    public boolean creative() {
        return creative;
    }

    // ------------------------------------------------------------------ zone box (#126)

    /** Client: ask for one axis of the zone to change by {@code delta} ({@link #BOX_RAD} or {@link #BOX_OFF}). */
    public void requestBox(int op, int axis, int delta) {
        sendPacketToServer(out -> out.writeByte(op).writeByte(axis).writeInt(delta), PKT_BOX);
    }

    private void receiveBox(MCDataInput data, ServerPlayer player) {
        int op = data.readByte(), axis = data.readByte(), delta = data.readInt();
        if (!mayEdit(player) || axis < 0 || axis > 2) return;
        boxAxis(op == BOX_RAD, axis, delta);
    }

    /** Moves one axis by {@code delta} and keeps the box in the tier's limits (the screen's rule, BoxPicker.set). */
    public void boxAxis(boolean isRadius, int axis, int delta) {
        legacyBox();
        int[] r = radius(), o = offset();
        int now = (isRadius ? r : o)[axis];
        BoxPicker.set(r, o, limits(), BoxPicker.Anchor.FRONT, face(), isRadius, axis, (int) Math.max(-1000, Math.min(1000, (long) now + delta)));
        setBox(r, o);
    }

    /** Sets the whole box, clamped to the tier's limits. */
    public void setBox(int[] radius, int[] offset) {
        int[] r = radius.clone(), o = offset.clone();
        BoxPicker.clamp(r, o, limits(), BoxPicker.Anchor.FRONT, face());
        for (int a = 0; a < 3; a++) {
            boxRad[a].set(r[a]);
            boxOff[a].set(o[a]);
        }
        boxSet.set(true);
        setChanged();
    }

    /** An old grinder (saved before #126) has only a size: its box is that cube, the same zone as before. */
    private void legacyBox() {
        if (boxSet.get() || level == null || level.isClientSide()) return;
        int[] r = GrinderLogic.radiusFromSize(GrinderLogic.clamp(size.get(), 1, maxSize()));
        for (int a = 0; a < 3; a++) {
            boxRad[a].set(r[a]);
            boxOff[a].set(0);
        }
        boxSet.set(true);
    }

    public int[] radius() {
        return new int[]{boxRad[0].get(), boxRad[1].get(), boxRad[2].get()};
    }

    public int[] offset() {
        return new int[]{boxOff[0].get(), boxOff[1].get(), boxOff[2].get()};
    }

    public BoxPicker.Limits limits() {
        return GrinderLogic.limits(maxSize());
    }

    /** The face the zone sits in front of. */
    public BoxPicker.Face face() {
        Direction f = facing();
        return BoxPicker.Face.of(f.getStepX(), f.getStepY(), f.getStepZ());
    }

    public Direction facing() {
        BlockState s = getBlockState();
        return s.hasProperty(MobGrinderBlock.FACING) ? s.getValue(MobGrinderBlock.FACING) : Direction.NORTH;
    }

    /** The zone relative to the grinder, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}. */
    public int[] box() {
        return BoxPicker.box(radius(), offset(), BoxPicker.Anchor.FRONT, face());
    }

    // ------------------------------------------------------------------ power sources (#126)

    public @Nullable UUID channel() {
        return channel;
    }

    /** Client: pick a Rift channel ("" = none). */
    public void requestChannel(String id) {
        sendPacketToServer(out -> out.writeString(id), PKT_CHANNEL);
    }

    private void receiveChannel(MCDataInput data, ServerPlayer player) {
        String v = data.readString();
        if (!mayEdit(player)) return;
        UUID id = null;
        if (!v.isEmpty()) {
            try {
                id = UUID.fromString(v);
            } catch (IllegalArgumentException e) {
                return;
            }
        }
        setChannel(id);
        sendChannels(player);
    }

    /**
     * Channel by id (null = none). Refused unless the grinder's owner may draw from it (an unowned grinder was claimed
     * by {@link #mayEdit} just before).
     */
    public boolean setChannel(@Nullable UUID id) {
        if (id != null && (owner.get() == null || !RiftApi.channels().canDraw(id, owner.get()))) return false;
        channel = id;
        nextDraw = 0;
        setChanged();
        return true;
    }

    /** The channels this player could pick (ones the grinder's owner, else the player, may draw from) to their screen. */
    private void sendChannels(ServerPlayer player) {
        java.util.UUID drawer = owner.get() != null ? owner.get() : player.getUUID();
        com.google.gson.JsonArray rows = new com.google.gson.JsonArray();
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(player))
            if (RiftApi.channels().canDraw(v.id(), drawer)) rows.add(ChannelRows.row(v));
        String json = rows.toString();
        sendPacketToClient(player, out -> out.writeString(json), PKT_CHANNEL);
    }

    /** Tops the buffer up from the Rift channel, as the Rift Magnet: when below half or every 10 ticks. */
    private void drawChannel(ServerLevel sl) {
        if (channel == null || owner.get() == null) return;
        long room = opStorage.getMaxOPStored() - opStorage.getOPStored(), now = sl.getGameTime();
        if (room <= 0 || now < nextDraw || !(opStorage.getOPStored() < opStorage.getMaxOPStored() / 2 || onInterval(10))) return;
        long want = GrinderLogic.channelWant(room, opStorage.maxReceive());
        long got = want <= 0 ? 0 : RiftApi.channels().draw(channel, want,
                new RiftApi.Access(owner.get(), sl.dimension(), worldPosition, RiftApi.Purpose.BLOCK, tier + 1, false), false);
        if (got > 0) opStorage.modifyEnergyStored(Math.min(got, opStorage.getMaxOPStored() - opStorage.getOPStored()));
        else nextDraw = now + 20;
    }

    public int links() {
        return level != null && level.isClientSide() ? linksShown.get() : port.links().size();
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
        if (player instanceof ServerPlayer sp) {
            entityFilter.syncClient(sp);
            sendChannels(sp);
        }
    }

    // ------------------------------------------------------------------ zone

    /** The kill zone in world space. */
    public AABB zone() {
        legacyBox();
        int[] b = box();
        return new AABB(worldPosition.getX() + b[0], worldPosition.getY() + b[1], worldPosition.getZ() + b[2],
                worldPosition.getX() + b[3] + 1, worldPosition.getY() + b[4] + 1, worldPosition.getZ() + b[5] + 1);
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
        signalRead = dev.restjack.draconicascension.ui.SignalRecheck.tick(this, signalRead); // #488
        GrinderLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != u.input()[tier]) opStorage.setMaxReceive(u.input()[tier]);
        topUp();
        if (size.get() > maxSize()) size.set(maxSize());
        legacyBox();
        int[] br = radius(), bo = offset();
        BoxPicker.clamp(br, bo, limits(), BoxPicker.Anchor.FRONT, face());
        if (!java.util.Arrays.equals(br, radius()) || !java.util.Arrays.equals(bo, offset())) setBox(br, bo); // a smaller tier limit after a config change
        xpShown.set(xp);
        port.tick();
        drawChannel(sl);
        channelShown.set(channel == null ? "" : channel.toString());
        channelName.set(channel == null ? "" : RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?"));
        linksShown.set(port.links().size());

        int st;
        if (!GrinderConfig.enabled()) st = GrinderLogic.ST_DISABLED;
        else if (!isTileEnabled()) st = GrinderLogic.ST_OFF;
        else if (opStorage.getOPStored() < GrinderLogic.runReserve(opPerHealth())) st = GrinderLogic.ST_NO_POWER;
        else st = status.get() == GrinderLogic.ST_RUNNING ? GrinderLogic.ST_RUNNING : GrinderLogic.ST_IDLE;
        boolean run = st == GrinderLogic.ST_RUNNING || st == GrinderLogic.ST_IDLE;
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
            dev.restjack.draconicascension.ManagedBytes.set(status, st);
            return;
        }
        if (coolDown > 0) {
            coolDown--;
            return;
        }
        dev.restjack.draconicascension.ManagedBytes.set(status, strike(sl, u));
        topUp(); // #310: refills after the strike's payment too, so no one sees it short until the next tick
    }

    /** Creative (#181): the buffer is full, so it never stops for power. */
    private void topUp() {
        if (creative) opStorage.modifyEnergyStored(opStorage.getMaxOPStored() - opStorage.getOPStored());
    }

    private void clientTick() {
        if (animA < 1) animA = Math.min(1, animA + animSpeed());
        else targetA = null;
        if (animB < 1) animB = Math.min(1, animB + animSpeed());
        else targetB = null;
    }

    /** One strike: hit up to perStrike mobs in the zone. Returns the status. */
    private int strike(ServerLevel sl, GrinderLogic.Tuning u) {
        List<LivingEntity> found = sl.getEntitiesOfClass(LivingEntity.class, zone(), e -> entityFilter.test(e) && valid(e));
        if (found.isEmpty()) {
            coolDown = GrinderLogic.IDLE_WAIT;
            return GrinderLogic.ST_IDLE;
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
            return starved ? GrinderLogic.ST_NO_POWER : GrinderLogic.ST_IDLE;
        }
        coolDown = Math.max(0, u.interval()[tier] - 1);
        int a = hit.get(0), b = hit.size() > 1 ? hit.get(1) : -1;
        // #462: only players close enough to see the sword (its renderer draws it up to 64 blocks); was everyone with the chunk
        var packet = sendPacketToClient(out -> out.writeInt(a).writeInt(b), PKT_XP);
        for (ServerPlayer p : strikeWatchers(sl.players(), worldPosition)) packet.sendToPlayer(p);
        if (UiSounds.due(sl.getGameTime(), lastStrikeSound, UiSounds.MACHINE_GAP_TICKS)) { // #140: strikes come every 2-4 ticks
            lastStrikeSound = sl.getGameTime();
            sl.playSound(null, worldPosition, SoundEvents.TRIDENT_THROW.value(), SoundSource.BLOCKS, 0.7F, 0.55F + sl.getRandom().nextFloat() * 0.1F);
        }
        return GrinderLogic.ST_RUNNING;
    }

    /** #462: how far (blocks) a strike's sword animation is sent: the block entity renderer's default view distance. */
    static final double STRIKE_SEEN = 64;

    /** #462: the players a strike's sword animation goes to: those within {@link #STRIKE_SEEN} blocks. */
    public static List<ServerPlayer> strikeWatchers(List<? extends ServerPlayer> players, BlockPos at) {
        List<ServerPlayer> out = new ArrayList<>();
        var c = at.getCenter();
        for (ServerPlayer p : players) if (p.distanceToSqr(c) <= STRIKE_SEEN * STRIKE_SEEN) out.add(p);
        return out;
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
        return XpMath.comparator(xp(), tankSize());
    }

    // ------------------------------------------------------------------ loot

    /** Drops into touching inventories on the sides switched on, XP orbs into the tank (zone + 4 blocks for orbs, + 1 for items, as DE). */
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
            if (!GrinderLogic.sideOn(dropSides.get(), dir.ordinal())) continue; // #126: sides picker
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

    /** Drain-only liquid XP tank for pumps and pipes (any c:experience fluid may be asked for). */
    public @Nullable ResourceHandler<FluidResource> fluid() {
        return XpTanks.liquid() ? tank : null;
    }

    private final class XpTank extends SnapshotJournal<Integer> implements ResourceHandler<FluidResource> {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int i) { return xp > 0 && XpTanks.liquid() ? FluidResource.of(XpTanks.fluid()) : FluidResource.EMPTY; }
        @Override public long getAmountAsLong(int i) { return XpMath.mb(xp); }
        @Override public long getCapacityAsLong(int i, FluidResource r) { return XpMath.mb(tankSize()); }
        @Override public boolean isValid(int i, FluidResource r) { return false; }
        @Override public int insert(int i, FluidResource r, int amount, TransactionContext tx) { return 0; }

        @Override
        public int extract(int i, FluidResource r, int amount, TransactionContext tx) {
            int points = i == 0 ? XpTanks.drainPoints(xp, r, amount) : 0;
            if (points <= 0) return 0;
            updateSnapshots(tx);
            xp -= points;
            return points * XpMath.MB_PER_POINT;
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
        int op = data.readByte(), levels = data.readInt(); // H2: the client picks the number; XpTanks clamps it
        xpRequest(player, op, levels);
    }

    /** Take / Store from the shared XP panel (#125). Only players who may change the grinder (L4). */
    public void xpRequest(ServerPlayer player, int op, int levels) {
        if (!mayEdit(player)) return; // L4: neighbours may not drain or fill the tank
        int now = XpTanks.request(player, op, levels, xp, tankSize());
        if (now == xp) return;
        xp = now;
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

    /** Broken: the weapon and the Battery item drop (settings, filter, energy and XP stay on the item). */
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
        legacyBox();
        t.putIntArray("rad", radius());
        t.putIntArray("off", offset());
        t.putInt("sides", dropSides.get() & GrinderLogic.ALL_SIDES);
        if (channel != null) t.putString("chan", channel.toString());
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
        var rad = t.getIntArray("rad").filter(a -> a.length == 3);
        if (rad.isPresent()) setBox(rad.get(), t.getIntArray("off").filter(a -> a.length == 3).orElse(new int[3]));
        else boxSet.set(false); // an item from before #126 (or DE's): the box comes from the size on the first tick
        dropSides.set((byte) (t.getIntOr("sides", GrinderLogic.ALL_SIDES) & GrinderLogic.ALL_SIDES));
        channel = parseChannel(t.getStringOr("chan", ""));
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

    private static @Nullable UUID parseChannel(String c) {
        try {
            return c.isEmpty() ? null : UUID.fromString(c);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isDefault() {
        legacyBox();
        return opStorage.getOPStored() <= 0 && xp <= 0 && entityFilter.nodeMap.isEmpty() && getRSMode() == RSMode.ALWAYS_ACTIVE
                && collectItems.get() && collectXp.get() && java.util.Arrays.equals(radius(), GrinderLogic.radiusFromSize(maxSize()))
                && java.util.Arrays.equals(offset(), new int[3]) && (dropSides.get() & GrinderLogic.ALL_SIDES) == GrinderLogic.ALL_SIDES
                && channel == null && kills.get() == 0;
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
        if (channel != null) t.putString("chan", channel.toString());
        owner.save(t);
        tag.put("mg", t);
        port.save(tag);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        port.load(tag);
        tag.getCompound("mg").ifPresent(t -> {
            long e = Math.max(0, t.getLongOr("e", 0L)); // saved since 1.9.0; older saves had none (the OP was lost)
            opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
            opStorage.modifyEnergyStored(e - opStorage.getOPStored());
            xp = Math.max(0, t.getIntOr("xp", 0));
            channel = parseChannel(t.getStringOr("chan", ""));
            owner.load(t);
            if (level != null && level.isClientSide()) return; // the screen gets the filter through its own packets
            t.getCompound("filter").ifPresent(f -> {
                pendingFilter = f.isEmpty() ? null : f.copy();
                attachFilter();
            });
        });
    }

    // ------------------------------------------------------------------ Crystal Binder links (#126, as the Rift Magnet)

    @Override public List<BlockPos> getLinks() { return port.links(); }
    @Override public boolean binderUsed(Player player, BlockPos linkTarget, Direction sideClicked) { return port.binderUsed(player, linkTarget, sideClicked); }
    @Override public boolean createLink(com.brandon3055.draconicevolution.api.energy.ICrystalLink otherCrystal) { return port.createLink(otherCrystal); }
    @Override public void breakLink(BlockPos otherCrystal) { port.breakLink(otherCrystal); }
    @Override public int balanceMode() { return 0; }
    @Override public int maxLinks() { return CrystalPort.MAX_LINKS; }
    @Override public int maxLinkRange() { return CrystalPort.RANGE; }
    @Override public long getEnergyStored() { return port.stored(); }
    @Override public long getMaxEnergyStored() { return port.capacity(); }
    @Override public void modifyEnergyStored(long energy) { port.receive(energy); }
    @Override public com.brandon3055.brandonscore.lib.Vec3D getBeamLinkPos(BlockPos linkTo) { return port.beamPos(); }
    @Override public boolean renderBeamTermination() { return true; }
}
