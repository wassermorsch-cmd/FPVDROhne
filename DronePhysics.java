package de.fpvdrone;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Flugmodell ohne Minecraft-Abhängigkeiten. Körperachsen: x rechts, y oben, -z vorne. */
public final class DronePhysics {
    public interface Collision {
        boolean blocked(double x, double y, double z, double radius);
    }

    private static final double G = 9.81;
    private static final double ANGLE_LIMIT = Math.toRadians(55);

    public final Vector3d pos = new Vector3d();
    public final Vector3d vel = new Vector3d();
    public final Quaterniond rot = new Quaterniond();
    private final Vector3d omega = new Vector3d();
    /** Härtester Aufprall (m/s) seit dem letzten Zurücksetzen dieses Werts. */
    public double impact;

    public void reset(double x, double y, double z, double yawDegrees) {
        pos.set(x, y, z);
        vel.zero();
        impact = 0;
        omega.zero();
        rot.rotationY(Math.PI - Math.toRadians(yawDegrees));
    }

    private static double curve(double stick, double expo) {
        return stick * (1 - expo) + stick * stick * stick * expo;
    }

    /** throttle 0..1; roll/pitch/yaw -1..1 (positiv: rechts, nach vorne, rechts). */
    public void step(double dt, DroneType t, double throttle, double roll, double pitch, double yaw,
                     boolean angleMode, Collision world) {
        // Am Boden ohne genug Schub: flach liegen, nur gieren und leicht rutschen.
        boolean grounded = world.blocked(pos.x, pos.y - 0.05, pos.z, t.radius) && throttle * t.thrustToWeight < 1;
        double slidePitch = 0, slideRoll = 0;
        if (grounded) {
            if (throttle > 0.03) {
                slidePitch = pitch;
                slideRoll = roll;
            }
            pitch = 0;
            roll = 0;
            angleMode = true;
        }
        double wantX, wantZ;
        double wantY = -curve(yaw, t.expo) * Math.toRadians(t.yawRate);

        if (angleMode) {
            // Welt-Oben im Körpersystem ergibt die aktuelle Neigung, unabhängig vom Yaw.
            Vector3d up = new Quaterniond(rot).conjugate().transform(new Vector3d(0, 1, 0));
            Vector3d target = new Quaterniond()
                    .rotationX(-pitch * ANGLE_LIMIT)
                    .rotateZ(-roll * ANGLE_LIMIT)
                    .conjugate()
                    .transform(new Vector3d(0, 1, 0));
            Vector3d err = new Vector3d(target).cross(up);
            double s = err.length();
            double angle = Math.atan2(s, target.dot(up));
            if (s > 1e-6) err.mul(angle / s);
            else if (angle > 1) err.set(0, 0, angle); // genau auf dem Kopf
            double max = Math.toRadians(t.maxRate);
            wantX = clamp(err.x * 8, -max, max);
            wantZ = clamp(err.z * 8, -max, max);
        } else {
            wantX = -curve(pitch, t.expo) * Math.toRadians(t.maxRate);
            wantZ = -curve(roll, t.expo) * Math.toRadians(t.maxRate);
        }

        double blend = 1 - Math.exp(-t.response * dt);
        omega.x += (wantX - omega.x) * blend;
        omega.y += (wantY - omega.y) * blend;
        omega.z += (wantZ - omega.z) * blend;

        double speed = omega.length();
        if (speed > 1e-9) {
            rot.rotateAxis(speed * dt, omega.x / speed, omega.y / speed, omega.z / speed);
            rot.normalize();
        }

        Vector3d acc = rot.transform(new Vector3d(0, 1, 0)).mul(throttle * t.thrustToWeight * G);
        acc.y -= G;
        acc.sub(new Vector3d(vel).mul(t.drag * vel.length() + 0.1));
        vel.add(acc.mul(dt));
        if (grounded) {
            Vector3d ahead = rot.transform(new Vector3d(0, 0, -1));
            double len = Math.hypot(ahead.x, ahead.z);
            if (len > 0.1) {
                double fx = ahead.x / len, fz = ahead.z / len; // rechts ist (-fz, fx)
                vel.x += (fx * slidePitch - fz * slideRoll) * 2.5 * dt;
                vel.z += (fz * slidePitch + fx * slideRoll) * 2.5 * dt;
            }
            double friction = Math.exp(-1.5 * dt);
            vel.x *= friction;
            vel.z *= friction;
        }
        move(dt, t.radius, world);
    }

    /** Achsenweise Kollision in kleinen Schritten, damit schnelle Drohnen nicht durch Wände gehen. */
    private void move(double dt, double r, Collision world) {
        int n = Math.max(1, (int) Math.ceil(vel.length() * dt / (r * 0.8)));
        double h = dt / n;
        for (int i = 0; i < n; i++) {
            for (int axis = 0; axis < 3; axis++) {
                double v = vel.get(axis);
                if (v == 0) continue;
                Vector3d next = new Vector3d(pos);
                next.setComponent(axis, next.get(axis) + v * h);
                if (world.blocked(next.x, next.y, next.z, r)) {
                    impact = Math.max(impact, Math.abs(v));
                    vel.setComponent(axis, axis == 1 && Math.abs(v) < 1 ? 0 : -v * 0.2);
                    if (axis == 1 && v < -1) { // Reibung beim harten Aufsetzen
                        vel.x *= 0.9;
                        vel.z *= 0.9;
                    }
                } else {
                    pos.set(next);
                }
            }
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
