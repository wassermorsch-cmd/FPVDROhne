package de.fpvdrone;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Rennstrecke: Tore, Reihenfolge, Zeiten. Ohne Minecraft-Abhängigkeiten. */
public final class Course {
    public static final double HALF = 1.5; // Tore sind 3 x 3 Blöcke

    /** Mittelpunkt und waagerechte Durchflugrichtung (nx, nz). */
    public record Gate(double x, double y, double z, double nx, double nz) {}

    public final List<Gate> gates = new ArrayList<>();
    public int next;
    public double time, lastLap;
    public boolean running;
    private final double[] best = new double[DroneType.values().length];
    private final Path file;

    public Course(Path file) {
        this.file = file;
        load();
    }

    public double best(DroneType type) {
        return best[type.ordinal()];
    }

    public void add(double x, double y, double z, double dx, double dz) {
        double len = Math.hypot(dx, dz);
        if (len < 0.1) {
            dx = 0;
            dz = 1;
            len = 1;
        }
        gates.add(new Gate(x, y, z, dx / len, dz / len));
        changed();
    }

    public void removeLast() {
        if (gates.isEmpty()) return;
        gates.remove(gates.size() - 1);
        changed();
    }

    /** Geänderte Strecke: alte Bestzeiten gelten nicht mehr. */
    private void changed() {
        java.util.Arrays.fill(best, 0);
        lastLap = 0;
        restart();
        save();
    }

    public void restart() {
        next = 0;
        time = 0;
        running = false;
    }

    /** Ein Physikschritt von (ax,ay,az) nach (bx,by,bz). Gibt true bei fertiger Runde zurück. */
    public boolean step(double dt, DroneType type, double ax, double ay, double az,
                        double bx, double by, double bz) {
        if (running) time += dt;
        if (gates.isEmpty() || !passes(gates.get(next), ax, ay, az, bx, by, bz)) return false;
        boolean finished = false;
        if (next == 0) {
            if (running) {
                lastLap = time;
                if (best(type) == 0 || time < best(type)) best[type.ordinal()] = time;
                finished = true;
                save();
            }
            running = true;
            time = 0;
        }
        next = (next + 1) % gates.size();
        return finished;
    }

    private static boolean passes(Gate g, double ax, double ay, double az, double bx, double by, double bz) {
        double before = (ax - g.x) * g.nx + (az - g.z) * g.nz;
        double after = (bx - g.x) * g.nx + (bz - g.z) * g.nz;
        if (!(before < 0 && after >= 0)) return false; // nur in Torrichtung
        double t = before / (before - after);
        double x = ax + (bx - ax) * t, y = ay + (by - ay) * t, z = az + (bz - az) * t;
        double side = -(x - g.x) * g.nz + (z - g.z) * g.nx;
        return Math.abs(side) <= HALF && Math.abs(y - g.y) <= HALF;
    }

    private void load() {
        if (file == null || !Files.exists(file)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
            int count = Integer.parseInt(p.getProperty("count", "0"));
            for (int i = 0; i < count; i++) {
                String[] v = p.getProperty("gate" + i).split(";");
                gates.add(new Gate(Double.parseDouble(v[0]), Double.parseDouble(v[1]), Double.parseDouble(v[2]),
                        Double.parseDouble(v[3]), Double.parseDouble(v[4])));
            }
            for (DroneType t : DroneType.values()) {
                best[t.ordinal()] = Double.parseDouble(p.getProperty("best." + t.name(), "0"));
            }
        } catch (IOException | RuntimeException e) {
            gates.clear();
            System.err.println("[fpvdrone] Strecke nicht geladen: " + e);
        }
    }

    private void save() {
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("count", Integer.toString(gates.size()));
        for (int i = 0; i < gates.size(); i++) {
            Gate g = gates.get(i);
            p.setProperty("gate" + i, g.x + ";" + g.y + ";" + g.z + ";" + g.nx + ";" + g.nz);
        }
        for (DroneType t : DroneType.values()) p.setProperty("best." + t.name(), Double.toString(best(t)));
        try (Writer w = Files.newBufferedWriter(file)) {
            p.store(w, "FPV Drone Strecke");
        } catch (IOException e) {
            System.err.println("[fpvdrone] Strecke nicht gespeichert: " + e);
        }
    }
}
