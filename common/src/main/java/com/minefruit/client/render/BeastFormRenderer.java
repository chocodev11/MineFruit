package com.minefruit.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.IdentityHashMap;
import java.util.Map;

/** Beast forms; fire and eyes shine where a form has a glow mask. */
public class BeastFormRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, BeastFormAnimatable> {
    /** The skin, and the parts of it that shine; those are null without a glow mask. */
    private record Body(Map<GeoBone, BoneMesh> skin, @Nullable Map<GeoBone, BoneMesh> light, @Nullable RenderType glow) {
    }

    private final Map<BakedGeoModel, Body> bodies = new IdentityHashMap<>();
    private Body body;
    private boolean glowing;

    public BeastFormRenderer(EntityRendererProvider.Context context, BeastFormAnimatable animatable) {
        super(context, new BeastFormModel(), animatable);
        addRenderLayer(new GeoRenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable RenderType renderType, MultiBufferSource source,
                               @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                if (buffer == null || body.glow == null) {
                    return;
                }
                glowing = true;
                reRender(model, poseStack, source, form, body.glow, source.getBuffer(body.glow), partialTick, packedLight, packedOverlay, -1);
                glowing = false;
            }
        });
    }

    @Override
    public void preRender(PoseStack poseStack, BeastFormAnimatable form, BakedGeoModel model, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        super.preRender(poseStack, form, model, buffers, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
        body = bodies.computeIfAbsent(model, m -> {
            ResourceLocation skin = getTextureLocation(form);
            ResourceLocation mask = skin.withPath(path -> path.replace(".png", "_glowmask.png"));
            boolean shines = Minecraft.getInstance().getResourceManager().getResource(mask).isPresent();
            return new Body(BoneMesh.bake(m), shines ? BoneMesh.bake(m, skin) : null, shines ? RenderType.eyes(mask) : null);
        });
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (!bone.isHidden()) {
            (glowing ? body.light : body.skin).get(bone).draw(poseStack.last(), buffer, glowing, packedLight, packedOverlay, colour);
        }
    }

    @Override
    public VertexConsumer checkAndRefreshBuffer(boolean isReRender, VertexConsumer buffer, MultiBufferSource bufferSource, RenderType renderType) {
        return glowing ? buffer : super.checkAndRefreshBuffer(isReRender, buffer, bufferSource, renderType);
    }
}
