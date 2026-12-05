package de.fpvdrone;

/**
 * Flugwerte je Drohne. Hier kannst du frei tunen.
 * thrustToWeight: Schub/Gewicht. drag: Luftwiderstand (1/m). radius: Kollisionsradius in Blöcken.
 * maxRate: maximale Drehrate in Grad/s (Roll/Pitch), yawRate ebenso für Yaw.
 * expo: 0..1, macht die Stickmitte feinfühliger. response: wie schnell die Drohne den Rates folgt.
 * camTilt: Kamerawinkel in Grad. cells: Akkuzellen.
 * batterySeconds: Flugzeit bei Halbgas (ungefähr). crashSpeed: Aufprall in m/s, ab dem es kracht.
 */
public enum DroneType {
    TINY_WHOOP("Tiny Whoop", 3.0, 0.12, 0.15, 500, 400, 0.45, 18, 15, 1, 180, 9),
    FREESTYLE("5-Zoll Freestyle", 7.0, 0.030, 0.25, 700, 500, 0.35, 22, 25, 6, 240, 12),
    RACER("Racer", 10.0, 0.018, 0.22, 850, 600, 0.25, 30, 40, 6, 180, 14),
    CINEWHOOP("Cinewhoop", 3.5, 0.050, 0.30, 350, 250, 0.50, 10, 10, 4, 480, 9),
    TOOTHPICK("3-Zoll Toothpick", 6.0, 0.050, 0.18, 700, 500, 0.35, 25, 25, 3, 240, 10),
    LONG_RANGE("7-Zoll Long Range", 4.5, 0.025, 0.35, 450, 300, 0.45, 12, 20, 6, 720, 10);

    public final String title;
    public final double thrustToWeight, drag, radius, response, batterySeconds, crashSpeed;
    public double maxRate, yawRate, expo, camTilt; // im Spiel einstellbar
    public final int cells;

    DroneType(String title, double twr, double drag, double radius, double maxRate, double yawRate,
              double expo, double response, double camTilt,
              int cells, double batterySeconds, double crashSpeed) {
        this.title = title;
        this.thrustToWeight = twr;
        this.drag = drag;
        this.radius = radius;
        this.maxRate = maxRate;
        this.yawRate = yawRate;
        this.expo = expo;
        this.response = response;
        this.camTilt = camTilt;
        this.cells = cells;
        this.batterySeconds = batterySeconds;
        this.crashSpeed = crashSpeed;
    }
}
