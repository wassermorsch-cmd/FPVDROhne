package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Blendet im FPV-Flug Hand und Gegenstand der Ich-Perspektive aus (Name aus dem Minecraft-26.3-Log bestätigt). */
@Mixin(targets = "net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer")
public abstract class HandMixin {
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void fpvdrone$hideHand(CallbackInfo ci) {
        if (!Flight.INSTANCE.active) return;
        ci.cancel();
    }
}
