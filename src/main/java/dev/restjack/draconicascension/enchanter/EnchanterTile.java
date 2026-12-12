package dev.restjack.draconicascension.enchanter;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.MachineOwner;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.XpMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Draconic Enchanter, Wyvern / Draconic / Chaotic (#422): one block entity. Three slots: the item to enchant, an
 * enchanted book to merge into it, and a Battery slot (a capacitor drained into the buffer, as the Mob Grinder's).
 * The screen asks for "this enchantment at this level" ({@link #PKT_ENCHANT}) or "merge the book" ({@link #PKT_MERGE});
 * the server checks everything again ({@link EnchanterRules}) and takes the OP from the buffer and the XP points from
 * the player who pressed the button.
 * <p>
 * Who may use it: the owner, their team or an op (the shared owner model, #14); the slots follow the same rule. The
 * slots are not offered to pipes. Broken, the items drop; the stored OP stays on the block item.
 */
public class EnchanterTile extends TileBCore implements MenuProvider, IInteractTile, ITilePlaceListener, Owned {
    public static final int TARGET_SLOT = 0, BOOK_SLOT = 1, BATTERY_SLOT = 2;
    /** Client to server: enchant (string enchantment id, int level); merge the book (no data). */
    public static final int PKT_ENCHANT = 1, PKT_MERGE = 2;

    private final int tier;
    public final OPStorage opStorage;
    public final ManagedItemHandler items = new ManagedItemHandler(this, 3);
    public final MachineOwner owner = new MachineOwner();
    /** The last reply, for the screen's status box; {@link #statusSeq} changes with every reply so the screen shows it again. */
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    /** True when the last reply was a success (the screen paints it green, else red). */
    public final ManagedBool statusOk = register(new ManagedBool("status_ok", false, DataFlags.SYNC_CONTAINER));
    /** Enchantments and merges done here, for the screen. */
    public final ManagedLong done = register(new ManagedLong("done", 0L, DataFlags.SAVE_NBT_SYNC_CONTAINER));

    public EnchanterTile(BlockPos pos, BlockState state) {
        super(Enchanters.TILE.get(), pos, state);
        tier = state.getBlock() instanceof EnchanterBlock b ? b.tier : EnchanterLogic.WYVERN;
        EnchanterLogic.Tuning u = tuning();
        opStorage = new OPStorage(this, u.buffer()[tier], u.input()[tier], 0);
        capManager.setManaged("energy", com.brandon3055.brandonscore.capability.CapabilityOP.OP, opStorage).syncContainer();
        capManager.setInternalManaged("slots", Capabilities.Item.BLOCK, items).saveTile();
        items.setSlotLimit(1);
        items.setStackValidator(this::canHold);
        items.setContentsChangeListener(slot -> setChanged());
        setupPowerSlot(items, BATTERY_SLOT, opStorage, false);
        setServerSidePacketHandler(PKT_ENCHANT, (in, p) -> enchant(p, in.readString(), in.readInt()));
        setServerSidePacketHandler(PKT_MERGE, (in, p) -> merge(p));
    }

    public int tier() {
        return tier;
    }

    public EnchanterLogic.Tuning tuning() {
        return EnchanterConfig.tuning();
    }

    private boolean canHold(int slot, ItemStack stack) {
        if (slot == BOOK_SLOT) return stack.is(Items.ENCHANTED_BOOK);
        return true; // the Battery slot's check is set by setupPowerSlot
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        items.loadPending();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) return;
        EnchanterLogic.Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != u.input()[tier]) opStorage.setMaxReceive(u.input()[tier]);
    }

    // ------------------------------------------------------------------ requests

    /** Client: ask for this enchantment at this level on the item in the slot. */
    public void requestEnchant(String id, int level) {
        sendPacketToServer(out -> out.writeString(id).writeInt(level), PKT_ENCHANT);
    }

    /** Client: ask to merge the book into the item. */
    public void requestMerge() {
        sendPacketToServer(out -> {}, PKT_MERGE);
    }

    /** May this player use it (and change its slots)? The owner, their team or an op; claims an unowned one. */
    public boolean mayEdit(ServerPlayer player) {
        return owner.edit(player, this::setChanged);
    }

    /**
     * Server: raise {@code id} on the item in the slot to {@code wanted}. Returns null when done, else the refusal's
     * key (also shown on the screen). Every check runs here, whatever the screen showed.
     */
    public @Nullable String enchant(ServerPlayer p, String id, int wanted) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        if (!EnchanterConfig.enabled()) return reply("disabled");
        Holder<Enchantment> h = EnchanterRules.byId(sl.registryAccess(), id);
        if (h == null) return reply(EnchanterRules.NOT_OFFERED);
        ItemStack item = items.getStackInSlot(TARGET_SLOT);
        EnchanterLogic.Tuning u = tuning();
        String why = EnchanterRules.refusal(item, h, wanted, u, tier);
        if (why != null) return reply(why);
        EnchanterLogic.Cost cost = EnchanterRules.enchantCost(item, h, wanted, u);
        String pay = canPay(p, cost);
        if (pay != null) return reply(pay, NumberFormat.shortNum(cost.op()), NumberFormat.shortNum(cost.xp()));
        pay(p, cost);
        items.setStackInSlot(TARGET_SLOT, EnchanterRules.enchanted(item, h, wanted));
        finish(sl, p, Component.translatable("msg.draconicascension.enchanter.done", EnchanterRules.name(h, wanted),
                NumberFormat.shortNum(cost.op()), NumberFormat.shortNum(cost.xp())));
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): {} put {} {} on {} for {} OP and {} XP points", EnchanterLogic.TIER_NAMES[tier],
                p.getName().getString(), id, wanted, item.getItem(), cost.op(), cost.xp());
        return null;
    }

    /** Server: merge the book into the item. Null when done, else the refusal's key. */
    public @Nullable String merge(ServerPlayer p) {
        if (!(level instanceof ServerLevel sl) || !mayEdit(p)) return "locked";
        if (!EnchanterConfig.enabled()) return reply("disabled");
        ItemStack item = items.getStackInSlot(TARGET_SLOT), book = items.getStackInSlot(BOOK_SLOT);
        if (item.isEmpty() || item.getCount() != 1 || EnchanterRules.isPlainBook(item)) return reply(EnchanterRules.NO_ITEM);
        if (!book.is(Items.ENCHANTED_BOOK)) return reply(EnchanterRules.NO_BOOK);
        EnchanterRules.Merge plan = EnchanterRules.merge(item, book, tuning(), tier);
        if (plan.empty()) return reply(EnchanterRules.NOTHING_TO_MERGE);
        String pay = canPay(p, plan.cost());
        if (pay != null) return reply(pay, NumberFormat.shortNum(plan.cost().op()), NumberFormat.shortNum(plan.cost().xp()));
        pay(p, plan.cost());
        items.setStackInSlot(TARGET_SLOT, EnchanterRules.merged(item, plan));
        items.setStackInSlot(BOOK_SLOT, ItemStack.EMPTY); // the book is used up, as at the anvil
        finish(sl, p, Component.translatable("msg.draconicascension.enchanter.merged", plan.steps().size(),
                NumberFormat.shortNum(plan.cost().op()), NumberFormat.shortNum(plan.cost().xp())));
        DraconicAscension.LOG.debug("Draconic Enchanter ({}): {} merged a book ({} changes) into {} for {} OP and {} XP points", EnchanterLogic.TIER_NAMES[tier],
                p.getName().getString(), plan.steps().size(), item.getItem(), plan.cost().op(), plan.cost().xp());
        return null;
    }

    /** XP paid: points, from the player who pressed the button; creative-mode players pay none (as at the anvil). */
    static boolean freeXp(Player p) {
        return p.getAbilities().instabuild;
    }

    /** Points the player has now (level plus progress). */
    static long points(Player p) {
        return XpMath.playerPoints(p.experienceLevel, p.experienceProgress);
    }

    private @Nullable String canPay(ServerPlayer p, EnchanterLogic.Cost cost) {
        if (opStorage.getOPStored() < cost.op()) return cost.op() > opStorage.getMaxOPStored() ? "too_big" : "no_power";
        if (!freeXp(p) && points(p) < cost.xp()) return "no_xp";
        return null;
    }

    private void pay(ServerPlayer p, EnchanterLogic.Cost cost) {
        opStorage.modifyEnergyStored(-cost.op());
        if (freeXp(p) || cost.xp() <= 0) return;
        XpMath.After after = XpMath.afterStore(p.experienceLevel, p.experienceProgress, cost.xp());
        p.experienceProgress = after.progress();
        p.totalExperience = (int) Math.max(0, p.totalExperience - cost.xp());
        p.setExperienceLevels(after.level()); // also re-syncs the XP bar
    }

    private void finish(ServerLevel sl, ServerPlayer p, MutableComponent line) {
        done.set(done.get() + 1);
        setChanged();
        sl.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1F, 1F);
        setStatus(line, true);
    }

    private String reply(String key, Object... args) {
        setStatus(Component.translatable("msg.draconicascension.enchanter." + key, args), false);
        return key;
    }

    private void setStatus(Component c, boolean ok) {
        status.set(c);
        statusOk.set(ok);
        statusSeq.set(statusSeq.get() + 1);
    }

    // ------------------------------------------------------------------ owner, menu

    @Override
    public void onTilePlaced(net.minecraft.world.item.context.BlockPlaceContext context, BlockState state) {
        owner.placed(context.getPlayer());
    }

    @Override public @Nullable UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return owner.name(); }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer) player.openMenu(this, worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new EnchanterMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Broken: the items drop (the OP stays on the block item). */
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

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (opStorage.getOPStored() > 0) {
            CompoundTag t = new CompoundTag();
            t.putLong("e", opStorage.getOPStored());
            components.set(Enchanters.DATA.get(), CustomData.of(t));
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Enchanters.DATA.get());
        if (d != null) setEnergy(d.copyTag().getLongOr("e", 0L));
    }

    private void setEnergy(long e) {
        long v = Math.max(0, e);
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], v));
        opStorage.modifyEnergyStored(v - opStorage.getOPStored());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        owner.save(t);
        tag.put("en", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("en").ifPresent(t -> {
            setEnergy(t.getLongOr("e", 0L));
            owner.load(t);
        });
    }
}
