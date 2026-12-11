package de.fpvdrone.mixin;

import de.fpvdrone.Flight;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow private boolean detached;

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Shadow protected abstract void setPosition(Vec3 position);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void fpvdrone$followDrone(float partialTick, CallbackInfo ci) {
        Flight flight = Flight.INSTANCE;
        if (!flight.active) return;
        flight.update();
        if (!flight.active) return;

        Quaternionf q = flight.freezing() ? flight.frozenRot : flight.cameraRotation();
        Vector3f forward = q.transform(new Vector3f(0, 0, -1));
        float yaw = (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
        float pitch = (float) Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, forward.y))));
        setRotation(yaw, pitch); // markiert die Matrizen als veraltet
        rotation.set(q);         // danach inklusive Roll überschreiben

        var p = flight.freezing() ? flight.frozenPos : flight.physics.pos;
        setPosition(new Vec3(p.x, p.y, p.z));
        detached = true; // eigene Figur sichtbar, keine Hand im Bild
    }
}
