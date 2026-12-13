package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Im FPV-Flug lassen sich Inventar und andere Container-Fenster nicht öffnen. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true, require = 0)
    private void fpvdrone$noInventory(Screen screen, CallbackInfo ci) {
        if (screen == null || !Flight.INSTANCE.active) return;
        for (Class<?> c = screen.getClass(); c != null; c = c.getSuperclass()) {
            if (c.getSimpleName().equals("AbstractContainerScreen")) {
                ci.cancel();
                return;
            }
        }
    }
}
