package de.fpvdrone;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.sdl.SDLInit;
import org.lwjgl.sdl.SDLJoystick;
import org.lwjgl.sdl.SDLStdinc;

/** Liest die Funke als USB-Joystick über SDL3 (das Minecraft 26.3 mitbringt). */
public final class Radio {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("fpvdrone.properties");

    private long handle;
    private boolean initialised;
    private long lastSearch;
    private String name = "";

    private final int[] axis = {2, 0, 1, 3};          // Throttle, Roll, Pitch, Yaw
    private final double[] rest = {-1, 0, 0, 0};
    private final double[] full = {1, 1, 1, 1};
    private int modeAxis = -1;
    private double modeAcro, modeAngle;
    private int armAxis = -1;
    private double armOff, armOn;
    private boolean calibrated;

    private int step = -1;
    private double[] baseline;

    public Radio() {
        load();
    }

    public void poll() {
        if (!initialised) {
            initialised = SDLInit.SDL_InitSubSystem(SDLInit.SDL_INIT_JOYSTICK);
            if (!initialised) return;
        }
        SDLJoystick.SDL_UpdateJoysticks();
        if (handle != 0 && !SDLJoystick.SDL_JoystickConnected(handle)) {
            SDLJoystick.SDL_CloseJoystick(handle);
            handle = 0;
        }
        if (handle == 0 && System.currentTimeMillis() - lastSearch > 1000) {
            lastSearch = System.currentTimeMillis();
            open();
        }
    }

    private void open() {
        IntBuffer ids = SDLJoystick.SDL_GetJoysticks();
        if (ids == null) return;
        int chosen = 0;
        for (int i = ids.position(); i < ids.limit(); i++) {
            int id = ids.get(i);
            String n = String.valueOf(SDLJoystick.SDL_GetJoystickNameForID(id));
            String low = n.toLowerCase(java.util.Locale.ROOT);
            boolean looksLikeRadio = low.contains("radiomaster") || low.contains("pocket")
                    || low.contains("edgetx") || low.contains("opentx");
            if (chosen == 0 || looksLikeRadio) {
                chosen = id;
                name = n;
            }
        }
        SDLStdinc.SDL_free(ids);
        if (chosen != 0) handle = SDLJoystick.SDL_OpenJoystick(chosen);
    }

    public boolean connected() {
        return handle != 0;
    }

    public String name() {
        return name;
    }

    private double[] raw() {
        double[] a = new double[SDLJoystick.SDL_GetNumJoystickAxes(handle)];
        for (int i = 0; i < a.length; i++) {
            a[i] = Math.max(-1, SDLJoystick.SDL_GetJoystickAxis(handle, i) / 32767.0);
        }
        return a;
    }

    private double read(int channel, double[] a) {
        int i = axis[channel];
        if (i >= a.length) return 0;
        double v = (a[i] - rest[channel]) / (full[channel] - rest[channel]);
        if (channel == 0) return Math.max(0, Math.min(1, v));
        v = Math.max(-1, Math.min(1, v));
        return Math.abs(v) < 0.02 ? 0 : v;
    }

    /** {Throttle 0..1, Roll, Pitch, Yaw -1..1} */
    public double[] sticks() {
        if (!connected()) return new double[4];
        double[] a = raw();
        return new double[] {read(0, a), read(1, a), read(2, a), read(3, a)};
    }

    /** null, wenn kein Schalter kalibriert ist. */
    public Boolean angleSwitch() {
        if (!connected() || modeAxis < 0) return null;
        double[] a = raw();
        if (modeAxis >= a.length) return null;
        return Math.abs(a[modeAxis] - modeAngle) < Math.abs(a[modeAxis] - modeAcro);
    }

    /** null, wenn kein Arm-Schalter kalibriert ist. */
    public Boolean armSwitch() {
        if (!connected() || armAxis < 0) return null;
        double[] a = raw();
        if (armAxis >= a.length) return null;
        return Math.abs(a[armAxis] - armOn) < Math.abs(a[armAxis] - armOff);
    }

    public boolean calibrated() {
        return calibrated;
    }

    public boolean calibrating() {
        return step >= 0;
    }

    public String prompt() {
        return switch (step) {
            case 0 -> "1/7: Throttle ganz unten, andere Sticks mittig, Schalter auf ACRO und DISARM";
            case 1 -> "2/7: Throttle ganz nach OBEN halten";
            case 2 -> "3/7: Roll ganz nach RECHTS halten";
            case 3 -> "4/7: Pitch ganz nach VORNE (oben) halten";
            case 4 -> "5/7: Yaw ganz nach RECHTS halten";
            case 5 -> "6/7: Modus-Schalter auf ANGLE (ohne Schalter einfach weiter)";
            case 6 -> "7/7: Arm-Schalter auf ARM (ohne Schalter einfach weiter)";
            default -> "";
        };
    }

    /** Pro Tastendruck ein Schritt. */
    public void calibrateNext() {
        if (!connected()) {
            step = -1;
            return;
        }
        if (step < 0) {
            step = 0;
            calibrated = false;
            return;
        }
        double[] now = raw();
        if (step == 0) {
            baseline = now;
            modeAxis = -1;
            armAxis = -1;
        } else if (step <= 4) {
            int channel = step - 1;
            int best = biggestChange(now, channel);
            if (best < 0) return; // Stick wurde nicht bewegt: Schritt wiederholen
            axis[channel] = best;
            rest[channel] = baseline[best];
            full[channel] = now[best];
        } else if (step == 5) {
            int best = biggestChange(now, 4);
            if (best >= 0) {
                modeAxis = best;
                modeAcro = baseline[best];
                modeAngle = now[best];
            }
        } else {
            int best = biggestChange(now, 4);
            if (best >= 0) {
                armAxis = best;
                armOff = baseline[best];
                armOn = now[best];
            }
            step = -1;
            calibrated = true;
            save();
            return;
        }
        step++;
    }

    private int biggestChange(double[] now, int assigned) {
        int best = -1;
        double most = 0.5;
        for (int i = 0; i < now.length && i < baseline.length; i++) {
            boolean used = false;
            for (int c = 0; c < assigned; c++) used |= axis[c] == i;
            if (step == 6) used |= i == modeAxis;
            double d = Math.abs(now[i] - baseline[i]);
            if (!used && d > most) {
                most = d;
                best = i;
            }
        }
        return best;
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
            for (int c = 0; c < 4; c++) {
                axis[c] = Integer.parseInt(p.getProperty("axis" + c));
                rest[c] = Double.parseDouble(p.getProperty("rest" + c));
                full[c] = Double.parseDouble(p.getProperty("full" + c));
            }
            modeAxis = Integer.parseInt(p.getProperty("modeAxis"));
            modeAcro = Double.parseDouble(p.getProperty("modeAcro"));
            modeAngle = Double.parseDouble(p.getProperty("modeAngle"));
            armAxis = Integer.parseInt(p.getProperty("armAxis", "-1"));
            armOff = Double.parseDouble(p.getProperty("armOff", "0"));
            armOn = Double.parseDouble(p.getProperty("armOn", "0"));
            calibrated = true;
        } catch (IOException | RuntimeException e) {
            calibrated = false; // kaputte Datei: neu kalibrieren
        }
    }

    private void save() {
        Properties p = new Properties();
        for (int c = 0; c < 4; c++) {
            p.setProperty("axis" + c, Integer.toString(axis[c]));
            p.setProperty("rest" + c, Double.toString(rest[c]));
            p.setProperty("full" + c, Double.toString(full[c]));
        }
        p.setProperty("modeAxis", Integer.toString(modeAxis));
        p.setProperty("modeAcro", Double.toString(modeAcro));
        p.setProperty("modeAngle", Double.toString(modeAngle));
        p.setProperty("armAxis", Integer.toString(armAxis));
        p.setProperty("armOff", Double.toString(armOff));
        p.setProperty("armOn", Double.toString(armOn));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            p.store(w, "FPV Drone Kalibrierung");
        } catch (IOException e) {
            System.err.println("[fpvdrone] Kalibrierung nicht gespeichert: " + e);
        }
    }
}
