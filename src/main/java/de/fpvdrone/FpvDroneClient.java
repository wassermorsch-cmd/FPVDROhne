package de.fpvdrone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class FpvDroneClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register(Pairing::onUse);
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("fpvdrone", "main"));
        KeyMapping toggle = key("toggle", InputConstants.KEY_V, category);
        KeyMapping calibrate = key("calibrate", InputConstants.KEY_K, category);
        KeyMapping drone = key("drone", InputConstants.KEY_N, category);
        KeyMapping mode = key("mode", InputConstants.KEY_M, category);
        KeyMapping reset = key("reset", InputConstants.KEY_J, category);

        KeyMapping mute = key("mute", InputConstants.KEY_B, category);

        KeyMapping gate = key("gate", InputConstants.KEY_H, category);
        KeyMapping ungate = key("ungate", InputConstants.KEY_U, category);

        KeyMapping menu = key("menu", InputConstants.KEY_O, category);
        KeyMapping chunk = key("chunk", InputConstants.KEY_C, category);

        Flight flight = Flight.INSTANCE;
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                flight.active = false;
                flight.forgetPlayerFlight();
                if (flight.settings.open) flight.settings.toggle();
                flight.updateSound();
                return;
            }
            flight.radio.poll();
            while (toggle.consumeClick()) flight.toggle();
            while (calibrate.consumeClick()) {
                flight.active = false;
                if (!flight.radio.connected()) flight.say("Keine Funke gefunden.");
                flight.radio.calibrateNext();
                if (flight.radio.calibrated()) flight.say("Kalibrierung gespeichert. V startet FPV.");
            }
            while (drone.consumeClick()) flight.nextDrone();
            while (mode.consumeClick()) flight.toggleMode();
            while (reset.consumeClick()) if (flight.active) flight.reset();
            while (mute.consumeClick()) {
                flight.muted = !flight.muted;
                flight.say(flight.muted ? "Motorsound aus" : "Motorsound an");
            }
            while (gate.consumeClick()) flight.placeGate();
            while (ungate.consumeClick()) flight.removeGate();
            while (menu.consumeClick()) flight.toggleMenu();
            while (chunk.consumeClick()) flight.toggleChunkMode();
            flight.playerFlightTick();
            PadMarkers.tick(flight);
            flight.menuTick();
            flight.followHeldItem();
            flight.updateSound();
        });

        // Im Flug die normale Anzeige (Hotbar, Herzen usw.) ausblenden. Unbekannte Namen werden übersprungen.
        for (String name : new String[] {"hotbar", "armor_bar", "health_bar", "food_bar", "air_bar", "mount_health",
                "info_bar", "experience_level", "held_item_tooltip"}) {
            try {
                HudElementRegistry.replaceElement(Identifier.fromNamespaceAndPath("minecraft", name),
                        original -> (g, d) -> {
                            if (!Flight.INSTANCE.active) original.extractRenderState(g, d);
                        });
                System.out.println("[fpvdrone] HUD-Teil wird im Flug ausgeblendet: " + name);
            } catch (RuntimeException e) {
                System.err.println("[fpvdrone] HUD-Teil NICHT ausgeblendet: " + name + " (" + e + ")");
            }
        }

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fpvdrone", "osd"),
                FpvDroneClient::drawOsd);
    }

    private static void drawHorizon(GuiGraphicsExtractor g, Flight f, int cx, int cy) {
        var q = f.physics.rot;
        var forward = q.transform(new org.joml.Vector3d(0, 0, -1));
        var up = q.transform(new org.joml.Vector3d(0, 1, 0));
        var right = q.transform(new org.joml.Vector3d(1, 0, 0));
        double pitch = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, forward.y))));
        double roll = Math.atan2(-right.y, up.y);
        double offset = Math.max(-60, Math.min(60, pitch * 1.2));
        for (int t = -60; t <= 60; t += 3) {
            if (Math.abs(t) < 12) continue; // Fadenkreuz frei lassen
            int x = cx + (int) Math.round(t * Math.cos(roll));
            int y = cy + (int) Math.round(offset - t * Math.sin(roll));
            g.fill(x, y, x + 2, y + 1, 0xCCFFFFFF);
        }
    }

    private static void drawStick(GuiGraphicsExtractor g, int cx, int cy, double x, double y) {
        g.fill(cx - 18, cy - 18, cx + 19, cy + 19, 0x60000000);
        g.fill(cx - 18, cy, cx + 19, cy + 1, 0x60FFFFFF);
        g.fill(cx, cy - 18, cx + 1, cy + 19, 0x60FFFFFF);
        int px = cx + (int) Math.round(x * 16);
        int py = cy - (int) Math.round(y * 16);
        g.fill(px - 2, py - 2, px + 3, py + 3, 0xFFFFFFFF);
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.fpvdrone." + name, InputConstants.Type.KEYBOARD, code, category));
    }

    /** Rauschen wie beim alten Fernseher ohne Antenne. */
    private static void drawStatic(GuiGraphicsExtractor g, int w, int h) {
        var rnd = java.util.concurrent.ThreadLocalRandom.current();
        for (int y = 0; y < h; y += 4) {
            int x = 0;
            while (x < w) {
                int len = 3 + rnd.nextInt(18);
                int gray = 30 + rnd.nextInt(200);
                g.fill(x, y, Math.min(w, x + len), y + 4, 0xFF000000 | gray << 16 | gray << 8 | gray);
                x += len;
            }
        }
    }

    private static void drawOsd(GuiGraphicsExtractor g, DeltaTracker delta) {
        Flight f = Flight.INSTANCE;
        var font = Minecraft.getInstance().font;
        int w = g.guiWidth(), h = g.guiHeight();
        int white = 0xFFFFFFFF, yellow = 0xFFFFFF55;

        if (f.radio.calibrating()) {
            g.text(font, f.radio.prompt(), 8, 8, yellow, true);
            g.text(font, "Dann K drücken", 8, 20, white, true);
            g.text(font, f.radio.name(), 8, 32, white, true);
        }
        if (f.hasMessage()) g.text(font, f.message, 8, 48, yellow, true);
        if (f.settings.open) {
            int x = w / 2 - 100, y = h / 2 - 60;
            g.fill(x - 8, y - 8, x + 208, y + 24 + 12 * f.settings.rows() + 14, 0xC0000000);
            g.text(font, "Einstellungen: " + f.type.title, x, y, yellow, true);
            for (int i = 0; i < f.settings.rows(); i++) {
                g.text(font, f.settings.line(f.type, i), x, y + 18 + 12 * i, i == f.settings.row ? yellow : white, true);
            }
            g.text(font, "Rechter Stick: wählen/ändern   O: schließen", x - 4, y + 22 + 12 * f.settings.rows(), white, true);
            return;
        }
        if (!f.active) return;
        if (f.signalLost()) {
            drawStatic(g, w, h);
            String text = "KEIN SIGNAL";
            int tw = font.width(text);
            g.fill(w / 2 - tw / 2 - 6, h / 2 - 8, w / 2 + tw / 2 + 6, h / 2 + 8, 0xFF000000);
            g.text(font, text, w / 2 - tw / 2, h / 2 - 4, white, false);
            return;
        }

        double[] s = f.radio.sticks();
        g.fill(w / 2 - 4, h / 2, w / 2 + 5, h / 2 + 1, white);
        g.fill(w / 2, h / 2 - 4, w / 2 + 1, h / 2 + 5, white);
        g.text(font, f.type.title + "  " + (f.angleMode() ? "ANGLE" : "ACRO"), 8, h - 36, white, true);
        g.text(font, String.format("THR %3.0f%%   %3.0f km/h   H %.1f m", s[0] * 100,
                f.physics.vel.length() * 3.6,
                f.physics.pos.y - Minecraft.getInstance().player.getY()), 8, h - 24, white, true);
        if (!f.radio.connected()) g.text(font, "FUNKE GETRENNT", w / 2 - 40, h / 2 + 14, yellow, true);
        else if (f.crashed) g.text(font, "CRASH - J zum Neustart", w / 2 - 55, h / 2 + 14, yellow, true);
        else if (f.battery <= 0) g.text(font, "AKKU LEER - J zum Neustart", w / 2 - 65, h / 2 + 14, yellow, true);
        else if (!f.armed()) {
            String hint = f.radio.armSwitch() == null ? "Throttle ganz nach unten"
                    : "DISARMED: Throttle unten, Schalter aus und wieder an";
            g.text(font, hint, w / 2 - font.width(hint) / 2, h / 2 + 14, yellow, true);
        }

        // Warnung bei fast leerem Akku (blinkt)
        if (f.armed() && f.battery > 0 && f.battery < 0.15 && (System.currentTimeMillis() / 400) % 2 == 0) {
            String warn = "AKKU NIEDRIG";
            g.text(font, warn, w / 2 - font.width(warn) / 2, h / 2 - 30, 0xFFFF5555, true);
        }
        g.text(font, f.armed() ? "ARMED" : "DISARMED", 8, h - 48, f.armed() ? 0xFF55FF55 : 0xFFFFAA00, true);

        int seconds = (int) f.flightSeconds;
        double volts = f.voltage(f.armed() ? s[0] : 0);
        int batteryColor = f.battery < 0.2 ? 0xFFFF5555 : white;
        g.text(font, String.format("%d:%02d", seconds / 60, seconds % 60), w - 70, h - 36, white, true);
        g.text(font, String.format("%.1fV %d%%", volts, (int) Math.ceil(f.battery * 100)), w - 70, h - 24,
                batteryColor, true);

        if (f.soundStatus().contains("FEHLER")) g.text(font, f.soundStatus(), 8, 62, white, true);

        GateOverlay.draw(g, f);
        GateOverlay.drawPads(g, f);
        Course c = f.course;
        if (!c.gates.isEmpty()) {
            double best = c.best(f.type);
            String line = String.format("Tor %d/%d   Zeit %.2f   Letzte %s   Best %s", c.next + 1, c.gates.size(),
                    c.time, c.lastLap > 0 ? String.format("%.2f", c.lastLap) : "-",
                    best > 0 ? String.format("%.2f", best) : "-");
            g.text(font, line, w / 2 - font.width(line) / 2, 8, white, true);
        }
        drawHorizon(g, f, w / 2, h / 2);
        drawStick(g, w / 2 - 30, h - 75, s[3], s[0] * 2 - 1); // links: Yaw / Throttle
        drawStick(g, w / 2 + 30, h - 75, s[1], s[2]);         // rechts: Roll / Pitch
    }
}
