package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Im Flug schickt der Client seine Position nicht, damit der Server-Spieler bei der Drohne bleibt (Chunk-Lader). */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
    @Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true, require = 0)
    private void fpvdrone$keepServerPosition(CallbackInfo ci) {
        if (Flight.INSTANCE.chunkLoading) ci.cancel();
    }
}
