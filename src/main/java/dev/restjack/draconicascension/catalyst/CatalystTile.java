package dev.restjack.draconicascension.catalyst;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.EnergyCrystal;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Crystal Network Monitor (shown name since #113; the id stays crystal_catalyst): joins the Draconic crystal network through one Crystal Binder link and reports what flows through
 * it. It moves no power: balanceMode() 2 makes DE's balance loop send it nothing ("diff <= 0 || balanceMode() == 2"
 * sends 0), and our balanceLinkedDevices() never sends. Its buffer is 1 OP only so nothing divides by zero.
 * <p>
 * The network walk ({@link CatalystWalk}) runs at most once a second, and only while someone is looking (screen or
 * world overlay asked within the last 2 s) or a redstone output needs it (then every 2 s; the comparator always reads
 * the last result). Nothing ever loads a chunk.
 */
public class CatalystTile extends TileCrystalBase implements IRedstoneEmitter, dev.restjack.draconicascension.team.Owned {
    private static final int FRESH = 20, WATCH_TIMEOUT = 40, IDLE_RATE = 40;

    private int redstoneMode = CatalystLogic.RS_OFF;

    // runtime (server only)
    private JsonObject snapshot;
    private long walkedAt = Long.MIN_VALUE / 2, askedAt = Long.MIN_VALUE / 2;
    /** Last time a Network Map (#10) read this Monitor; keeps it walking at the redstone rate while a map is open. */
    private long mapAskedAt = Long.MIN_VALUE / 2;
    private final Map<Long, Long> prevStored = new HashMap<>();
    private int comparator;
    private boolean signal;

    public CatalystTile(BlockPos pos, BlockState state) {
        super(Catalyst.TILE.get(), TechLevel.WYVERN, pos, state);
        opStorage.setCapacity(1).setMaxTransfer(0);
    }

    // ------------------------------------------------------------------ Draconic network behaviour

    @Override
    public EnergyCrystal.CrystalType getCrystalType() {
        return EnergyCrystal.CrystalType.RELAY; // only a name key and MAX_LINKS for DE; maxLinks() is ours
    }

    @Override
    public int maxLinks() {
        return 1;
    }

    /** 2 = DE's balance loop sends nothing to us. */
    @Override
    public int balanceMode() {
        return 2;
    }

    @Override
    public void balanceLinkedDevices() {
        if (level.isClientSide()) return;
        // Keep DE's dead-link cleanup, skip the balancing: the Monitor never sends power.
        for (BlockPos linked : new ArrayList<>(getLinks())) {
            if (LoadedLookup.isLoaded(level, linked) && !(LoadedLookup.blockEntity(level, linked) instanceof ICrystalLink)) {
                breakLink(linked);
                return;
            }
        }
    }

    @Override
    public boolean hasStaticFX() {
        return false; // our renderer draws the crystal and hologram
    }

    @Override
    public CrystalFXBase createStaticFX() {
        return null;
    }

    @Override
    public Vec3D getBeamLinkPos(BlockPos linkTo) {
        return new Vec3D(worldPosition.getX() + 0.5, worldPosition.getY() + Catalyst.CRYSTAL_Y, worldPosition.getZ() + 0.5);
    }

    @Override
    public boolean renderBeamTermination() {
        return true;
    }

    // ------------------------------------------------------------------ ticking + walk

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide()) return;
        long now = level.getGameTime();
        boolean watched = now - askedAt < WATCH_TIMEOUT;
        boolean mapped = now - mapAskedAt < WATCH_TIMEOUT * 2; // a map polls every 2 s
        if (watched || ((redstoneMode != CatalystLogic.RS_OFF || mapped) && now - walkedAt >= IDLE_RATE)) {
            if (now - walkedAt >= FRESH) walk(now);
        } else if (now - walkedAt >= IDLE_RATE * 5 && (now + worldPosition.hashCode()) % 20 == 0) {
            walk(now); // keep the comparator roughly current at low cost (every 10 s)
        }
    }

    private void walk(long now) {
        snapshot = CatalystWalk.walk(level, this, prevStored, now - walkedAt);
        walkedAt = now;
        snapshot.addProperty("x", worldPosition.getX());
        snapshot.addProperty("y", worldPosition.getY());
        snapshot.addProperty("z", worldPosition.getZ());
        CatalystLogic.Totals t = CatalystLogic.totals(snapshot);
        int newComp = CatalystLogic.comparator(t.stored(), t.capacity());
        boolean newSignal = CatalystLogic.signal(redstoneMode, snapshot);
        if (newComp != comparator || newSignal != signal) {
            comparator = newComp;
            signal = newSignal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    /** The latest snapshot for a screen or overlay, walking first if it is older than a second. */
    JsonObject screenState() {
        long now = level.getGameTime();
        askedAt = now;
        if (snapshot == null || now - walkedAt >= FRESH) walk(now);
        JsonObject o = snapshot.deepCopy();
        o.addProperty("rs", redstoneMode);
        o.addProperty("sig", signal);
        o.addProperty("cmp", comparator);
        o.addProperty("age", now - walkedAt);
        return o;
    }

    /**
     * What the Network Map (#10) reads: the last snapshot with the redstone state and its age, or null before the first
     * walk. It never walks (one network view, #113); it only asks this Monitor to keep walking every 2 s for a while.
     */
    JsonObject mapState() {
        long now = level.getGameTime();
        mapAskedAt = now;
        if (snapshot == null) return null;
        JsonObject o = snapshot.deepCopy();
        o.addProperty("rs", redstoneMode);
        o.addProperty("sig", signal);
        o.addProperty("cmp", comparator);
        o.addProperty("age", now - walkedAt);
        return o;
    }

    /**
     * What Jade shows (#113): the last snapshot cut to the totals and counts everyone may see ({@link CatalystLogic#limited},
     * audit L6) with the redstone output and comparator; null before the first walk. Jade never starts a walk.
     */
    public JsonObject jadeState() {
        if (snapshot == null) return null;
        JsonObject o = CatalystLogic.limited(snapshot);
        o.addProperty("rs", redstoneMode);
        o.addProperty("cmp", comparator);
        return o;
    }

    /** Placer (audit #14): only the owner, the owner's team or an op may change the redstone mode. */
    private java.util.UUID owner;
    private String ownerName = "";

    String ownerName() {
        return ownerName;
    }

    /** Full network view (positions, kinds, the overlay): owner, team or op (audit L6). */
    boolean seesAll(net.minecraft.server.level.ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.seesAll(owner, p);
    }

    boolean mayEdit(net.minecraft.server.level.ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p);
    }

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }


    /** May this player change the Catalyst? An unowned one (machine-placed, old save) is claimed by its first editor. */
    boolean edit(net.minecraft.server.level.ServerPlayer p) {
        if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p)) return false;
        if (owner == null) {
            owner = p.getUUID();
            ownerName = p.getGameProfile().name();
            setChanged();
        }
        return true;
    }

    void cycleRedstone(int steps) {
        redstoneMode = CatalystLogic.OUTPUT.step(redstoneMode, steps);
        signal = CatalystLogic.signal(redstoneMode, snapshot);
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        setChanged();
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public int getWeakPower(BlockState blockState, Direction side) {
        return signal ? 15 : 0;
    }

    @Override
    public int getStrongPower(BlockState blockState, Direction side) {
        return 0;
    }

    // ------------------------------------------------------------------ Network Map index (#10)

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) CatalystIndex.add(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        CatalystIndex.remove(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CatalystIndex.remove(this);
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        // Crystal Binder clicks never get here: DE handles them in its right-click event and cancels it.
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) {
            if (player.isShiftKeyDown()) Catalyst.toggleOverlay.accept(worldPosition);
            else Catalyst.openScreen.accept(worldPosition);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void addDisplayData(List<Component> displayList) {
        displayList.add(Component.translatable("hud.draconicascension.crystal_catalyst.links", getLinks().size()).withStyle(ChatFormatting.GREEN));
        displayList.add(Component.translatable("hud.draconicascension.crystal_catalyst.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        opStorage.setCapacity(1).setMaxTransfer(0); // DE sets the tier's buffer on placement; we hold none
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
    }

    // ------------------------------------------------------------------ save

    /**
     * Break: the item keeps the redstone mode (#106, {@code ui.SavedSettings}) through our own component, copied by the
     * loot table, only when it is not the fresh default, so untouched Catalysts still stack.
     */
    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    /** The settings that travel on the item; empty for a fresh Catalyst. */
    public CompoundTag itemSettings() {
        CompoundTag t = new CompoundTag();
        if (redstoneMode != CatalystLogic.RS_OFF) t.putInt("red", redstoneMode);
        return t;
    }

    public void readItemSettings(CompoundTag t) {
        redstoneMode = CatalystLogic.OUTPUT.load(t.getIntOr("red", redstoneMode)); // #148: a broken value loads as Off
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = itemSettings();
        if (!t.isEmpty()) components.set(Catalyst.SETTINGS.get(), net.minecraft.world.item.component.CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter components) {
        super.applyImplicitComponents(components);
        var d = components.get(Catalyst.SETTINGS.get());
        if (d != null) readItemSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putInt("cc_red", redstoneMode);
        if (owner != null) tag.putString("cc_owner", owner.toString());
        tag.putString("cc_owner_name", ownerName);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        opStorage.setCapacity(1).setMaxTransfer(0); // DE resets it to the tier's buffer here
        redstoneMode = CatalystLogic.OUTPUT.load(tag.getIntOr("cc_red", redstoneMode));
        java.util.UUID ow = dev.restjack.draconicascension.rift.RiftChannel.uuid(tag.getStringOr("cc_owner", ""));
        if (ow != null) owner = ow;
        ownerName = tag.getStringOr("cc_owner_name", ownerName);
    }
}
