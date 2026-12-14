package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Client particles and sounds for the Rift Vault's look (job 19, run 2b; docs/jobs/19-vault-design.md "Motion"). Only
 * vanilla particle types, so no client class is needed: called from the vault's block events on the client.
 */
public final class VaultEffects {
    private VaultEffects() {}

    /**
     * The look's lite colour (trim highlights): Drake, Wyvern, Draconic, Chaotic (0xRRGGBB, from {@link TierColours#lite},
     * #251), then Creative (#503, {@link CreativeLook#LITE}).
     */
    public static final int[] LITE = new int[CreativeLook.LOOK + 1];
    /** The look's trim colour, also the swirl's tint (0xRRGGBB, the shared tier palette {@link TierColours}, #251; Creative pink #503). */
    public static final int[] TRIM = new int[CreativeLook.LOOK + 1];

    static {
        for (int t = 0; t < 4; t++) {
            LITE[t] = TierColours.lite(t) & 0xFFFFFF;
            TRIM[t] = TierColours.rgb(t);
        }
        LITE[CreativeLook.LOOK] = CreativeLook.LITE;
        TRIM[CreativeLook.LOOK] = CreativeLook.RGB;
    }

    /** #503: the look index of a vault: its tier (clamped), or {@link CreativeLook#LOOK} for the Creative Vault. */
    public static int look(int tier, boolean creative) {
        return CreativeLook.look(creative, VaultLogic.tier(tier));
    }

    /** Remote open: motes in the look's lite colour ({@link #look}) rise in a ring round the vault, with a soft charge sound. */
    static void shimmer(Level level, BlockPos pos, int look) {
        RandomSource r = level.getRandom();
        DustParticleOptions dust = new DustParticleOptions(LITE[look], 0.8F);
        for (int i = 0; i < 40; i++) {
            double a = r.nextDouble() * Math.PI * 2, rad = 0.55 + r.nextDouble() * 0.15;
            double x = pos.getX() + 0.5 + Math.cos(a) * rad, z = pos.getZ() + 0.5 + Math.sin(a) * rad, y = pos.getY() + r.nextDouble() * 0.9;
            level.addParticle(i % 3 == 0 ? ParticleTypes.END_ROD : dust, x, y, z, 0, 0.03 + r.nextDouble() * 0.03, 0);
        }
        level.playLocalSound(pos, RiftVaults.SOUND_REMOTE.get(), SoundSource.BLOCKS, 0.3F, 1.4F, false);
    }

    /** Kit tier-up: the lid bursts open (the renderer does that), a shimmer rises out of it, beacon and end-portal sounds. */
    static void burst(Level level, BlockPos pos, int look) {
        RandomSource r = level.getRandom();
        DustParticleOptions dust = new DustParticleOptions(TRIM[look], 1.2F);
        for (int i = 0; i < 30; i++) {
            double x = pos.getX() + 0.2 + r.nextDouble() * 0.6, z = pos.getZ() + 0.2 + r.nextDouble() * 0.6;
            level.addParticle(i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : dust, x, pos.getY() + 0.7, z,
                    (r.nextDouble() - 0.5) * 0.05, 0.08 + r.nextDouble() * 0.08, (r.nextDouble() - 0.5) * 0.05);
        }
        level.playLocalSound(pos, RiftVaults.SOUND_UPGRADE.get(), SoundSource.BLOCKS, 0.6F, 1.0F, false);
        level.playLocalSound(pos, RiftVaults.SOUND_UPGRADE_FILL.get(), SoundSource.BLOCKS, 0.6F, 0.8F, false);
    }
}
