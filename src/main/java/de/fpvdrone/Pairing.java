package de.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Rechtsklick mit Fernbedienung oder Goggles:
 * auf eine hingestellte Drohne zielen = verbinden; Goggles ohne Ziel = Flug starten oder beenden.
 */
final class Pairing {
    private Pairing() {}

    static InteractionResult onUse(Player player, Level world, InteractionHand hand) {
        var item = player.getItemInHand(hand).getItem();
        boolean goggles = item == FpvDrone.GOGGLES;
        boolean remote = item == FpvDrone.REMOTE;
        if (!goggles && !remote) return InteractionResult.PASS;

        System.out.println("[fpvdrone] Rechtsklick mit " + (goggles ? "Goggles" : "Fernbedienung") + " (clientseitig=" + (world == Minecraft.getInstance().level) + ")");
        Minecraft mc = Minecraft.getInstance();
        boolean wasActive = Flight.INSTANCE.active;
        if (world == mc.level) { // nur auf der Client-Seite handeln, der Server soll nur nichts anziehen lassen
            Flight flight = Flight.INSTANCE;
            BlockPos target = targetedDrone(mc, flight);
            if (remote) {
                if (target == null) flight.say("Zum Verbinden auf eine hingestellte Drohne zielen.");
                else flight.pairRemote(target);
            } else if (target != null && !flight.active) {
                flight.pairGoggles(target);
            } else {
                flight.toggle();
            }
        }
        // Goggles: beim Flugstart normal aufsetzen (PASS), sonst nicht (SUCCESS)
        return goggles ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static BlockPos targetedDrone(Minecraft mc, Flight flight) {
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (flight.padType(pos) != null) return pos;
        }
        return null;
    }
}
