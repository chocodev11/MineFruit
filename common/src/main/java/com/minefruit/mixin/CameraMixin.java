package com.minefruit.mixin;

import com.minefruit.client.CameraShake;
import com.minefruit.client.FollowCamera;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private float eyeHeight;
    @Shadow
    private float eyeHeightOld;
    @Shadow
    private boolean detached;
    @Shadow
    private Vec3 position;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    @Final
    private Vector3f forwards;
    @Shadow
    @Final
    private Vector3f left;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void minefruit$follow(BlockGetter level, Entity entity, boolean isDetached, boolean mirrored, float partialTick, CallbackInfo ci) {
        Vec3 eyes = entity.getPosition(partialTick).add(0, Mth.lerp(partialTick, this.eyeHeightOld, this.eyeHeight), 0);
        if (FollowCamera.frame(entity, eyes)) {
            this.setRotation(FollowCamera.yaw(), FollowCamera.pitch());
            this.setPosition(FollowCamera.place(level, entity, new Vec3(this.forwards), new Vec3(this.left)));
            this.detached = !FollowCamera.inside(entity);
        }
        float shake = CameraShake.strength(this.position, partialTick);
        if (shake > 0) {
            this.setRotation(this.yRot + shake * CameraShake.wave(partialTick, 2.1f), this.xRot + shake * CameraShake.wave(partialTick, 2.7f));
        }
    }
}
