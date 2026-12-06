package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Blendet im FPV-Flug die Hand mit dem Gegenstand aus. Greift der Name nicht, passiert nichts (require = 0). */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
public abstract class HandMixin {
    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true, require = 0)
    private void fpvdrone$hideHand(CallbackInfo ci) {
        if (Flight.INSTANCE.active) ci.cancel();
    }
}
