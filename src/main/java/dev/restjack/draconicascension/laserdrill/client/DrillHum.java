package dev.restjack.draconicascension.laserdrill.client;

import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * The Crystal Laser Drill's hum (#375 part 5): a loop of {@code item.laser_drill.hum} (sounds.json points it at vanilla's
 * beacon hum; DA ships no sound files) that follows the player while the beam fires, deeper for Drake and higher up to
 * Chaotic ({@link LaserDrillLook#humPitch}), at the drill's Laser hum setting (#403; {@link LaserDrillLook#humVolume}). Everyone near
 * hears it, like the beam they see. It stops when the beam stops, the hum goes to 0 (or the drill is muted) or the player is gone.
 */
final class DrillHum extends AbstractTickableSoundInstance {
    private final Player player;
    private boolean ended;

    DrillHum(Player player, int tier, float volume) {
        super(LaserDrills.HUM.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.player = player;
        this.looping = true;
        this.delay = 0;
        this.volume = volume;
        this.pitch = LaserDrillLook.humPitch(tier);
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
        float v = LaserDrillLook.humVolume(LaserDrills.settings(player.getUseItem()).humLevel());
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
