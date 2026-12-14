package de.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Zeichnet die Tore ins Bild, indem die 3D-Punkte selbst auf den Bildschirm projiziert werden. */
final class GateOverlay {
    private GateOverlay() {}

    static void draw(GuiGraphicsExtractor g, Flight f) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        double focal = h / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        Quaterniond inverse = new Quaterniond(f.physics.rot)
                .rotateX(Math.toRadians(f.type.camTilt)).conjugate();

        for (int i = 0; i < f.course.gates.size(); i++) {
            Course.Gate gate = f.course.gates.get(i);
            int color = i == f.course.next ? 0xFFFFDD00 : 0x90FFFFFF;
            double r = Course.HALF;
            for (int s = 0; s <= 48; s++) {
                double a = -r + 2 * r * s / 48.0;
                dot(g, f, inverse, focal, gate, a, -r, color);
                dot(g, f, inverse, focal, gate, a, r, color);
                dot(g, f, inverse, focal, gate, -r, a, color);
                dot(g, f, inverse, focal, gate, r, a, color);
            }
            int[] c = project(f, inverse, focal, w, h, gate.x(), gate.y(), gate.z());
            if (c != null) g.text(mc.font, Integer.toString(i + 1), c[0] - 2, c[1] - 4, color, true);
        }
    }

    /** Das H der Startplaetze, flach auf dem Boden, durch alles hindurch sichtbar (wie die Tore). */
    static void drawPads(GuiGraphicsExtractor g, Flight f) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        double focal = h / 2.0 / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
        Quaterniond inverse = new Quaterniond(f.physics.rot)
                .rotateX(Math.toRadians(f.type.camTilt)).conjugate();
        int color = 0xFFF0B400, soft = 0x90F0B400;
        for (var pad : PadMarkers.PADS) {
            double cx = pad.getX() + 0.5, cy = pad.getY() + 0.1, cz = pad.getZ() + 0.5;
            if (f.physics.pos.distanceSquared(cx, cy, cz) > 200 * 200) continue;
            for (double t = -0.45; t <= 0.451; t += 0.075) {
                padDot(g, f, inverse, focal, w, h, cx - 0.35, cy, cz + t, color);
                padDot(g, f, inverse, focal, w, h, cx + 0.35, cy, cz + t, color);
            }
            for (double t = -0.30; t <= 0.301; t += 0.075) padDot(g, f, inverse, focal, w, h, cx + t, cy, cz, color);
            for (double t = 0.6; t <= 2.0; t += 0.2) padDot(g, f, inverse, focal, w, h, cx, cy + t, cz, soft);
        }
    }

    private static void padDot(GuiGraphicsExtractor g, Flight f, Quaterniond inverse, double focal, int w, int h,
                               double x, double y, double z, int color) {
        int[] p = project(f, inverse, focal, w, h, x, y, z);
        if (p != null) g.fill(p[0], p[1], p[0] + 2, p[1] + 2, color);
    }

    private static void dot(GuiGraphicsExtractor g, Flight f, Quaterniond inverse, double focal,
                            Course.Gate gate, double side, double up, int color) {
        int[] p = project(f, inverse, focal, g.guiWidth(), g.guiHeight(),
                gate.x() - gate.nz() * side, gate.y() + up, gate.z() + gate.nx() * side);
        if (p != null) g.fill(p[0], p[1], p[0] + 2, p[1] + 2, color);
    }

    private static int[] project(Flight f, Quaterniond inverse, double focal, int w, int h,
                                 double x, double y, double z) {
        Vector3d v = inverse.transform(new Vector3d(x, y, z).sub(f.physics.pos));
        if (v.z > -0.2) return null; // hinter der Kamera
        int sx = (int) Math.round(w / 2.0 + focal * v.x / -v.z);
        int sy = (int) Math.round(h / 2.0 - focal * v.y / -v.z);
        return sx < 0 || sy < 0 || sx >= w || sy >= h ? null : new int[] {sx, sy};
    }
}
