package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blendet im FPV-Flug die Hand mit dem Gegenstand aus. Die Namen in Minecraft 26.3 konnte ich nicht prüfen,
 * deshalb mehrere Kandidaten. Passt keiner, passiert nichts (require = 0), und das Spiel startet trotzdem.
 */
@Mixin(targets = {"net.minecraft.client.renderer.ItemInHandRenderer", "net.minecraft.client.renderer.GameRenderer"})
public abstract class HandMixin {
    @Inject(method = {"renderHandsWithItems", "submitHandsWithItems", "renderItemInHand"},
            at = @At("HEAD"), cancellable = true, require = 0)
    private void fpvdrone$hideHand(CallbackInfo ci) {
        if (Flight.INSTANCE.active) ci.cancel();
    }
}
