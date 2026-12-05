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
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("fpvdrone", "main"));
        KeyMapping toggle = key("toggle", InputConstants.KEY_V, category);
        KeyMapping calibrate = key("calibrate", InputConstants.KEY_K, category);
        KeyMapping drone = key("drone", InputConstants.KEY_N, category);
        KeyMapping mode = key("mode", InputConstants.KEY_M, category);
        KeyMapping reset = key("reset", InputConstants.KEY_J, category);

        Flight flight = Flight.INSTANCE;
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                flight.active = false;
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
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fpvdrone", "osd"),
                FpvDroneClient::drawOsd);
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.fpvdrone." + name, InputConstants.Type.KEYBOARD, code, category));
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
        if (!f.active) return;

        double[] s = f.radio.sticks();
        g.fill(w / 2 - 4, h / 2, w / 2 + 5, h / 2 + 1, white);
        g.fill(w / 2, h / 2 - 4, w / 2 + 1, h / 2 + 5, white);
        g.text(font, f.type.title + "  " + (f.angleMode() ? "ANGLE" : "ACRO"), 8, h - 36, white, true);
        g.text(font, String.format("THR %3.0f%%   %3.0f km/h   H %.1f m", s[0] * 100,
                f.physics.vel.length() * 3.6,
                f.physics.pos.y - Minecraft.getInstance().player.getY()), 8, h - 24, white, true);
        if (!f.radio.connected()) g.text(font, "FUNKE GETRENNT", w / 2 - 40, h / 2 + 14, yellow, true);
        else if (!f.armed()) g.text(font, "Throttle ganz nach unten", w / 2 - 60, h / 2 + 14, yellow, true);
    }
}
