package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.minefruit.saoule.FemmeSaouleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;

public class FemmeSaouleModel extends GeoModel<FemmeSaouleEntity> {
    private static final ResourceLocation MODEL = MineFruit.id("geo/npc/femme_saoule.geo.json");
    private static final ResourceLocation TEXTURE = MineFruit.id("textures/npc/femme_saoule.png");
    private static final ResourceLocation ANIMATION = MineFruit.id("animations/npc/femme_saoule.animation.json");
    private static final double SIGHT = 8.0;

    @Override
    public ResourceLocation getModelResource(FemmeSaouleEntity npc) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FemmeSaouleEntity npc) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FemmeSaouleEntity npc) {
        return ANIMATION;
    }

    /** On every screen she looks at the player in front of it, which costs neither a search nor a packet. */
    @Override
    public void setCustomAnimations(FemmeSaouleEntity npc, long instanceId, AnimationState<FemmeSaouleEntity> state) {
        GeoBone head = getAnimationProcessor().getBone("Head");
        LocalPlayer player = Minecraft.getInstance().player;
        float yaw = 0;
        float pitch = 0;
        if (player != null) {
            Vec3 to = player.getEyePosition(state.getPartialTick()).subtract(npc.getEyePosition());
            float turn = Mth.wrapDegrees((float) Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG - npc.getYRot());
            if (to.lengthSqr() < SIGHT * SIGHT && Math.abs(turn) < 100) {
                yaw = Mth.clamp(turn, -55, 55);
                pitch = Mth.clamp((float) -Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG, -25, 20);
            }
        }
        float step = Math.min(1, Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() * 0.25f);
        npc.headYaw = Mth.lerp(step, npc.headYaw, yaw);
        npc.headPitch = Mth.lerp(step, npc.headPitch, pitch);
        head.setRotX(head.getRotX() - npc.headPitch * Mth.DEG_TO_RAD);
        head.setRotY(head.getRotY() - npc.headYaw * Mth.DEG_TO_RAD);
    }
}
