package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.UUID;

/**
 * The death and regrowth loop of the Crystal Companion (#613 part 3), outside the creature: the shatter, the safety of a
 * dropped core, seed or companion item (never despawns, can't burn or be destroyed, comes back from the void), and the
 * water and glowstone ritual that turns a core into a seed.
 * <p>
 * The void rule: a dropped core, seed or companion item that falls below the world goes to its owner: into their
 * inventory (or at their feet when it is full) when they are online, else onto the world's list ({@link CompanionIds})
 * and into their inventory on their next login. Nothing is lost.
 */
public final class CompanionLoop {
    private CompanionLoop() {}

    /** The kinds of holder item, as saved for an offline owner. */
    public static final String ITEM = "item", CORE = "core", SEED = "seed";

    /** Blocks from the core within which a glowstone dust item takes part in the ritual. */
    public static final double RITUAL_REACH = 2.0;
    /** Ticks between ritual checks of a core lying in water. */
    public static final int RITUAL_EVERY = 10;
    /** How far (blocks) below the world's bottom a dropped holder may fall before it is sent to its owner. */
    private static final int VOID_MARGIN = 8;

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) returnPending(p);
        });
    }

    /** The holder item of {@code kind} for {@code data}. */
    public static ItemStack stack(String kind, CompanionData data) {
        Item item = switch (kind) {
            case CORE -> Companions.CORE.get();
            case SEED -> Companions.SEED.get();
            default -> Companions.ITEM.get();
        };
        ItemStack s = new ItemStack(item);
        s.set(Companions.DATA.get(), data);
        return s;
    }

    /**
     * Every tick of a dropped holder ({@code kind}) with companion data, server side: never despawns, and comes back from
     * the void. Returns true when the item entity is gone (the tick stops there).
     */
    public static boolean guard(ItemEntity e, String kind) {
        if (!(e.level() instanceof ServerLevel level)) return false;
        CompanionData data = e.getItem().get(Companions.DATA.get());
        if (data == null) return false;
        if (e.getAge() != -32768) e.setUnlimitedLifetime();
        if (e.getY() < level.getMinY() - VOID_MARGIN && data.owner().isPresent()) {
            sendToOwner(level.getServer(), data.owner().get(), kind, data, e.getItem().getCount());
            e.discard();
            return true;
        }
        return false;
    }

    /** Gives the holder to its owner now, or keeps it on the list for their next login. */
    static void sendToOwner(MinecraftServer server, UUID owner, String kind, CompanionData data, int count) {
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        for (int i = 0; i < Math.max(1, count); i++) {
            if (p != null) give(p, stack(kind, data));
            else CompanionIds.get(server).keepFor(owner, new CompanionIds.Pending(kind, data));
        }
        if (p != null) Feedback.bar(p, Feedback.Kind.DONE, "msg.draconicascension.crystal_companion.void_return");
        DraconicAscension.LOG.info("Crystal Companion {} fell into the void as its {}; {}", data.id(), kind, p != null ? "given back to its owner" : "kept for its owner's next login");
    }

    private static void give(Player p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    /** Hands back what fell into the void while {@code p} was away. */
    static void returnPending(ServerPlayer p) {
        List<CompanionIds.Pending> list = CompanionIds.get(p.level().getServer()).takePending(p.getUUID());
        for (CompanionIds.Pending h : list) give(p, stack(h.kind(), h.data()));
        if (!list.isEmpty()) Feedback.bar(p, Feedback.Kind.DONE, "msg.draconicascension.crystal_companion.void_return");
    }

    /**
     * The ritual, from a core's tick: a core lying in water with a glowstone dust item within {@link #RITUAL_REACH}
     * blocks turns into a seed with the same data, using up one glowstone dust. A copy of a companion that has moved on
     * (or is out in the world) only fizzles. Returns true when it changed.
     */
    public static boolean ritual(ItemEntity core) {
        if (!(core.level() instanceof ServerLevel level) || (core.tickCount + core.getId()) % RITUAL_EVERY != 0 || !core.isInWater()) return false;
        CompanionData data = core.getItem().get(Companions.DATA.get());
        if (data == null) return false;
        List<ItemEntity> dust = level.getEntitiesOfClass(ItemEntity.class, core.getBoundingBox().inflate(RITUAL_REACH),
                g -> g.isAlive() && g != core && g.getItem().is(Items.GLOWSTONE_DUST));
        if (dust.isEmpty()) return false;
        Vec3 at = core.position();
        CompanionIds ids = CompanionIds.get(level.getServer());
        if (ids.check(level.getServer(), data) != CompanionIdRules.Verdict.OK) {
            level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 0.2, at.z, 6, 0.15, 0.1, 0.15, 0.01);
            return false;
        }
        ItemEntity g = dust.get(0);
        ItemStack rest = g.getItem().copy();
        rest.shrink(1);
        if (rest.isEmpty()) g.discard();
        else g.setItem(rest);
        long gen = ids.move(data, CompanionIdRules.State.SEED, null);
        core.setItem(stack(SEED, data.withGen(gen, 0F)));
        level.sendParticles(ParticleTypes.GLOW, at.x, at.y + 0.3, at.z, 20, 0.3, 0.3, 0.3, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 10, 0.2, 0.4, 0.2, 0.03);
        level.playSound(null, at.x, at.y, at.z, CompanionSounds.SEED.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 0.8F, 1.4F);
        return true;
    }

    /** The death burst: amethyst shard pieces flying out, a glass and amethyst shatter sound. Particles only, no loot. */
    public static void shatter(ServerLevel level, Vec3 at, float height) {
        double y = at.y + height * 0.5;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_CLUSTER.defaultBlockState()), at.x, y, at.z, 40, 0.35, 0.35, 0.35, 0.2);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()), at.x, y, at.z, 15, 0.3, 0.3, 0.3, 0.15);
        level.sendParticles(ParticleTypes.END_ROD, at.x, y, at.z, 8, 0.3, 0.3, 0.3, 0.08);
        // the amethyst break is the creature's own death sound (CompanionSounds.DEATH); this is the shards scattering
        level.playSound(null, at.x, y, at.z, CompanionSounds.SHATTER.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
