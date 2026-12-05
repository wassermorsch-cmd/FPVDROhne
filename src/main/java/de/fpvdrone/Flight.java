package de.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

/** Verbindet Funke, Physik und Minecraft-Welt. */
public final class Flight {
    public static final Flight INSTANCE = new Flight();

    public final Radio radio = new Radio();
    public final DronePhysics physics = new DronePhysics();
    public DroneType type = DroneType.TINY_WHOOP;
    public boolean active;
    private boolean armed;
    private boolean keyboardAngle = true;
    private long last;
    private Object level;
    public String message = "";
    private long messageUntil;

    public void say(String text) {
        message = text;
        messageUntil = System.currentTimeMillis() + 3000;
    }

    public boolean hasMessage() {
        return System.currentTimeMillis() < messageUntil;
    }

    public boolean angleMode() {
        Boolean s = radio.angleSwitch();
        return s != null ? s : keyboardAngle;
    }

    public boolean armed() {
        return armed;
    }

    public void toggleMode() {
        if (radio.angleSwitch() != null) say("Modus wird über den Schalter an der Funke gewählt");
        else keyboardAngle = !keyboardAngle;
    }

    public void nextDrone() {
        type = DroneType.values()[(type.ordinal() + 1) % DroneType.values().length];
        say("Drohne: " + type.title);
    }

    public void toggle() {
        if (active) {
            active = false;
        } else if (!radio.connected()) {
            say("Keine Funke gefunden. USB anstecken und 'Joystick' wählen.");
        } else if (!radio.calibrated()) {
            say("Bitte zuerst mit K kalibrieren.");
        } else {
            active = true;
            reset();
        }
    }

    public void reset() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        double yaw = Math.toRadians(player.getYRot());
        physics.reset(player.getX() - Math.sin(yaw) * 1.5, player.getY() + type.radius + 0.05,
                player.getZ() + Math.cos(yaw) * 1.5, player.getYRot());
        level = Minecraft.getInstance().level;
        armed = false;
        last = System.nanoTime();
    }

    /** Einmal pro Bild. */
    public void update() {
        Minecraft mc = Minecraft.getInstance();
        radio.poll();
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - last) / 1e9);
        last = now;
        if (mc.player == null || mc.level != level || !mc.player.isAlive()) {
            active = false;
            return;
        }
        if (mc.isPaused()) return;

        double[] s = radio.sticks();
        if (!radio.connected()) armed = false; // Failsafe
        else if (!armed && s[0] < 0.05) armed = true;
        if (!armed) s = new double[4];

        var world = mc.level;
        DronePhysics.Collision collision = (x, y, z, r) ->
                !world.noCollision(new AABB(x - r, y - r, z - r, x + r, y + r, z + r));

        int steps = Math.max(1, (int) Math.ceil(dt / 0.004));
        for (int i = 0; i < steps; i++) {
            physics.step(dt / steps, type, s[0], s[1], s[2], s[3], angleMode(), collision);
        }
    }

    public Quaternionf cameraRotation() {
        return new Quaternionf(physics.rot).rotateX((float) Math.toRadians(type.camTilt));
    }
}
