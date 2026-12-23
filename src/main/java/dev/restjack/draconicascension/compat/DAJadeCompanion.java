package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.companion.CompanionChargerBlock;
import dev.restjack.draconicascension.companion.CompanionChargerTile;
import dev.restjack.draconicascension.companion.CompanionConfig;
import dev.restjack.draconicascension.companion.CompanionData;
import dev.restjack.draconicascension.companion.CompanionLoop;
import dev.restjack.draconicascension.companion.Companions;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Crystal Companion (#613): its tier (part 5: and its last stand, and a worker's pouch), role (with the guard radius) and owner. Jade's own health
 * line stays. Part 4: a Farmer's or Collector's linked chest, what it is doing, and the XP a Collector holds. The server sends the owner's name, since a client only knows the owner's id. Part 3: the Companion
 * Charger: what it is doing (the right-click line) and its stored energy; #628: what is inside (what it came in as, its
 * name, the tier it regrows at or upgrades to, the upgrade material, its owner). A dropped core or seed needs no lines of
 * its own: Jade's item description shows the item's tooltip (name, owner, role, tier).
 */
final class DAJadeCompanion {
    private DAJadeCompanion() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_companion");
    static final String KEY = "da_companion";
    static final Identifier CHARGER = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "companion_charger");
    static final String CHARGER_KEY = "da_companion_charger";

    static void register(IWailaCommonRegistration r) {
        r.registerEntityDataProvider(Data.INSTANCE, CrystalCompanion.class);
        r.registerBlockDataProvider(ChargerData.INSTANCE, CompanionChargerTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerEntityComponent(Tip.INSTANCE, CrystalCompanion.class);
        r.registerBlockComponent(ChargerTip.INSTANCE, CompanionChargerBlock.class);
    }

    enum ChargerData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CompanionChargerTile c)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", c.opStorage.getOPStored());
            t.putLong("m", c.opStorage.getMaxOPStored());
            t.putString("st", c.status().name());
            t.putInt("pct", c.percent());
            t.putLong("per", c.perTick());
            CompanionData held = c.held();
            if (held != null) { // #628: what is inside
                CompoundTag in = new CompoundTag();
                in.putString("name", held.name());
                in.putString("owner", held.ownerName());
                in.putString("kind", c.kind());
                in.putInt("tier", c.targetTier());
                in.putBoolean("up", c.targetTier() > held.tier());
                in.putBoolean("mat", !c.material().isEmpty());
                t.put("in", in);
            }
            data.put(CHARGER_KEY, t);
        }

        @Override
        public Identifier getUid() { return CHARGER; }
    }

    enum ChargerTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(CHARGER_KEY);
            if (t.isEmpty()) return;
            CompanionChargerTile.Status st;
            try {
                st = CompanionChargerTile.Status.valueOf(t.getStringOr("st", "EMPTY"));
            } catch (IllegalArgumentException e) {
                st = CompanionChargerTile.Status.EMPTY;
            }
            boolean fine = CompanionChargerTile.fine(st);
            tooltip.add(Component.translatable(CompanionChargerTile.statusKey(st), CompanionChargerTile.statusArg(st, t.getIntOr("pct", 0), t.getLongOr("per", 0)))
                    .withStyle(fine ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
            CompoundTag in = t.getCompoundOrEmpty("in");
            if (!in.isEmpty()) inside(tooltip, in);
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
        }

        @Override
        public Identifier getUid() { return CHARGER; }

        /**
         * #628: the companion inside, one line each: what it came in as, its name, the tier it regrows at (or upgrades
         * to), whether the upgrade material is in, and its owner.
         */
        private static void inside(ITooltip tooltip, CompoundTag in) {
            Item kind = switch (in.getStringOr("kind", CompanionLoop.SEED)) {
                case CompanionLoop.CORE -> Companions.CORE.get();
                case CompanionLoop.ITEM -> Companions.ITEM.get();
                default -> Companions.SEED.get();
            };
            tooltip.add(Component.translatable("jade.draconicascension.companion_charger.holds", Component.translatable(kind.getDescriptionId()))
                    .withStyle(ChatFormatting.GRAY));
            String name = in.getStringOr("name", "");
            if (!name.isEmpty())
                tooltip.add(Component.translatable("tooltip.draconicascension.crystal_companion.name", JadeText.fit(name, JadeText.NAME_CHARS)).withStyle(ChatFormatting.GRAY));
            Component tier = Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.tierName(in.getIntOr("tier", 0)));
            tooltip.add((in.getBooleanOr("up", false)
                    ? Component.translatable("jade.draconicascension.companion_charger.upgrades_to", tier)
                    : Component.translatable("jade.draconicascension.companion_charger.regrows_as", tier)).withStyle(ChatFormatting.DARK_PURPLE));
            boolean mat = in.getBooleanOr("mat", false);
            tooltip.add(Component.translatable(mat ? "jade.draconicascension.companion_charger.material.in" : "jade.draconicascension.companion_charger.material.none")
                    .withStyle(mat ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            Component owner = JadeLines.ownerDetail(true, in.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }
    }

    enum Data implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (!(accessor.getEntity() instanceof CrystalCompanion c)) return;
            CompoundTag t = new CompoundTag();
            t.putInt("tier", c.tier());
            if (CompanionRules.stats(c.tier()).lastStand())
                t.putLong("standLeft", CompanionRules.lastStandLeft(c.level().getGameTime(), c.lastStand()));
            t.putString("owner", c.ownerName());
            t.putString("role", c.role().id);
            if (c.stale()) t.putBoolean("stale", true); // part 6: an old copy, which an op can adopt
            if (c.role() == CompanionRules.Role.GUARD) t.putInt("radius", CompanionConfig.guardRadius());
            if (c.role().works()) {
                t.putInt("radius", c.workRadius());
                int slots = CompanionRules.pouchSlots(c.tier());
                if (slots > 0) {
                    t.putInt("pouch", c.pouchUsed());
                    t.putInt("pouchMax", slots);
                }
                if (c.chest() != null) {
                    var p = c.chest().pos();
                    t.putString("chest", p.getX() + ", " + p.getY() + ", " + p.getZ());
                }
                if (c.level() instanceof net.minecraft.server.level.ServerLevel sl) t.putString("work", c.work.status(sl).id);
                if (c.storedXp() > 0) t.putInt("xp", c.storedXp());
            }
            data.put(KEY, t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.tier",
                    Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.tierName(t.getIntOr("tier", 0)))).withStyle(ChatFormatting.DARK_PURPLE));
            // part 5: the last stand (Draconic and Chaos)
            if (t.contains("standLeft")) {
                long left = t.getLongOr("standLeft", 0);
                tooltip.add((left <= 0 ? Component.translatable("tooltip.draconicascension.crystal_companion.last_stand.ready")
                        : Component.translatable("tooltip.draconicascension.crystal_companion.last_stand.wait",
                        dev.restjack.draconicascension.ui.NumberFormat.duration((left + 19) / 20)))
                        .withStyle(left <= 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            CompanionRules.Role role = CompanionRules.Role.fromId(t.getStringOr("role", ""));
            Component roleName = Component.translatable("tooltip.draconicascension.crystal_companion.role." + role.id);
            tooltip.add(role == CompanionRules.Role.GUARD || role.works()
                    ? Component.translatable("jade.draconicascension.crystal_companion.role_guard", roleName,
                            t.getIntOr("radius", role.works() ? CompanionRules.WORK_RADIUS : CompanionRules.GUARD_RADIUS)).withStyle(ChatFormatting.GRAY)
                    : Component.translatable("jade.draconicascension.crystal_companion.role", roleName).withStyle(ChatFormatting.GRAY));
            if (role.works()) {
                String chest = t.getStringOr("chest", "");
                if (!chest.isEmpty())
                    tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.chest", chest).withStyle(ChatFormatting.GRAY));
                CompanionRules.WorkStatus st = CompanionRules.WorkStatus.fromId(t.getStringOr("work", ""));
                tooltip.add(Component.translatable(st == CompanionRules.WorkStatus.WORKING ? "ui.draconicascension.status.working"
                                : "jade.draconicascension.crystal_companion.work." + st.id)
                        .withStyle(st == CompanionRules.WorkStatus.WORKING ? ChatFormatting.LIGHT_PURPLE
                                : st == CompanionRules.WorkStatus.SITTING ? ChatFormatting.GRAY : ChatFormatting.RED));
                if (t.contains("pouchMax"))
                    tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.pouch", t.getIntOr("pouch", 0), t.getIntOr("pouchMax", 0)).withStyle(ChatFormatting.GRAY));
                int xp = t.getIntOr("xp", 0);
                if (xp > 0) tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.xp", xp).withStyle(ChatFormatting.GREEN));
            }
            Component owner = JadeLines.ownerDetail(true, t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
            if (t.getBooleanOr("stale", false)) {
                tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.stale").withStyle(ChatFormatting.RED));
                tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.stale.adopt").withStyle(ChatFormatting.GRAY)); // #622
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
