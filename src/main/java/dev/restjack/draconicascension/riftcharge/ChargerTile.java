package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.ward.WardFtb;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Rift Charger (#41): card slots, a charge and a discharge slot (#53), an OP buffer fed by cables, and optionally a Rift
 * channel it draws from live. It never picks players itself: {@link ChargeService} asks every charger holding a
 * player's card for {@link #supply} once a tick and makes the chosen ones {@link #pay}. Owner controls (#50) live here.
 */
public class ChargerTile extends TileBCore implements MenuProvider, IInteractTile {
    public final int tier;
    public final int cards;
    public final int chargeSlot, dischargeSlot;
    public final ManagedItemHandler items;
    public final OPStorage opStorage;

    // owner settings (saved, also kept on the item when broken, #20 style)
    UUID owner;
    String ownerName = "";
    String name = "";
    @Nullable UUID channel;
    int accept = ChargeLogic.ACCEPT_TEAM;
    boolean acceptDimensional = true;
    boolean showLocation;
    final boolean[] primary;
    final int[] priority, playerPriority;
    final long[] rate;

    // runtime (server)
    private long sentThisTick;
    private boolean upkeepPaid = true;
    private long upkeepNow;
    final long[] sentSlot, lastSecond;
    private int second;
    private long sentSecond, lastSecondTotal;

    public ChargerTile(BlockPos pos, BlockState state) {
        super(RiftCharge.TILE.get(), pos, state);
        tier = state.getBlock() instanceof ChargerBlock b ? b.tier : 0;
        cards = ChargeLogic.CARD_SLOTS[tier];
        chargeSlot = cards;
        dischargeSlot = cards + 1;
        primary = new boolean[cards];
        java.util.Arrays.fill(primary, true);
        priority = new int[cards];
        playerPriority = new int[cards];
        rate = new long[cards];
        sentSlot = new long[cards];
        lastSecond = new long[cards];
        items = new ManagedItemHandler(this, cards + 2);
        items.setStackValidator((slot, stack) -> slot < cards ? cardAllowed(stack)
                : slot == chargeSlot ? EnergyUtils.canReceiveEnergy(stack) : EnergyUtils.canExtractEnergy(stack));
        items.setContentsChangeListener(slot -> {
            setChanged();
            if (slot < cards) cardsChanged();
        });
        long buffer = ChargeConfig.get(ChargeConfig.BUFFER[tier]);
        opStorage = new OPStorage(this, buffer, buffer, 0);
        capManager.setManaged("energy", CapabilityOP.OP, opStorage).saveTile().syncContainer();
        capManager.setInternalManaged("inventory", net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, items).saveTile();
    }

    public static void register(RegisterCapabilitiesEvent event) {
        CapabilityOP.registerBlockEntity(event, RiftCharge.TILE.get());
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        items.loadPending();
    }

    // ------------------------------------------------------------------ cards

    private boolean cardAllowed(ItemStack stack) {
        BindingCard.Data d = BindingCard.data(stack);
        if (d == null) return false;
        return ChargeLogic.accepts(accept, d.owner().equals(owner), WardFtb.sameTeam(owner, d.owner()), BindingCard.dimensional(stack), acceptDimensional);
    }

    public ItemStack card(int slot) {
        return items.getStackInSlot(slot);
    }

    /** The card in this slot still passes the owner's rules (they may have changed after it went in). */
    boolean accepted(int slot) {
        ItemStack s = card(slot);
        return !s.isEmpty() && cardAllowed(s);
    }

    private void cardsChanged() {
        if (level instanceof ServerLevel) {
            ChargeService.index(this);
            register();
        }
    }

    /** Rewrites this charger's entries in the world registry (offline listing, #47). */
    void register() {
        if (!(level instanceof ServerLevel sl)) return;
        Map<UUID, ChargerRegistry.Entry> map = new HashMap<>();
        for (int i = 0; i < cards; i++) {
            BindingCard.Data d = BindingCard.data(card(i));
            if (d == null) continue;
            var e = new ChargerRegistry.Entry(at(), owner == null ? d.owner() : owner, ownerName, name, tier, showLocation, primary[i], priority[i]);
            map.merge(d.owner(), e, (a, b) -> a.primary() || !b.primary() ? a : b);
        }
        ChargerRegistry.get(sl.getServer()).put(at(), map);
    }

    String at() {
        return ChargerRegistry.at(level.dimension().identifier().toString(), worldPosition.asLong());
    }

    /** Best slot holding {@code player}'s card here: a primary before a backup, then the lower priority number. -1 = none. */
    int slotFor(UUID player) {
        int best = -1;
        for (int i = 0; i < cards; i++) {
            BindingCard.Data d = BindingCard.data(card(i));
            if (d == null || !d.owner().equals(player)) continue;
            if (best < 0 || (primary[i] && !primary[best]) || (primary[i] == primary[best] && priority[i] < priority[best])) best = i;
        }
        return best;
    }

    // ------------------------------------------------------------------ power

    RiftApi.Access access() {
        return new RiftApi.Access(owner == null ? new UUID(0, 0) : owner, level.dimension(), worldPosition, RiftApi.Purpose.PLAYER_CHARGE);
    }

    double fee(boolean crossDim) {
        return ChargeLogic.feePercent(ChargeConfig.get(ChargeConfig.FEE), ChargeConfig.get(ChargeConfig.DIM_FEE), crossDim);
    }

    long channelSupply(long amount) {
        if (channel == null || amount <= 0) return 0;
        return Math.max(0, RiftApi.channels().draw(channel, amount, access(), true));
    }

    /** What this slot could deliver this tick (rate limits, throughput left, upkeep paid, buffer + channel). */
    long supply(int slot, boolean crossDim) {
        if (!upkeepPaid || slot < 0 || !accepted(slot)) return 0;
        long cap = Math.min(ChargeLogic.cardRate(rate[slot], ChargeConfig.get(ChargeConfig.CARD_RATE[tier])) - sentSlot[slot],
                ChargeConfig.get(ChargeConfig.THROUGHPUT[tier]) - sentThisTick);
        if (cap <= 0) return 0;
        long have = ChargeLogic.affordable(opStorage.getOPStored(), fee(crossDim));
        if (have < cap) have += ChargeLogic.affordable(channelSupply(ChargeLogic.cost(cap - have, crossDim ? ChargeConfig.get(ChargeConfig.DIM_FEE) : 0)),
                crossDim ? ChargeConfig.get(ChargeConfig.DIM_FEE) : 0);
        return Math.min(cap, have);
    }

    /**
     * Pays for {@code amount} OP to a player and returns what was paid for (may be less). Buffer first with the charger
     * fee, then live from the channel, where the Rift engine applies its own fee (plus the Dimensional surcharge across
     * dimensions). Each OP pays exactly one fee.
     */
    long pay(int slot, long amount, boolean crossDim) {
        long done = 0;
        long fromBuffer = Math.min(amount, ChargeLogic.affordable(opStorage.getOPStored(), fee(crossDim)));
        if (fromBuffer > 0) {
            opStorage.modifyEnergyStored(-ChargeLogic.cost(fromBuffer, fee(crossDim)));
            done += fromBuffer;
        }
        if (done < amount && channel != null) {
            double dim = crossDim ? ChargeConfig.get(ChargeConfig.DIM_FEE) : 0;
            long got = Math.max(0, RiftApi.channels().draw(channel, ChargeLogic.cost(amount - done, dim), access(), false));
            long d = Math.min(amount - done, ChargeLogic.affordable(got, dim));
            long spare = got - ChargeLogic.cost(d, dim);
            if (spare > 0) opStorage.modifyEnergyStored(Math.min(spare, opStorage.getMaxOPStored() - opStorage.getOPStored()));
            done += d;
        }
        if (slot >= 0) sentSlot[slot] += done;
        sentThisTick += done;
        sentSecond += done;
        return done;
    }

    /** Power that did not fit the player's items goes back into the buffer (never lost, rule 25). */
    void refund(long amount) {
        if (amount > 0) opStorage.modifyEnergyStored(Math.min(amount, opStorage.getMaxOPStored() - opStorage.getOPStored()));
    }

    boolean upkeepPaid() {
        return upkeepPaid;
    }

    long upkeepNow() {
        return upkeepNow;
    }

    int activeCards() {
        int n = 0;
        var server = level.getServer();
        for (int i = 0; i < cards; i++) {
            BindingCard.Data d = BindingCard.data(card(i));
            if (d == null || !accepted(i)) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(d.owner());
            if (p != null && ChargeLogic.cardValid(d.generation(), ChargeData.get(p).generation())) n++;
        }
        return n;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        sentThisTick = 0;
        java.util.Arrays.fill(sentSlot, 0);
        // upkeep (#51): per active card, every tick, paid from the buffer, then the channel
        upkeepNow = ChargeLogic.upkeep(activeCards(), ChargeConfig.get(ChargeConfig.UPKEEP));
        if (upkeepNow > 0) {
            long fromBuffer = Math.min(upkeepNow, opStorage.getOPStored());
            long rest = upkeepNow - fromBuffer;
            long fromChannel = rest > 0 ? channelSupply(rest) : 0;
            upkeepPaid = fromChannel >= rest;
            if (upkeepPaid) {
                opStorage.modifyEnergyStored(-fromBuffer);
                if (rest > 0) RiftApi.channels().draw(channel, rest, access(), false);
            }
        } else {
            upkeepPaid = true;
        }
        itemSlots();
        if (++second >= 20) {
            second = 0;
            lastSecondTotal = sentSecond;
            sentSecond = 0;
            System.arraycopy(secondAcc, 0, lastSecond, 0, cards);
            java.util.Arrays.fill(secondAcc, 0);
        }
    }

    /** Delivered per slot this second, filled by ChargeService through {@link #note}. */
    private final long[] secondAcc = new long[ChargeLogic.CARD_SLOTS[2]];

    void note(int slot, long delivered) {
        if (slot >= 0 && slot < cards) secondAcc[slot] += delivered;
    }

    /** Charge / discharge slots (#53): battery in = buffer fills; item in = it charges (charger fee, like a player). */
    private void itemSlots() {
        long r = ChargeConfig.get(ChargeConfig.SLOT_RATE[tier]);
        ItemStack bat = items.getStackInSlot(dischargeSlot);
        if (!bat.isEmpty()) {
            long room = Math.min(r, opStorage.getMaxOPStored() - opStorage.getOPStored());
            if (room > 0) {
                long got = EnergyUtils.extractEnergy(bat, room, false);
                if (got > 0) {
                    opStorage.modifyEnergyStored(got);
                    items.setStackInSlot(dischargeSlot, bat); // components changed in place: mark the slot dirty
                }
            }
        }
        ItemStack it = items.getStackInSlot(chargeSlot);
        if (!it.isEmpty() && upkeepPaid) {
            long want = Math.min(r, EnergyUtils.insertEnergy(it, r, true));
            if (want > 0) {
                long paid = pay(-1, want, false);
                long put = EnergyUtils.insertEnergy(it, paid, false);
                refund(paid - put);
                if (put > 0) items.setStackInSlot(chargeSlot, it);
            }
        }
    }

    public long lastSecondTotal() {
        return lastSecondTotal;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Placer becomes the owner (ChargerBlock.setPlacedBy, after the item's saved settings were applied). */
    void setOwner(Player player, boolean restored) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().name();
        setChanged();
        register();
        if (restored && player instanceof ServerPlayer sp)
            sp.sendSystemMessage(Component.translatable("msg.draconicascension.rift_charger.restored").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) {
            ChargeService.index(this);
            register();
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        ChargeService.unindex(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ChargeService.unindex(this);
    }

    /** Broken: drop cards and slot items, forget the registry entries. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s.copy());
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
            ChargerRegistry.get(sl.getServer()).remove(at());
            ChargeService.unindex(this);
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ interaction

    public boolean canEdit(Player p) {
        if (p instanceof ServerPlayer sp && sp.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return true;
        return owner == null || owner.equals(p.getUUID()) || WardFtb.sameTeam(owner, p.getUUID());
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);
        String k = "msg.draconicascension.rift_charger.";
        // anyone: put your own bound card in, or sneak with an empty hand to take your cards back
        boolean quickInsert = held.getItem() instanceof BindingCard && (!canEdit(player) || player.isShiftKeyDown());
        if (quickInsert) {
            BindingCard.Data d = BindingCard.data(held);
            if (d == null) {
                sp.sendOverlayMessage(Component.translatable(k + "blank").withStyle(ChatFormatting.RED));
            } else if (!d.owner().equals(player.getUUID()) && !canEdit(player)) {
                sp.sendOverlayMessage(Component.translatable(k + "not_yours").withStyle(ChatFormatting.RED));
            } else if (!cardAllowed(held)) {
                sp.sendOverlayMessage(Component.translatable(k + "refused", ownerName).withStyle(ChatFormatting.RED));
            } else {
                for (int i = 0; i < cards; i++) {
                    if (!card(i).isEmpty()) continue;
                    items.setStackInSlot(i, held.split(1));
                    sp.sendOverlayMessage(Component.translatable(k + "inserted", i + 1, ChargeLogic.codeText(d.code())).withStyle(ChatFormatting.LIGHT_PURPLE));
                    return InteractionResult.CONSUME;
                }
                sp.sendOverlayMessage(Component.translatable(k + "full").withStyle(ChatFormatting.RED));
            }
            return InteractionResult.CONSUME;
        }
        if (held.isEmpty() && player.isShiftKeyDown()) {
            int n = 0;
            for (int i = 0; i < cards; i++) {
                BindingCard.Data d = BindingCard.data(card(i));
                if (d == null || !d.owner().equals(player.getUUID())) continue;
                ItemStack out = card(i).copy();
                items.setStackInSlot(i, ItemStack.EMPTY);
                if (!player.getInventory().add(out)) player.drop(out, false);
                n++;
            }
            sp.sendOverlayMessage(Component.translatable(n > 0 ? k + "taken" : k + "none_yours", n).withStyle(n > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            return InteractionResult.CONSUME;
        }
        if (!canEdit(player)) {
            sp.sendOverlayMessage(Component.translatable(k + "not_owner", ownerName).withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }
        player.openMenu(this, worldPosition);
        return InteractionResult.CONSUME;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ChargerMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return name.isEmpty() ? getBlockState().getBlock().getName() : Component.literal(name);
    }

    public String displayName() {
        return getDisplayName().getString();
    }

    // ------------------------------------------------------------------ screen

    /** Screen state (ChargeNet): everything the charger screen shows; {@code viewer} for the channel picker. */
    JsonObject screenState(ServerPlayer viewer) {
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", opStorage.getOPStored());
        o.addProperty("m", opStorage.getMaxOPStored());
        o.addProperty("name", name);
        o.addProperty("owner", ownerName);
        o.addProperty("edit", canEdit(viewer));
        o.addProperty("accept", accept);
        o.addProperty("adim", acceptDimensional);
        o.addProperty("show", showLocation);
        o.addProperty("upk", upkeepNow);
        o.addProperty("paid", upkeepPaid);
        o.addProperty("sec", lastSecondTotal);
        o.addProperty("fee", fee(false));
        o.addProperty("dfee", ChargeConfig.get(ChargeConfig.DIM_FEE));
        o.addProperty("cap", ChargeConfig.get(ChargeConfig.CARD_RATE[tier]));
        o.addProperty("thr", ChargeConfig.get(ChargeConfig.THROUGHPUT[tier]));
        o.addProperty("range", ChargeConfig.get(ChargeConfig.WYVERN_RANGE));
        JsonArray chans = new JsonArray();
        String chName = "";
        int chColor = 0;
        for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(viewer)) {
            if (!RiftApi.channels().canDraw(v.id(), owner == null ? viewer.getUUID() : owner)) continue;
            JsonObject c = new JsonObject();
            c.addProperty("id", v.id().toString());
            c.addProperty("n", v.name());
            c.addProperty("c", v.color());
            chans.add(c);
            if (v.id().equals(channel)) {
                chName = v.name();
                chColor = v.color();
            }
        }
        if (channel != null && chName.isEmpty()) chName = RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?");
        o.add("chans", chans);
        o.addProperty("ch", channel == null ? "" : channel.toString());
        o.addProperty("chn", chName);
        o.addProperty("chc", chColor);
        o.addProperty("api", !RiftApi.channels().equals(RiftApi.RiftChannels.NONE));
        JsonArray slots = new JsonArray();
        var server = viewer.level().getServer();
        for (int i = 0; i < cards; i++) {
            JsonObject s = new JsonObject();
            ItemStack st = card(i);
            BindingCard.Data d = BindingCard.data(st);
            s.addProperty("pri", primary[i]);
            s.addProperty("p", priority[i]);
            s.addProperty("pp", playerPriority[i]);
            s.addProperty("r", rate[i]);
            s.addProperty("last", lastSecond[i]);
            if (d != null) {
                ServerPlayer p = server.getPlayerList().getPlayer(d.owner());
                s.addProperty("who", d.name());
                s.addProperty("code", ChargeLogic.codeText(d.code()));
                s.addProperty("dim", BindingCard.dimensional(st));
                s.addProperty("ok", accepted(i));
                s.addProperty("on", p != null);
                s.addProperty("valid", p == null || ChargeLogic.cardValid(d.generation(), ChargeData.get(p).generation()));
            }
            slots.add(s);
        }
        o.add("slots", slots);
        return o;
    }

    /** A change from the screen (validated here). Returns an error key for the status box, or null. */
    String action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (a.equals("get")) return null;
        if (!canEdit(player)) return "no_edit";
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        boolean slotOk = i >= 0 && i < cards;
        switch (a) {
            case "name" -> name = msg.get("v").getAsString().strip().substring(0, Math.min(32, msg.get("v").getAsString().strip().length()));
            case "accept" -> accept = Math.floorMod(msg.get("v").getAsInt(), 3);
            case "adim" -> acceptDimensional = !acceptDimensional;
            case "show" -> showLocation = !showLocation;
            case "ch" -> {
                String v = msg.get("v").getAsString();
                if (v.isEmpty()) channel = null;
                else {
                    UUID id;
                    try {
                        id = UUID.fromString(v);
                    } catch (IllegalArgumentException e) {
                        return "bad_channel";
                    }
                    if (!RiftApi.channels().canDraw(id, owner == null ? player.getUUID() : owner)) return "channel_denied";
                    channel = id;
                }
            }
            case "pri" -> {
                if (!slotOk) return null;
                primary[i] = !primary[i];
            }
            case "p" -> {
                if (!slotOk) return null;
                priority[i] = ChargeLogic.clampPriority(priority[i] + msg.get("d").getAsInt());
            }
            case "pp" -> {
                if (!slotOk) return null;
                playerPriority[i] = ChargeLogic.clampPriority(playerPriority[i] + msg.get("d").getAsInt());
            }
            case "r" -> {
                if (!slotOk) return null;
                rate[i] = Math.max(0, Math.min(ChargeConfig.get(ChargeConfig.CARD_RATE[tier]), msg.get("v").getAsLong()));
            }
            case "reset" -> {
                name = "";
                channel = null;
                accept = ChargeLogic.ACCEPT_TEAM;
                acceptDimensional = true;
                showLocation = false;
                java.util.Arrays.fill(primary, true);
                java.util.Arrays.fill(priority, 0);
                java.util.Arrays.fill(playerPriority, 0);
                java.util.Arrays.fill(rate, 0);
            }
            default -> {
                return null;
            }
        }
        setChanged();
        register();
        ChargeService.index(this);
        return null;
    }

    /** Primary / Backup + priority from the card owner's own charging page (#44): only for slots holding their card. */
    boolean setFromPage(ServerPlayer player, int slot, Boolean prim, int delta) {
        if (slot < 0 || slot >= cards) return false;
        BindingCard.Data d = BindingCard.data(card(slot));
        if (d == null || (!d.owner().equals(player.getUUID()) && !canEdit(player))) return false;
        if (prim != null) primary[slot] = prim;
        priority[slot] = ChargeLogic.clampPriority(priority[slot] + delta);
        setChanged();
        register();
        return true;
    }

    // ------------------------------------------------------------------ save

    private boolean isDefault() {
        if (!name.isEmpty() || channel != null || accept != ChargeLogic.ACCEPT_TEAM || !acceptDimensional || showLocation) return false;
        for (int i = 0; i < cards; i++) if (!primary[i] || priority[i] != 0 || playerPriority[i] != 0 || rate[i] != 0) return false;
        return true;
    }

    CompoundTag settingsTag() {
        CompoundTag t = new CompoundTag();
        t.putString("name", name);
        if (channel != null) t.putString("channel", channel.toString());
        t.putInt("accept", accept);
        t.putBoolean("adim", acceptDimensional);
        t.putBoolean("show", showLocation);
        int[] pri = new int[cards];
        for (int i = 0; i < cards; i++) pri[i] = primary[i] ? 1 : 0;
        t.putIntArray("primary", pri);
        t.putIntArray("priority", priority.clone());
        t.putIntArray("pprio", playerPriority.clone());
        t.putLongArray("rate", rate.clone());
        return t;
    }

    void readSettings(CompoundTag t) {
        name = t.getStringOr("name", name);
        String c = t.getStringOr("channel", "");
        try {
            channel = c.isEmpty() ? null : UUID.fromString(c);
        } catch (IllegalArgumentException e) {
            channel = null;
        }
        accept = Math.floorMod(t.getIntOr("accept", accept), 3);
        acceptDimensional = t.getBooleanOr("adim", acceptDimensional);
        showLocation = t.getBooleanOr("show", showLocation);
        int[] pri = t.getIntArray("primary").orElse(new int[0]);
        int[] p = t.getIntArray("priority").orElse(new int[0]), pp = t.getIntArray("pprio").orElse(new int[0]);
        long[] r = t.getLongArray("rate").orElse(new long[0]);
        // a smaller charger keeps the first slots' settings (fusion upgrade only goes up, so normally all fit)
        for (int i = 0; i < cards; i++) {
            if (i < pri.length) primary[i] = pri[i] != 0;
            if (i < p.length) priority[i] = ChargeLogic.clampPriority(p[i]);
            if (i < pp.length) playerPriority[i] = ChargeLogic.clampPriority(pp[i]);
            if (i < r.length) rate[i] = Math.max(0, r[i]);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(RiftCharge.SETTINGS.get(), CustomData.of(settingsTag()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftCharge.SETTINGS.get()); // read always, so the component is not kept on the block
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rc_settings", settingsTag());
        if (owner != null) tag.putString("rc_owner", owner.toString());
        tag.putString("rc_owner_name", ownerName);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("rc_settings").ifPresent(this::readSettings);
        String o = tag.getStringOr("rc_owner", "");
        try {
            if (!o.isEmpty()) owner = UUID.fromString(o);
        } catch (IllegalArgumentException ignored) {}
        ownerName = tag.getStringOr("rc_owner_name", ownerName);
    }

    // ------------------------------------------------------------------ Jade / HUD

    JsonObject jade() {
        JsonObject o = new JsonObject();
        int used = 0;
        for (int i = 0; i < cards; i++) if (!card(i).isEmpty()) used++;
        o.addProperty("cards", used);
        o.addProperty("slots", cards);
        o.addProperty("sec", lastSecondTotal);
        o.addProperty("paid", upkeepPaid);
        o.addProperty("upk", upkeepNow);
        o.addProperty("ch", channel == null ? "" : RiftApi.channels().view(channel).map(RiftApi.ChannelView::name).orElse("?"));
        o.addProperty("owner", ownerName);
        o.addProperty("name", name);
        return o;
    }
}
