package dev.restjack.draconicascension.elevator.client;

import dev.restjack.draconicascension.elevator.ElevatorBlock;
import dev.restjack.draconicascension.elevator.ElevatorNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Elevator Crystal keys (#358). Vanilla sends no jump event to the server, so, as other elevator mods do, the client
 * watches its own keys: at the start of each client tick, only while the player stands on an Elevator Crystal (one
 * block look-up, and only when on the ground), a fresh press of jump sends {@link ElevatorNet.Use} up and a fresh press
 * of sneak sends it down. A key held while stepping on, or still held after a move, does nothing until it is let go,
 * so one press is one floor. The server checks everything again.
 */
public final class ElevatorClient {
    private ElevatorClient() {}

    /** The keys' state last tick; true while off an elevator, so only a press made on one counts. */
    private static boolean wasJump = true, wasSneak = true;

    public static void register(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.screen != null || !p.onGround() || p.isSpectator() || p.isPassenger()
                || p.getAbilities().flying || !(mc.level.getBlockState(p.getOnPos()).getBlock() instanceof ElevatorBlock)) {
            wasJump = wasSneak = true;
            return;
        }
        boolean jump = mc.options.keyJump.isDown(), sneak = mc.options.keyShift.isDown();
        if (jump && !wasJump) ClientPacketDistributor.sendToServer(new ElevatorNet.Use(true));
        else if (sneak && !wasSneak) ClientPacketDistributor.sendToServer(new ElevatorNet.Use(false));
        wasJump = jump;
        wasSneak = sneak;
    }
}
