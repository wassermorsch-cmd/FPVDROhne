package de.fpvdrone;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

/** Verbindet Funke, Physik und Minecraft-Welt. */
public final class Flight {
    public static final Flight INSTANCE = new Flight();

    public final Radio radio = new Radio();
    public final DronePhysics physics = new DronePhysics();
    private final MotorSound sound = new MotorSound();
    public boolean muted;
    public final Course course = new Course(net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("fpvdrone-strecke.properties"));
    public final Settings settings = new Settings(net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("fpvdrone-einstellungen.properties"));
    public DroneType type = DroneType.TINY_WHOOP;
    public boolean active;
    private boolean armed;
    private boolean lastArmSwitch = true;
    public boolean crashed;
    public double battery = 1;
    public double flightSeconds;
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

    private DroneType heldDrone() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        var item = player.getMainHandItem().getItem();
        for (DroneType t : DroneType.values()) {
            if (FpvDrone.ITEMS[t.ordinal()] == item) return t;
        }
        return null;
    }

    /** Einmal pro Tick: Der Gegenstand in der Haupthand bestimmt die Drohne. */
    public void followHeldItem() {
        DroneType held = heldDrone();
        if (held == null || held == type || settings.open || (active && fromPad)) return;
        type = held;
        say("Drohne: " + type.title);
        if (active) reset();
    }

    public void nextDrone() {
        if (active && fromPad) {
            say("Du fliegst die hingestellte Drohne.");
            return;
        }
        if (heldDrone() != null && !settings.open) {
            say("Die Drohne in deiner Hand ist ausgewählt.");
            return;
        }
        type = DroneType.values()[(type.ordinal() + 1) % DroneType.values().length];
        if (active) reset(); // neue Drohne, neuer Akku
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

    private boolean fromPad;

    /** Nächste hingestellte Drohne im Umkreis von 6 Blöcken, sonst null. Setzt auch den Typ. */
    private net.minecraft.core.BlockPos findPad() {
        var mc = Minecraft.getInstance();
        var center = mc.player.blockPosition();
        net.minecraft.core.BlockPos found = null;
        DroneType foundType = null;
        int best = Integer.MAX_VALUE;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -6; dz <= 6; dz++) {
                    int distance = dx * dx + dy * dy + dz * dz;
                    if (distance >= best) continue;
                    var pos = center.offset(dx, dy, dz);
                    var block = mc.level.getBlockState(pos).getBlock();
                    for (DroneType t : DroneType.values()) {
                        if (FpvDrone.BLOCKS[t.ordinal()] == block) {
                            best = distance;
                            found = pos;
                            foundType = t;
                        }
                    }
                }
            }
        }
        if (foundType != null) type = foundType;
        return found;
    }

    public void reset() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        double yaw = Math.toRadians(player.getYRot());
        var pad = findPad();
        fromPad = pad != null;
        if (pad == null) {
            physics.reset(player.getX() - Math.sin(yaw) * 1.5, player.getY() + type.radius + 0.05,
                    player.getZ() + Math.cos(yaw) * 1.5, player.getYRot());
        } else {
            // knapp hinter der hingestellten Drohne, damit die Kamera nicht im Modell steckt
            double x = pad.getX() + 0.5 + Math.sin(yaw) * 0.9;
            double z = pad.getZ() + 0.5 - Math.cos(yaw) * 0.9;
            double y = pad.getY() + type.radius + 0.02;
            double r = type.radius;
            if (!Minecraft.getInstance().level.noCollision(new AABB(x - r, y - r, z - r, x + r, y + r, z + r))) {
                x = pad.getX() + 0.5;
                z = pad.getZ() + 0.5;
            }
            physics.reset(x, y, z, player.getYRot());
        }
        level = Minecraft.getInstance().level;
        armed = false;
        lastArmSwitch = true; // Schalter muss erst aus, dann wieder an
        crashed = false;
        battery = 1;
        flightSeconds = 0;
        course.restart();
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
        if (mc.isPaused() || settings.open) return;

        double[] s = radio.sticks();
        Boolean armSwitch = radio.armSwitch();
        if (!radio.connected() || crashed || battery <= 0) {
            armed = false; // Failsafe, Crash oder Akku leer
        } else if (armSwitch == null) {
            if (!armed && s[0] < 0.05) armed = true;
        } else if (!armSwitch) {
            armed = false;
        } else if (!lastArmSwitch && s[0] < 0.05) {
            armed = true;
        }
        if (armSwitch != null) lastArmSwitch = armSwitch;
        if (!armed) {
            s = new double[4];
        } else {
            // Bei Halbgas ist der Faktor ungefähr 1
            battery = Math.max(0, battery - dt * (0.2 + 2.26 * Math.pow(s[0], 1.5)) / type.batterySeconds);
            flightSeconds += dt;
        }

        var world = mc.level;
        DronePhysics.Collision collision = (x, y, z, r) ->
                !world.noCollision(new AABB(x - r, y - r, z - r, x + r, y + r, z + r));

        int steps = Math.max(1, (int) Math.ceil(dt / 0.004));
        for (int i = 0; i < steps; i++) {
            double x = physics.pos.x, y = physics.pos.y, z = physics.pos.z;
            physics.step(dt / steps, type, s[0], s[1], s[2], s[3], angleMode(), collision);
            if (!crashed && course.step(dt / steps, type, x, y, z, physics.pos.x, physics.pos.y, physics.pos.z)) {
                say(String.format("Runde: %.2f s", course.lastLap));
            }
        }
        if (physics.impact > type.crashSpeed) {
            crashed = true;
            course.restart();
            armed = false;
        }
        physics.impact = 0;
    }

    public double voltage(double throttle) {
        return type.cells * (3.5 + 0.7 * battery - 0.25 * throttle);
    }

    /** Einmal pro Tick, auch wenn FPV aus ist, damit der Sound sicher verstummt. */
    public void updateSound() {
        Minecraft mc = Minecraft.getInstance();
        boolean running = active && armed && !muted && mc.player != null && !mc.isPaused()
                && radio.connected();
        sound.set(type, running ? radio.sticks()[0] : 0, running, settings.volume / 100.0);
    }

    public String soundStatus() {
        return muted ? "Sound: stumm (B drücken)" : sound.status();
    }

    /** In FPV: Tor an der Drohne. Sonst: Tor dort, wo die Spielfigur steht und hinschaut. */
    public void placeGate() {
        var player = Minecraft.getInstance().player;
        if (active) {
            var forward = physics.rot.transform(new org.joml.Vector3d(0, 0, -1));
            course.add(physics.pos.x, physics.pos.y, physics.pos.z, forward.x, forward.z);
        } else {
            double yaw = Math.toRadians(player.getYRot());
            course.add(player.getX(), player.getY() + Course.HALF, player.getZ(), -Math.sin(yaw), Math.cos(yaw));
        }
        say("Tor " + course.gates.size() + " gesetzt");
    }

    public void removeGate() {
        course.removeLast();
        say("Noch " + course.gates.size() + " Tore");
    }

    public void toggleMenu() {
        if (!settings.open && !(radio.connected() && radio.calibrated())) {
            say("Für das Menü Funke anschließen und kalibrieren.");
            return;
        }
        settings.toggle();
        armed = false;
        lastArmSwitch = true;
        course.restart();
    }

    /** Einmal pro Tick. */
    public void menuTick() {
        if (!settings.open) return;
        double[] s = radio.sticks();
        settings.navigate(type, s[1], s[2], System.currentTimeMillis());
    }

    public Quaternionf cameraRotation() {
        return new Quaternionf(physics.rot).rotateX((float) Math.toRadians(type.camTilt));
    }
}
