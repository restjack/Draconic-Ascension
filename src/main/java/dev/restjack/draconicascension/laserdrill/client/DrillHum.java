package dev.restjack.draconicascension.laserdrill.client;

import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * The Crystal Laser Drill's hum (#375 part 5): a loop of {@code item.laser_drill.hum} (sounds.json points it at vanilla's
 * beacon hum; DA ships no sound files) that follows the player while the beam fires, deeper for Drake and higher up to
 * Chaotic ({@link LaserDrillLook#humPitch}), at the drill's Laser hum setting (#403; {@link LaserDrillLook#humVolume}). Everyone near
 * hears it, like the beam they see. It stops when the beam stops, the hum goes to 0 (or the drill is muted) or the player is gone.
 * #419: a drill with a Muffler on hums at its percent of that for everyone ({@link LaserModules#heardHum}); the module is
 * looked up again every {@link #MUFFLER_CHECK} ticks, not every tick. #420: then times this computer's "Laser Drill
 * sounds" ({@link LookConfig#drillSoundPercent}, {@link LaserDrillMath#heard}); OFF stops it.
 */
final class DrillHum extends AbstractTickableSoundInstance {
    /** #419: ticks between looks at the drill's Muffler. */
    static final int MUFFLER_CHECK = 10;
    private final Player player;
    private boolean ended, muffled;
    private int age;

    DrillHum(Player player, int tier, float volume) {
        super(LaserDrills.HUM.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = volume;
        this.pitch = LaserDrillLook.humPitch(tier);
        this.muffled = LaserModules.active(player.getUseItem()).muffler();
        follow();
    }

    /** Stop at the next sound tick. */
    void end() {
        ended = true;
    }

    @Override
    public void tick() {
        if (ended || player.isRemoved() || !DrillBeams.firing(player)) {
            stop();
            return;
        }
        if (++age % MUFFLER_CHECK == 0) muffled = LaserModules.active(player.getUseItem()).muffler();
        float v = LaserDrillLook.humVolume(LaserDrillMath.heard(LaserDrills.settings(player.getUseItem()).humLevel(), muffled,
                LaserDrillConfig.mufflerPercent(), LookConfig.drillSoundPercent()));
        if (v <= 0) {
            stop();
            return;
        }
        volume = v;
        follow();
    }

    private void follow() {
        x = player.getX();
        y = player.getEyeY();
        z = player.getZ();
    }
}
