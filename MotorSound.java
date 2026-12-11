package de.fpvdrone;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Erzeugt den Motorsound selbst (vier leicht verstimmte Motoren plus Propellerrauschen). */
public final class MotorSound {
    private static final int RATE = 44100;
    private static final double[] DETUNE = {1.0, 1.013, 0.987, 1.027};

    private volatile double targetHz = 200;
    private volatile double targetVolume;
    private Thread thread;
    private volatile String state = "nicht gestartet (nicht armed oder stumm)";

    private final double[] phase = new double[4];
    private final java.util.Random random = new java.util.Random();
    private double hz = 200, volume, noise;

    /** Lautstärke 0 bedeutet still. */
    public void set(DroneType type, double throttle, boolean running, double gain) {
        double low = switch (type) {
            case TINY_WHOOP -> 420;
            case FREESTYLE -> 180;
            case RACER -> 230;
            case CINEWHOOP -> 150;
            case TOOTHPICK -> 300;
            case LONG_RANGE -> 130;
        };
        targetHz = low * (1 + 2.2 * Math.sqrt(Math.max(0, throttle)));
        targetVolume = running ? (0.10 + 0.18 * throttle) * gain : 0;
        if (running && thread == null) {
            thread = new Thread(this::play, "fpvdrone-sound");
            thread.setDaemon(true);
            thread.start();
        }
    }

    private volatile double targetWind;
    private double wind;

    /** Fahrtwind: je schneller, desto mehr Rauschen (m/s). */
    public void speed(double metersPerSecond) {
        targetWind = Math.min(1, metersPerSecond / 25.0);
    }

    /** Diagnosezeile für die Anzeige im Spiel. */
    public String status() {
        return "Sound: " + state + ", Pegel " + Math.round(targetVolume * 100);
    }

    void fill(byte[] out) {
        for (int i = 0; i < out.length / 2; i++) {
            hz += (targetHz - hz) * 0.0008;
            volume += (targetVolume - volume) * 0.002;
            wind += (targetWind - wind) * 0.0005;
            double sum = 0;
            for (int m = 0; m < 4; m++) {
                phase[m] = (phase[m] + hz * DETUNE[m] / RATE) % 1.0;
                double a = phase[m] * 2 * Math.PI;
                sum += Math.sin(a) + 0.5 * Math.sin(2 * a) + 0.35 * Math.sin(3 * a) + 0.15 * Math.sin(5 * a);
            }
            noise += (random.nextDouble() * 2 - 1 - noise) * 0.25;
            double v = Math.max(-1, Math.min(1, (sum / 6 + noise * (0.5 + 0.8 * wind)) * volume * (1 + 0.3 * wind)));
            short s = (short) (v * 32767);
            out[2 * i] = (byte) s;
            out[2 * i + 1] = (byte) (s >> 8);
        }
    }

    private void play() {
        try {
            AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format, 8192);
                line.start();
                state = "läuft";
                byte[] buffer = new byte[1024];
                while (true) {
                    fill(buffer);
                    line.write(buffer, 0, buffer.length);
                }
            }
        } catch (Throwable e) { // Sound ist optional, das Spiel soll weiterlaufen
            state = "FEHLER " + e;
            System.err.println("[fpvdrone] Kein Motorsound: " + e);
        }
    }
}
