package de.fpvdrone;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Menü im OSD, bedient mit dem rechten Stick. Speichert Rates, Expo, Kamerawinkel und Lautstärke. */
public final class Settings {
    private static final String[] NAMES = {
        "Rate Roll/Pitch", "Rate Yaw", "Expo", "Kamerawinkel", "Motorlautstärke", "Diese Drohne: Standard"
    };

    public boolean open;
    public int row;
    public int volume = 100;
    private final double[][] defaults = new double[DroneType.values().length][];
    private final Path file;
    private int held;
    private long nextRepeat;

    public Settings(Path file) {
        this.file = file;
        for (DroneType t : DroneType.values()) defaults[t.ordinal()] = values(t);
        load();
    }

    private static double[] values(DroneType t) {
        return new double[] {t.maxRate, t.yawRate, t.expo, t.camTilt};
    }

    private static void apply(DroneType t, double[] v) {
        t.maxRate = clamp(v[0], 100, 1200);
        t.yawRate = clamp(v[1], 100, 900);
        t.expo = clamp(v[2], 0, 0.9);
        t.camTilt = clamp(v[3], 0, 60);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public void toggle() {
        open = !open;
        held = 9; // Stick muss erst zur Mitte
        if (!open) save();
    }

    /** Einmal pro Tick bei offenem Menü. */
    public void navigate(DroneType type, double roll, double pitch, long now) {
        int dir = pitch > 0.6 ? 1 : pitch < -0.6 ? 2 : roll < -0.6 ? 3 : roll > 0.6 ? 4 : 0;
        if (dir == 0) {
            if (Math.abs(roll) < 0.3 && Math.abs(pitch) < 0.3) held = 0;
            return;
        }
        if (held == 9 || (dir == held && now < nextRepeat)) return;
        nextRepeat = now + (dir == held ? 150 : 400);
        held = dir;
        if (dir == 1) row = (row + NAMES.length - 1) % NAMES.length;
        else if (dir == 2) row = (row + 1) % NAMES.length;
        else change(type, dir == 3 ? -1 : 1);
    }

    private void change(DroneType t, int sign) {
        double[] v = values(t);
        switch (row) {
            case 0 -> v[0] += 25 * sign;
            case 1 -> v[1] += 25 * sign;
            case 2 -> v[2] = Math.round((v[2] + 0.05 * sign) * 100) / 100.0;
            case 3 -> v[3] += sign;
            case 4 -> volume = (int) clamp(volume + 10 * sign, 0, 200);
            default -> {
                if (sign > 0) v = defaults[t.ordinal()].clone();
            }
        }
        apply(t, v);
    }

    public int rows() {
        return NAMES.length;
    }

    public String line(DroneType t, int i) {
        String value = switch (i) {
            case 0 -> Math.round(t.maxRate) + " Grad/s";
            case 1 -> Math.round(t.yawRate) + " Grad/s";
            case 2 -> String.format("%.2f", t.expo);
            case 3 -> Math.round(t.camTilt) + " Grad";
            case 4 -> volume + " %";
            default -> "Stick rechts";
        };
        return (i == row ? "> " : "  ") + NAMES[i] + ":  " + value;
    }

    private void load() {
        if (file == null || !Files.exists(file)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
            volume = (int) clamp(Integer.parseInt(p.getProperty("volume", "100")), 0, 200);
            for (DroneType t : DroneType.values()) {
                String s = p.getProperty(t.name());
                if (s == null) continue;
                String[] a = s.split(";");
                apply(t, new double[] {Double.parseDouble(a[0]), Double.parseDouble(a[1]),
                        Double.parseDouble(a[2]), Double.parseDouble(a[3])});
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[fpvdrone] Einstellungen nicht geladen: " + e);
        }
    }

    private void save() {
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("volume", Integer.toString(volume));
        for (DroneType t : DroneType.values()) {
            p.setProperty(t.name(), t.maxRate + ";" + t.yawRate + ";" + t.expo + ";" + t.camTilt);
        }
        try (Writer w = Files.newBufferedWriter(file)) {
            p.store(w, "FPV Drone Einstellungen");
        } catch (IOException e) {
            System.err.println("[fpvdrone] Einstellungen nicht gespeichert: " + e);
        }
    }
}
