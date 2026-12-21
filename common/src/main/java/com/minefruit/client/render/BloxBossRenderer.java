package com.minefruit.client.render;

import com.minefruit.boss.BloxBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import java.util.IdentityHashMap;
import java.util.Map;

public class BloxBossRenderer extends GeoEntityRenderer<BloxBossEntity> {
    // a resource reload makes new models and a new renderer, so nothing has to be thrown out here
    private final Map<BakedGeoModel, Map<GeoBone, BoneMesh>> baked = new IdentityHashMap<>();
    private Map<GeoBone, BoneMesh> meshes = Map.of();
    private boolean glowing;

    public BloxBossRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new BloxBossModel());
        addRenderLayer(new AutoGlowingGeoLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, BloxBossEntity boss, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource buffers,
                               @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                glowing = true;
                super.render(poseStack, boss, model, renderType, buffers, buffer, partialTick, packedLight, packedOverlay);
                glowing = false;
            }
        });
    }

    @Override
    public void preRender(PoseStack poseStack, BloxBossEntity boss, BakedGeoModel model, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, boss, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        meshes = baked.computeIfAbsent(model, m -> BoneMesh.bake(m, getTextureLocation(boss)));
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (!bone.isHidden()) {
            meshes.get(bone).draw(poseStack.last(), buffer, glowing, packedLight, packedOverlay, colour);
        }
    }
}
