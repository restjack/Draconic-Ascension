package dev.restjack.draconicascension.nexus;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.brandonscore.lib.datamanager.ManagedUUID;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftData;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.vault.VaultData;
import dev.restjack.draconicascension.vault.VaultKey;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Chaotic Rift Nexus block entity (#12). Once a second it decides its state ({@link NexusLogic#decide}), pays the upkeep
 * while linked and puts itself into (or takes itself out of) {@link NexusLinks}. Every five seconds it counts the
 * channels it covers from the saved channel lists (for the screen). Saved: its OP, the Link switch and the owner;
 * never the link itself, so nothing in the networks depends on a saved Nexus state.
 */
public class NexusTile extends TileBCore implements MenuProvider, IInteractTile, dev.restjack.draconicascension.team.Owned {
    /** Client to server: set the Link switch (int 0 / 1). */
    public static final int PKT_LINK = 60;
    /** Seconds between channel counts. */
    static final int COUNT_SECONDS = 5;

    public final OPStorage opStorage;

    public final ManagedBool linkOn = register(new ManagedBool("link_on", true, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedUUID owner = register(new ManagedUUID("owner", (UUID) null, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString ownerName = register(new ManagedString("owner_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte state = register(new ManagedByte("state", (byte) NexusLogic.OFF, DataFlags.SYNC_TILE));
    public final ManagedString teamName = register(new ManagedString("team_name", "", DataFlags.SYNC_CONTAINER));
    public final ManagedInt powerChannels = register(new ManagedInt("n_power", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt vaultChannels = register(new ManagedInt("n_vault", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedInt tankChannels = register(new ManagedInt("n_tank", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));

    private int ticks, seconds;
    private @Nullable UUID teamId;
    private String placeKey;

    public NexusTile(BlockPos pos, BlockState state) {
        super(Nexus.TILE.get(), pos, state);
        long buf = tuning().buffer();
        opStorage = new OPStorage(this, buf, buf, 0);
        capManager.setManaged("energy", CapabilityOP.OP, opStorage).syncContainer();
    }

    public NexusLogic.Tuning tuning() {
        return NexusConfig.tuning();
    }

    public int state() {
        return state.get();
    }

    public boolean linked() {
        return state.get() == NexusLogic.LINKED;
    }

    /** "dim|pos": this Nexus's entry in {@link NexusLinks}. */
    String place() {
        if (placeKey == null && level != null) placeKey = level.dimension().identifier() + "|" + worldPosition.asLong();
        return placeKey;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long buf = tuning().buffer();
        if (opStorage.getMaxOPStored() != buf) opStorage.setCapacity(Math.max(buf, opStorage.getOPStored()));
        if (opStorage.maxReceive() != opStorage.getMaxOPStored()) opStorage.setMaxReceive(opStorage.getMaxOPStored());
        if (ticks++ % NexusLogic.SECOND == 0) second(sl.getServer());
    }

    /** Once a second: the state, the upkeep, the link entry; every {@link #COUNT_SECONDS} the covered channels. */
    void second(MinecraftServer server) {
        UUID o = owner.get();
        RiftTeams.Team team = o == null ? null : RiftTeams.of(server, o);
        teamId = team == null ? null : team.id();
        teamName.set(team == null ? "" : team.name());
        String place = place();
        int before = state.get();
        int s = NexusLogic.decide(NexusLinks.enabled(), o != null, linkOn.get(), o != null && NexusLinks.otherWorking(place, o),
                before == NexusLogic.LINKED, opStorage.getOPStored(), tuning());
        long drain = NexusLogic.drain(s, tuning());
        if (drain > 0) opStorage.modifyEnergyStored(-Math.min(drain, opStorage.getOPStored()));
        if (s == NexusLogic.LINKED) NexusLinks.put(place, o, teamId);
        else NexusLinks.remove(place);
        if (s != before) {
            state.set((byte) s);
            if (level != null) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (seconds++ % COUNT_SECONDS == 0) count(server, o);
    }

    /** The channels this Nexus covers (or would cover once linked), from the saved channel lists: no world walk. */
    private void count(MinecraftServer server, @Nullable UUID o) {
        int p = 0, v = 0, t = 0;
        if (o != null) {
            for (RiftChannel ch : RiftData.get(server).channels.values()) if (NexusLogic.covers(o, teamId, ch.owner, ch.team)) p++;
            for (VaultData.Channel ch : dev.restjack.draconicascension.vault.VaultNetwork.indexOf(server).all()) if (coversKey(o, ch.key)) v++;
            for (TankChannels.Channel ch : TankChannels.get(server).all().values()) if (coversKey(o, ch.vaultKey())) t++;
        }
        powerChannels.set(p);
        vaultChannels.set(v);
        tankChannels.set(t);
    }

    private boolean coversKey(UUID o, @Nullable VaultKey k) {
        if (k == null) return false;
        return switch (k.scope()) {
            case PERSONAL -> o.equals(k.owner());
            case TEAM -> teamId != null && teamId.equals(k.owner());
            case PUBLIC -> false;
        };
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) NexusLinks.remove(place());
    }

    // ------------------------------------------------------------------ owner

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return ownerName.get(); }
    @Override public boolean allowsEdit(ServerPlayer p) { return TeamAccess.mayEdit(owner.get(), p); }

    public void setOwner(@Nullable Player player) {
        owner.set(player == null ? null : player.getUUID());
        ownerName.set(player == null ? "" : player.getName().getString());
    }

    public void setStatus(Component c) {
        status.set(c);
        statusSeq.set(statusSeq.get() + 1);
    }

    // ------------------------------------------------------------------ packets, menu

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id == PKT_LINK) {
            boolean on = data.readInt() != 0;
            if (!TeamAccess.mayEdit(owner.get(), client)) {
                setStatus(TeamAccess.blocked(ownerName.get()));
                return;
            }
            if (owner.isNull()) setOwner(client);
            linkOn.set(on);
            setStatus(Component.translatable("screen.draconicascension.rift_nexus.link").append(": ").append(Component.translatable(on
                    ? "screen.draconicascension.rift_nexus.on" : "screen.draconicascension.rift_nexus.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED)));
            if (level instanceof ServerLevel sl) second(sl.getServer());
            setChanged();
        } else super.receivePacketFromClient(data, client, id);
    }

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
        return new NexusMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putBoolean("link", linkOn.get());
        return t;
    }

    private void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer(), e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        linkOn.set(t.getBooleanOr("link", true));
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && linkOn.get();
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Nexus.DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Nexus.DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("nx", settings());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("nx").ifPresent(this::readSettings);
    }

    // ------------------------------------------------------------------ tests

    /** GameTests: run one second's work now. */
    public void secondForTest() {
        if (level instanceof ServerLevel sl) second(sl.getServer());
    }

    /** GameTests: the owner without a player entity. */
    public void ownerForTest(UUID id, String name) {
        owner.set(id);
        ownerName.set(name);
    }
}
