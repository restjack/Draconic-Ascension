package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.NumberFormat;
import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedUUID;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.EnergyCrystal;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Solar Crystal (DA 1.5.0): a source on the Draconic crystal network. Once a second it reads the world clock, sky,
 * weather, dimension and redstone and sets its output ({@link SolarLogic#frac}); every tick it makes that much into its
 * buffer, then sends it out in the owner's order: bound links (even split), then blocks on its output faces, then the
 * buffer keeps the rest. It never takes power from the network ({@link #balanceMode()} 2), and its own push ignores DE's
 * fill-percentage balancing, so a big capacitor buffer does not hold power back from the relays.
 * Links: one per corner gem, Drake 1 .. Chaotic 4.
 */
public class SolarCrystalTile extends TileCrystalBase implements MenuProvider, dev.restjack.draconicascension.team.Owned, dev.restjack.draconicascension.ScreenCapRate,
        dev.restjack.draconicascension.weave.WeaveBuiltIn {
    public static final int CAP_SLOT = 0;
    /** Client to server packet ids (DE's own: 10 = break link by index, 20 = break all). */
    public static final int PKT_REDSTONE = 30, PKT_FACE = 31, PKT_BEAMS = 32;

    public final ManagedItemHandler items = new ManagedItemHandler(this, 1);
    public final ManagedByte redstone = register(new ManagedByte("redstone", SolarLogic.RS_IGNORE, DataFlags.SAVE_NBT_SYNC_TILE));
    /** Output faces, one bit per Direction ordinal; all on by default so an unlinked crystal works as a plain generator. */
    public final ManagedByte faces = register(new ManagedByte("faces", 0x3F, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool beams = register(new ManagedBool("beams", true, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedUUID owner = register(new ManagedUUID("owner", (java.util.UUID) null,DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString ownerName = register(new ManagedString("owner_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    /** OP per tick right now (renderer: ring speed, core glow; screen). */
    /** Exact output (OP/t) on the server; #462: the client gets it only with the screen open (was every second to everyone). */
    public final ManagedLong output = register(new ManagedLong("output", DataFlags.SYNC_CONTAINER));
    public final ManagedByte status = register(new ManagedByte("status", SolarLogic.IDLE, DataFlags.SYNC_TILE));
    public final ManagedByte weather = register(new ManagedByte("weather", DataFlags.SYNC_CONTAINER));
    public final ManagedByte dim = register(new ManagedByte("dim", DataFlags.SYNC_CONTAINER));
    public final ManagedBool sky = register(new ManagedBool("sky", true, DataFlags.SYNC_CONTAINER));
    /** What went to links and to faces over the last second, OP per tick. */
    public final ManagedLong toLinks = register(new ManagedLong("to_links", DataFlags.SYNC_CONTAINER));
    public final ManagedLong toFaces = register(new ManagedLong("to_faces", DataFlags.SYNC_CONTAINER));
    /** #462: the output the world view (tilt, HUD) shows, in steps of 1% of the peak ({@link SolarLogic#shownOutput}). Not saved. */
    public final ManagedLong outputShown = register(new ManagedLong("output_shown", DataFlags.SYNC_TILE, DataFlags.DONT_DIRTY));

    private int timer;
    private long linkAcc, faceAcc;
    /** Client renderer state: smoothed tilt (degrees), accumulated gimbal angle, last frame time (ticks). */
    public float renderAim, renderRing, renderTime = -1;
    private int lastComparator = -1;
    /** #669: the Weave Relay this crystal is linked to with the Crystal Binder (saved), or null; what its port last gave. */
    private @Nullable BlockPos weaveRelay;
    private int weaveSent = -1;

    public SolarCrystalTile(BlockPos pos, BlockState state) {
        super(SolarCrystals.TILE.get(), state.getBlock() instanceof SolarCrystalBlock b ? b.techLevel : TechLevel.DRACONIUM, pos, state);
        // Tile only: breaking the block drops the capacitor, it never packs it into the item.
        capManager.setInternalManaged("slots", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
        items.setSlotLimit(1);
        items.setStackValidator((slot, stack) -> TileFusionConductor.capacitorTier(stack) > 0);
        items.setContentsChangeListener(slot -> {
            updateCapacity();
            setChanged();
        });
        updateCapacity();
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        items.loadPending();
        updateCapacity();
    }

    public SolarLogic.Tuning tuning() {
        return SolarConfig.tuning();
    }

    /** Creative Solar Crystal (#181): full output day and night. */
    public boolean creative() {
        return getBlockState().getBlock() instanceof SolarCrystalBlock b && b.creative;
    }

    public int capTier() {
        return TileFusionConductor.capacitorTier(items.getStackInSlot(CAP_SLOT));
    }

    /** The buffer the capacitor (and the config) gives, without OP held above it (#680). */
    public long realCapacity() {
        return SolarLogic.buffer(tuning(), getTier(), capTier());
    }

    /**
     * #680, the Fusion Conductor's rule (#647): the buffer follows the capacitor, but OP above a smaller buffer (the
     * capacitor taken out or swapped for a smaller one, or a smaller config) is never cut. The capacity stays at the
     * stored amount while that is above the real buffer, so nothing has room to add more, and comes down with it as the
     * OP is sent out; the crystal makes no OP until it is below the real buffer again.
     */
    private void updateCapacity() {
        long cap = SolarLogic.capacity(realCapacity(), opStorage.getOPStored());
        if (opStorage.getMaxOPStored() != cap) opStorage.setCapacity(cap).setMaxTransfer(cap);
    }

    // ------------------------------------------------------------------ Draconic network

    @Override
    public EnergyCrystal.CrystalType getCrystalType() {
        return EnergyCrystal.CrystalType.CRYSTAL_IO; // only used by DE for a name key; links come from maxLinks()
    }

    @Override
    public int maxLinks() {
        return SolarLogic.links(getTier());
    }

    /** 2: DE's balance loop never sends us anything. */
    @Override
    public int balanceMode() {
        return 2;
    }

    /** Our own push: the buffer goes to the links, split evenly, as much as each has room for. */
    @Override
    public void balanceLinkedDevices() {
        if (level.isClientSide()) return;
        List<BlockPos> links = getLinks();
        int n = links.size(), left = n;
        long avail = opStorage.getOPStored();
        for (int i = 0; i < n; i++) {
            BlockPos p = links.get(i);
            long gave = 0;
            if (LoadedLookup.isLoaded(level, p)) {
                BlockEntity be = LoadedLookup.blockEntity(level, p);
                if (!(be instanceof ICrystalLink link)) {
                    breakLink(p);
                    return;
                }
                if (!(be instanceof SolarCrystalTile) && avail > 0) {
                    // #302: a void shows DE a buffer sized for DE's own pass; its real room is its intake limit left
                    long room = link instanceof dev.restjack.draconicascension.rift.RiftCrystalTile v && v.isVoid() ? v.voidRoom()
                            : link.getMaxEnergyStored() - link.getEnergyStored();
                    gave = Math.max(0, Math.min(avail / left, room));
                    if (gave > 0) {
                        link.modifyEnergyStored(gave);
                        opStorage.modifyEnergyStored(-gave);
                        avail -= gave;
                    }
                }
            }
            left--;
            linkAcc += gave;
            if (i < transferRatesArrays.size()) transferRatesArrays.get(i)[tick % 20] = (int) Math.min(Integer.MAX_VALUE, gave);
        }
    }

    @Override
    public boolean hasStaticFX() {
        return false;
    }

    @Override
    public CrystalFXBase createStaticFX() {
        return null;
    }

    /** Link beams end at the crystal in the gimbal. */
    @Override
    public Vec3D getBeamLinkPos(BlockPos linkTo) {
        return new Vec3D(worldPosition.getX() + 0.5, worldPosition.getY() + 0.62, worldPosition.getZ() + 0.5);
    }

    @Override
    public boolean renderBeamTermination() {
        return true;
    }

    // ------------------------------------------------------------------ tick

    /** #462: the open screen gets the energy store every {@link dev.restjack.draconicascension.ScreenCapRate#EVERY} ticks. */
    @Override
    public void detectAndSendChanges(boolean containerListeners) {
        if (!dev.restjack.draconicascension.ScreenCapRate.holdCaps(this, containerListeners)) super.detectAndSendChanges(containerListeners);
    }


    @Override
    public void tick() {
        if (level instanceof ServerLevel) {
            if (++timer >= 20) {
                timer = 0;
                refresh();
            }
            long gen = SolarLogic.generated(output.get(), opStorage.getOPStored(), realCapacity()); // #680: none while over-full
            if (gen > 0) opStorage.modifyEnergyStored(gen);
        }
        super.tick(); // DE: balanceLinkedDevices (ours, links first) and the link effects
        if (level instanceof ServerLevel) {
            pushFaces();
            if (opStorage.getMaxOPStored() > realCapacity()) updateCapacity(); // #680: an over-full buffer shrinks as it empties
        }
    }

    /** Once a second: what the sun, sky, weather, dimension and redstone allow right now. */
    private void refresh() {
        SolarLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != SolarLogic.capacity(SolarLogic.buffer(u, getTier(), capTier()), opStorage.getOPStored()))
            updateCapacity(); // config saved while running
        boolean creative = creative();
        // #181: the Creative crystal sees a clear noon sky wherever it is (redstone still turns it off)
        boolean seesSky = creative || level.canSeeSky(worldPosition.above());
        int d = creative ? SolarLogic.DIM_OVERWORLD : !level.dimensionType().hasSkyLight() ? SolarLogic.DIM_DARK : level.dimensionType().hasFixedTime() ? SolarLogic.DIM_FIXED
                : level.dimension() == Level.OVERWORLD ? SolarLogic.DIM_OVERWORLD : SolarLogic.DIM_SKYLIT;
        BlockPos up = worldPosition.above();
        int w = creative || !level.isRainingAt(up) ? SolarLogic.CLEAR : level.isThundering() ? SolarLogic.THUNDER : SolarLogic.RAIN;
        boolean powered = level.hasNeighborSignal(worldPosition);
        boolean off = !RedstoneControl.STANDARD.runs(redstone.get(), powered);
        SolarLogic.Result r = SolarLogic.frac(u, getTier(), creative ? 1.0 : SolarLogic.sun(level.getOverworldClockTime()), d, seesSky, w, off);
        output.set(SolarLogic.output(u, getTier(), r.frac()));
        outputShown.set(SolarLogic.shownOutput(outputShown.get(), output.get(), SolarConfig.peak(getTier())));
        dev.restjack.draconicascension.ManagedBytes.set(status, (byte) r.status());
        dev.restjack.draconicascension.ManagedBytes.set(weather, (byte) w);
        dev.restjack.draconicascension.ManagedBytes.set(dim, (byte) d);
        sky.set(seesSky);
        toLinks.set(linkAcc / 20);
        toFaces.set(faceAcc / 20);
        linkAcc = faceAcc = 0;
        int c = comparator();
        if (c != lastComparator) {
            lastComparator = c;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        weaveSecond();
    }

    // ------------------------------------------------------------------ #669: a built-in crystal on the Crystal Weave

    /** Once a second, after the output is set: its Relay hears when the producing port changes; a Relay that dropped it is forgotten. */
    private void weaveSecond() {
        if (weaveRelay == null) return;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.check(level, worldPosition, this);
        int now = weaveSignal(dev.restjack.draconicascension.weave.WeaveBuiltIns.SOLAR_PRODUCING);
        if (now == weaveSent) return;
        weaveSent = now;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(level, worldPosition, this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) dev.restjack.draconicascension.weave.WeaveBuiltIns.loaded(level, worldPosition, this); // #669: its Relay reads it again
    }

    @Override
    public dev.restjack.draconicascension.weave.WeaveBuiltIns.Kind weaveKind() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.SOLAR;
    }

    @Override
    public int weaveTier() {
        return getTier();
    }

    @Override
    public @Nullable BlockPos weaveRelay() {
        return weaveRelay;
    }

    @Override
    public void setWeaveRelay(@Nullable BlockPos relay) {
        weaveRelay = relay == null ? null : relay.immutable();
        weaveSent = -1;
        setChanged();
    }

    @Override
    public boolean weaveMayEdit(ServerPlayer p) {
        return canEdit(p);
    }

    @Override
    public String weaveOwnerName() {
        return ownerName.get();
    }

    @Override
    public int weaveSignal(int port) {
        return port == dev.restjack.draconicascension.weave.WeaveBuiltIns.SOLAR_PRODUCING ? dev.restjack.draconicascension.weave.WeaveBuiltIns.solarProducing(output.get()) : 0;
    }

    /** Whatever the links left goes to energy blocks on the output faces, split evenly. */
    private void pushFaces() {
        int mask = faces.get();
        if (mask == 0 || opStorage.getOPStored() <= 0) return;
        int outs = Integer.bitCount(mask & 0x3F);
        for (Direction d : Direction.values()) {
            if ((mask & (1 << d.ordinal())) == 0) continue;
            long avail = opStorage.getOPStored();
            if (avail <= 0) return;
            long offer = avail / Math.max(1, outs--);
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be == null || be instanceof ICrystalLink) continue; // crystals get power through links, not faces
            IOPStorage target = EnergyUtils.getStorage(be, d.getOpposite());
            if (target == null || !target.canReceive()) continue;
            long took = target.receiveOP(offer, false);
            if (took > 0) {
                opStorage.modifyEnergyStored(-took);
                faceAcc += took;
            }
        }
    }

    public int comparator() {
        return SolarLogic.comparator(opStorage.getOPStored(), opStorage.getMaxOPStored());
    }

    public long stored() {
        return opStorage.getOPStored();
    }

    public long capacity() {
        return opStorage.getMaxOPStored();
    }

    public com.brandon3055.brandonscore.api.power.OPStorage storage() {
        return opStorage;
    }

    /** 0..1 of peak, for the renderer. */
    public float frac() {
        long peak = SolarConfig.peak(getTier()); // #426: was tuning(), a new set every frame
        return peak <= 0 ? 0 : (float) Math.min(1, outputShown.get() / (double) peak);
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        super.onTilePlaced(context, state);
        updateCapacity();
        if (context.getPlayer() != null) {
            owner.set(context.getPlayer().getUUID());
            ownerName.set(context.getPlayer().getGameProfile().name());
        }
    }

    /** Owner, owner's team or an operator; an unowned crystal (placed by a command) is open to all. */
    public boolean canEdit(Player p) {
        return p instanceof ServerPlayer sp && dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner.get(), sp);
    }

    /** #460: a computer sets the redstone control ({@link dev.restjack.draconicascension.compat.ComputerAccess}): null when set, else why not. */
    public @Nullable String computerRedstone(String mode) {
        return dev.restjack.draconicascension.compat.ComputerAccess.setRedstone(owner.get(), mode, c -> {
            redstone.set((byte) c);
            setChanged();
        });
    }

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return ownerName.get(); }


    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        // Right-click with a capacitor: put it in (or swap) without opening the screen.
        if (TileFusionConductor.capacitorTier(held) > 0 && canEdit(sp)) {
            ItemStack old = items.getStackInSlot(CAP_SLOT).copy();
            items.setStackInSlot(CAP_SLOT, held.split(1));
            if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
            Feedback.bar(sp, Feedback.Kind.INFO, "msg.draconicascension.solar_crystal.capacitor",
                    NumberFormat.shortNum(realCapacity())); // #680: the new buffer, not OP still held above it
            return InteractionResult.CONSUME;
        }
        if (!canEdit(sp)) {
            Feedback.bar(sp, dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName.get())); // issue #14
            return InteractionResult.CONSUME;
        }
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new SolarMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (!canEdit(client)) {
            Feedback.bar(client, dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName.get()));
            return;
        }
        switch (id) {
            case PKT_REDSTONE -> redstone.set((byte) RedstoneControl.STANDARD.load(data.readByte()));
            case PKT_FACE -> {
                int f = SolarLogic.clamp(data.readByte(), 0, 5);
                faces.set((byte) (faces.get() ^ (1 << f)));
            }
            case PKT_BEAMS -> beams.set(!beams.get());
            default -> super.receivePacketFromClient(data, client, id); // 10 / 20: unbind
        }
    }

    /** Broken: the capacitor drops. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            ItemStack s = items.getStackInSlot(CAP_SLOT);
            if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
            items.setStackInSlot(CAP_SLOT, ItemStack.EMPTY);
            dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(level, worldPosition, this); // #669: its Weave link goes on both ends
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        super.addDisplayData(displayList);
        int st = SolarLogic.clamp(status.get(), 0, SolarLogic.STATUS_KEYS.length - 1);
        // #487: a redstone stop says what the Control panel says
        displayList.add((st == SolarLogic.REDSTONE ? Component.translatable(SolarLogic.stateKey(st, redstone.get()))
                : Component.translatable("hud.draconicascension.solar_crystal." + SolarLogic.STATUS_KEYS[st], NumberFormat.shortNum(outputShown.get())))
                .withStyle(st == SolarLogic.RUN || st == SolarLogic.DARK ? ChatFormatting.GOLD : st == SolarLogic.NIGHT ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ save

    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    /**
     * The settings that travel on the item (#106, {@code ui.SavedSettings}): redstone, faces and beams, only when they
     * differ from a fresh crystal (so untouched crystals still stack). Links and the buffer stay behind as before.
     */
    public CompoundTag itemSettings() {
        CompoundTag t = new CompoundTag();
        if (redstone.get() != SolarLogic.RS_IGNORE) t.putByte("red", (byte) redstone.get());
        if (faces.get() != 0x3F) t.putByte("faces", (byte) faces.get());
        if (!beams.get()) t.putBoolean("beams", false);
        return t;
    }

    public void readItemSettings(CompoundTag t) {
        redstone.set((byte) RedstoneControl.STANDARD.load(t.getByteOr("red", (byte) redstone.get())));
        faces.set((byte) (t.getByteOr("faces", (byte) faces.get()) & 0x3F));
        beams.set(t.getBooleanOr("beams", beams.get()));
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = itemSettings();
        if (!t.isEmpty()) components.set(SolarCrystals.SETTINGS.get(), net.minecraft.world.item.component.CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var d = components.get(SolarCrystals.SETTINGS.get());
        if (d != null) readItemSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("sc_cap", opStorage.getMaxOPStored());
        if (weaveRelay != null) tag.putLong("sc_weave", weaveRelay.asLong()); // #669
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag); // DE sets its own tier capacity here; ours comes back below and in setLevel
        long cap = tag.getLongOr("sc_cap", 0);
        if (cap > 0) opStorage.setCapacity(cap).setMaxTransfer(cap);
        weaveRelay = tag.getLong("sc_weave").map(BlockPos::of).orElse(null); // #669
    }
}
