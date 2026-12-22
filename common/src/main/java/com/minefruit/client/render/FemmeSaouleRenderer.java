package com.minefruit.client.render;

import com.minefruit.saoule.FemmeSaouleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

import java.util.Map;

public class FemmeSaouleRenderer extends GeoEntityRenderer<FemmeSaouleEntity> {
    private BakedGeoModel baked;
    private Map<GeoBone, BoneMesh> meshes = Map.of();

    public FemmeSaouleRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new FemmeSaouleModel());
        withScale(0.7f);
    }

    @Override
    public void preRender(PoseStack poseStack, FemmeSaouleEntity npc, BakedGeoModel model, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, npc, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        if (baked != model) {
            baked = model;
            meshes = BoneMesh.bake(model);
        }
    }

    /** GeckoLib only turns living entities. */
    @Override
    protected void applyRotations(FemmeSaouleEntity npc, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(npc, poseStack, ageInTicks, npc.getYRot(), partialTick, nativeScale);
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (bone.getScaleX() != 0) {            // cups and mouths that the clip has put away
            meshes.get(bone).draw(poseStack.last(), buffer, false, packedLight, packedOverlay, colour);
        }
    }
}
