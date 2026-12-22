package com.minefruit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.minefruit.client.fx.FxRenderer;
import com.minefruit.client.render.HakiShaders;
import com.minefruit.client.render.SenseView;
import com.minefruit.client.render.Senses;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    private RenderTarget translucentTarget;
    @Shadow
    private Frustum cullingFrustum;

    /** Bodies that the Farsight Aura draws do not need the outline of the game, which takes several passes over the whole screen. */
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;shouldEntityAppearGlowing(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean minefruit$ownOutline(Minecraft mc, Entity entity, Operation<Boolean> original) {
        return !SenseView.shows(entity) && original.call(mc, entity);
    }

    /** Parts of the world that nobody has looked at yet are not built, but whoever stands there can be noticed. */
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;isSectionCompiled(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean minefruit$noticeInTheDark(boolean compiled, @Local Entity entity) {
        return compiled || Senses.sees(entity);
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderEntity(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
    private void minefruit$watch(LevelRenderer self, Entity entity, double x, double y, double z, float partialTick, PoseStack pose, MultiBufferSource buffers, Operation<Void> original) {
        HakiShaders.collect(entity);
        original.call(self, entity, x, y, z, partialTick, pose, SenseView.watch(entity, buffers));
    }

    /** Fabulous graphics put the layers of the world together in a pass that overwrites its depth, which later effects still need. */
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PostChain;process(F)V", ordinal = 1, shift = At.Shift.AFTER))
    private void minefruit$keepDepth(CallbackInfo ci) {
        this.minecraft.getMainRenderTarget().copyDepthFrom(this.translucentTarget);
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderDebug(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/Camera;)V"))
    private void minefruit$renderEffects(DeltaTracker delta, boolean blockOutline, Camera camera, GameRenderer renderer, LightTexture light, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        HakiShaders.draw();
        FxRenderer.render(camera, this.cullingFrustum, delta.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void minefruit$finish(DeltaTracker delta, boolean blockOutline, Camera camera, GameRenderer renderer, LightTexture light, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        SenseView.finish(camera, view, projection, delta.getGameTimeDeltaPartialTick(false));
    }
}
