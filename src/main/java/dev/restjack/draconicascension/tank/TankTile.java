package dev.restjack.draconicascension.tank;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.ui.AlertSender;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.XpTanks;
import dev.restjack.draconicascension.vault.RiftRemote;
import dev.restjack.draconicascension.vault.VaultCardItem;
import dev.restjack.draconicascension.vault.VaultCards;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultKitItem;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Rift Tank (#11). Every tank with the same three colours, scope and tier shares one store of fluids on the server
 * ({@link TankChannels}); Drake and Wyvern channels also share a dimension. The block keeps its colours, scope, sides
 * (Off / In / Out / Both with a rate each, #8), tank mode (#18, #20), comparator target (#5), card slots (Push / Pull,
 * Void, Remote Range, Fluid Filter), the bucket slots and the upgrade slot (#6), and an energy buffer for the Push / Pull
 * card and the other-dimension cost (#16). The channel holds the fluids, the slot locks and overflow modes (#1, #2), the
 * liquid XP (#11), the Spill target, the alert (#14) and the level history (#17).
 * <p>
 * Pipes act as the tank's owner: a Team tank whose owner left the team stops its pipes. A null side reads a Public tank
 * only and never moves fluid. A side set Off or In of a Personal or Team tank shows its slots as empty (#677).
 */
public class TankTile extends TileBCore implements MenuProvider, IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener,
        dev.restjack.draconicascension.team.Owned {
    public static final int SLOT_IN = 0, SLOT_OUT = 1, SLOT_UPGRADE = 2, SLOT_CARD = 3, SLOTS = 7;
    /** Client to server: one JSON action (the screen). */
    public static final int PKT_ACT = 50;
    /** Server to client: the screen's view, built for that player ({@link #view}). */
    public static final int PKT_VIEW = 51;
    public static final int PUBLIC = 0, TEAM = 1, PERSONAL = 2;

    private final int tier;
    public final ManagedItemHandler items = new ManagedItemHandler(this, SLOTS);
    public final OPStorage opStorage;
    public final MachineOwner owner = new MachineOwner();
    /** Look for the renderer and Jade (fluid shown, fill, colours, linked, nearby tanks on the channel). */
    public final ManagedString look = register(new ManagedString("look", "", DataFlags.SYNC_TILE));
    /**
     * #462: the look's fill (band heights, ripple, percent, slots used), sent apart from {@link #look} because it moves
     * while the contents change; {@link #lookJson} puts the two together. Not saved.
     */
    public final ManagedString fill = register(new ManagedString("fill", "", DataFlags.SYNC_TILE, DataFlags.DONT_DIRTY));
    /**
     * The screen's copy of everything, on the client. Each player with the screen open gets their own ({@link #PKT_VIEW}):
     * the channel's contents only for a player who may use the channel.
     */
    public final ManagedString view = register(new ManagedString("view", "{}", DataFlags.NONE));

    private final int[] colours = {-1, -1, -1};
    private int scope = PERSONAL;
    private @Nullable UUID keyOwner;
    /** World sides 0..5 (Direction index): mode and mB per tick. */
    private final int[] sides = new int[6], rates = new int[6];
    /** {@code show}: the fluid slot this tank shows (1..n), 0 = the fullest (#11 follow-up). */
    private int tankMode = TankLogic.NORMAL, cmpTarget, show, unit = TankLogic.UNIT_B;
    /** Per world side: the one fluid that side moves ("" = any). */
    private final String[] sideFluid = {"", "", "", "", "", ""};
    private boolean slosh = true, beam = true;
    /** #24: the channel's mB at the last look, and until when the surface ripples after it changed. */
    private long lastTotal = -1, rippleUntil;

    private @Nullable String joined;
    private int lastComparator = -1;
    /** Players with the screen open, each with the view last sent to them. */
    private final java.util.Map<ServerPlayer, String> viewers = new java.util.LinkedHashMap<>();
    private long[] lastAmounts = new long[0];
    private String lastMsg = "";
    private boolean upgrading;
    private final Handler[] handlers = new Handler[7];
    private final EnergyJournal energyJournal = new EnergyJournal();

    public TankTile(BlockPos pos, BlockState state) {
        super(Tanks.TILE.get(), pos, state);
        tier = state.getBlock() instanceof TankBlock b ? b.tier : 0;
        long buf = tuning().buffer()[tier];
        opStorage = new OPStorage(this, buf, buf, 0);
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        java.util.Arrays.fill(sides, TankLogic.IN);
        java.util.Arrays.fill(rates, 1000);
        setClientSidePacketHandler(PKT_VIEW, in -> view.set(in.readString()));
    }

    public int tier() {
        return tier;
    }

    public TankLogic.Tuning tuning() {
        return TankConfig.tuning();
    }

    // ------------------------------------------------------------------ slots

    private boolean canHold(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (slot == SLOT_IN) return true;
        if (slot == SLOT_OUT) return false;
        if (slot == SLOT_UPGRADE) return stack.getItem() instanceof VaultKitItem k && k.tier() == tier + 1;
        int i = slot - SLOT_CARD;
        if (!TankLogic.cardSlotOpen(tuning(), tier, i)) return false;
        String kind = cardKind(stack);
        if (kind == null) return false;
        for (int j = 0; j < 4; j++) if (j != i && kind.equals(cardKind(items.getStackInSlot(SLOT_CARD + j)))) return false;
        return true;
    }

    /**
     * #259: the upgrade or card slot {@code slot} can be used: the tier has it, or it still holds an item. The menu turns the
     * others off and the screen draws them locked.
     */
    public boolean slotUsable(int slot) {
        boolean open = slot == SLOT_UPGRADE ? TankLogic.upgradeSlotOpen(tier) : TankLogic.cardSlotOpen(tuning(), tier, slot - SLOT_CARD);
        return TankLogic.slotShown(open, !items.getStackInSlot(slot).isEmpty());
    }

    /** "push", "void", "range", "filter", or null when the stack is not a card a tank takes. */
    public static @Nullable String cardKind(ItemStack stack) {
        if (stack.getItem() instanceof TankFilterCard) return "filter";
        VaultCards.Card c = VaultCardItem.card(stack);
        if (c == null) return null;
        return switch (c.kind()) {
            case PUSH_PULL -> "push";
            case VOID -> "void";
            case REMOTE_RANGE -> "range";
            default -> null;
        };
    }

    public boolean hasCard(String kind) {
        return card(kind) != null;
    }

    private @Nullable ItemStack card(String kind) {
        for (int j = 0; j < Math.min(4, tuning().cardSlots()[tier]); j++) {
            ItemStack s = items.getStackInSlot(SLOT_CARD + j);
            if (kind.equals(cardKind(s))) return s;
        }
        return null;
    }

    private int cardSlot(String kind) {
        for (int j = 0; j < 4; j++) if (kind.equals(cardKind(items.getStackInSlot(SLOT_CARD + j)))) return SLOT_CARD + j;
        return -1;
    }

    /** May pipes and Push / Pull put this fluid in (the Fluid Filter Card, #13)? */
    /** A side's own fluid choice (Ctrl-click in the Sides view); null side (player, look) = any. */
    boolean sideAllows(@Nullable Direction side, FluidResource r) {
        if (side == null) return true;
        String want = sideFluid[side.get3DDataValue()];
        return want.isEmpty() || want.equals(BuiltInRegistries.FLUID.getKey(r.getFluid()).toString());
    }

    public boolean filterAllows(FluidResource r) {
        ItemStack f = card("filter");
        return f == null || TankFilterCard.allows(f, r);
    }

    // ------------------------------------------------------------------ channel

    /** The channel's key, or null while a colour is unset (the tank is not linked). */
    public @Nullable String channelKey() {
        if (level == null || colours[0] < 0 || colours[1] < 0 || colours[2] < 0) return null;
        VaultKey k = vaultKey();
        if (k == null) return null;
        String s = k.asString();
        return tuning().crosses(tier) ? s : s + "@" + level.dimension().identifier();
    }

    /** The tank's key as a Vault key (the same colours open the same-coloured Vault, #10). */
    public @Nullable VaultKey vaultKey() {
        if (colours[0] < 0 || colours[1] < 0 || colours[2] < 0) return null;
        VaultKey.Scope sc = VaultKey.Scope.of(scope);
        if (sc != VaultKey.Scope.PUBLIC && keyOwner == null) return null;
        return new VaultKey(sc, keyOwner, colours[0], colours[1], colours[2], VaultLogic.tier(tier));
    }

    /** "Red Red Blue" (or "Not linked"). */
    public String channelName() {
        if (colours[0] < 0 || colours[1] < 0 || colours[2] < 0) return Component.translatable("screen.draconicascension.rift_tank.not_linked").getString();
        StringBuilder b = new StringBuilder();
        for (int c : colours) b.append(b.isEmpty() ? "" : " ").append(Component.translatable("color.minecraft." + net.minecraft.world.item.DyeColor.byId(c).getName()).getString());
        return b.toString();
    }

    public @Nullable TankChannels.Channel channel() {
        String k = channelKey();
        if (k == null || !(level instanceof ServerLevel sl)) return null;
        return TankChannels.get(sl.getServer()).channel(k, tier, tuning());
    }

    private @Nullable TankChannels.Channel spillChannel(TankChannels.Channel ch) {
        if (ch.spill == null || !(level instanceof ServerLevel sl)) return null;
        VaultKey k = vaultKey();
        if (k == null) return null;
        String s = new VaultKey(k.scope(), k.owner(), ch.spill[0], ch.spill[1], ch.spill[2], k.tier()).asString();
        if (!tuning().crosses(tier)) s += "@" + level.dimension().identifier();
        if (s.equals(ch.key)) return null;
        return TankChannels.get(sl.getServer()).channel(s, tier, tuning());
    }

    private String memberId() {
        return level.dimension().identifier() + "|" + worldPosition.getX() + "|" + worldPosition.getY() + "|" + worldPosition.getZ();
    }

    /** Joins the channel of the current key (leaving the old one), and sets the channel's home dimension. */
    private void join() {
        if (!(level instanceof ServerLevel sl)) return;
        String k = channelKey();
        if (java.util.Objects.equals(k, joined)) return;
        TankChannels data = TankChannels.get(sl.getServer());
        if (joined != null) {
            TankChannels.Channel old = data.find(joined);
            if (old != null && old.members.remove(memberId())) old.changed();
            forget(sl, data, old);
        }
        joined = k;
        if (k != null) {
            TankChannels.Channel ch = data.channel(k, tier, tuning());
            if (ch.home.isEmpty()) ch.home = level.dimension().identifier().toString();
            if (ch.members.add(memberId())) ch.changed();
        }
        for (int i = 0; i < handlers.length; i++) handlers[i] = null;
        invalidateCapabilities();
    }

    private void leave() {
        if (!(level instanceof ServerLevel sl) || joined == null) return;
        TankChannels data = TankChannels.get(sl.getServer());
        TankChannels.Channel old = data.find(joined);
        if (old != null && old.members.remove(memberId())) old.changed();
        forget(sl, data, old);
        joined = null;
    }

    /** #449: a channel left with nothing on it goes from the save, and so do Vault Tablet pairs naming it. */
    private static void forget(ServerLevel sl, TankChannels data, TankChannels.@Nullable Channel old) {
        if (data.forgetIfUnused(old)) dev.restjack.draconicascension.vault.RiftTabletData.get(sl.getServer()).forgetChannel(old.id);
    }

    /** Away from the channel's home dimension: each mB costs OP (#16). */
    public boolean away(TankChannels.Channel ch) {
        return tuning().crosses(tier) && level != null && !ch.home.isEmpty() && !ch.home.equals(level.dimension().identifier().toString())
                && !nexusLinked(); // #12: a Rift Nexus link makes every dimension home
    }

    /** #12: a Chaotic Rift Nexus links this tank's channel (its key's owner or team; a Public tank by the tank's owner). */
    public boolean nexusLinked() {
        if (!(level instanceof ServerLevel sl)) return false;
        VaultKey k = vaultKey();
        return k != null && dev.restjack.draconicascension.nexus.NexusLinks.coversKey(sl.getServer(), k, owner.get());
    }

    // ------------------------------------------------------------------ access

    public static boolean mayUse(ServerPlayer p, String key) {
        VaultKey k = VaultKey.parse(key.contains("@") ? key.substring(0, key.indexOf('@')) : key);
        return k != null && VaultNetwork.mayUse(p, k);
    }

    public boolean mayUseChannel(ServerPlayer p) {
        VaultKey k = vaultKey();
        return k != null && VaultNetwork.mayUse(p, k);
    }

    /** #677: a computer reads the channel's fluids: a Public tank, or one with a side set Out or Both. */
    public boolean computerReads() {
        return VaultLogic.computerReads(scope == PUBLIC, sides);
    }

    /** Pipes act as the owner (a Team tank whose owner left the team stops). */
    public boolean ownerOk() {
        VaultKey k = vaultKey();
        if (k == null || !(level instanceof ServerLevel sl)) return false;
        return VaultNetwork.ownerMayUse(sl.getServer(), owner.get(), k);
    }

    @Override
    public @Nullable UUID accessOwner() {
        return owner.get();
    }

    @Override
    public String accessOwnerName() {
        return owner.name();
    }

    // ------------------------------------------------------------------ moving fluid

    /** Energy taken for the other-dimension cost and Push / Pull, rolled back with a transaction. */
    private final class EnergyJournal extends SnapshotJournal<Long> {
        private TankChannels.Channel at;

        void spend(TankChannels.Channel ch, long op, TransactionContext tx) {
            if (op <= 0) return;
            at = ch;
            updateSnapshots(tx);
            ch.op = Math.max(0, ch.op - op);
        }

        @Override
        protected Long createSnapshot() {
            return at == null ? 0L : at.op;
        }

        @Override
        protected void revertToSnapshot(Long s) {
            if (at != null) at.op = s;
        }

        @Override
        protected void onRootCommit(Long original) {
            if (at != null && at.op != original) at.changed(); // #386: no change, no save
        }
    }

    /** The channel's shared power pool: every tank on it pays from it, any tank on it can fill it. */
    public long poolCap() {
        return Math.max(0, tuning().buffer()[tier]);
    }

    /** Moves this tank's buffered OP (from cables) into the channel pool. */
    private void feed(TankChannels.Channel ch) {
        long move = Math.min(opStorage.getOPStored(), poolCap() - ch.op);
        if (move <= 0) return;
        opStorage.modifyEnergyStored(-move);
        ch.op += move;
        ch.changed();
        setChanged();
    }

    /**
     * Puts up to {@code amount} of {@code r} into the channel (into {@code slot}, or where it goes when -1). Liquid XP
     * goes to the channel's XP. A full slot then does its overflow: Stop, Void (taken and destroyed) or Spill (into
     * the Spill channel). {@code pipe}: the Void card destroys what the filter refuses or what does not fit. Returns
     * what was taken.
     */
    static long fill(TankChannels.Channel ch, @Nullable TankChannels.Channel spill, FluidResource r, long amount, int slot, boolean voidCard,
                     TransactionContext tx) {
        if (r.isEmpty() || amount <= 0) return 0;
        if (XpTanks.isXp(r)) {
            long points = Math.min(amount / TankLogic.MB_PER_POINT, Math.max(0, TankLogic.xpCap(TankConfig.tuning(), ch.tier) - ch.xp));
            if (points <= 0) return 0;
            ch.journal.touch(tx);
            ch.xp += points;
            return points * TankLogic.MB_PER_POINT;
        }
        int target = slot >= 0 ? slot : ch.store.target(r);
        long in = ch.store.fill(target, r, amount, true);
        long rest = amount - in;
        int of = target >= 0 ? ch.store.slot(target).overflow : TankLogic.STOP;
        ch.journal.touch(tx);
        if (in > 0) ch.store.fill(target, r, in, false);
        if (rest <= 0) return in;
        if (of == TankLogic.VOID || voidCard) return amount; // the rest is destroyed
        if (of == TankLogic.SPILL && spill != null) {
            long s = spill.store.fill(r, rest, true);
            if (s > 0) {
                spill.journal.touch(tx);
                spill.store.fill(r, s, false);
            }
            return in + s;
        }
        return in;
    }

    static long drain(TankChannels.Channel ch, FluidResource r, long amount, int slot, TransactionContext tx) {
        if (amount <= 0) return 0;
        if (XpTanks.isXp(r) && slot < 0 || slot == ch.store.size()) {
            if (!XpTanks.isXp(r)) return 0;
            long points = Math.min(ch.xp, amount / TankLogic.MB_PER_POINT);
            if (points <= 0) return 0;
            ch.journal.touch(tx);
            ch.xp -= points;
            return points * TankLogic.MB_PER_POINT;
        }
        long can = slot >= 0 ? (r.equals(ch.store.slot(slot).fluid) ? ch.store.drain(slot, amount, true) : 0) : ch.store.drain(r, amount, true);
        if (can <= 0) return 0;
        ch.journal.touch(tx);
        return slot >= 0 ? ch.store.drain(slot, can, false) : ch.store.drain(r, can, false);
    }

    /**
     * One view of the channel for a pipe side, the player (buckets, the bucket slots) or a Bucket Card. The XP slot
     * (index = slots) shows when a mod adds liquid XP.
     */
    final class Handler implements ResourceHandler<FluidResource> {
        private final @Nullable Direction side;
        private final boolean player;

        Handler(@Nullable Direction side, boolean player) {
            this.side = side;
            this.player = player;
        }

        private @Nullable TankChannels.Channel ch() {
            if (!player && side == null && scope != PUBLIC) return null;
            if (!player && !ownerOk()) return null;
            return channel();
        }

        private boolean mayIn(FluidResource r) {
            if (player) return true;
            return side != null && TankLogic.mayInsert(sides[side.get3DDataValue()], tankMode) && filterAllows(r) && sideAllows(side, r);
        }

        private boolean mayOut(FluidResource r) {
            return player || side != null && TankLogic.mayExtract(sides[side.get3DDataValue()]) && sideAllows(side, r);
        }

        /** #677: this side shows the channel's fluids (else its slots read as empty, size and capacity only). */
        private boolean shows() {
            return player || side != null && VaultLogic.showsContents(scope == PUBLIC, sides[side.get3DDataValue()]);
        }

        /** mB the energy buffer pays for when away from home; Long.MAX when free. */
        private long affordable(TankChannels.Channel ch) {
            long per = TankLogic.crossCost(tuning(), tier, 1, away(ch));
            return per <= 0 ? Long.MAX_VALUE : ch.op / per;
        }

        private void pay(TankChannels.Channel ch, long mb, TransactionContext tx) {
            energyJournal.spend(ch, TankLogic.crossCost(tuning(), tier, mb, away(ch)), tx);
        }

        @Override
        public int size() {
            TankChannels.Channel ch = ch();
            return ch == null ? 0 : ch.store.size() + (XpTanks.liquid() ? 1 : 0);
        }

        @Override
        public FluidResource getResource(int i) {
            TankChannels.Channel ch = ch();
            if (ch == null || i < 0 || !shows()) return FluidResource.EMPTY;
            if (i == ch.store.size()) return ch.xp > 0 && XpTanks.liquid() ? FluidResource.of(XpTanks.fluid()) : FluidResource.EMPTY;
            if (i > ch.store.size()) return FluidResource.EMPTY;
            var s = ch.store.slot(i);
            return s.raw != null || s.fluid == null || s.amount <= 0 ? FluidResource.EMPTY : s.fluid;
        }

        @Override
        public long getAmountAsLong(int i) {
            TankChannels.Channel ch = ch();
            if (ch == null || i < 0 || !shows()) return 0;
            if (i == ch.store.size()) return ch.xp * TankLogic.MB_PER_POINT;
            if (i > ch.store.size()) return 0;
            var s = ch.store.slot(i);
            return s.raw != null ? 0 : s.amount;
        }

        @Override
        public long getCapacityAsLong(int i, FluidResource r) {
            TankChannels.Channel ch = ch();
            if (ch == null || i < 0) return 0;
            if (i == ch.store.size()) return TankLogic.xpCap(tuning(), tier) * TankLogic.MB_PER_POINT;
            return i < ch.store.size() ? ch.store.capacity() : 0;
        }

        @Override
        public boolean isValid(int i, FluidResource r) {
            TankChannels.Channel ch = ch();
            if (ch == null || side == null && !player || !mayIn(r)) return false;
            if (i == ch.store.size()) return XpTanks.isXp(r);
            return shows() ? ch.store.accepts(i, r) : i >= 0 && i < ch.store.size() && ch.store.target(r) >= 0; // #677: as the insert below
        }

        @Override
        public int insert(int i, FluidResource r, int amount, TransactionContext tx) {
            TankChannels.Channel ch = ch();
            if (ch == null || side == null && !player || r.isEmpty()) return 0;
            if (!mayIn(r)) return !player && hasCard("void") && side != null && TankLogic.mayInsert(sides[side.get3DDataValue()], tankMode) && sideAllows(side, r) ? amount : 0;
            long n = Math.min(amount, affordable(ch));
            // #677: a side that shows empty slots puts fluid where it goes (a pipe can't see which slot holds it)
            int slot = i == ch.store.size() || !shows() ? -1 : i;
            long in = fill(ch, spillChannel(ch), r, n, slot, !player && hasCard("void"), tx);
            pay(ch, in, tx);
            return (int) in;
        }

        @Override
        public int insert(FluidResource r, int amount, TransactionContext tx) {
            return insert(-1, r, amount, tx);
        }

        @Override
        public int extract(int i, FluidResource r, int amount, TransactionContext tx) {
            TankChannels.Channel ch = ch();
            if (ch == null || side == null && !player || r.isEmpty() || !mayOut(r)) return 0;
            long n = Math.min(amount, affordable(ch));
            long out = drain(ch, r, n, i, tx);
            pay(ch, out, tx);
            return (int) out;
        }

        @Override
        public int extract(FluidResource r, int amount, TransactionContext tx) {
            return extract(-1, r, amount, tx);
        }
    }

    /**
     * #499: liquid XP for a machine next to this tank (the Disenchanter), as points: takes ({@code take}) or puts up to
     * {@code points} into the channel's XP through {@code side}, the tank's side that faces the machine. The same rules
     * as a pipe on that side: the owner check, the side set Out or Both to take and In or Both to put (a Drain-only tank
     * takes nothing in), a side kept for another fluid refuses, the channel's XP room, and the OP for a tank away from
     * home. Points, not mB, so it works with no liquid XP mod. Returns the points moved (or that would move).
     */
    public long machineXp(Direction side, long points, boolean take, boolean simulate) {
        if (points <= 0 || side == null || !ownerOk()) return 0;
        TankChannels.Channel ch = channel();
        if (ch == null) return 0;
        int i = side.get3DDataValue();
        if (take ? !TankLogic.mayExtract(sides[i]) : !TankLogic.mayInsert(sides[i], tankMode)) return 0;
        if (!sideFluid[i].isEmpty() && (XpTanks.fluid() == null || !sideAllows(side, FluidResource.of(XpTanks.fluid())))) return 0;
        long n = Math.min(points, take ? ch.xp : Math.max(0, TankLogic.xpCap(tuning(), tier) - ch.xp));
        long per = TankLogic.crossCost(tuning(), tier, TankLogic.MB_PER_POINT, away(ch));
        if (per > 0) n = Math.min(n, ch.op / per);
        if (n <= 0 || simulate) return Math.max(0, n);
        ch.xp += take ? -n : n;
        if (per > 0) ch.op = Math.max(0, ch.op - per * n);
        ch.changed();
        return n;
    }

    /** The Fluid capability: one handler per side (null = the look-only view). */
    public @Nullable ResourceHandler<FluidResource> fluidHandler(@Nullable Direction side) {
        int i = side == null ? 6 : side.get3DDataValue();
        if (handlers[i] == null) handlers[i] = new Handler(side, false);
        return handlers[i];
    }

    private Handler playerHandler() {
        return new Handler(null, true);
    }

    /** A Bucket Card's access to a channel (no tank needed: plain player access; the card pays its own other-dimension cost, #678). */
    public record CardAccess(TankChannels.Channel channel, ResourceHandler<FluidResource> handler) {}

    public static ResourceHandler<FluidResource> channelHandler(TankChannels.Channel ch, ServerLevel level) {
        return new ResourceHandler<>() {
            @Override public int size() { return ch.store.size(); }
            @Override public FluidResource getResource(int i) {
                var s = ch.store.slot(i);
                return s.raw != null || s.fluid == null || s.amount <= 0 ? FluidResource.EMPTY : s.fluid;
            }
            @Override public long getAmountAsLong(int i) { return ch.store.slot(i).raw != null ? 0 : ch.store.slot(i).amount; }
            @Override public long getCapacityAsLong(int i, FluidResource r) { return ch.store.capacity(); }
            @Override public boolean isValid(int i, FluidResource r) { return ch.store.accepts(i, r); }
            @Override public int insert(int i, FluidResource r, int amount, TransactionContext tx) { return (int) fill(ch, null, r, amount, i, false, tx); }
            @Override public int insert(FluidResource r, int amount, TransactionContext tx) { return (int) fill(ch, null, r, amount, -1, false, tx); }
            @Override public int extract(int i, FluidResource r, int amount, TransactionContext tx) { return (int) drain(ch, r, amount, i, tx); }
            @Override public int extract(FluidResource r, int amount, TransactionContext tx) { return (int) drain(ch, r, amount, -1, tx); }
        };
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        items.loadPending();
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long now = level.getGameTime();
        TankLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (onInterval(20) || joined == null && channelKey() != null) join();
        TankChannels.Channel ch = channel();
        if (ch != null) {
            feed(ch);
            boolean ok = ownerOk(); // the bucket slots, the upgrade slot and Cauldron mode act as the owner, like pipes
            if (ok && onInterval(5)) buckets(ch);
            if (ok && onInterval(10)) {
                upgrade(ch);
                if (isRemoved()) return; // #676: upgraded; looking the channel up again would make the old one anew
            }
            if (onInterval(u.pushInterval()) && hasCard("push") && ownerOk()) pushPull(ch, u);
            if (ok && onInterval(20) && tankMode == TankLogic.CAULDRON) cauldron(ch);
            if (onInterval(20) && hasCard("range")) ch.rangeSeen = now;
            if (now - ch.sampledAt >= TankLogic.SAMPLE_TICKS) {
                ch.sampledAt = now;
                ch.sample();
            }
            if (now - ch.alertAt >= 100) {
                ch.alertAt = now;
                alert(sl, ch);
            }
        }
        if (onInterval(20)) updateLook(ch);
        if (onInterval(10)) {
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
        if (!viewers.isEmpty() && onInterval(5)) sendViews(ch);
    }

    /** The bucket In slot: a full container is emptied into the channel, an empty one filled from the picked slot; the result goes Out. */
    private void buckets(TankChannels.Channel ch) {
        ItemStack in = items.getStackInSlot(SLOT_IN);
        if (in.isEmpty()) return;
        ItemStack out = items.getStackInSlot(SLOT_OUT);
        ItemStack one = in.copyWithCount(1);
        NonNullList<ItemStack> list = NonNullList.withSize(1, one);
        ItemStacksResourceHandler h = new ItemStacksResourceHandler(list);
        ResourceHandler<FluidResource> cap = ItemAccess.forHandlerIndexStrict(h, 0).getCapability(Capabilities.Fluid.ITEM);
        if (cap == null) return;
        Handler tank = playerHandler();
        int moved;
        try (Transaction tx = Transaction.openRoot()) {
            moved = ResourceHandlerUtil.move(cap, tank, r -> true, Integer.MAX_VALUE, tx);
            if (moved <= 0) {
                FluidResource want = pickedFluid(ch);
                if (want != null) moved = ResourceHandlerUtil.move(tank, cap, r -> r.equals(want), Integer.MAX_VALUE, tx);
            }
            ItemStack result = h.getResource(0).toStack(h.getAmountAsInt(0));
            boolean fits = out.isEmpty() || ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
            if (moved <= 0 || !fits) return;
            tx.commit();
            items.setStackInSlot(SLOT_IN, in.copyWithCount(in.getCount() - 1));
            if (!result.isEmpty()) items.setStackInSlot(SLOT_OUT, out.isEmpty() ? result : out.copyWithCount(out.getCount() + result.getCount()));
        }
        if (slosh) level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.3F, 1.1F);
    }

    private int pick;

    private @Nullable FluidResource pickedFluid(TankChannels.Channel ch) {
        if (pick >= 0 && pick < ch.store.size()) {
            var s = ch.store.slot(pick);
            if (s.raw == null && s.fluid != null && s.amount > 0) return s.fluid;
        }
        for (int i = 0; i < ch.store.size(); i++) {
            var s = ch.store.slot(i);
            if (s.raw == null && s.fluid != null && s.amount > 0) return s.fluid;
        }
        return null;
    }

    /** The upgrade slot (#6): a Vault Upgrade Kit of the next tier moves the channel's fluids up a tier and swaps the block. */
    private void upgrade(TankChannels.Channel ch) {
        ItemStack kit = items.getStackInSlot(SLOT_UPGRADE);
        if (kit.isEmpty() || !(kit.getItem() instanceof VaultKitItem k) || k.tier() != tier + 1 || tier >= 3) return;
        if (!(level instanceof ServerLevel sl)) return;
        VaultKey key = vaultKey();
        if (key == null) return;
        TankLogic.Tuning u = tuning();
        String to = key.withTier(tier + 1).asString() + (u.crosses(tier + 1) ? "" : "@" + level.dimension().identifier());
        TankChannels.Channel up = TankChannels.get(sl.getServer()).channel(to, tier + 1, u);
        // #676: the slot settings (locks, overflow, Spill, alert) go along when the higher channel has none of its own
        boolean copy = up != ch && TankLogic.slotSettingsNew(up.store) && up.spill == null && !up.alertOn;
        try (Transaction tx = Transaction.openRoot()) {
            if (copy) up.journal.touch(tx);
            for (int i = 0; i < ch.store.size(); i++) {
                var s = ch.store.slot(i);
                if (s.raw != null) {
                    message("upgrade_raw");
                    return;
                }
                // the setting goes on the same slot, so the fluid below lands where its lock and overflow are
                int at = copy && i < up.store.size() && (s.shown() == null || up.store.accepts(i, s.shown())) ? i : -1;
                if (at >= 0) {
                    if (s.lock != null && up.store.slot(at).lock == null) up.store.slot(at).lock = s.lock;
                    up.store.setOverflow(at, s.overflow);
                }
                if (s.fluid == null || s.amount <= 0) continue;
                FluidResource f = s.fluid;
                long have = s.amount;
                // straight into the store: a slot's Void or Spill must not take what does not fit
                int into = at >= 0 ? at : up.store.target(f);
                if (up.store.fill(into, f, have, true) < have) {
                    message("upgrade_full");
                    return;
                }
                up.journal.touch(tx);
                up.store.fill(into, f, have, false);
                drain(ch, f, have, i, tx);
            }
            if (ch.xp > 0) {
                ch.journal.touch(tx);
                up.journal.touch(tx);
                long cap = TankLogic.xpCap(u, tier + 1);
                if (up.xp + ch.xp > cap) {
                    message("upgrade_full");
                    return;
                }
                up.xp += ch.xp;
                ch.xp = 0;
            }
            tx.commit();
        }
        // #676: the stored OP goes along (up to the new pool's cap; any rest stays on the old channel)
        long op = TankLogic.opMoved(ch.op, up.op, Math.max(0, u.buffer()[tier + 1]));
        if (op > 0) {
            ch.op -= op;
            up.op += op;
        }
        boolean alone = ch.members.size() == 1 && ch.members.contains(memberId());
        if (copy) {
            if (ch.spill != null) up.spill = ch.spill.clone();
            up.alertOn = ch.alertOn;
            up.alertAbove = ch.alertAbove;
            up.alertPct = ch.alertPct;
            up.alertTo = ch.alertTo;
            if (alone) {
                // no other tank uses the old channel: its settings went up, so it is left empty and forgotten below
                for (int i = 0; i < ch.store.size(); i++) {
                    ch.store.slot(i).lock = null;
                    ch.store.setOverflow(i, TankLogic.STOP);
                }
                ch.spill = null;
                ch.alertOn = false;
                ch.alertTo = null;
            }
        }
        ch.changed();
        up.changed();
        CompoundTag saved = settings();
        owner.save(saved);
        CompoundTag inv = items.serializeNBT();
        upgrading = true;
        leave();
        BlockPos pos = worldPosition;
        level.setBlockAndUpdate(pos, Tanks.block(tier + 1).defaultBlockState());
        if (level.getBlockEntity(pos) instanceof TankTile next) {
            next.readSettings(saved);
            next.owner.load(saved);
            next.items.deserializeNBT(inv);
            next.items.setStackInSlot(SLOT_UPGRADE, kit.copyWithCount(kit.getCount() - 1));
            next.setChanged();
        }
        level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    /** Push / Pull card: Out sides push into the block there, In sides pull from it, up to the side's rate; OP per bucket. */
    private void pushPull(TankChannels.Channel ch, TankLogic.Tuning u) {
        int interval = u.pushInterval();
        for (Direction d : Direction.values()) {
            int mode = sides[d.get3DDataValue()];
            if (mode == TankLogic.OFF) continue;
            BlockPos at = worldPosition.relative(d);
            if (!level.isLoaded(at)) continue;
            if (level.getBlockEntity(at) instanceof TankTile other && java.util.Objects.equals(other.channelKey(), channelKey())) continue;
            ResourceHandler<FluidResource> next = level.getCapability(Capabilities.Fluid.BLOCK, at, d.getOpposite());
            if (next == null) continue;
            int max = (int) Math.min(Integer.MAX_VALUE, (long) TankLogic.rate(rates[d.get3DDataValue()], u.maxRate()[tier]) * interval);
            long canPay = u.opPerBucket() <= 0 ? Long.MAX_VALUE : ch.op * 1000 / u.opPerBucket();
            max = (int) Math.min(max, canPay);
            if (max <= 0) continue;
            Handler mine = (Handler) fluidHandler(d);
            try (Transaction tx = Transaction.openRoot()) {
                int moved = 0;
                if (TankLogic.mayExtract(mode)) moved += ResourceHandlerUtil.move(mine, next, r -> true, max, tx);
                if (TankLogic.mayInsert(mode, tankMode) && moved < max) moved += ResourceHandlerUtil.move(next, mine, this::filterAllows, max - moved, tx);
                if (moved > 0) {
                    energyJournal.spend(ch, TankLogic.pushCost(u, moved), tx);
                    tx.commit();
                }
            }
        }
    }

    /** Cauldron mode (#20): fills the cauldron below with water or lava from the channel, paying the other-dimension cost (#678). */
    private void cauldron(TankChannels.Channel ch) {
        BlockPos below = worldPosition.below();
        BlockState st = level.getBlockState(below);
        FluidResource water = FluidResource.of(Fluids.WATER), lava = FluidResource.of(Fluids.LAVA);
        long cost;
        if (st.is(Blocks.CAULDRON)) {
            cost = TankLogic.crossCost(tuning(), tier, 1000, away(ch));
            if (!TankLogic.affords(ch.op, cost)) return;
            if (ch.store.drain(water, 1000, true) >= 1000) {
                ch.store.drain(water, 1000, false);
                level.setBlockAndUpdate(below, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            } else if (ch.store.drain(lava, 1000, true) >= 1000) {
                ch.store.drain(lava, 1000, false);
                level.setBlockAndUpdate(below, Blocks.LAVA_CAULDRON.defaultBlockState());
            } else return;
        } else if (st.is(Blocks.WATER_CAULDRON) && st.getValue(LayeredCauldronBlock.LEVEL) < 3 && ch.store.drain(water, 334, true) >= 334
                && TankLogic.affords(ch.op, cost = TankLogic.crossCost(tuning(), tier, 334, away(ch)))) {
            ch.store.drain(water, 334, false);
            level.setBlockAndUpdate(below, st.setValue(LayeredCauldronBlock.LEVEL, st.getValue(LayeredCauldronBlock.LEVEL) + 1));
        } else return;
        if (cost > 0) ch.op = Math.max(0, ch.op - cost);
        ch.changed();
        if (slosh) level.playSound(null, below, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.3F, 1F);
    }

    /** Ward alert (#14): once when the channel's level passes the set mark, to whoever turned it on. */
    private void alert(ServerLevel sl, TankChannels.Channel ch) {
        if (!ch.alertOn || ch.alertTo == null) return;
        int pct = TankLogic.percent(ch.store.used(), ch.store.total());
        if (!ch.edge.check(TankLogic.alertBad(ch.alertAbove, ch.alertPct, pct), TankLogic.alertClear(ch.alertAbove, ch.alertPct, pct), sl.getGameTime())) return;
        AlertSender.send(sl.getServer(), ch.alertTo, Alerts.DEFAULT, getBlockState().getBlock().getName(),
                Component.translatable("msg.draconicascension.rift_tank.alert_at", channelName()),
                Component.translatable(ch.alertAbove ? "msg.draconicascension.rift_tank.alert_above" : "msg.draconicascension.rift_tank.alert_below",
                        ch.alertPct, pct));
    }

    public int comparator() {
        TankChannels.Channel ch = level instanceof ServerLevel ? channel() : null;
        if (ch == null) return 0;
        if (cmpTarget > 0 && cmpTarget <= ch.store.size()) {
            var s = ch.store.slot(cmpTarget - 1);
            return TankLogic.comparator(s.raw != null ? 0 : s.amount, ch.store.capacity());
        }
        return TankLogic.comparator(ch.store.used(), ch.store.total());
    }

    // ------------------------------------------------------------------ look (renderer, Jade)

    private String mergedLook = "", mergedOf = "", mergedFill = "";

    /** #462: the whole look JSON (look and fill put together), for the renderer and Jade; kept until either changes. */
    public String lookJson() {
        String l = look.get(), f = fill.get();
        if (!l.equals(mergedOf) || !f.equals(mergedFill)) {
            mergedLook = TankLogic.mergeLook(l, f);
            mergedOf = l;
            mergedFill = f;
        }
        return mergedLook;
    }

    private void updateLook(@Nullable TankChannels.Channel ch) {
        JsonObject o = new JsonObject();
        JsonArray k = new JsonArray();
        for (int c : colours) k.add(c);
        o.add("k", k);
        o.addProperty("l", ch != null);
        int light = 0;
        if (ch != null) {
            // #11: every fluid as a band, heaviest at the bottom, each as tall as its share of the whole tank;
            // the Show button picks one slot instead (its band as tall as that slot is full)
            JsonArray ly = new JsonArray();
            java.util.List<Integer> idx = new java.util.ArrayList<>();
            if (show > 0 && show <= ch.store.size()) idx.add(show - 1);
            else for (int i = 0; i < ch.store.size(); i++) idx.add(i);
            idx.removeIf(i -> {
                var s = ch.store.slot(i);
                return s.raw != null || s.fluid == null || s.amount <= 0;
            });
            idx.sort(java.util.Comparator.comparingInt((Integer i) -> ch.store.slot(i).fluid.getFluidType().getDensity()).reversed());
            long whole = show > 0 ? ch.store.capacity() : ch.store.total();
            for (int i : idx) {
                var s = ch.store.slot(i);
                JsonObject b = new JsonObject();
                b.addProperty("f", BuiltInRegistries.FLUID.getKey(s.fluid.getFluid()).toString());
                b.addProperty("h", whole <= 0 ? 0 : (int) Math.min(1000, s.amount * 1000 / whole));
                ly.add(b);
                light = Math.max(light, s.fluid.getFluidType().getLightLevel());
            }
            o.add("ly", ly);
            long used = ch.store.used();
            if (lastTotal >= 0 && used != lastTotal) rippleUntil = level.getGameTime() + 60;
            lastTotal = used;
            o.addProperty("rip", level.getGameTime() < rippleUntil);
            o.addProperty("n", channelName());
            o.addProperty("pct", TankLogic.percent(ch.store.used(), ch.store.total()));
            o.addProperty("cap", ch.store.capacity());
            o.addProperty("used", ch.store.size() - (int) java.util.stream.IntStream.range(0, ch.store.size()).filter(i -> ch.store.slot(i).fluid == null).count());
            o.addProperty("slots", ch.store.size());
            // #28: nearby tanks on the channel, for the Tablet beam
            JsonArray peers = new JsonArray();
            String dim = level.dimension().identifier().toString();
            for (String m : ch.members) {
                String[] p = m.split("\\|");
                if (p.length != 4 || !p[0].equals(dim)) continue;
                try {
                    int x = Integer.parseInt(p[1]) - worldPosition.getX(), y = Integer.parseInt(p[2]) - worldPosition.getY(), z = Integer.parseInt(p[3]) - worldPosition.getZ();
                    if ((x | y | z) == 0 || Math.abs(x) > 48 || Math.abs(y) > 48 || Math.abs(z) > 48) continue;
                    JsonArray a = new JsonArray();
                    a.add(x);
                    a.add(y);
                    a.add(z);
                    peers.add(a);
                } catch (NumberFormatException ignored) {
                }
                if (peers.size() >= 8) break;
            }
            o.add("peers", peers);
        }
        o.addProperty("st", status(ch));
        o.addProperty("beam", beam);
        o.addProperty("t", tier);
        String[] parts = TankLogic.splitLook(o); // #462: the fill goes apart from the rest
        if (!parts[0].equals(look.get())) look.set(parts[0]);
        if (!parts[1].equals(fill.get())) fill.set(parts[1]);
        BlockState bs = getBlockState();
        if (bs.hasProperty(TankBlock.LIGHT) && bs.getValue(TankBlock.LIGHT) != Math.clamp(light, 0, 15)) {
            level.setBlock(worldPosition, bs.setValue(TankBlock.LIGHT, Math.clamp(light, 0, 15)), 3);
        }
    }

    public int status(@Nullable TankChannels.Channel ch) {
        boolean needs = hasCard("push") || ch != null && away(ch);
        boolean power = ch != null && ch.op > 0;
        return TankLogic.status(true, ch != null, ch == null || ownerOk(), needs, power, ch != null && ch.store.full());
    }

    // ------------------------------------------------------------------ the screen's view

    void opened(ServerPlayer p) {
        viewers.put(p, "");
        if (level instanceof ServerLevel) sendViews(channel());
    }

    void closed(ServerPlayer p) {
        viewers.remove(p);
    }

    /**
     * Sends each player with the screen open their view, when it changed: with the channel's contents for a player who
     * may use the channel (while the owner's key holds), without them for anyone else. Each kind is built once.
     */
    private void sendViews(TankChannels.@Nullable Channel linked) {
        boolean ok = linked != null && ownerOk();
        String with = null, without = null;
        for (var e : viewers.entrySet()) {
            ServerPlayer p = e.getKey();
            String v;
            if (ok && mayUseChannel(p)) v = with != null ? with : (with = buildView(linked, linked));
            else v = without != null ? without : (without = buildView(linked, null));
            if (v.equals(e.getValue())) continue;
            e.setValue(v);
            if (!(p instanceof net.neoforged.neoforge.common.util.FakePlayer)) sendPacketToClient(p, out -> out.writeString(v), PKT_VIEW);
        }
        lastMsg = ""; // shown once
    }

    /** The view last sent to {@code p} ("{}" when they have no screen open). */
    String viewFor(ServerPlayer p) {
        String v = viewers.get(p);
        return v == null || v.isEmpty() ? "{}" : v;
    }

    /** {@code ch}: the channel to show, or null for a player who may not see it. */
    private String buildView(TankChannels.@Nullable Channel linked, TankChannels.@Nullable Channel ch) {
        TankLogic.Tuning u = tuning();
        JsonObject o = new JsonObject();
        JsonArray k = new JsonArray();
        for (int c : colours) k.add(c);
        o.add("key", k);
        o.addProperty("sc", scope);
        o.addProperty("tier", tier);
        o.addProperty("own", owner.name());
        o.addProperty("name", channelName());
        o.addProperty("lk", linked != null);
        o.addProperty("st", status(linked));
        if (linked != null && ch == null) o.addProperty("na", true);
        o.addProperty("op", ch != null ? ch.op : opStorage.getOPStored());
        o.addProperty("opcap", ch != null ? poolCap() : opStorage.getMaxOPStored());
        o.addProperty("mode", tankMode);
        o.addProperty("cmp", cmpTarget);
        o.addProperty("show", show);
        o.addProperty("sig", comparator());
        o.addProperty("unit", unit);
        o.addProperty("pick", pick);
        o.addProperty("slosh", slosh);
        o.addProperty("beam", beam);
        o.addProperty("crosses", u.crosses(tier));
        o.addProperty("cost", Math.max(0, u.crossCost()[tier]));
        o.addProperty("cards", u.cardSlots()[tier]);
        o.addProperty("maxrate", u.maxRate()[tier]);
        o.addProperty("msg", lastMsg);
        JsonArray sd = new JsonArray(), rt = new JsonArray();
        for (int i = 0; i < 6; i++) {
            sd.add(sides[i]);
            rt.add(TankLogic.rate(rates[i], u.maxRate()[tier]));
        }
        o.add("sides", sd);
        o.add("rates", rt);
        JsonArray sf = new JsonArray();
        for (String f : sideFluid) sf.add(f);
        o.add("sfl", sf);
        JsonArray kinds = new JsonArray();
        for (int j = 0; j < 4; j++) {
            String c = cardKind(items.getStackInSlot(SLOT_CARD + j));
            kinds.add(c == null ? "" : c);
        }
        o.add("kinds", kinds);
        ItemStack f = card("filter");
        if (f != null) {
            JsonObject fo = new JsonObject();
            fo.addProperty("allow", TankFilterCard.allowList(f));
            JsonArray l = new JsonArray();
            for (String e : TankFilterCard.entries(f)) l.add(e);
            fo.add("list", l);
            o.add("filter", fo);
        }
        if (ch != null) {
            o.addProperty("cap", ch.store.capacity());
            o.addProperty("away", away(ch));
            o.addProperty("home", ch.home);
            o.addProperty("members", ch.members.size());
            o.addProperty("xp", ch.xp);
            o.addProperty("xpcap", TankLogic.xpCap(u, tier));
            o.addProperty("xpl", XpTanks.liquid());
            if (lastAmounts.length != ch.store.size()) lastAmounts = new long[ch.store.size()];
            JsonArray slots = new JsonArray();
            for (int i = 0; i < ch.store.size(); i++) {
                var s = ch.store.slot(i);
                JsonObject r = new JsonObject();
                if (s.raw != null) r.addProperty("raw", true);
                if (s.fluid != null && s.amount > 0) r.addProperty("f", BuiltInRegistries.FLUID.getKey(s.fluid.getFluid()).toString());
                r.addProperty("a", s.raw != null ? 0 : s.amount);
                if (s.lock != null) r.addProperty("lk", BuiltInRegistries.FLUID.getKey(s.lock.getFluid()).toString());
                r.addProperty("of", s.overflow);
                long a = s.raw != null ? 0 : s.amount;
                r.addProperty("r", (a - lastAmounts[i]) / 5);
                lastAmounts[i] = a;
                slots.add(r);
            }
            o.add("slots", slots);
            if (ch.spill != null) {
                JsonArray sp = new JsonArray();
                for (int c : ch.spill) sp.add(c);
                o.add("spill", sp);
            }
            o.addProperty("al", ch.alertOn);
            o.addProperty("ab", ch.alertAbove);
            o.addProperty("apct", ch.alertPct);
            JsonArray hist = new JsonArray();
            for (int i = 0; i < ch.history.length; i++) {
                JsonArray row = new JsonArray();
                for (int j = 0; j < TankLogic.SAMPLES; j++) row.add(ch.history[i][(ch.histAt + j) % TankLogic.SAMPLES]);
                hist.add(row);
            }
            o.add("hist", hist);
        }
        return o.toString();
    }

    private void message(String key) {
        lastMsg = key;
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        // #4: a bucket or any fluid container on the block fills or empties it, no screen needed
        if (!player.isShiftKeyDown() && !(held.getItem() instanceof BucketCard) && FluidUtil.getFirstStackContained(held) != null
                && ItemAccess.forPlayerInteraction(player, hand).getCapability(Capabilities.Fluid.ITEM) != null) {
            TankChannels.Channel ch = channel();
            if (ch == null) {
                Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.not_linked");
                return InteractionResult.CONSUME;
            }
            if (!mayUseChannel(sp)) {
                Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.no_access");
                return InteractionResult.CONSUME;
            }
            if (FluidUtil.interactWithFluidHandler(player, hand, worldPosition, playerHandler())) {
                if (slosh) level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.3F, 0.9F);
                return InteractionResult.CONSUME;
            }
        }
        if (channelKey() != null && !mayUseChannel(sp) && !owner.edit(sp, this::setChanged)) return InteractionResult.CONSUME;
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new TankMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
        if (keyOwner == null && context.getPlayer() != null) keyOwner = context.getPlayer().getUUID();
    }

    /**
     * Placed by a player, after the item's saved settings are read (they are applied after {@link #onTilePlaced}). A
     * Personal or Team key the placer may not use is not kept: the tank starts unlinked on the placer's own Personal key,
     * as a fresh tank does. Its other settings stay.
     */
    void placedBy(ServerPlayer p) {
        VaultKey.Scope sc = VaultKey.Scope.of(scope);
        if (sc == VaultKey.Scope.PUBLIC || keyOwner == null) return;
        if (VaultNetwork.mayUse(p, new VaultKey(sc, keyOwner, 0, 0, 0, VaultLogic.tier(tier)))) return;
        boolean wasLinked = colours[0] >= 0 && colours[1] >= 0 && colours[2] >= 0;
        colours[0] = colours[1] = colours[2] = -1;
        scope = PERSONAL;
        keyOwner = p.getUUID();
        join();
        setChanged();
        if (wasLinked) Feedback.bar(p, Feedback.Kind.NOTICE, "msg.draconicascension.rift_tank.key_reset");
    }

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id != PKT_ACT) {
            super.receivePacketFromClient(data, client, id);
            return;
        }
        String json = data.readString();
        if (json.length() > 2000 || client.distanceToSqr(worldPosition.getCenter()) > 64) return;
        JsonObject m;
        try {
            m = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            return;
        }
        act(client, m);
        sendViews(channel());
    }

    private static int num(JsonObject m, String k) {
        return m.has(k) ? m.get(k).getAsInt() : 0;
    }

    /** One click from the screen. Settings need the owner's rights; the channel's own settings also need channel access. */
    void act(ServerPlayer p, JsonObject m) {
        String a = m.has("a") ? m.get("a").getAsString() : "";
        int i = num(m, "i"), d = num(m, "d") < 0 ? -1 : 1;
        boolean back = d < 0;
        TankChannels.Channel ch = channel();
        lastMsg = "";
        switch (a) {
            case "unit" -> unit = TankLogic.cycle(unit, TankLogic.UNITS, back);
            case "pick" -> pick = Math.max(0, i);
            case "xp" -> {
                if (ch == null || !mayUseChannel(p)) return;
                long cap = TankLogic.xpCap(tuning(), tier);
                int levels = Math.max(0, num(m, "n"));
                int now = (int) Math.min(Integer.MAX_VALUE, ch.xp);
                int after = XpTanks.request(p, num(m, "op"), levels, now, (int) Math.min(Integer.MAX_VALUE, cap));
                if (after != now) {
                    ch.xp = TankLogic.xpAfter(ch.xp, now, after);
                    ch.changed();
                    if (slosh) level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.3F, 1F);
                }
            }
            case "jei" -> {
                if (ch == null || !mayUseChannel(p) || !m.has("f")) return;
                jeiFill(p, ch, m.getAsJsonArray("f"));
            }
            case "vault" -> {
                VaultKey k = vaultKey();
                if (k == null) {
                    Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.not_linked");
                    return;
                }
                BlockPos here = worldPosition;
                RiftRemote.openFromTank(p, k, q -> q.distanceToSqr(here.getCenter()) <= 64 && !isRemoved());
            }
            default -> {
                if (!owner.edit(p, this::setChanged)) return;
                settingAct(p, a, i, d, back, ch, m);
            }
        }
        setChanged();
    }

    /**
     * #11 pick 19, JEI's "+": fills one empty bucket from the player's inventory per bucket of each fluid the recipe
     * needs (rounded up), from this channel. Says how many it filled, or why none.
     */
    private void jeiFill(ServerPlayer p, TankChannels.Channel ch, JsonArray want) {
        int filled = 0;
        String lack = null;
        long cost = TankLogic.crossCost(tuning(), tier, 1000, away(ch)); // #678: each bucket pays the other-dimension cost
        for (var e : want) {
            if (!e.isJsonArray() || e.getAsJsonArray().size() != 2) continue;
            Identifier id = Identifier.tryParse(e.getAsJsonArray().get(0).getAsString());
            long mb = e.getAsJsonArray().get(1).getAsLong();
            var fluid = id == null ? null : BuiltInRegistries.FLUID.getOptional(id).orElse(null);
            if (fluid == null || fluid.getBucket() == net.minecraft.world.item.Items.AIR) continue;
            FluidResource r = FluidResource.of(fluid);
            for (long n = Math.min(36, Math.max(1, (mb + 999) / 1000)); n > 0; n--) {
                int slot = p.getInventory().findSlotMatchingItem(new ItemStack(net.minecraft.world.item.Items.BUCKET));
                if (slot < 0) {
                    lack = "no_bucket";
                    break;
                }
                if (ch.store.drain(r, 1000, true) < 1000) {
                    lack = "no_fluid";
                    break;
                }
                if (!TankLogic.affords(ch.op, cost)) {
                    lack = "no_power";
                    break;
                }
                ch.store.drain(r, 1000, false);
                if (cost > 0) ch.op -= cost;
                p.getInventory().getItem(slot).shrink(1);
                ItemStack full = new ItemStack(fluid.getBucket());
                if (!p.getInventory().add(full)) p.drop(full, false);
                filled++;
            }
        }
        if (filled > 0) {
            ch.changed();
            Feedback.bar(p, Feedback.Kind.DONE, "msg.draconicascension.rift_tank.jei_filled", filled);
            if (slosh) level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.3F, 1F);
        } else Feedback.bar(p, Feedback.Kind.FAIL, "no_bucket".equals(lack) ? "msg.draconicascension.rift_tank.jei_no_bucket"
                : "no_power".equals(lack) ? "msg.draconicascension.rift_tank.jei_no_power" : "msg.draconicascension.rift_tank.jei_no_fluid");
    }

    private void settingAct(ServerPlayer p, String a, int i, int d, boolean back, @Nullable TankChannels.Channel ch, JsonObject m) {
        switch (a) {
            case "col" -> {
                if (i < 0 || i > 2) return;
                colours[i] = colours[i] < 0 ? (back ? 15 : 0) : Math.floorMod(colours[i] + d, 16);
                join();
            }
            case "unlink" -> {
                colours[0] = colours[1] = colours[2] = -1;
                join();
            }
            case "scope" -> {
                int next = TankLogic.cycle(scope, 3, back);
                if (next == TEAM) {
                    var team = RiftTeams.of(p.level().getServer(), owner.get() != null ? owner.get() : p.getUUID());
                    if (team == null) {
                        message("no_team");
                        next = TankLogic.cycle(next, 3, back);
                    } else keyOwner = team.id();
                }
                if (next == PERSONAL) keyOwner = owner.get() != null ? owner.get() : p.getUUID();
                scope = next;
                join();
            }
            case "side" -> {
                if (i < 0 || i > 5) return;
                sides[i] = Math.floorMod(num(m, "v"), 4);
                invalidateCapabilities();
            }
            case "sfluid" -> {
                if (i < 0 || i > 5) return;
                // "" (any), then each fluid on the channel in slot order
                java.util.List<String> opts = new java.util.ArrayList<>(java.util.List.of(""));
                if (ch != null && mayUseChannel(p)) for (int k = 0; k < ch.store.size(); k++) {
                    var s = ch.store.slot(k);
                    FluidResource f = s.shown();
                    if (s.raw != null || f == null) continue;
                    String id = BuiltInRegistries.FLUID.getKey(f.getFluid()).toString();
                    if (!opts.contains(id)) opts.add(id);
                }
                if (!opts.contains(sideFluid[i])) opts.add(sideFluid[i]);
                sideFluid[i] = opts.get(Math.floorMod(opts.indexOf(sideFluid[i]) + d, opts.size()));
                invalidateCapabilities();
            }
            case "rate" -> {
                if (i < 0 || i > 5) return;
                int step = m.has("big") && m.get("big").getAsBoolean() ? TankLogic.RATE_STEP * 4 : TankLogic.RATE_STEP;
                rates[i] = TankLogic.rate(rates[i] + d * step, tuning().maxRate()[tier]);
            }
            case "allsides" -> {
                java.util.Arrays.fill(sides, Math.floorMod(num(m, "v"), 4));
                invalidateCapabilities();
            }
            case "mode" -> {
                tankMode = TankLogic.cycle(tankMode, TankLogic.TANK_MODES, back);
                invalidateCapabilities();
            }
            case "cmp" -> cmpTarget = Math.floorMod(cmpTarget + d, (ch == null ? 0 : ch.store.size()) + 1);
            case "show" -> {
                show = Math.floorMod(show + d, (ch == null ? 0 : ch.store.size()) + 1);
                updateLook(ch);
            }
            case "slosh" -> slosh = !slosh;
            case "beam" -> beam = !beam;
            case "fmode", "fadd", "fdel" -> filterAct(p, a, i);
            default -> {
                if (ch == null || !mayUseChannel(p)) {
                    message("no_access");
                    return;
                }
                channelAct(p, a, i, d, back, ch);
            }
        }
    }

    /** #675: the tanks on {@code ch} whose chunk is loaded (this one included). */
    private java.util.List<TankTile> loadedOn(TankChannels.Channel ch) {
        java.util.List<TankTile> out = new java.util.ArrayList<>();
        out.add(this);
        if (!(level instanceof ServerLevel sl)) return out;
        for (String m : ch.members) {
            String[] p = m.split("\\|");
            if (p.length != 4) continue;
            Identifier dim = Identifier.tryParse(p[0]);
            if (dim == null) continue;
            ServerLevel l = sl.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dim));
            if (l == null) continue;
            try {
                BlockPos at = new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                if (l.isLoaded(at) && l.getBlockEntity(at) instanceof TankTile t && t != this && t.channel() == ch) out.add(t);
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    /** #675: after a Sort, Show, the comparator target and the picked slot name the same fluid as before. */
    void slotsMoved(TankChannels.Channel ch, int[] to) {
        show = TankLogic.movedSlot(show, to, true);
        cmpTarget = TankLogic.movedSlot(cmpTarget, to, true);
        pick = TankLogic.movedSlot(pick, to, false);
        setChanged();
        updateLook(ch);
    }

    private void channelAct(ServerPlayer p, String a, int i, int d, boolean back, TankChannels.Channel ch) {
        switch (a) {
            case "lock" -> {
                if (!ch.store.toggleLock(i)) message("lock_empty");
            }
            case "of" -> {
                if (i < 0 || i >= ch.store.size()) return;
                ch.store.setOverflow(i, TankLogic.cycle(ch.store.slot(i).overflow, TankLogic.OVERFLOWS, back));
            }
            case "sort" -> {
                int[] to = ch.sort();
                // #675: the per-slot settings of every loaded tank on the channel follow their fluid
                for (TankTile t : loadedOn(ch)) t.slotsMoved(ch, to);
            }
            case "spill" -> {
                if (i < 0 || i > 2) return;
                if (ch.spill == null) ch.spill = colours.clone();
                ch.spill[i] = Math.floorMod(ch.spill[i] + d, 16);
            }
            case "spillclear" -> ch.spill = null;
            case "alert" -> {
                ch.alertOn = !ch.alertOn;
                ch.alertTo = p.getUUID();
            }
            case "adir" -> ch.alertAbove = !ch.alertAbove;
            case "apct" -> ch.alertPct = Math.clamp(ch.alertPct + d * 5, 5, 95);
            default -> {
                return;
            }
        }
        ch.changed();
    }

    /** The Fluid Filter Card in a card slot: mode, add the held fluid, remove an entry. */
    private void filterAct(ServerPlayer p, String a, int i) {
        int slot = cardSlot("filter");
        if (slot < 0) {
            message("no_filter");
            return;
        }
        ItemStack card = items.getStackInSlot(slot).copy();
        switch (a) {
            case "fmode" -> TankFilterCard.flip(card);
            case "fdel" -> TankFilterCard.remove(card, i);
            case "fadd" -> {
                var fs = FluidUtil.getFirstStackContained(p.getMainHandItem());
                if (fs == null || fs.isEmpty()) {
                    message("held_no_fluid");
                    return;
                }
                if (!TankFilterCard.add(card, BuiltInRegistries.FLUID.getKey(fs.getFluid()).toString())) message("filter_full");
            }
            default -> {
                return;
            }
        }
        items.setStackInSlot(slot, card);
    }

    // ------------------------------------------------------------------ break, save, item

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel && !upgrading) {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
            leave();
        }
        super.preRemoveSideEffects(pos, state);
    }

    CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("c", colours.clone());
        t.putInt("scope", scope);
        if (keyOwner != null) t.putString("key_owner", keyOwner.toString());
        t.putIntArray("sides", sides.clone());
        t.putIntArray("rates", rates.clone());
        ListTag sf = new ListTag();
        for (String f : sideFluid) sf.add(StringTag.valueOf(f));
        t.put("side_fluids", sf);
        t.putInt("mode", tankMode);
        t.putInt("cmp", cmpTarget);
        t.putInt("show", show);
        t.putInt("unit", unit);
        t.putBoolean("slosh", slosh);
        t.putBoolean("beam", beam);
        t.putLong("e", opStorage.getOPStored());
        return t;
    }

    void readSettings(CompoundTag t) {
        t.getIntArray("c").filter(a -> a.length == 3).ifPresent(a -> {
            for (int i = 0; i < 3; i++) colours[i] = a[i] < 0 || a[i] > 15 ? -1 : a[i];
        });
        scope = Math.floorMod(t.getIntOr("scope", PERSONAL), 3);
        String ko = t.getStringOr("key_owner", "");
        try {
            keyOwner = ko.isEmpty() ? keyOwner : UUID.fromString(ko);
        } catch (IllegalArgumentException ignored) {
        }
        t.getIntArray("sides").filter(a -> a.length == 6).ifPresent(a -> {
            for (int i = 0; i < 6; i++) sides[i] = Math.floorMod(a[i], 4);
        });
        t.getIntArray("rates").filter(a -> a.length == 6).ifPresent(a -> System.arraycopy(a, 0, rates, 0, 6));
        ListTag sf = t.getList("side_fluids").orElseGet(ListTag::new);
        for (int i = 0; i < 6; i++) sideFluid[i] = i < sf.size() ? sf.get(i).asString().orElse("") : "";
        tankMode = Math.floorMod(t.getIntOr("mode", TankLogic.NORMAL), TankLogic.TANK_MODES);
        cmpTarget = Math.max(0, t.getIntOr("cmp", 0));
        show = Math.max(0, t.getIntOr("show", 0));
        unit = Math.floorMod(t.getIntOr("unit", TankLogic.UNIT_B), TankLogic.UNITS);
        slosh = t.getBooleanOr("slosh", true);
        beam = t.getBooleanOr("beam", true);
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        joined = null;
    }

    private boolean isDefault() {
        return colours[0] < 0 && colours[1] < 0 && colours[2] < 0 && opStorage.getOPStored() <= 0;
    }

    @Override
    public boolean saveToItem() {
        return false;
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Tanks.TANK_DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Tanks.TANK_DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = settings();
        t.putInt("pick", pick);
        owner.save(t);
        tag.put("tank", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("tank").ifPresent(t -> {
            readSettings(t);
            pick = t.getIntOr("pick", 0);
            owner.load(t);
        });
    }

    // ------------------------------------------------------------------ GameTests

    /** A Public key of three colours, joined at once. */
    public void keyForTest(int c1, int c2, int c3) {
        colours[0] = c1;
        colours[1] = c2;
        colours[2] = c3;
        scope = PUBLIC;
        join();
    }

    public void sideForTest(Direction d, int mode) {
        sides[d.get3DDataValue()] = mode;
        invalidateCapabilities();
    }

    public void modeForTest(int mode) {
        tankMode = mode;
    }

    public void sideFluidForTest(Direction d, String fluid) {
        sideFluid[d.get3DDataValue()] = fluid;
        invalidateCapabilities();
    }
}
