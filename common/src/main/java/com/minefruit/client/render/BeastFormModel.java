package com.minefruit.client.render;

import com.minefruit.MineFruit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;

public class BeastFormModel extends GeoModel<BeastFormAnimatable> {
    @Override
    public ResourceLocation getModelResource(BeastFormAnimatable animatable) {
        return MineFruit.id("geo/form/" + safeId(animatable) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BeastFormAnimatable animatable) {
        return MineFruit.id("textures/form/" + safeId(animatable) + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(BeastFormAnimatable animatable) {
        return MineFruit.id("animations/form/" + safeId(animatable) + ".animation.json");
    }

    /** The wheel behind the Buddha turns through every clip, one round in eight seconds. */
    @Override
    public void setCustomAnimations(BeastFormAnimatable animatable, long instanceId, AnimationState<BeastFormAnimatable> state) {
        getBone("wheel").ifPresent(wheel -> wheel.setRotZ((state.getData(DataTickets.ENTITY).tickCount % 160 + state.getPartialTick()) * Mth.TWO_PI / 160));
    }

    private static String safeId(BeastFormAnimatable animatable) {
        String id = animatable.getFormId();
        return (id == null || id.isEmpty()) ? "buddha" : id;
    }
}
