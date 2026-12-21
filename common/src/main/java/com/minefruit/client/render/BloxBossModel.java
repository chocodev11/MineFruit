package com.minefruit.client.render;

import com.minefruit.MineFruit;
import com.minefruit.boss.BloxBossEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class BloxBossModel extends GeoModel<BloxBossEntity> {
    @Override
    public ResourceLocation getModelResource(BloxBossEntity animatable) {
        return MineFruit.id("geo/boss/" + safeId(animatable) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BloxBossEntity animatable) {
        return MineFruit.id("textures/boss/" + safeId(animatable) + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(BloxBossEntity animatable) {
        return MineFruit.id("animations/boss/" + safeId(animatable) + ".animation.json");
    }

    /** The head looks at the target on top of what the clip does with it. */
    @Override
    public void setCustomAnimations(BloxBossEntity animatable, long instanceId, AnimationState<BloxBossEntity> state) {
        GeoBone head = getAnimationProcessor().getBone("head");
        EntityModelData look = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (head != null && look != null) {
            head.setRotX(head.getRotX() + Mth.clamp(look.headPitch() * 0.6f, -25.0f, 25.0f) * Mth.DEG_TO_RAD);
            head.setRotY(head.getRotY() + Mth.clamp(look.netHeadYaw(), -60.0f, 60.0f) * Mth.DEG_TO_RAD);
        }
    }

    private static String safeId(BloxBossEntity animatable) {
        String id = animatable.getBossId();
        return (id == null || id.isEmpty()) ? "gorilla_king" : id;
    }
}
