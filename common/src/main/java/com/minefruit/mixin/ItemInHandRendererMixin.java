package com.minefruit.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.HakiBlade;
import com.minefruit.client.render.MultiBlade;
import com.minefruit.client.render.SwingPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
    private void minefruit$hideHandInForm(AbstractClientPlayer player, float partialTicks, float pitch,
                                          InteractionHand hand, float swingProgress, ItemStack stack,
                                          float equipProgress, PoseStack poseStack, MultiBufferSource buffer,
                                          int combinedLight, CallbackInfo ci) {
        if (ClientFormCache.hasForm(player.getUUID())) {
            ci.cancel();
        }
    }

    @Shadow
    protected abstract void renderPlayerArm(PoseStack poseStack, MultiBufferSource buffer, int light, float equipProgress, float swingProgress, HumanoidArm arm);

    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
    private void minefruit$swingHand(AbstractClientPlayer player, float partialTicks, float pitch,
                                     InteractionHand hand, float swingProgress, ItemStack stack,
                                     float equipProgress, PoseStack poseStack, MultiBufferSource buffer,
                                     int combinedLight, CallbackInfo ci) {
        if (SwingPose.view(player, hand, partialTicks, poseStack) && stack.isEmpty() && !player.isInvisible()) {
            renderPlayerArm(poseStack, buffer, combinedLight, 0.0f, 0.0f, player.getMainArm().getOpposite());
        }
    }

    @ModifyVariable(method = "renderItem", at = @At("HEAD"), argsOnly = true)
    private ItemStack minefruit$oneBladePerHand(ItemStack stack, LivingEntity entity, ItemStack held, ItemDisplayContext context, boolean leftArm,
                                                PoseStack poseStack, MultiBufferSource buffer, int light) {
        return MultiBlade.inHand(entity, stack, leftArm);
    }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void minefruit$coatBlade(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftArm, PoseStack poseStack,
                                     MultiBufferSource buffer, int light, CallbackInfo ci) {
        HakiBlade.hold(entity, stack);
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void minefruit$bladeDone(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftArm, PoseStack poseStack,
                                     MultiBufferSource buffer, int light, CallbackInfo ci) {
        HakiBlade.release();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack minefruit$secondBlade(ItemStack held, @Local LocalPlayer player) {
        return MultiBlade.inOffHand(player, held);
    }
}
