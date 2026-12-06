package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blendet im FPV-Flug die Hand mit dem Gegenstand aus. In 26.3 heißt die Klasse ItemInHandRenderer, ihr Paket
 * kenne ich nicht sicher. Deshalb @Pseudo mit mehreren Kandidaten: Fehlt ein Ziel, wird es ohne Fehler übersprungen.
 */
@Pseudo
@Mixin(targets = {
        "net.minecraft.client.renderer.item.ItemInHandRenderer",
        "net.minecraft.client.renderer.entity.ItemInHandRenderer",
        "net.minecraft.client.renderer.hand.ItemInHandRenderer",
        "net.minecraft.client.renderer.player.ItemInHandRenderer",
        "net.minecraft.client.player.ItemInHandRenderer",
        "net.minecraft.client.ItemInHandRenderer"})
public abstract class HandMixin {
    @Inject(method = {"submitHandsWithItems", "renderHandsWithItems"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void fpvdrone$hideHand(CallbackInfo ci) {
        if (Flight.INSTANCE.active) ci.cancel();
    }
}
