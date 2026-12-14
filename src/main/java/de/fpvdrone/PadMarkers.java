package de.fpvdrone;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Merkt sich die Startplatz-Bloecke in der Naehe, damit das H im Flug durch alles hindurch zu sehen ist. */
final class PadMarkers {
    private PadMarkers() {}

    static final Set<BlockPos> PADS = new HashSet<>();
    private static int ticks;
    private static int lastCount = -1;

    static void tick(Flight f) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || FpvDrone.STARTPLATZ == null) { PADS.clear(); return; }
        if (ticks++ % 20 != 0) return;
        Level lvl = mc.level;
        PADS.removeIf(p -> lvl.hasChunkAt(p) && !lvl.getBlockState(p).is(FpvDrone.STARTPLATZ));
        if (f.active) scan(lvl, f.physics.pos.x, f.physics.pos.y, f.physics.pos.z, 12, 6);
        else scan(lvl, mc.player.getX(), mc.player.getY(), mc.player.getZ(), 16, 6);
        report();
    }

    private static void scan(Level lvl, double cx, double cy, double cz, int r, int ry) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int x0 = (int) Math.floor(cx), y0 = (int) Math.floor(cy), z0 = (int) Math.floor(cz);
        for (int x = x0 - r; x <= x0 + r; x++)
            for (int z = z0 - r; z <= z0 + r; z++)
                for (int y = y0 - ry; y <= y0 + ry; y++) {
                    m.set(x, y, z);
                    if (lvl.hasChunkAt(m) && lvl.getBlockState(m).is(FpvDrone.STARTPLATZ)) PADS.add(m.immutable());
                }
    }

    static void report() {
        if (PADS.size() != lastCount) {
            lastCount = PADS.size();
            System.out.println("[fpvdrone] Startplaetze bekannt: " + lastCount);
        }
    }
}
