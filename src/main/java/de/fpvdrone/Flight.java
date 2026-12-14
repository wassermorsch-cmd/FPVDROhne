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
        System.out.println("[fpvdrone] Meldung: " + text);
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
        System.out.println("[fpvdrone] toggle(): active=" + active + " paired=" + paired() + " tooFar=" + tooFar()
                + " funke=" + radio.connected() + " kalibriert=" + radio.calibrated());
        if (active) {
            active = false;
            land();
        } else if (!paired()) {
            say(remotePad == null && gogglesPad == null
                    ? "Erst verbinden: auf die hingestellte Drohne zielen, Rechtsklick mit Fernbedienung und mit Goggles."
                    : remotePad == null ? "Fernbedienung ist noch nicht verbunden."
                    : gogglesPad == null ? "Goggles sind noch nicht verbunden."
                    : "Fernbedienung und Goggles gehören nicht zur selben Drohne (oder sie wurde abgebaut).");
        } else if (tooFar()) {
            say("Du bist zu weit von der verbundenen Drohne weg (max. 10 Blöcke).");
        } else if (!radio.connected()) {
            say("Keine Funke gefunden. USB anstecken und 'Joystick' wählen.");
        } else if (!radio.calibrated()) {
            say("Bitte zuerst mit K kalibrieren.");
        } else {
            active = true;
            reset();
            removePad();
            if (!startPlayerFlight()) equipForFlight();
        }
    }

    private boolean fromPad;
    private net.minecraft.core.BlockPos remotePad, gogglesPad;

    /** Typ der Drohne, die an dieser Stelle steht, sonst null. */
    public DroneType padType(net.minecraft.core.BlockPos pos) {
        var block = Minecraft.getInstance().level.getBlockState(pos).getBlock();
        for (DroneType t : DroneType.values()) {
            if (FpvDrone.BLOCKS[t.ordinal()] == block) return t;
        }
        return null;
    }

    public void pairRemote(net.minecraft.core.BlockPos pos) {
        remotePad = pos;
        say(padType(pos).title + ": Fernbedienung verbunden" + (paired() ? " - Goggles auch, bereit!" : ". Jetzt die Goggles verbinden."));
    }

    public void pairGoggles(net.minecraft.core.BlockPos pos) {
        gogglesPad = pos;
        say(padType(pos).title + ": Goggles verbunden" + (paired() ? " - Fernbedienung auch, bereit!" : ". Jetzt die Fernbedienung verbinden."));
    }

    /** Beim Start verschwindet der Block, denn die Drohne fliegt ja jetzt. */
    private void removePad() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || remotePad == null) return;
        final var pos = remotePad;
        var dim = mc.level.dimension();
        server.execute(() -> {
            var lvl = server.getLevel(dim);
            if (lvl != null) lvl.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        });
    }


    // ---- Chunk-Lader: Der echte Spieler fliegt mit der Drohne, am Startort bleibt eine Pilot-Kopie ----
    /** Chunk-Lader an/aus (Taste C), gilt ab dem nächsten Flug. */
    public boolean chunkMode = true;
    private boolean flyingPlayer;          // Spieler befindet sich (technisch) bei der Drohne
    private double ox, oy, oz;
    private float oyaw, opitch;
    private int returnTicks;
    private int flightTicks;
    private net.minecraft.world.entity.player.Player ghost;
    private net.minecraft.world.entity.Entity vehicle; // Kissen/Sitz, auf dem der Pilot sitzt
    private net.minecraft.world.item.ItemStack savedMain = net.minecraft.world.item.ItemStack.EMPTY;
    private net.minecraft.world.item.ItemStack savedHead = net.minecraft.world.item.ItemStack.EMPTY;

    private static void noPhysics(Object entity, boolean v) {
        try {
            net.minecraft.world.entity.Entity.class.getField("noPhysics").setBoolean(entity, v);
        } catch (Throwable ignored) { }
    }

    private static Object call(Object target, String name, Object... args) {
        try {
            for (var m : target.getClass().getMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
                try { return m.invoke(target, args); } catch (IllegalArgumentException ignored) { }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** Die Kopie bekommt die Spielerinfo (Skin) des echten Spielers, obwohl sie eine eigene Kennung hat. */
    private static void skinFromPlayer(Minecraft mc, net.minecraft.world.entity.player.Player real, Object ghost) {
        boolean set = false;
        Object info = null;
        try {
            var conn = mc.getConnection();
            info = conn == null ? null : call(conn, "getPlayerInfo", real.getUUID());
            if (info != null) {
                for (Class<?> c = ghost.getClass(); c != null; c = c.getSuperclass()) {
                    for (var fl : c.getDeclaredFields()) {
                        if (fl.getType().isInstance(info) && fl.getType().getSimpleName().equals("PlayerInfo")) {
                            fl.setAccessible(true);
                            fl.set(ghost, info);
                            set = true;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            System.out.println("[fpvdrone] Skin-Fehler: " + t);
        }
        System.out.println("[fpvdrone] Skin: Info=" + (info != null) + " Feld gesetzt=" + set);
    }

    /** Pilot-Kopie mit Goggles und Fernbedienung am Startort. */
    private void spawnGhost(Minecraft mc, net.minecraft.world.entity.player.Player real) {
        try {
            Class<?> cls = Class.forName("net.minecraft.client.player.RemotePlayer");
            for (var c : cls.getConstructors()) {
                var pt = c.getParameterTypes();
                if (pt.length != 2 || !pt[0].isInstance(mc.level)) continue;
                Object profile = null;
                for (var m : real.getClass().getMethods()) {
                    if (m.getParameterCount() == 0 && m.getName().toLowerCase().contains("profile")
                            && pt[1].isAssignableFrom(m.getReturnType())) { profile = m.invoke(real); break; }
                }
                if (profile == null) continue;
                var g = (net.minecraft.world.entity.player.Player) c.newInstance(mc.level, profile);
                g.setPos(ox, oy, oz);
                g.setYRot(oyaw);
                g.setXRot(opitch);
                call(g, "setYHeadRot", oyaw);
                call(g, "setYBodyRot", oyaw);
                g.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(FpvDrone.GOGGLES));
                g.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(FpvDrone.REMOTE));
                g.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(FpvDrone.POSE));
                call(g, "setId", -48151);
                skinFromPlayer(mc, real, g);
                call(g, "setPose", real.getPose());
                call(g, "setUUID", java.util.UUID.randomUUID()); // sonst "Duplicate entity UUID": Skin kommt weiter ueber das Profil
                call(mc.level, "addEntity", g);
                if (vehicle != null) call(g, "startRiding", vehicle); // Pilot-Kopie sitzt weiter
                ghost = g;
                return;
            }
        } catch (Throwable t) {
            ghost = null;
        }
    }

    /** Spieler fliegt mit. Gibt false zurück, wenn der Chunk-Lader nicht geht (dann gilt das alte Verhalten). */
    private boolean startPlayerFlight() {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        var server = mc.getSingleplayerServer();
        System.out.println("[fpvdrone] Flugstart: chunkMode=" + chunkMode + " player=" + (p != null)
                + " server=" + (server != null) + " level=" + (mc.level != null));
        if (!chunkMode || p == null || server == null || mc.level == null) return false;
        ox = p.getX(); oy = p.getY(); oz = p.getZ();
        oyaw = p.getYRot(); opitch = p.getXRot();
        vehicle = p.getVehicle();
        System.out.println("[fpvdrone] Pilot: Fahrzeug=" + vehicle + " Pose=" + p.getPose());
        if (vehicle != null) {
            call(p, "stopRiding");
            var vid = p.getUUID();
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayer(vid);
                if (sp != null) call(sp, "stopRiding");
            });
        }
        spawnGhost(mc, p);
        // lokal ausblenden, was an der echten Spielerfigur sichtbar wäre (nur Anzeige, nichts wird verändert)
        savedMain = p.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND);
        savedHead = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
        p.setInvisible(true);
        noPhysics(p, true);
        var id = p.getUUID();
        server.execute(() -> {
            var sp = server.getPlayerList().getPlayer(id);
            if (sp != null) noPhysics(sp, true);
        });
        flyingPlayer = true;
        returnTicks = 0;
        flightTicks = 0;
        System.out.println("[fpvdrone] Chunk-Lader v2 gestartet, Geist=" + (ghost != null)
                + " Start=" + (int) ox + "," + (int) oy + "," + (int) oz);
        return true;
    }

    /** Jeden Tick: Spieler bei der Drohne halten, nach dem Flug sicher zurückbringen. */
    public void playerFlightTick() {
        if (!flyingPlayer) return;
        var mc = Minecraft.getInstance();
        var p = mc.player;
        var server = mc.getSingleplayerServer();
        if (p == null || server == null || mc.level == null) { flyingPlayer = false; ghost = null; return; }
        double x, y, z;
        if (active) {
            x = physics.pos.x; y = physics.pos.y - p.getEyeHeight(); z = physics.pos.z; // Augen genau an der Drohne, sonst Block-Overlay an der Decke
        } else {
            x = ox; y = oy; z = oz;
            returnTicks++;
        }
        p.setPos(x, y, z);
        p.setDeltaMovement(0, 0, 0);
        p.setOnGround(true);
        var id = p.getUUID();
        final double fx = x, fy = y, fz = z;
        final boolean log = (++flightTicks % 40) == 1;
        server.execute(() -> {
            var sp = server.getPlayerList().getPlayer(id);
            if (sp == null) { if (log) System.out.println("[fpvdrone] Server-Spieler nicht gefunden"); return; }
            // Server-Spieler direkt zur Drohne setzen, damit der Server dort Chunks laedt
            noPhysics(sp, true);
            sp.setPos(fx, fy, fz);
            sp.setDeltaMovement(0, 0, 0);
            if (sp.isAlive() && sp.getHealth() < sp.getMaxHealth()) sp.setHealth(sp.getMaxHealth());
            if (log) System.out.println("[fpvdrone] Tick " + flightTicks + ": Ziel " + (int) fx + "," + (int) fy + "," + (int) fz
                    + " Server-Spieler " + (int) sp.getX() + "," + (int) sp.getY() + "," + (int) sp.getZ()
                    + " Chunk geladen=" + sp.level().hasChunkAt(net.minecraft.core.BlockPos.containing(fx, fy, fz)));
        });
        if (!active) {
            // erst loslassen, wenn der Boden am Startort wieder geladen ist
            boolean loaded = mc.level.hasChunkAt(net.minecraft.core.BlockPos.containing(ox, oy, oz));
            if ((loaded && returnTicks >= 15) || returnTicks > 400) endPlayerFlight(mc, p, server);
        }
    }

    private void endPlayerFlight(Minecraft mc, net.minecraft.world.entity.player.Player p, net.minecraft.server.MinecraftServer server) {
        flyingPlayer = false;
        System.out.println("[fpvdrone] Chunk-Lader beendet nach " + returnTicks + " Rueckkehr-Ticks");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, savedMain);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, savedHead);
        p.setInvisible(false);
        noPhysics(p, false);
        p.setDeltaMovement(0, 0, 0);
        if (ghost != null) {
            if (vehicle != null) call(ghost, "stopRiding");
            try { ghost.discard(); } catch (Throwable ignored) { }
            ghost = null;
        }
        var id = p.getUUID();
        final var v = vehicle;
        vehicle = null;
        if (v != null) {
            call(p, "startRiding", v);
            server.execute(() -> {
                var sp = server.getPlayerList().getPlayer(id);
                if (sp == null) return;
                Object e = call(sp.level(), "getEntity", v.getId());
                if (e != null) call(sp, "startRiding", e);
            });
        }
        server.execute(() -> {
            var sp = server.getPlayerList().getPlayer(id);
            if (sp != null) noPhysics(sp, false);
        });
        say("Zurück beim Piloten.");
    }

    public void toggleChunkMode() {
        chunkMode = !chunkMode;
        say(chunkMode ? "Chunk-Lader an (ab dem nächsten Flug)" : "Chunk-Lader aus (ab dem nächsten Flug)");
    }

    /** Beim Verlassen der Welt: Zustand zurücksetzen. */
    public void forgetPlayerFlight() { flyingPlayer = false; ghost = null; vehicle = null; }

    /** Beim Start: Brille auf den Kopf, Fernbedienung in die Hand. */
    private void equipForFlight() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            var inv = p.getInventory();
            var head = net.minecraft.world.entity.EquipmentSlot.HEAD;
            if (p.getItemBySlot(head).getItem() != FpvDrone.GOGGLES) {
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    var s = inv.getItem(i);
                    if (s.getItem() != FpvDrone.GOGGLES) continue;
                    var one = s.copyWithCount(1);
                    s.shrink(1);
                    var old = p.getItemBySlot(head).copy();
                    p.setItemSlot(head, one);
                    if (!old.isEmpty() && !inv.add(old)) net.minecraft.world.Containers.dropItemStack(p.level(), p.getX(), p.getY(), p.getZ(), old);
                    break;
                }
            }
            var main = net.minecraft.world.InteractionHand.MAIN_HAND;
            var off = net.minecraft.world.InteractionHand.OFF_HAND;
            if (p.getItemInHand(main).getItem() != FpvDrone.REMOTE && p.getItemInHand(off).getItem() != FpvDrone.REMOTE) {
                takeRemote(p);
            }
            // zweite Hand: eine Attrappe, solange man fliegt
            if (p.getItemInHand(off).isEmpty() && p.getItemInHand(main).getItem() == FpvDrone.REMOTE) {
                p.setItemInHand(off, new net.minecraft.world.item.ItemStack(FpvDrone.POSE));
                offhandDummy = true;
            }
        });
    }

    private boolean offhandDummy;

    private void takeRemote(net.minecraft.server.level.ServerPlayer p) {
        var inv = p.getInventory();
        var main = net.minecraft.world.InteractionHand.MAIN_HAND;
        {
            for (int j = 0; j < inv.getContainerSize(); j++) {
                var r = inv.getItem(j);
                if (r.getItem() != FpvDrone.REMOTE) continue;
                var remote = r.copy();
                var inHand = p.getItemInHand(main).copy();
                inv.setItem(j, inHand); // leer oder der bisherige Gegenstand wandert an den Platz der Fernbedienung
                p.setItemInHand(main, remote);
                break;
            }
        }
    }

    /** Brille wieder absetzen: zurück ins Inventar. */
    private void takeOffGoggles() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) return;
        var id = mc.player.getUUID();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            if (offhandDummy) {
                offhandDummy = false;
                var off = net.minecraft.world.InteractionHand.OFF_HAND;
                if (p.getItemInHand(off).getItem() == FpvDrone.POSE) p.setItemInHand(off, net.minecraft.world.item.ItemStack.EMPTY);
            }
            var worn = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
            if (worn.getItem() != FpvDrone.GOGGLES) return;
            var copy = worn.copy();
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
            if (!p.getInventory().add(copy)) net.minecraft.world.Containers.dropItemStack(p.level(), p.getX(), p.getY(), p.getZ(), copy);
        });
    }

    /** Beim Beenden: Die Drohne steht danach genau dort, wo sie gelandet ist. */
    private void land() {
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server == null || mc.level == null || remotePad == null) return;
        DroneType t = type;
        var from = remotePad;
        int x = (int) Math.floor(physics.pos.x);
        int z = (int) Math.floor(physics.pos.z);
        int y = (int) Math.floor(physics.pos.y);
        var target = new net.minecraft.core.BlockPos(x, y, z);
        // nach unten bis auf festen Boden suchen
        for (int i = 0; i < 64 && target.getY() > mc.level.getMinY(); i++) {
            var below = target.below();
            if (!mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) break;
            target = below;
        }
        for (int i = 0; i < 4 && !mc.level.getBlockState(target).isAir(); i++) target = target.above();
        if (!mc.level.getBlockState(target).isAir()) target = from;
        final var to = target;
        final var block = FpvDrone.BLOCKS[t.ordinal()];
        var dim = mc.level.dimension();
        server.execute(() -> {
            var lvl = server.getLevel(dim);
            if (lvl == null) return;
            lvl.setBlock(to, block.defaultBlockState(), 3);
        });
        takeOffGoggles();
        remotePad = to;
        gogglesPad = to;
        say(t.title + ": gelandet. Fernbedienung und Goggles bleiben verbunden.");
    }

    private boolean tooFar() {
        var p = Minecraft.getInstance().player;
        return p.distanceToSqr(remotePad.getX() + 0.5, remotePad.getY() + 0.5, remotePad.getZ() + 0.5) > 100;
    }

    /** Fernbedienung und Goggles gehören zur selben, noch stehenden Drohne. */
    public boolean paired() {
        return remotePad != null && remotePad.equals(gogglesPad) && Minecraft.getInstance().level != null
                && (active || padType(remotePad) != null);
    }

    /** Nächste hingestellte Drohne im Umkreis von 6 Blöcken, sonst null. Setzt auch den Typ. */
    private net.minecraft.core.BlockPos findPad() {
        var mc = Minecraft.getInstance();
        if (paired()) {
            DroneType t = padType(remotePad); // null, solange die Drohne fliegt (Block ist dann weg)
            if (t != null) type = t;
            return remotePad;
        }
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
        noSignal = false;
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
            if (active && mc.player != null && mc.level == level) land();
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

        Quaternionf prevRot = cameraRotation();
        var prevPos = new org.joml.Vector3d(physics.pos);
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
        if (!noSignal && world.getFluidState(net.minecraft.core.BlockPos.containing(physics.pos.x, physics.pos.y, physics.pos.z))
                .is(net.minecraft.tags.FluidTags.WATER)) {
            // Wasser: Drohne ist kaputt, Signal bleibt weg bis zum Zurücksetzen (J)
            noSignal = true;
            frozenRot = prevRot; // kurzes Standbild, dann Rauschen
            frozenPos = prevPos;
            freezeUntil = System.nanoTime() + 600_000_000L;
            crashed = true;
            armed = false;
            course.restart();
            say("Drohne abgesoffen. J setzt zurück.");
        }
        hitMobs(dt);
    }

    /** Unter Wasser: Bild weg, nur Rauschen. */
    public boolean noSignal;
    public Quaternionf frozenRot = new Quaternionf();
    public org.joml.Vector3d frozenPos = new org.joml.Vector3d();
    private long freezeUntil;

    /** Kurz nach dem Wasserkontakt steht das Bild still. */
    public boolean freezing() { return noSignal && System.nanoTime() < freezeUntil; }

    /** Erst nach dem Standbild kommt das Rauschen. */
    public boolean signalLost() { return noSignal && System.nanoTime() >= freezeUntil; }
    private double hitCooldown;

    /** Mit Tempo in ein Lebewesen fliegen tut weh. */
    private void hitMobs(double dt) {
        hitCooldown -= dt;
        double speed = physics.vel.length();
        var mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (hitCooldown > 0 || speed < 1 || server == null || mc.player == null) return;
        double r = type.radius + 0.3;
        var box = new AABB(physics.pos.x - r, physics.pos.y - r, physics.pos.z - r,
                physics.pos.x + r, physics.pos.y + r, physics.pos.z + r);
        var me = mc.player;
        var hits = mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box, e -> e != me && e != ghost);
        if (hits.isEmpty()) return;
        hitCooldown = 0.5;
        // leicht vom Mob wegstoßen
        var mob = hits.get(0);
        double dx = physics.pos.x - mob.getX();
        double dy = physics.pos.y - (mob.getY() + mob.getBbHeight() / 2);
        double dz = physics.pos.z - mob.getZ();
        double len = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double push = Math.min(4, 1.5 + speed * 0.25);
        physics.vel.mul(0.25).add(dx / len * push, dy / len * push * 0.5, dz / len * push);
        if (speed < 3) return; // langsam: nur Stoß, kein Schaden
        final float damage = (float) Math.min(20, (speed - 2) * 0.8);
        var dim = mc.level.dimension();
        var id = me.getUUID();
        server.execute(() -> {
            var lvl = server.getLevel(dim);
            var p = server.getPlayerList().getPlayer(id);
            if (lvl == null || p == null) return;
            for (var e : lvl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box, x -> x != p)) {
                e.hurtServer(lvl, lvl.damageSources().playerAttack(p), damage);
            }
        });
        say(String.format("Treffer! %.0f Schaden", damage));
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
        sound.speed(running ? physics.vel.length() : 0);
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
