package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.team.Owned;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The one item a trophy pedestal shows. Saved, sent to clients for the renderer and Jade, dropped when the pedestal
 * breaks. Since #127 it also saves its owner (the placer; only the owner, their team or an op may put, take or toggle
 * spinning) and whether the item spins. Old saves have neither: they load unowned (claimed by the first player who
 * puts or takes an item) and spinning.
 * <p>
 * Issue #151: when a stranger (or an explosion) breaks an owned pedestal that shows an item, the item does not drop
 * loose: the pedestal drops as an item that carries it (with the owner and the spin setting). Placing that item puts
 * it all back, so only the owner, their team or an op can take the item out. See {@link #carryAway()}.
 */
public class TrophyPedestalTile extends BlockEntity implements Owned {
    private ItemStack item = ItemStack.EMPTY;
    private boolean spin = TrophyPedestalRules.SPIN_DEFAULT;
    /** #372: the way a seated statue faces (2D data value), set when an item is put on. */
    private int face = TrophyPedestalRules.FACE_DEFAULT;
    public final MachineOwner owner = new MachineOwner();
    /** #151: the pedestal already dropped as an item that carries the shown item (not saved: the block is going). */
    private boolean carried;

    public TrophyPedestalTile(BlockPos pos, BlockState state) {
        super(Deco.PEDESTAL_TILE.get(), pos, state);
    }

    public ItemStack item() {
        return item;
    }

    public void setItem(ItemStack stack) {
        item = stack.copy();
        changed();
        if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    /** #372: the way a seated statue faces (0 south, 1 west, 2 north, 3 east). */
    public int face() {
        return face;
    }

    /** #372: sets the facing (before {@link #setItem}, which saves and sends it). */
    public void setFace(int face2d) {
        face = TrophyPedestalRules.faceOf(face2d);
    }

    /** Does the shown item turn (and bob)? */
    public boolean spins() {
        return spin;
    }

    public void setSpin(boolean on) {
        spin = on;
        changed();
    }

    /**
     * The placer owns it (#127). A pedestal item that carries an item (#151) already gave its owner back: that owner
     * stays, so a stranger who places it can't then take the item out.
     */
    public void placedBy(@Nullable net.minecraft.world.entity.player.Player player) {
        if (owner.get() == null) owner.placed(player);
        changed();
    }

    /** #151: should breaking it now keep the shown item on the pedestal item? {@code breaker} null: an explosion. */
    public boolean keepsItemOnBreak(@Nullable ServerPlayer breaker) {
        return TrophyPedestalRules.keepsItemOnPedestal(owner.get() != null, !item.isEmpty(), breaker != null && TeamAccess.mayEdit(owner.get(), breaker));
    }

    /**
     * #151: drops the pedestal as an item that carries the shown item, its owner and spin setting, and empties the
     * block so nothing else drops (the block's normal drop is skipped too, see {@link #carried()}). Spawned straight
     * into the world (not through block drops), so it also happens in creative or with block drops turned off.
     */
    public void carryAway() {
        if (level == null || level.isClientSide() || item.isEmpty()) return;
        ItemStack stack = new ItemStack(getBlockState().getBlock());
        stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(getType(), saveCustomOnly(level.registryAccess())));
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
        item = ItemStack.EMPTY;
        carried = true;
    }

    public boolean carried() {
        return carried;
    }

    /** #151: the item a dropped pedestal item carries, or empty. */
    public static ItemStack carriedItem(ItemStack pedestal, @Nullable HolderLookup.Provider registries) {
        TypedEntityData<BlockEntityType<?>> data = pedestal.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || registries == null) return ItemStack.EMPTY;
        return data.copyTagWithoutId().read("item", ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, registries)).orElse(ItemStack.EMPTY);
    }

    /** #151: the owner's name saved on a dropped pedestal item, or "". */
    public static String carriedOwnerName(ItemStack pedestal) {
        TypedEntityData<BlockEntityType<?>> data = pedestal.get(DataComponents.BLOCK_ENTITY_DATA);
        return data == null ? "" : data.copyTagWithoutId().getStringOr("owner_name", "");
    }

    /** May this player put, take or toggle spinning? Claims an unowned pedestal; a refusal is said on the action bar. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::changed);
    }

    @Override
    public @Nullable UUID accessOwner() {
        return owner.get();
    }

    @Override
    public String accessOwnerName() {
        return owner.name();
    }

    /** Saves and sends the new state to clients (renderer, Jade). */
    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!item.isEmpty()) output.store("item", ItemStack.CODEC, item);
        if (spin != TrophyPedestalRules.SPIN_DEFAULT) output.putBoolean(TrophyPedestalRules.SPIN_KEY, spin);
        if (face != TrophyPedestalRules.FACE_DEFAULT) output.putInt(TrophyPedestalRules.FACE_KEY, face);
        owner.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        item = input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        spin = TrophyPedestalRules.spinOf(input.read(TrophyPedestalRules.SPIN_KEY, com.mojang.serialization.Codec.BOOL).orElse(null));
        face = TrophyPedestalRules.faceOf(input.read(TrophyPedestalRules.FACE_KEY, com.mojang.serialization.Codec.INT).orElse(null));
        owner.load(input);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !item.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, item);
        item = ItemStack.EMPTY;
    }
}
